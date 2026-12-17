package com.paylink.mock.topupnet;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** TopUpNet mock biller: mobile top-ups, REST/JSON, asynchronous (accepted now, result by callback later). */
@SpringBootApplication(scanBasePackages = "com.paylink.mock")
public class TopUpNetMockApplication {

    public static void main(String[] args) {
        SpringApplication.run(TopUpNetMockApplication.class, args);
    }
}
