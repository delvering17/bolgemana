package com.bolgemana.collector.application.summarizer;

import com.bolgemana.collector.application.summarizer.dto.SummarizeResult;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Disabled("실제 OpenAI API 호출(수동 실행)")
class UpdateSummarizerTest {

    @Autowired
    private GithubReleaseSummarizer summarizer;

    private final Logger log = LoggerFactory.getLogger(this.getClass());

    private final String title = "v2.1.337";
    private final String body = """
        ## What's changed

        - Added `/plugin install <git address>` in the terminal: type or paste a `git@`, `https://` or `owner/repo` address to install a plugin and use it right away
        - Added "Run in background" for a running skill in Desktop, cloud and Remote Control sessions, except on third-party providers; `background: false` in its frontmatter keeps it in the conversation
        - Added `built_in` to the MCP server details that hooks receive: Claude Desktop sets it on its own servers, some of which run commands or control the computer
        - Added picture cards for mods: in the terminal, a `Button` can hold `Box` and `Image` elements as one control
        - Fixed Claude losing the git branch and status after a compaction in folders where `git status` is slow
        - Fixed a freeze when a long diff with tabs or thousands of small hunks was shown with syntax highlighting off
        - Fixed `/diff` showing "No diff content" instead of file changes when git's `color.ui` or `color.diff` is `always`
        - Fixed `/loop` and other session-only scheduled tasks running twice after forking a session that is still open
        - Fixed Claude not recognizing attached files by name in cloud sessions when the name has non-English letters, such as 報告.txt
        - Changed `claude -p` and SDK runs to end with `is_error: true` and exit 1 when auto mode could not check an action; set `CLAUDE_CODE_DISABLE_UNCHECKED_ACTIONS_ERROR=1` to opt out
        - Changed `allowedMcpServers` to no longer block Claude Code's own Artifacts server; `deniedMcpServers` and your organization's Artifacts setting still do
        - [VSCode] Added a View button to the notification for a session that waits behind another one in the same panel
        - [VSCode] Changed proposed diffs: saving one accepts the edit with no click in it first, and its Accept and Reject icons show at once beside a Claude tab
        - [VSCode] Changed `vscode://anthropic.claude-code/open` links to accept prompts over 5,000 characters again
        """;

    @Test
    @DisplayName("LLM을 사용하여 업데이트 내용을 요약한다")
    void summarizeWithLlm() {
        SummarizeResult summarizeResult = summarizer.summarize(title, title, body);
        assertThat(summarizeResult.title()).startsWith(title);
        assertThat(summarizeResult.content()).isNotBlank();
        log.info("요약 제목 {}\n{}", summarizeResult.title(), summarizeResult.content());
    }
}
