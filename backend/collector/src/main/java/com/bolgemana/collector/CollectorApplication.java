package com.bolgemana.collector;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import java.time.Clock;

@SpringBootApplication(scanBasePackages = "com.bolgemana")
@EntityScan("com.bolgemana")
@EnableJpaRepositories("com.bolgemana")
public class CollectorApplication {

    static void main(String[] args) {
        SpringApplication.run(CollectorApplication.class, args);
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

}
