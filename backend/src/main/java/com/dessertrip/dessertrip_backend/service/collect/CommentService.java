package com.dessertrip.dessertrip_backend.service.collect;

import com.dessertrip.dessertrip_backend.common.ApiException;
import com.dessertrip.dessertrip_backend.common.ErrorCode;
import com.dessertrip.dessertrip_backend.dto.collect.CommentCreateRequest;
import com.dessertrip.dessertrip_backend.dto.collect.CommentLikeResponse;
import com.dessertrip.dessertrip_backend.dto.collect.CommentListResponse;
import com.dessertrip.dessertrip_backend.dto.collect.CommentListResponse.CommentItem;
import com.dessertrip.dessertrip_backend.dto.collect.CommentResponse;
import com.dessertrip.dessertrip_backend.dto.collect.CommentUpdateRequest;
import com.dessertrip.dessertrip_backend.entity.collect.Comment;
import com.dessertrip.dessertrip_backend.entity.collect.CommentLike;
import com.dessertrip.dessertrip_backend.entity.collect.User;
import com.dessertrip.dessertrip_backend.repository.collect.CommentLikeRepository;
import com.dessertrip.dessertrip_backend.repository.collect.CommentRepository;
import com.dessertrip.dessertrip_backend.repository.collect.PostRepository;
import com.dessertrip.dessertrip_backend.repository.collect.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CommentService {

    private final CommentRepository commentRepository;
    private final CommentLikeRepository commentLikeRepository;
    private final PostRepository postRepository;
    private final UserRepository userRepository;
    private final CurrentUserService currentUser;

    public CommentService(
            CommentRepository commentRepository,
            CommentLikeRepository commentLikeRepository,
            PostRepository postRepository,
            UserRepository userRepository,
            CurrentUserService currentUser
    ) {
        this.commentRepository = commentRepository;
        this.commentLikeRepository = commentLikeRepository;
        this.postRepository = postRepository;
        this.userRepository = userRepository;
        this.currentUser = currentUser;
    }

    /** 댓글·답글 목록 조회 */
    @Transactional(readOnly = true)
    public CommentListResponse getComments(Integer postId, int page, int size) {
        if (!postRepository.existsById(postId)) {
            throw new ApiException(ErrorCode.NOT_FOUND, "게시글을 찾을 수 없습니다.");
        }
        if (page < 0) {
            throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "page", "0 이상이어야 합니다.");
        }
        if (size < 1) {
            throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "size", "1 이상이어야 합니다.");
        }

        Integer currentUserId = currentUser.get().getId();
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "createdAt", "id"));
        Page<Comment> commentPage = commentRepository.findByPostId(postId, pageable);

        List<Comment> content = commentPage.getContent();
        List<Integer> commentIds = content.stream().map(Comment::getId).toList();
        Set<Integer> userIds = content.stream().map(Comment::getUserId).collect(Collectors.toSet());

        Map<Integer, String> userNames = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getName));

        List<CommentLike> likes = commentIds.isEmpty()
                ? List.of()
                : commentLikeRepository.findByCommentIdIn(commentIds);

        Map<Integer, Long> likeCountMap = likes.stream()
                .collect(Collectors.groupingBy(CommentLike::getCommentId, Collectors.counting()));

        Set<Integer> likedByMe = likes.stream()
                .filter(like -> like.getUserId().equals(currentUserId))
                .map(CommentLike::getCommentId)
                .collect(Collectors.toSet());

        List<CommentItem> items = content.stream()
                .map(c -> new CommentItem(
                        c.getId(),
                        c.getParentCommentId(),
                        c.getUserId(),
                        userNames.getOrDefault(c.getUserId(), "알 수 없음"),
                        c.getCommentText(),
                        likeCountMap.getOrDefault(c.getId(), 0L),
                        likedByMe.contains(c.getId()),
                        c.getCreatedAt()
                ))
                .toList();

        return new CommentListResponse(
                items,
                commentPage.getNumber(),
                commentPage.getSize(),
                commentPage.getTotalElements(),
                commentPage.hasNext()
        );
    }

    /** 댓글·답글 등록 */
    @Transactional
    public CommentResponse createComment(Integer postId, CommentCreateRequest request) {
        User me = currentUser.get();

        if (!postRepository.existsById(postId)) {
            throw new ApiException(ErrorCode.NOT_FOUND, "게시글을 찾을 수 없습니다.");
        }
        if (request == null || request.getCommentText() == null || request.getCommentText().isBlank()) {
            throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "comment_text", "댓글 내용은 필수입니다.");
        }

        Integer parentId = request.getParentCommentId();
        if (parentId != null) {
            Comment parent = commentRepository.findById(parentId)
                    .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "부모 댓글을 찾을 수 없습니다."));
            if (!parent.getPostId().equals(postId)) {
                throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "parent_comment_id", "해당 게시글의 댓글에만 답글을 작성할 수 있습니다.");
            }
            if (parent.getParentCommentId() != null) {
                throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "parent_comment_id", "답글에는 다시 답글을 작성할 수 없습니다.");
            }
        }

        Comment saved = commentRepository.save(
                new Comment(me.getId(), postId, parentId, request.getCommentText().trim())
        );

        return new CommentResponse(
                saved.getId(),
                saved.getPostId(),
                saved.getParentCommentId(),
                me.getId(),
                me.getName(),
                saved.getCommentText(),
                0L,
                false,
                saved.getCreatedAt() != null ? saved.getCreatedAt() : LocalDateTime.now()
        );
    }

    /** 댓글·답글 수정 */
    @Transactional
    public CommentResponse updateComment(Integer commentId, CommentUpdateRequest request) {
        User me = currentUser.get();

        if (request == null || request.getCommentText() == null || request.getCommentText().isBlank()) {
            throw ApiException.ofField(ErrorCode.VALIDATION_FAILED, "comment_text", "댓글 내용은 필수입니다.");
        }

        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "댓글을 찾을 수 없습니다."));

        if (!comment.getUser().getUserId().equals(currentUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "본인이 작성한 댓글만 수정/삭제할 수 있습니다.");
        }

        comment.setCommentText(request.getCommentText().trim());

        long likeCount = commentLikeRepository.countByCommentId(commentId);
        boolean isLiked = commentLikeRepository.existsByUserIdAndCommentId(me.getId(), commentId);

        return new CommentResponse(
                comment.getId(),
                comment.getPostId(),
                comment.getParentCommentId(),
                me.getId(),
                me.getName(),
                comment.getCommentText(),
                likeCount,
                isLiked,
                comment.getCreatedAt() != null ? comment.getCreatedAt() : LocalDateTime.now()
        );
    }

    /** 댓글·답글 논리 삭제 (deleted_at) */
    @Transactional
    public void deleteComment(Integer commentId) {
        Integer userId = currentUser.get().getId();

        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "댓글을 찾을 수 없습니다."));

        if (!comment.getUser().getUserId().equals(currentUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "본인이 작성한 댓글만 수정/삭제할 수 있습니다.");
        }

        // 부모 댓글 삭제 시 달려 있는 답글들도 함께 논리 삭제 처리
        if (comment.getParentCommentId() == null) {
            List<Comment> replies = commentRepository.findByParentCommentId(comment.getId());
            if (!replies.isEmpty()) {
                commentRepository.deleteAll(replies);
            }
        }

        commentRepository.delete(comment);
    }

    /** 댓글 좋아요 등록 */
    @Transactional
    public CommentLikeResponse likeComment(Integer commentId) {
        Integer userId = currentUser.get().getId();

        if (!commentRepository.existsById(commentId)) {
            throw new ApiException(ErrorCode.NOT_FOUND, "댓글을 찾을 수 없습니다.");
        }

        if (!commentLikeRepository.existsByUserIdAndCommentId(userId, commentId)) {
            commentLikeRepository.save(new CommentLike(userId, commentId));
        }

        long likeCount = commentLikeRepository.countByCommentId(commentId);
        return new CommentLikeResponse(commentId, true, likeCount);
    }

    /** 댓글 좋아요 취소 (물리 삭제) */
    @Transactional
    public CommentLikeResponse unlikeComment(Integer commentId) {
        Integer userId = currentUser.get().getId();

        if (!commentRepository.existsById(commentId)) {
            throw new ApiException(ErrorCode.NOT_FOUND, "댓글을 찾을 수 없습니다.");
        }

        commentLikeRepository.findByUserIdAndCommentId(userId, commentId)
                .ifPresent(commentLikeRepository::delete);

        long likeCount = commentLikeRepository.countByCommentId(commentId);
        return new CommentLikeResponse(commentId, false, likeCount);
    }
}