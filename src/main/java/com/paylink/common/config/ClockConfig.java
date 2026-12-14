package com.paylink.common.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The single source of "now". Inject {@link Clock} instead of calling {@code Instant.now()},
 * so tests can move time forward (velocity rule, retries after 1/5/15 minutes, promotion dates).
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
