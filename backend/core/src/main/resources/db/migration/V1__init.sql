CREATE TABLE tools (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '툴 PK',
    slug         VARCHAR(50)  NOT NULL COMMENT 'URL 및 코드 식별용 영문 슬러그 (예: codex, claude-code)',
    display_name VARCHAR(100) NOT NULL COMMENT '화면에 표시되는 툴 이름',
    source_type  VARCHAR(30)  NOT NULL COMMENT '수집 소스 유형 (GITHUB_RELEASES, HTML_CHANGELOG)',
    source_url   VARCHAR(500) NOT NULL COMMENT '공식 릴리즈/체인지로그 수집 URL',
    etag         VARCHAR(255) NULL COMMENT 'HTTP 조건부 요청용 ETag (If-None-Match 캐시 키)',
    is_active    BOOLEAN      NOT NULL DEFAULT TRUE COMMENT '수집 및 구독 노출 활성화 여부',
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 일시',
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_tools_slug UNIQUE (slug)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '수집 대상 AI 툴 목록';

CREATE TABLE raw_updates (
    id               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '원본 업데이트 PK',
    tool_id          BIGINT       NOT NULL COMMENT '툴 ID (tools.id 논리 참조)',
    external_id      VARCHAR(255) NOT NULL COMMENT '외부 소스의 고유 식별자 (예: GitHub Release ID, 중복 수집 방지용)',
    content_hash     CHAR(64)     NOT NULL COMMENT '원본 제목+본문 SHA-256 해시 (내용 변경 및 중복 판별용)',
    raw_title        VARCHAR(500) NOT NULL COMMENT '수집된 원본 제목',
    raw_body         MEDIUMTEXT   NOT NULL COMMENT '수집된 원본 본문',
    source_url       VARCHAR(500) NOT NULL COMMENT '해당 업데이트 원문 링크',
    published_at     DATETIME     NULL COMMENT '원본 게시 일시',
    collected_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '수집 일시',
    summarize_status VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT 'AI 요약 처리 상태 (PENDING, DONE, FAILED)',
    retry_count      INT          NOT NULL DEFAULT 0 COMMENT 'AI 요약 실패 시 재시도 횟수',
    PRIMARY KEY (id),
    CONSTRAINT uk_raw_updates_tool_external UNIQUE (tool_id, external_id),
    INDEX idx_raw_updates_status (summarize_status, retry_count)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '수집된 AI 툴 원본 업데이트 내역';

CREATE TABLE update_summaries (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '업데이트 요약 PK',
    raw_update_id   BIGINT       NOT NULL COMMENT '원본 업데이트 ID (raw_updates.id 논리 참조, 1:1)',
    tool_id         BIGINT       NOT NULL COMMENT '툴 ID (tools.id 논리 참조)',
    digest_date     DATE         NOT NULL COMMENT '발송 대상 다이제스트 기준일 (KST, 아카이브 조회 키)',
    title_ko        VARCHAR(300) NOT NULL COMMENT 'AI가 생성한 한국어 요약 제목',
    category        VARCHAR(30)  NOT NULL COMMENT '업데이트 카테고리 (RELEASE, MODEL, FEATURE, FIX, DEPRECATION 등)',
    importance      VARCHAR(20)  NOT NULL COMMENT '중요도 (HIGH, MEDIUM, LOW)',
    summary_bullets JSON         NOT NULL COMMENT '핵심 요약 불릿 목록 (JSON 문자열 배열)',
    why_it_matters  TEXT         NOT NULL COMMENT '개발자 관점에서 왜 중요한지 한 줄/단락 해설',
    source_url      VARCHAR(500) NOT NULL COMMENT '원문 링크 (조회 편의용 역정규화)',
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '요약 생성 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_update_summaries_raw_update UNIQUE (raw_update_id),
    INDEX idx_update_summaries_digest_tool (digest_date, tool_id),
    INDEX idx_update_summaries_tool (tool_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'Spring AI로 구조화 요약된 업데이트 결과';

CREATE TABLE subscribers (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '구독자 PK',
    email        VARCHAR(255) NOT NULL COMMENT '구독자 이메일 주소',
    status       VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT '구독 상태 (PENDING: 인증대기, ACTIVE: 구독중, UNSUBSCRIBED: 수신거부)',
    verify_token VARCHAR(64)  NULL COMMENT '이메일 본인 인증용 1회용 토큰 (인증 완료 후 NULL 처리)',
    manage_token VARCHAR(64)  NOT NULL COMMENT '구독 툴 변경 및 수신거부 링크용 지속 토큰',
    verified_at  DATETIME     NULL COMMENT '이메일 인증 완료 일시',
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '최초 구독 신청 일시',
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_subscribers_email UNIQUE (email),
    CONSTRAINT uk_subscribers_verify_token UNIQUE (verify_token),
    CONSTRAINT uk_subscribers_manage_token UNIQUE (manage_token)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '뉴스레터 구독자 정보';

CREATE TABLE subscriber_tools (
    subscriber_id BIGINT NOT NULL COMMENT '구독자 ID (subscribers.id 논리 참조)',
    tool_id       BIGINT NOT NULL COMMENT '구독 선택한 툴 ID (tools.id 논리 참조)',
    PRIMARY KEY (subscriber_id, tool_id),
    INDEX idx_subscriber_tools_tool (tool_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '구독자별 구독 선택한 툴 매핑';

CREATE TABLE daily_mail_deliveries (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '일간 메일 발송 이력 PK',
    subscriber_id BIGINT      NOT NULL COMMENT '구독자 ID (subscribers.id 논리 참조)',
    digest_date   DATE        NOT NULL COMMENT '발송 대상 다이제스트 기준일 (KST)',
    delivery_type VARCHAR(30) NOT NULL DEFAULT 'DIGEST' COMMENT '발송 유형 (DIGEST, 추후 대체 콘텐츠 확장용)',
    summary_ids   JSON        NOT NULL COMMENT '메일에 포함된 update_summaries.id 목록 (JSON 배열 스냅샷)',
    status        VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT '발송 상태 (PENDING, SENT, FAILED)',
    retry_count   INT         NOT NULL DEFAULT 0 COMMENT '발송 실패 시 재시도 횟수',
    last_error    TEXT        NULL COMMENT '최근 발송 실패 에러 메시지',
    sent_at       DATETIME    NULL COMMENT '발송 완료 일시',
    created_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '발송 레코드 생성 일시',
    PRIMARY KEY (id),
    CONSTRAINT uk_daily_mail_deliveries_sub_date UNIQUE (subscriber_id, digest_date),
    INDEX idx_daily_mail_deliveries_date_status (digest_date, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '구독자별 일간 메일 발송 이력 및 중복 발송 방지';
