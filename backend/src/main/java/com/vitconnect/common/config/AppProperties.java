package com.vitconnect.common.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Typed view of the "app.*" settings in application.yml.
 * Spring fills this record at startup, so the rest of the code never reads raw strings.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt) {

    public record Jwt(String secret, Duration expiration) {
    }
}
