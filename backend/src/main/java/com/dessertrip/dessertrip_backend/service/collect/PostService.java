package com.dessertrip.dessertrip_backend.service.collect;

import com.dessertrip.dessertrip_backend.common.ApiException;
import com.dessertrip.dessertrip_backend.common.ErrorCode;
import com.dessertrip.dessertrip_backend.common.collect.FileUrlResolver;
import com.dessertrip.dessertrip_backend.dto.collect.PostCreateRequest;
import com.dessertrip.dessertrip_backend.dto.collect.PostDetailResponse;
import com.dessertrip.dessertrip_backend.dto.collect.PostListResponse;
import com.dessertrip.dessertrip_backend.dto.collect.PostListResponse.AuthorInfo;
import com.dessertrip.dessertrip_backend.dto.collect.PostListResponse.PostSummary;
import com.dessertrip.dessertrip_backend.dto.collect.PostUpdateRequest;
import com.dessertrip.dessertrip_backend.entity.collect.Post;
import com.dessertrip.dessertrip_backend.entity.collect.PostCategory;
import com.dessertrip.dessertrip_backend.entity.collect.User;
import com.dessertrip.dessertrip_backend.repository.collect.PostCategoryRepository;
import com.dessertrip.dessertrip_backend.repository.collect.PostRepository;
import com.dessertrip.dessertrip_backend.repository.collect.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PostService {

    private final PostRepository postRepository;
    private final PostCategoryRepository postCategoryRepository;
    private final UserRepository userRepository;
    private final CurrentUserService currentUser;
    private final FileUrlResolver urls;

    public PostService(
            PostRepository postRepository,
            PostCategoryRepository postCategoryRepository,
            UserRepository userRepository,
            CurrentUserService currentUser,
            FileUrlResolver urls
    ) {
        this.postRepository = postRepository;
        this.postCategoryRepository = postCategoryRepository;
        this.userRepository = userRepository;
        this.currentUser = currentUser;
        this.urls = urls;
    }

    @Transactional(readOnly = true)
    public PostListResponse getPostList(String sort, int page, int size, Integer authorId) {
        String order = (sort == null || sort.isBlank()) ? "latest" : sort.trim();
        if (!List.of("latest", "popular").contains(order)) {
            throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "sort", "latest 또는 popular 중 하나여야 합니다.");
        }
        if (page < 0) {
            throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "page", "0 이상이어야 합니다.");
        }
        if (size < 1) {
            throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "size", "1 이상이어야 합니다.");
        }

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));

        Page<Post> postPage = (authorId != null)
                ? postRepository.findByUserId(authorId, pageable)
                : postRepository.findAll(pageable);

        List<PostSummary> summaries = postPage.getContent().stream()
                .map(this::toPostSummary)
                .toList();

        return new PostListResponse(
                summaries,
                postPage.getNumber(),
                postPage.getSize(),
                postPage.getTotalElements(),
                postPage.hasNext()
        );
    }

    @Transactional(readOnly = true)
    public PostDetailResponse getPostDetail(Integer postId) {
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "게시글을 찾을 수 없습니다."));

        String userName = userRepository.findById(post.getUserId())
                .map(User::getName)
                .orElse("알 수 없음");

        PostDetailResponse.AuthorInfo author = new PostDetailResponse.AuthorInfo(post.getUserId(), userName);

        PostDetailResponse.CategoryInfo category = new PostDetailResponse.CategoryInfo(
                post.getPostCategory().getId(),
                post.getPostCategory().getName()
        );

        List<String> imageUrls = post.getImages().stream()
                .map(img -> urls.toUrl(img.getImageUrl()))
                .toList();

        return new PostDetailResponse(
                post.getId(),
                post.getPostTitle(),
                post.getPostText(),
                category,
                author,
                post.getCafeId(),
                post.getDessertId(),
                post.getCafeMenuId(),
                post.getVisitDate(),
                post.getRating(),
                post.getStickerId(),
                imageUrls,
                0L,
                0L,
                false,
                false,
                post.getCreatedAt()
        );
    }

    @Transactional
    public PostDetailResponse createPost(PostCreateRequest request) {
        Integer userId = currentUser.get().getId();

        if (request.getPostTitle() == null || request.getPostTitle().isBlank()) {
            throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "post_title", "게시글 제목은 필수입니다.");
        }

        PostCategory generalCategory = postCategoryRepository.findById(1)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "일반 게시글 카테고리를 찾을 수 없습니다."));

        Post post = new Post(userId, generalCategory, request.getPostTitle().trim());
        post.updateContent(null, request.getPostText());
        if (request.getImages() != null) {
            post.replaceImages(request.getImages());
        }

        Post saved = postRepository.save(post);
        return getPostDetail(saved.getId());
    }

    @Transactional
    public PostDetailResponse updatePost(Integer postId, PostUpdateRequest request) {
        Integer userId = currentUser.get().getId();

        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "게시글을 찾을 수 없습니다."));

        if (!post.getUserId().equals(userId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "본인이 작성한 게시글만 수정할 수 있습니다.");
        }

        // 자유 게시글(id=1)이 아닌 테이스팅 노트 공유글(dessertId != null)은 커뮤니티에서 수정 차단
        if (!post.getPostCategory().getId().equals(1) || post.getDessertId() != null) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "테이스팅 노트 공유 게시글은 커뮤니티에서 수정할 수 없습니다.");
        }

        if (request.getPostTitle() != null && request.getPostTitle().isBlank()) {
            throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "post_title", "게시글 제목은 비워둘 수 없습니다.");
        }

        String trimmedTitle = (request.getPostTitle() != null) ? request.getPostTitle().trim() : null;
        post.updateContent(trimmedTitle, request.getPostText());

        if (request.getImages() != null) {
            post.replaceImages(request.getImages());
        }

        return getPostDetail(post.getId());
    }

    @Transactional
    public void deletePost(Integer postId) {
        Integer userId = currentUser.get().getId();

        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "게시글을 찾을 수 없습니다."));

        if (!post.getUserId().equals(userId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "본인이 작성한 게시글만 삭제할 수 있습니다.");
        }

        postRepository.delete(post);
    }

    private PostSummary toPostSummary(Post post) {
        String thumbnailUrl = post.getImages().isEmpty()
                ? null
                : urls.toUrl(post.getImages().get(0).getImageUrl());

        String userName = userRepository.findById(post.getUserId())
                .map(User::getName)
                .orElse("알 수 없음");

        AuthorInfo author = new AuthorInfo(post.getUserId(), userName);

        long likeCount = 0L;
        long commentCount = 0L;

        return new PostSummary(
                post.getId(),
                post.getPostTitle(),
                author,
                thumbnailUrl,
                likeCount,
                commentCount,
                post.getCreatedAt()
        );
    }
}