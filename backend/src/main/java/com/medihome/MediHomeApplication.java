package com.medihome;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class MediHomeApplication {

    public static void main(String[] args) {
        SpringApplication.run(MediHomeApplication.class, args);
    }
}
