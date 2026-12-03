package com.dessertrip.dessertrip_backend.repository.collect;

import com.dessertrip.dessertrip_backend.entity.collect.PostLike;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PostLikeRepository extends JpaRepository<PostLike, Integer> {

    boolean existsByUserIdAndPostId(Integer userId, Integer postId);

    Optional<PostLike> findByUserIdAndPostId(Integer userId, Integer postId);

    long countByPostId(Integer postId);
}