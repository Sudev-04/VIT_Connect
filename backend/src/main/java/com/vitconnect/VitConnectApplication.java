package com.vitconnect;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class VitConnectApplication {

    public static void main(String[] args) {
        SpringApplication.run(VitConnectApplication.class, args);
    }
}
