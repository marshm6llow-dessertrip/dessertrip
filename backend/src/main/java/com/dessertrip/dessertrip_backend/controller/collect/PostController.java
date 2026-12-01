package com.dessertrip.dessertrip_backend.controller.collect;

import com.dessertrip.dessertrip_backend.dto.collect.PostDetailResponse;
import com.dessertrip.dessertrip_backend.dto.collect.PostListResponse;
import com.dessertrip.dessertrip_backend.service.collect.PostService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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
}