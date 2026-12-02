package com.dessertrip.dessertrip_backend.service.collect;

import com.dessertrip.dessertrip_backend.common.ApiException;
import com.dessertrip.dessertrip_backend.common.ErrorCode;
import com.dessertrip.dessertrip_backend.dto.collect.PostBookmarkResponse;
import com.dessertrip.dessertrip_backend.dto.collect.PostLikeResponse;
import com.dessertrip.dessertrip_backend.entity.collect.PostLike;
import com.dessertrip.dessertrip_backend.entity.collect.PostMark;
import com.dessertrip.dessertrip_backend.repository.collect.PostLikeRepository;
import com.dessertrip.dessertrip_backend.repository.collect.PostMarkRepository;
import com.dessertrip.dessertrip_backend.repository.collect.PostRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PostReactionService {

    private final PostRepository postRepository;
    private final PostLikeRepository postLikeRepository;
    private final PostMarkRepository postMarkRepository;
    private final CurrentUserService currentUser;

    public PostReactionService(
            PostRepository postRepository,
            PostLikeRepository postLikeRepository,
            PostMarkRepository postMarkRepository,
            CurrentUserService currentUser
    ) {
        this.postRepository = postRepository;
        this.postLikeRepository = postLikeRepository;
        this.postMarkRepository = postMarkRepository;
        this.currentUser = currentUser;
    }

    /** 게시글 좋아요 등록 */
    @Transactional
    public PostLikeResponse likePost(Integer postId) {
        Integer userId = currentUser.get().getId();

        if (!postRepository.existsById(postId)) {
            throw new ApiException(ErrorCode.NOT_FOUND, "게시글을 찾을 수 없습니다.");
        }

        if (!postLikeRepository.existsByUserIdAndPostId(userId, postId)) {
            postLikeRepository.save(new PostLike(userId, postId));
        }

        long likeCount = postLikeRepository.countByPostId(postId);
        return new PostLikeResponse(postId, true, likeCount);
    }

    /** 게시글 좋아요 취소 (물리 삭제) */
    @Transactional
    public PostLikeResponse unlikePost(Integer postId) {
        Integer userId = currentUser.get().getId();

        if (!postRepository.existsById(postId)) {
            throw new ApiException(ErrorCode.NOT_FOUND, "게시글을 찾을 수 없습니다.");
        }

        postLikeRepository.findByUserIdAndPostId(userId, postId)
                .ifPresent(postLikeRepository::delete);

        long likeCount = postLikeRepository.countByPostId(postId);
        return new PostLikeResponse(postId, false, likeCount);
    }

    /** 게시글 북마크 등록 */
    @Transactional
    public PostBookmarkResponse bookmarkPost(Integer postId) {
        Integer userId = currentUser.get().getId();

        if (!postRepository.existsById(postId)) {
            throw new ApiException(ErrorCode.NOT_FOUND, "게시글을 찾을 수 없습니다.");
        }

        if (!postMarkRepository.existsByUserIdAndPostId(userId, postId)) {
            postMarkRepository.save(new PostMark(userId, postId));
        }

        return new PostBookmarkResponse(postId, true);
    }

    /** 게시글 북마크 해제 (물리 삭제) */
    @Transactional
    public PostBookmarkResponse unbookmarkPost(Integer postId) {
        Integer userId = currentUser.get().getId();

        if (!postRepository.existsById(postId)) {
            throw new ApiException(ErrorCode.NOT_FOUND, "게시글을 찾을 수 없습니다.");
        }

        postMarkRepository.findByUserIdAndPostId(userId, postId)
                .ifPresent(postMarkRepository::delete);

        return new PostBookmarkResponse(postId, false);
    }
}