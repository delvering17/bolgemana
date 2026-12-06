package com.bolgemana.api.subscription;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SubscriptionProperties.class)
class SubscriptionConfiguration implements WebMvcConfigurer {

    private final SubscriptionProperties properties;

    SubscriptionConfiguration(SubscriptionProperties properties) {
        this.properties = properties;
    }

    @Bean
    Clock subscriptionClock() {
        return Clock.systemUTC();
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        if (properties.hasFrontend()) {
            var frontend = properties.frontendBaseUrl();
            registry.addMapping("/api/**")
                    .allowedOrigins(frontend.getScheme() + "://" + frontend.getRawAuthority())
                    .allowedMethods("GET", "POST", "PUT");
        }
    }
}
