package com.bolgemana.api.subscription;

import com.bolgemana.notification.SubscriptionMailProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.net.URI;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SubscriptionProperties.class)
class SubscriptionConfiguration implements WebMvcConfigurer {

    private final SubscriptionMailProperties properties;

    SubscriptionConfiguration(SubscriptionMailProperties properties) {
        this.properties = properties;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        if (properties.hasFrontend()) {
            URI frontend = properties.frontendBaseUrl();
            registry.addMapping("/api/**")
                    .allowedOrigins(frontend.getScheme() + "://" + frontend.getRawAuthority())
                    .allowedMethods("GET", "POST", "PUT");
        }
    }
}
