-- 로그인·회원가입(#52 인증 서버 연동)에 필요한 DB 변경. 서버 코드(User, EmailVerification)에 맞춘다.
-- 이미 DB 를 만든 사람은 이 파일을 한 번 실행한다. (새로 만드는 사람은 dessertrip_schema.sql 에 포함되어 있음)
-- (DB 변경 파일 누락으로 서버가 켜지지 않던 문제 보완: 배시온, 2026-12-03)
USE dessertrip;

-- 비밀번호를 바꾼 시각 (바꾸기 전에 발급된 로그인 토큰을 막는 데 사용)
ALTER TABLE `user`
    ADD COLUMN `password_changed_at` DATETIME NULL COMMENT '비밀번호 변경 시각' AFTER `user_password`;

-- 이메일 인증번호 (회원가입·비밀번호 재설정)
CREATE TABLE IF NOT EXISTS `email_verification` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '데이터 고유 식별자',
    `email` VARCHAR(255) NOT NULL COMMENT '인증할 이메일',
    `purpose` VARCHAR(20) NOT NULL COMMENT 'SIGNUP | PASSWORD_RESET',
    `code_hash` VARCHAR(100) NOT NULL COMMENT '인증번호 해시',
    `expires_at` DATETIME NOT NULL COMMENT '인증번호 만료 시각',
    `attempts` INT NOT NULL DEFAULT 0 COMMENT '틀린 횟수',
    `verified_at` DATETIME NULL COMMENT '인증 성공 시각',
    `token_hash` VARCHAR(100) NULL COMMENT '인증 성공 후 발급한 토큰 해시',
    `token_expires_at` DATETIME NULL COMMENT '토큰 만료 시각',
    `token_used_at` DATETIME NULL COMMENT '토큰 사용 시각',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 시각',
    PRIMARY KEY (`id`),
    KEY idx_email_verification_email (email, purpose)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='이메일 인증번호';
