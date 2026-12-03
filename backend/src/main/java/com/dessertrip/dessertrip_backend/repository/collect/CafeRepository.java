package com.dessertrip.dessertrip_backend.repository.collect;

import com.dessertrip.dessertrip_backend.entity.collect.Cafe;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CafeRepository extends JpaRepository<Cafe, Integer> {

    List<Cafe> findByNameContainingIgnoreCaseOrAddressContainingIgnoreCase(String name, String address);

    /** 구글 장소 ID 로 찾기 (구글 지도 카페 ↔ 우리 카페 연결) */
    Optional<Cafe> findByGooglePlaceId(String googlePlaceId);

    List<Cafe> findByGooglePlaceIdIn(Collection<String> googlePlaceIds);
}
