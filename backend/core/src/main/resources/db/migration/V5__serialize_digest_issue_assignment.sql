CREATE TABLE digest_issue_lock (
    id TINYINT NOT NULL COMMENT '요약 저장과 발송 대상 조회가 공유하는 잠금 행 ID',
    PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '뉴스레터 발송일 배정과 대상 조회 순서를 보장하는 잠금';

INSERT INTO digest_issue_lock (id) VALUES (1);
