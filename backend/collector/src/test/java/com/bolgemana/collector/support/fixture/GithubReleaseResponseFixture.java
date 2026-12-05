package com.bolgemana.collector.support.fixture;

import com.bolgemana.collector.infrastructure.dto.GithubReleaseResponse;

import java.time.Instant;

public final class GithubReleaseResponseFixture {

    private static final Instant DEFAULT_PUBLISHED_AT = Instant.parse("2026-12-02T02:16:28Z");

    private GithubReleaseResponseFixture() {
    }

    public static GithubReleaseResponse official() {
        return official(100L, "0.174.0");
    }

    public static GithubReleaseResponse official(Long id, String name) {
        return new GithubReleaseResponse(
                id,
                "rust-v" + name,
                name,
                "## What's Changed\n- New feature added",
                "https://github.com/openai/codex/releases/tag/rust-v" + name,
                DEFAULT_PUBLISHED_AT,
                false,
                false
        );
    }

    public static GithubReleaseResponse prerelease(Long id) {
        return new GithubReleaseResponse(
                id,
                "rust-v0.176.0-alpha.1",
                "0.176.0-alpha.1",
                "alpha release",
                "https://github.com/openai/codex/releases/tag/rust-v0.176.0-alpha.1",
                DEFAULT_PUBLISHED_AT,
                false,
                true
        );
    }

    public static GithubReleaseResponse draft(Long id) {
        return new GithubReleaseResponse(
                id,
                "rust-v0.175.0",
                "0.175.0",
                "draft release",
                "https://github.com/openai/codex/releases/tag/rust-v0.175.0",
                DEFAULT_PUBLISHED_AT,
                true,
                false
        );
    }

    public static GithubReleaseResponse withoutName(Long id, String tagName) {
        return new GithubReleaseResponse(
                id,
                tagName,
                null,
                "body content",
                "https://github.com/openai/codex/releases/tag/" + tagName,
                DEFAULT_PUBLISHED_AT,
                false,
                false
        );
    }

    public static GithubReleaseResponse withoutBody(Long id) {
        return new GithubReleaseResponse(
                id,
                "rust-v0.174.0",
                "0.174.0",
                null,
                "https://github.com/openai/codex/releases/tag/rust-v0.174.0",
                DEFAULT_PUBLISHED_AT,
                false,
                false
        );
    }
}
