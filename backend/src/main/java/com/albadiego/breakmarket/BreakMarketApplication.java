package com.albadiego.breakmarket;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class BreakMarketApplication {

    public static void main(String[] args) {
        SpringApplication.run(BreakMarketApplication.class, args);
    }

}
