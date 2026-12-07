package com.dessertrip.dessertrip_backend.repository.cafe;

import com.dessertrip.dessertrip_backend.entity.collect.Post;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 카페 상세 '기록' 탭: 이 카페로 공유된 커뮤니티 게시글. (담당: 배시온) */
public interface CafePostRepository extends JpaRepository<Post, Integer> {

    List<Post> findTop20ByCafeIdOrderByIdDesc(Integer cafeId);
}
