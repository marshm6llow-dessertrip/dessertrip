package com.dessertrip.dessertrip_backend.service.collect;

import com.dessertrip.dessertrip_backend.common.ApiException;
import com.dessertrip.dessertrip_backend.common.ErrorCode;
import com.dessertrip.dessertrip_backend.common.collect.FileUrlResolver;
import com.dessertrip.dessertrip_backend.common.collect.UploadPolicy;
import com.dessertrip.dessertrip_backend.dto.collect.PostCreateRequest;
import com.dessertrip.dessertrip_backend.dto.collect.PostDetailResponse;
import com.dessertrip.dessertrip_backend.dto.collect.PostListResponse;
import com.dessertrip.dessertrip_backend.dto.collect.PostListResponse.AuthorInfo;
import com.dessertrip.dessertrip_backend.dto.collect.PostListResponse.PostSummary;
import com.dessertrip.dessertrip_backend.dto.collect.PostUpdateRequest;
import com.dessertrip.dessertrip_backend.entity.collect.Dessert;
import com.dessertrip.dessertrip_backend.entity.collect.Post;
import com.dessertrip.dessertrip_backend.entity.collect.PostCategory;
import com.dessertrip.dessertrip_backend.entity.collect.PostImage;
import com.dessertrip.dessertrip_backend.entity.collect.User;
import com.dessertrip.dessertrip_backend.repository.collect.CommentRepository;
import com.dessertrip.dessertrip_backend.repository.collect.PostCategoryRepository;
import com.dessertrip.dessertrip_backend.repository.collect.PostLikeRepository;
import com.dessertrip.dessertrip_backend.repository.collect.PostMarkRepository;
import com.dessertrip.dessertrip_backend.repository.collect.PostRepository;
import com.dessertrip.dessertrip_backend.repository.collect.DessertRepository;
import com.dessertrip.dessertrip_backend.repository.collect.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class PostService {

    private final PostRepository postRepository;
    private final PostCategoryRepository postCategoryRepository;
    private final UserRepository userRepository;
    private final CommentRepository commentRepository;
    private final PostLikeRepository postLikeRepository;
    private final PostMarkRepository postMarkRepository;
    private final CurrentUserService currentUser;
    private final FileStorageService fileStorage;
    private final FileUrlResolver urls;
    private final DessertRepository dessertRepository;

    public PostService(
            PostRepository postRepository,
            PostCategoryRepository postCategoryRepository,
            UserRepository userRepository,
            CommentRepository commentRepository,
            PostLikeRepository postLikeRepository,
            PostMarkRepository postMarkRepository,
            DessertRepository dessertRepository,
            CurrentUserService currentUser,
            FileStorageService fileStorage,
            FileUrlResolver urls
    ) {
        this.postRepository = postRepository;
        this.postCategoryRepository = postCategoryRepository;
        this.userRepository = userRepository;
        this.commentRepository = commentRepository;
        this.postLikeRepository = postLikeRepository;
        this.postMarkRepository = postMarkRepository;
        this.currentUser = currentUser;
        this.fileStorage = fileStorage;
        this.urls = urls;
        this.dessertRepository = dessertRepository;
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

        Page<Post> postPage;
        if ("popular".equals(order) && authorId == null) {
            postPage = postRepository.findAllOrderByPopular(PageRequest.of(page, size));
        } else {
            Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
            postPage = (authorId != null)
                    ? postRepository.findByUserId(authorId, pageable)
                    : postRepository.findAll(pageable);
        }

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
        Integer currentUserId = currentUser.get().getId();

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

        String postText = post.getPostText();
        var dessertOpt = (post.getDessertId() != null)
                ? dessertRepository.findById(post.getDessertId())
                : java.util.Optional.<Dessert>empty();

        if (dessertOpt.isPresent()) {
            Dessert dessert = dessertOpt.get();
            // 1) 후기 본문이 Post에 비어 있으면 Dessert의 테이스팅 노트 본문으로 채움
            if ((postText == null || postText.isBlank()) && dessert.getDescription() != null) {
                postText = dessert.getDescription();
            }
            // 2) 사진이 Post에 비어 있으면 Dessert 첨부 사진 -> 스티커 이미지 순으로 채움
            if (imageUrls.isEmpty()) {
                List<String> dessertFiles = dessert.imageFileNames();
                if (!dessertFiles.isEmpty()) {
                    imageUrls = dessertFiles.stream()
                            .map(urls::toUrl)
                            .toList();
                } else if (dessert.getSticker() != null && dessert.getSticker().getImgUrl() != null) {
                    imageUrls = List.of(urls.toUrl(dessert.getSticker().getImgUrl()));
                }
            }
        }

        long likeCount = postLikeRepository.countByPostId(post.getId());
        long commentCount = commentRepository.countByPostId(post.getId());
        boolean isLiked = postLikeRepository.existsByUserIdAndPostId(currentUserId, post.getId());
        boolean isBookmarked = postMarkRepository.existsByUserIdAndPostId(currentUserId, post.getId());

        PostDetailResponse response = new PostDetailResponse(
                post.getId(),
                post.getPostTitle(),
                postText,
                category,
                author,
                post.getCafeId(),
                post.getDessertId(),
                post.getCafeMenuId(),
                post.getVisitDate(),
                post.getRating(),
                post.getStickerId(),
                imageUrls,
                likeCount,
                commentCount,
                isLiked,
                isBookmarked,
                post.getCreatedAt()
        );

        dessertOpt.ifPresent(dessert -> {
            var cafe = dessert.getCafe();
            String cafeName = (cafe != null) ? cafe.getName() : null;
            String cafeAddress = (cafe != null) ? cafe.getAddress() : null;
            Double cafeLat = (cafe != null) ? cafe.getLatitude() : null;
            Double cafeLng = (cafe != null) ? cafe.getLongitude() : null;
            String dessertName = Dessert.UNNAMED.equals(dessert.getName()) ? null : dessert.getName();
            String dessertCategoryName = (dessert.getCategory() != null) ? dessert.getCategory().getName() : null;
            response.setTastingNoteInfo(cafeName, cafeAddress, cafeLat, cafeLng, dessertName, dessertCategoryName);

            if (response.getVisitDate() == null && dessert.getVisitDate() != null) {
                response.setVisitDate(dessert.getVisitDate());
            }
        });

        return response;
    }

    @Transactional
    public PostDetailResponse createPost(PostCreateRequest request, List<MultipartFile> newPhotos) {
        Integer userId = currentUser.get().getId();

        if (request == null || request.getPostTitle() == null || request.getPostTitle().isBlank()) {
            throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "post_title", "게시글 제목은 필수입니다.");
        }

        PostCategory generalCategory = postCategoryRepository.findById(1)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "일반 게시글 카테고리를 찾을 수 없습니다."));

        List<String> initialFiles = (request.getImages() != null) ? new ArrayList<>(request.getImages()) : new ArrayList<>();
        List<MultipartFile> photos = (newPhotos == null)
                ? List.of()
                : newPhotos.stream().filter(f -> f != null && !f.isEmpty()).toList();

        if (initialFiles.size() + photos.size() > UploadPolicy.MAX_IMAGE_COUNT) {
            throw ApiException.ofField(ErrorCode.TOO_MANY_PHOTOS, "images",
                    "사진은 최대 " + UploadPolicy.MAX_IMAGE_COUNT + "장까지 등록할 수 있습니다.");
        }

        List<String> savedFiles = new ArrayList<>();
        try {
            for (MultipartFile photo : photos) {
                savedFiles.add(fileStorage.store(photo, "photos"));
            }

            List<String> allFiles = new ArrayList<>(initialFiles);
            allFiles.addAll(savedFiles);

            Post post = new Post(userId, generalCategory, request.getPostTitle().trim());
            post.updateContent(null, request.getPostText());
            if (!allFiles.isEmpty()) {
                post.replaceImages(allFiles);
            }

            Post saved = postRepository.save(post);
            return getPostDetail(saved.getId());
        } catch (RuntimeException e) {
            savedFiles.forEach(fileStorage::deleteQuietly);
            throw e;
        }
    }

    @Transactional
    public PostDetailResponse updatePost(Integer postId, PostUpdateRequest request, List<MultipartFile> newPhotos) {
        Integer userId = currentUser.get().getId();

        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "게시글을 찾을 수 없습니다."));

        if (!post.getUserId().equals(userId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "본인이 작성한 게시글만 수정할 수 있습니다.");
        }

        if (request != null && request.getPostTitle() != null && request.getPostTitle().isBlank()) {
            throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "post_title", "게시글 제목은 비워둘 수 없습니다.");
        }

        List<MultipartFile> photos = (newPhotos == null)
                ? List.of()
                : newPhotos.stream().filter(f -> f != null && !f.isEmpty()).toList();

        boolean hasImageChange = !photos.isEmpty()
                || (request != null && (request.getKeepImages() != null || request.getImages() != null));

        List<String> savedFiles = new ArrayList<>();
        try {
            if (hasImageChange) {
                List<String> current = post.getImages().stream().map(PostImage::getImageUrl).toList();
                List<String> keep = new ArrayList<>();

                if (request != null && request.getImages() != null) {
                    keep.addAll(request.getImages());
                } else if (request == null || request.getKeepImages() == null) {
                    keep.addAll(current);
                } else {
                    Set<String> owned = new LinkedHashSet<>(current);
                    for (String url : request.getKeepImages()) {
                        String fileName = urls.toFileName(url);
                        if (fileName != null && owned.contains(fileName) && !keep.contains(fileName)) {
                            keep.add(fileName);
                        }
                    }
                }

                if (keep.size() + photos.size() > UploadPolicy.MAX_IMAGE_COUNT) {
                    throw ApiException.ofField(ErrorCode.TOO_MANY_PHOTOS, "images",
                            "사진은 최대 " + UploadPolicy.MAX_IMAGE_COUNT + "장까지 등록할 수 있습니다.");
                }

                for (MultipartFile photo : photos) {
                    savedFiles.add(fileStorage.store(photo, "photos"));
                }

                List<String> allFiles = new ArrayList<>(keep);
                allFiles.addAll(savedFiles);
                post.replaceImages(allFiles);
            }

            if (request != null) {
                String trimmedTitle = (request.getPostTitle() != null) ? request.getPostTitle().trim() : null;
                post.updateContent(trimmedTitle, request.getPostText());
            }

            return getPostDetail(post.getId());
        } catch (RuntimeException e) {
            savedFiles.forEach(fileStorage::deleteQuietly);
            throw e;
        }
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

        long likeCount = postLikeRepository.countByPostId(post.getId());
        long commentCount = commentRepository.countByPostId(post.getId());

        Integer categoryId = (post.getPostCategory() != null) ? post.getPostCategory().getId() : 1;

        return new PostSummary(
                post.getId(),
                categoryId,
                post.getPostTitle(),
                author,
                thumbnailUrl,
                likeCount,
                commentCount,
                post.getCreatedAt()
        );
    }
}