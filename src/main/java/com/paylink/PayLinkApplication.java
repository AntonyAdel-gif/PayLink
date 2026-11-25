package com.paylink;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the PayLink backend.
 * Phase 1: empty skeleton (web + SQL Server + Flyway). Business modules are added in Phase 2.
 */
@SpringBootApplication
public class PayLinkApplication {

    public static void main(String[] args) {
        SpringApplication.run(PayLinkApplication.class, args);
    }
}
