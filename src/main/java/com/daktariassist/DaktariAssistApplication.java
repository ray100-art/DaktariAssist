package com.daktariassist;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class DaktariAssistApplication {

    public static void main(String[] args) {
        SpringApplication.run(DaktariAssistApplication.class, args);
    }
}
