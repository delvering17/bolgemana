INSERT INTO raw_updates (tool_id, external_id, content_hash, raw_title, raw_body, source_url, summarize_status)
SELECT id, 'e2e-release', SHA2('e2e-release', 256), 'Codex release', 'Release notes', 'https://example.test/release', 'DONE'
FROM tools WHERE slug = 'codex';

INSERT INTO update_summaries (raw_update_id, tool_id, digest_date, title, content, source_url)
SELECT id, tool_id, '2026-12-02', 'Codex 테스트 업데이트', '- 새 설정이 추가됐다.', source_url
FROM raw_updates WHERE external_id = 'e2e-release';
