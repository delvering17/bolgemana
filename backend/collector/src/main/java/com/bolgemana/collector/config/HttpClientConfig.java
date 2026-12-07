package com.bolgemana.collector.config;

import com.bolgemana.collector.infrastructure.ChangelogClient;
import com.bolgemana.collector.infrastructure.GithubReleaseClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.support.RestClientHttpServiceGroupConfigurer;
import org.springframework.web.service.registry.ImportHttpServices;

@Configuration
@ImportHttpServices(group = "github", types = GithubReleaseClient.class)
@ImportHttpServices(group = "changelog", types = ChangelogClient.class)
public class HttpClientConfig {

    @Bean
    RestClientHttpServiceGroupConfigurer githubGroupConfigurer() {
        return groups -> groups.filterByName("github")
                .forEachClient((groupName, builder) -> {
                    builder.defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github+json")
                            .defaultHeader(HttpHeaders.USER_AGENT, "bolgemana");
                });
    }

    @Bean
    RestClientHttpServiceGroupConfigurer changelogGroupConfigurer() {
        return groups -> groups.filterByName("changelog")
                .forEachClient((groupName, builder) -> builder.defaultHeader(HttpHeaders.USER_AGENT, "bolgemana"));
    }

}
