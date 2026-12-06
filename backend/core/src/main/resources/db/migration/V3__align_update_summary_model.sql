-- 변환 결과가 TEXT에 들어가는지 기존 테이블을 변경하기 전에 확인한다.
CREATE TEMPORARY TABLE update_summary_content_backfill (
    id      BIGINT NOT NULL PRIMARY KEY,
    content TEXT   NOT NULL
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

SET @previous_group_concat_max_len = @@SESSION.group_concat_max_len;
-- TEXT보다 큰 결과를 만들어야 용량 초과를 INSERT에서 감지할 수 있다.
SET SESSION group_concat_max_len = 262144;

INSERT INTO update_summary_content_backfill (id, content)
SELECT summary.id,
       COALESCE(GROUP_CONCAT(CONCAT('- ', items.bullet) ORDER BY items.position SEPARATOR '\n'), '')
FROM update_summaries summary
LEFT JOIN JSON_TABLE(
    summary.summary_bullets, '$[*]' COLUMNS (
        position FOR ORDINALITY,
        bullet LONGTEXT PATH '$' ERROR ON ERROR
    )
) items ON TRUE
GROUP BY summary.id;

SET SESSION group_concat_max_len = @previous_group_concat_max_len;

ALTER TABLE update_summaries
    ADD COLUMN content TEXT NULL COMMENT 'AI 요약 본문 (Markdown 글머리표, 요약할 변경이 없으면 빈 문자열)';

UPDATE update_summaries summary
JOIN update_summary_content_backfill backfill ON backfill.id = summary.id
SET summary.content = backfill.content;

DROP TEMPORARY TABLE update_summary_content_backfill;

ALTER TABLE update_summaries
    CHANGE COLUMN title_ko title VARCHAR(500) NOT NULL COMMENT '요약 제목 (요약할 변경이 없으면 원본 제목)',
    MODIFY COLUMN content TEXT NOT NULL COMMENT 'AI 요약 본문 (Markdown 글머리표, 요약할 변경이 없으면 빈 문자열)',
    MODIFY COLUMN category VARCHAR(30) NULL COMMENT '업데이트 카테고리 (현재 미사용)',
    DROP COLUMN importance,
    DROP COLUMN why_it_matters,
    DROP COLUMN summary_bullets;

ALTER TABLE raw_updates
    ADD COLUMN release_version VARCHAR(500) NULL COMMENT '공식 릴리즈 버전 표기 (GitHub 태그 등, 미제공 시 NULL)'
        AFTER raw_title;
