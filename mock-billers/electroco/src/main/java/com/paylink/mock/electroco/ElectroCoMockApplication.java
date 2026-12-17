package com.paylink.mock.electroco;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** ElectroCo mock biller: electricity bills, REST/JSON, answers in under a second. */
@SpringBootApplication(scanBasePackages = "com.paylink.mock")
public class ElectroCoMockApplication {

    public static void main(String[] args) {
        SpringApplication.run(ElectroCoMockApplication.class, args);
    }
}
