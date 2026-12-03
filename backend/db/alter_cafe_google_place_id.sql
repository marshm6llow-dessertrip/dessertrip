-- 구글 지도 카페와 우리 DB 카페를 연결하는 google_place_id 칸 추가. (담당: 배시온, 팀 합의 2026-12-03)
-- 이미 DB 를 만든 사람은 이 파일을 한 번 실행한다. (새로 만드는 사람은 dessertrip_schema.sql 에 포함되어 있음)
-- - 지도 핀은 구글 주변 카페로 표시하고, 누군가 그 카페에서 기록하면 장소 ID 로 cafe 행을 만든다.
-- - 같은 구글 장소가 두 번 들어가지 않도록 UNIQUE. (NULL 은 여러 개 가능 → 직접 넣은 카페는 NULL)
USE dessertrip;

ALTER TABLE `cafe`
    ADD COLUMN `google_place_id` VARCHAR(255) NULL COMMENT '구글 Places 장소 ID (구글 지도 카페와 연결, 없으면 NULL)' AFTER `id`,
    ADD UNIQUE KEY uq_cafe_google_place_id (google_place_id);
