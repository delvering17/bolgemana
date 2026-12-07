package com.bolgemana.mail;

import com.bolgemana.notification.MailSupportConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication
@Import(MailSupportConfiguration.class)
@EntityScan("com.bolgemana.domain")
@EnableJpaRepositories("com.bolgemana.domain")
public class MailApplication {

    static void main(String[] args) {
        SpringApplication.run(MailApplication.class, args);
    }
}
