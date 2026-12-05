-- 공유된 테이스팅 노트의 디저트 카테고리 보존
ALTER TABLE post
    ADD COLUMN dessert_category_id INT DEFAULT NULL
        COMMENT '공유 당시 디저트 카테고리 ID'
        AFTER dessert_id,
    ADD CONSTRAINT fk_post_dessert_category
        FOREIGN KEY (dessert_category_id)
        REFERENCES dessert_category (id);

-- 기존 공유 게시글의 카테고리 보완
UPDATE post p
JOIN dessert d ON p.dessert_id = d.id
JOIN post_category pc ON p.post_category_id = pc.id
SET p.dessert_category_id = d.dessert_category_id
WHERE pc.category_name = '테이스팅 노트'
  AND p.dessert_category_id IS NULL;
