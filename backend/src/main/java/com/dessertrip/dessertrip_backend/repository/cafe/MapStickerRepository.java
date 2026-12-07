package com.dessertrip.dessertrip_backend.repository.cafe;

import com.dessertrip.dessertrip_backend.entity.collect.Dessert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

/** 지도 핀용: 구글 장소 ID 가 있는 카페들에 등록된 모든 사용자의 디저트(스티커). (담당: 배시온) */
public interface MapStickerRepository extends JpaRepository<Dessert, Integer> {

    @Query("select d from Dessert d join fetch d.sticker join fetch d.cafe c left join fetch d.category "
            + "where c.googlePlaceId in :placeIds order by d.createdAt desc")
    List<Dessert> findByCafeGooglePlaceIds(@Param("placeIds") Collection<String> placeIds);

    /** 카페 상세 메뉴 탭: 한 카페에 기록된 모든 디저트 (최신순) */
    @Query("select d from Dessert d join fetch d.sticker left join fetch d.category "
            + "where d.cafe.id = :cafeId order by d.createdAt desc")
    List<Dessert> findByCafeId(@Param("cafeId") Integer cafeId);
}
