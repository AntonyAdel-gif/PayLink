package com.paylink.mock.common;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Shared beans. Settlement files are cut by the biller's local day (Cairo by default). */
@Configuration
public class MockConfig {

    @Bean
    public ZoneId billerZone(@Value("${mock.zone:Africa/Cairo}") String zone) {
        return ZoneId.of(zone);
    }

    @Bean
    public Clock clock(ZoneId billerZone) {
        return Clock.system(billerZone);
    }
}
