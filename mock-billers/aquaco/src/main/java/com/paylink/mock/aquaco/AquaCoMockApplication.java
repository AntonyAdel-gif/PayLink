package com.paylink.mock.aquaco;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** AquaCo mock biller: water bills, SOAP-style XML over HTTP, 2-4 seconds per call. */
@SpringBootApplication(scanBasePackages = "com.paylink.mock")
public class AquaCoMockApplication {

    public static void main(String[] args) {
        SpringApplication.run(AquaCoMockApplication.class, args);
    }
}
