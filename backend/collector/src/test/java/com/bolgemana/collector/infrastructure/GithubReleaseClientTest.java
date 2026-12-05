package com.bolgemana.collector.infrastructure;

import com.bolgemana.collector.infrastructure.dto.GithubReleaseResponse;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;


@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Disabled("실제 GitHub API 호출(수동 실행)")
class GithubReleaseClientTest {

    private final static Logger log = LoggerFactory.getLogger(GithubReleaseClientTest.class);

    @Autowired
    private GithubReleaseClient githubReleaseClient;

    @Test
    @DisplayName("실제 Gihub API 호출 확인 테스트(Codex)")
    void callGithubApiCodex() {
        URI uri = UriComponentsBuilder.fromUriString("https://api.github.com/repos/openai/codex/releases")
                .queryParam("per_page", 10)
                .build(true)
                .toUri();

        ResponseEntity<List<GithubReleaseResponse>> responseEntity = githubReleaseClient.getReleases(uri, null);

        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);

        log.info("statusCode= {}", responseEntity.getStatusCode());
        log.info("Headers= {}", responseEntity.getHeaders());
        log.info("====updates====");
        if (responseEntity.getBody() != null) {
            for (GithubReleaseResponse githubReleaseResponse : responseEntity.getBody()) {
                log.info("id= {}", githubReleaseResponse.id());
                log.info("tagName= {}", githubReleaseResponse.tagName());
                log.info("name= {}", githubReleaseResponse.name());
                log.info("body= {}", githubReleaseResponse.body());
                log.info("htmlUrl= {}", githubReleaseResponse.htmlUrl());
                log.info("publishedAt= {}", githubReleaseResponse.publishedAt());
                log.info("draft= {}", githubReleaseResponse.draft());
                log.info("prerelease= {}", githubReleaseResponse.prerelease());
                log.info("<>");
            }
        }
        log.info("========");
    }

}