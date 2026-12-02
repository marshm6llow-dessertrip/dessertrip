package com.dessertrip.dessertrip_backend.controller.collect;

import com.dessertrip.dessertrip_backend.dto.collect.CommentCreateRequest;
import com.dessertrip.dessertrip_backend.dto.collect.CommentLikeResponse;
import com.dessertrip.dessertrip_backend.dto.collect.CommentListResponse;
import com.dessertrip.dessertrip_backend.dto.collect.CommentResponse;
import com.dessertrip.dessertrip_backend.dto.collect.CommentUpdateRequest;
import com.dessertrip.dessertrip_backend.dto.collect.MessageResponse;
import com.dessertrip.dessertrip_backend.service.collect.CommentService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class CommentController {

    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    /** 댓글·답글 목록 조회 */
    @GetMapping("/posts/{postId}/comments")
    public CommentListResponse list(
            @PathVariable Integer postId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return commentService.getComments(postId, page, size);
    }

    /** 댓글·답글 등록 */
    @PostMapping("/posts/{postId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponse create(
            @PathVariable Integer postId,
            @RequestBody CommentCreateRequest request
    ) {
        return commentService.createComment(postId, request);
    }

    /** 댓글·답글 수정 */
    @PatchMapping("/comments/{commentId}")
    public CommentResponse update(
            @PathVariable Integer commentId,
            @RequestBody CommentUpdateRequest request
    ) {
        return commentService.updateComment(commentId, request);
    }

    /** 댓글·답글 삭제 (논리 삭제) */
    @DeleteMapping("/comments/{commentId}")
    public MessageResponse delete(@PathVariable Integer commentId) {
        commentService.deleteComment(commentId);
        return new MessageResponse("댓글이 삭제되었습니다.");
    }

    /** 댓글 좋아요 등록 */
    @PostMapping("/comments/{commentId}/likes")
    public CommentLikeResponse like(@PathVariable Integer commentId) {
        return commentService.likeComment(commentId);
    }

    /** 댓글 좋아요 취소 (물리 삭제) */
    @DeleteMapping("/comments/{commentId}/likes")
    public CommentLikeResponse unlike(@PathVariable Integer commentId) {
        return commentService.unlikeComment(commentId);
    }
}