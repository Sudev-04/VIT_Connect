package com.vitconnect;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * UserDetailsServiceAutoConfiguration is excluded because we authenticate with our own JWTs;
 * otherwise Spring Boot would create an unused in-memory user and log a generated password.
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
public class VitConnectApplication {

    public static void main(String[] args) {
        SpringApplication.run(VitConnectApplication.class, args);
    }
}
