package com.dessertrip.dessertrip_backend.repository.cafe;

import com.dessertrip.dessertrip_backend.entity.cafe.CafeMark;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** 카페 북마크. (담당: 배시온) */
public interface CafeMarkRepository extends JpaRepository<CafeMark, Integer> {

    boolean existsByUserIdAndCafeId(Integer userId, Integer cafeId);

    Optional<CafeMark> findByUserIdAndCafeId(Integer userId, Integer cafeId);

    long countByCafeId(Integer cafeId);

    List<CafeMark> findByUserIdOrderByIdDesc(Integer userId);
}
