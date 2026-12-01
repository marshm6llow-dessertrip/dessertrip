package com.dessertrip.dessertrip_backend.controller.collect;

import com.dessertrip.dessertrip_backend.dto.collect.PostCreateRequest;
import com.dessertrip.dessertrip_backend.dto.collect.PostDetailResponse;
import com.dessertrip.dessertrip_backend.dto.collect.PostListResponse;
import com.dessertrip.dessertrip_backend.dto.collect.PostUpdateRequest;
import com.dessertrip.dessertrip_backend.service.collect.PostService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/posts")
public class PostController {

    private final PostService postService;

    public PostController(PostService postService) {
        this.postService = postService;
    }

    /** 게시글 통합 목록 조회 */
    @GetMapping
    public PostListResponse list(
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) Integer author
    ) {
        return postService.getPostList(sort, page, size, author);
    }

    /** 게시글 상세 조회 */
    @GetMapping("/{postId}")
    public PostDetailResponse detail(@PathVariable Integer postId) {
        return postService.getPostDetail(postId);
    }

    /** 일반 게시글 작성 (JSON 전용) */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public PostDetailResponse create(@RequestBody PostCreateRequest request) {
        return postService.createPost(request, List.of());
    }

    /** 일반 게시글 작성 (사진 파일 첨부: multipart/form-data) */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public PostDetailResponse createWithPhotos(
            @RequestPart("request") PostCreateRequest request,
            @RequestPart(value = "photos", required = false) List<MultipartFile> photos
    ) {
        return postService.createPost(request, photos);
    }

    /** 게시글 수정 (JSON 전용) */
    @PatchMapping(value = "/{postId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public PostDetailResponse update(
            @PathVariable Integer postId,
            @RequestBody PostUpdateRequest request
    ) {
        return postService.updatePost(postId, request, List.of());
    }

    /** 게시글 수정 (사진 파일 첨부: multipart/form-data) */
    @PatchMapping(value = "/{postId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PostDetailResponse updateWithPhotos(
            @PathVariable Integer postId,
            @RequestPart(value = "request", required = false) PostUpdateRequest request,
            @RequestPart(value = "photos", required = false) List<MultipartFile> photos
    ) {
        return postService.updatePost(postId, request, photos);
    }

    /** 게시글 삭제 */
    @DeleteMapping("/{postId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer postId) {
        postService.deletePost(postId);
    }
}