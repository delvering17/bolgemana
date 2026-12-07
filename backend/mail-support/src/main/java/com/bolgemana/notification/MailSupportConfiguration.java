package com.bolgemana.notification;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SubscriptionMailProperties.class)
@Import({HtmlMailSender.class, SubscriptionLinks.class})
public class MailSupportConfiguration {
}
