package com.dessertrip.dessertrip_backend.repository.collect;

import com.dessertrip.dessertrip_backend.entity.collect.CommentLike;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CommentLikeRepository extends JpaRepository<CommentLike, Integer> {

    boolean existsByUserIdAndCommentId(Integer userId, Integer commentId);

    Optional<CommentLike> findByUserIdAndCommentId(Integer userId, Integer commentId);

    long countByCommentId(Integer commentId);

    List<CommentLike> findByCommentIdIn(Collection<Integer> commentIds);

    void deleteByCommentId(Integer commentId);
}