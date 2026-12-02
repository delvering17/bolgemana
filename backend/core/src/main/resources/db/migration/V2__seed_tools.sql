INSERT INTO tools (slug, display_name, source_type, source_url, is_active)
VALUES
    ('codex',           'Codex',           'GITHUB_RELEASES', 'https://api.github.com/repos/openai/codex/releases',              TRUE),
    ('claude-code',     'Claude Code',     'GITHUB_RELEASES', 'https://api.github.com/repos/anthropics/claude-code/releases',    TRUE),
    ('gemini-cli',      'Gemini CLI',      'GITHUB_RELEASES', 'https://api.github.com/repos/google-gemini/gemini-cli/releases',  TRUE),
    ('antigravity',     'Antigravity',     'HTML_CHANGELOG',  'https://antigravity.google/docs/changelog',                       TRUE),
    ('gemini-api',      'Gemini API',      'HTML_CHANGELOG',  'https://ai.google.dev/gemini-api/docs/changelog',                 TRUE),
    ('claude-platform', 'Claude Platform', 'HTML_CHANGELOG',  'https://platform.claude.com/docs/release-notes/overview',         TRUE);
