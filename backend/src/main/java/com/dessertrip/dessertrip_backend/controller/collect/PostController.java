package com.dessertrip.dessertrip_backend.controller.collect;

import com.dessertrip.dessertrip_backend.dto.collect.PostCreateRequest;
import com.dessertrip.dessertrip_backend.dto.collect.PostDetailResponse;
import com.dessertrip.dessertrip_backend.dto.collect.PostListResponse;
import com.dessertrip.dessertrip_backend.dto.collect.PostUpdateRequest;
import com.dessertrip.dessertrip_backend.service.collect.PostService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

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

    /** 일반 게시글 작성 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PostDetailResponse create(@RequestBody PostCreateRequest request) {
        return postService.createPost(request);
    }

    /** 게시글 수정 */
    @PatchMapping("/{postId}")
    public PostDetailResponse update(
            @PathVariable Integer postId,
            @RequestBody PostUpdateRequest request
    ) {
        return postService.updatePost(postId, request);
    }

    /** 게시글 삭제 */
    @DeleteMapping("/{postId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer postId) {
        postService.deletePost(postId);
    }
}