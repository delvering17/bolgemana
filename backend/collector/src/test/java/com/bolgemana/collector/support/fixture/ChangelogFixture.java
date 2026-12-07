package com.bolgemana.collector.support.fixture;

public final class ChangelogFixture {

    private ChangelogFixture() {
    }

    public static final String ANTIGRAVITY_HTML = """
            <main>
              <div class="rn-panel">
                <h2 class="rn-panel-heading">Antigravity App</h2>
                <article class="release-entry" id="rel-app-1.2.0">
                  <a class="rn-version-tag" href="/releases?tab=app&amp;version=1.2.0">v1.2.0</a>
                  <time>December 3, 2026</time>
                  <h3 class="rn-headline">App improvements</h3>
                  <p class="rn-summary">Changes to the App.</p>
                  <ul><li class="rn-item">Added a shortcut.</li></ul>
                </article>
              </div>
              <div class="rn-panel">
                <h2 class="rn-panel-heading">Antigravity CLI</h2>
                <article class="release-entry" id="rel-cli-1.2.0">
                  <a class="rn-version-tag" href="/releases?tab=cli&amp;version=1.2.0">v1.2.0</a>
                  <time>December 4, 2026</time>
                  <h3 class="rn-headline">CLI improvements</h3>
                  <p class="rn-summary">CLI bug fixes.</p>
                </article>
              </div>
            </main>
            """;

    public static final String GEMINI_INITIAL_MARKDOWN = """
            # Release notes

            ## December 4, 2026  {% id="12-04-2026" %}

            * **Caching change**. Updated caching behavior.

            ## November 30, 2026  {% id="11-30-2026" %}

            * Historical change.
            """;

    public static final String GEMINI_MARKDOWN = GEMINI_INITIAL_MARKDOWN.replace("## November 30", """
            ## December 4, 2026  {% id="12-04-2026-addendum" %}

            * **API change**. Added a feature to the API.

            ## November 30""");

    public static final String CLAUDE_HTML = """
            <main>
              <h3 id="december-4-2026">December 4, 2026</h3>
              <ul><li>API feature released.</li></ul>
              <h3 id="december-3-2026">December 3, 2026</h3>
              <p>New configuration option.</p>
            </main>
            """;
}
