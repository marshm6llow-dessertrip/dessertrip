package com.dessertrip.dessertrip_backend.service.collect;

import com.dessertrip.dessertrip_backend.common.ApiException;
import com.dessertrip.dessertrip_backend.common.ErrorCode;
import com.dessertrip.dessertrip_backend.common.collect.FileUrlResolver;
import com.dessertrip.dessertrip_backend.dto.collect.PostListResponse;
import com.dessertrip.dessertrip_backend.dto.collect.PostListResponse.AuthorInfo;
import com.dessertrip.dessertrip_backend.dto.collect.PostListResponse.PostSummary;
import com.dessertrip.dessertrip_backend.entity.collect.Post;
import com.dessertrip.dessertrip_backend.entity.collect.User;
import com.dessertrip.dessertrip_backend.repository.collect.PostRepository;
// TODO: UserRepository가 있는 패키지 경로로 맞춰주세요 (collect 또는 friend)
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
    private final UserRepository userRepository;
    private final CurrentUserService currentUser;
    private final FileUrlResolver urls;

    public PostService(
            PostRepository postRepository,
            UserRepository userRepository,
            CurrentUserService currentUser,
            FileUrlResolver urls
    ) {
        this.postRepository = postRepository;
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

        // 우선 최신순(createdAt DESC, id DESC)으로 정렬 (인기순은 PostLike 구현 후 확장)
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

    private PostSummary toPostSummary(Post post) {
        String thumbnailUrl = post.getImages().isEmpty()
                ? null
                : urls.toUrl(post.getImages().get(0).getImageUrl());

        String userName = userRepository.findById(post.getUserId())
                .map(User::getName)
                .orElse("알 수 없음");

        AuthorInfo author = new AuthorInfo(post.getUserId(), userName);

        // PostLike, Comment 엔티티 구현 후 실제 카운트 쿼리로 연결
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