package com.dessertrip.dessertrip_backend.repository.collect;

import com.dessertrip.dessertrip_backend.entity.collect.PostMark;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PostMarkRepository extends JpaRepository<PostMark, Integer> {

    boolean existsByUserIdAndPostId(Integer userId, Integer postId);

    Optional<PostMark> findByUserIdAndPostId(Integer userId, Integer postId);
}