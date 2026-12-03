package com.dessertrip.dessertrip_backend.controller.collect;

import com.dessertrip.dessertrip_backend.dto.collect.PostBookmarkResponse;
import com.dessertrip.dessertrip_backend.dto.collect.PostLikeResponse;
import com.dessertrip.dessertrip_backend.service.collect.PostReactionService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/posts")
public class PostReactionController {

    private final PostReactionService postReactionService;

    public PostReactionController(PostReactionService postReactionService) {
        this.postReactionService = postReactionService;
    }

    /** 게시글 좋아요 등록 */
    @PostMapping("/{postId}/likes")
    public PostLikeResponse like(@PathVariable Integer postId) {
        return postReactionService.likePost(postId);
    }

    /** 게시글 좋아요 취소 */
    @DeleteMapping("/{postId}/likes")
    public PostLikeResponse unlike(@PathVariable Integer postId) {
        return postReactionService.unlikePost(postId);
    }

    /** 게시글 북마크 등록 */
    @PostMapping("/{postId}/bookmarks")
    public PostBookmarkResponse bookmark(@PathVariable Integer postId) {
        return postReactionService.bookmarkPost(postId);
    }

    /** 게시글 북마크 해제 */
    @DeleteMapping("/{postId}/bookmarks")
    public PostBookmarkResponse unbookmark(@PathVariable Integer postId) {
        return postReactionService.unbookmarkPost(postId);
    }
}