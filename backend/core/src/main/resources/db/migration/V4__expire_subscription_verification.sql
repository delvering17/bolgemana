ALTER TABLE subscribers
    ADD COLUMN verify_token_expires_at DATETIME NULL COMMENT '이메일 인증 토큰 만료 일시 (KST)' AFTER verify_token,
    MODIFY COLUMN verify_token VARCHAR(64) NULL COMMENT '이메일 인증 토큰의 SHA-256 해시',
    MODIFY COLUMN manage_token VARCHAR(64) COLLATE utf8mb4_0900_bin NOT NULL COMMENT '구독 관리 및 수신거부용 토큰';

UPDATE subscribers
SET verify_token = SHA2(verify_token, 256)
WHERE verify_token IS NOT NULL;
