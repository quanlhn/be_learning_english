package com.learningenglish.shared.time;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class TimeConfiguration {
    @Bean
    Clock applicationClock() { return Clock.systemUTC(); }
}
