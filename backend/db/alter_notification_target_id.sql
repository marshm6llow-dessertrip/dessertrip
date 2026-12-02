-- 알림이 가리키는 대상(친구 요청·스티커 선물·스티커 요청·게시글 id)을 저장하는 컬럼 추가. (담당: 배시온)
-- 알림 화면에서 바로 수락·거절하거나 해당 화면으로 이동할 때 사용합니다.
USE dessertrip;
ALTER TABLE `notification`
    ADD COLUMN `target_id` INT NULL COMMENT '알림 대상 id (notification_type 에 따라 friend_request / sticker_share / sticker_request / post 의 id)' AFTER `notification_text`,
    ADD INDEX `idx_noti_user_created` (`user_id`, `created_at`),
    ADD INDEX `idx_noti_type_target` (`notification_type`, `target_id`);
