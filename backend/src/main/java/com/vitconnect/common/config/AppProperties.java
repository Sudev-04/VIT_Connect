package com.vitconnect.common.config;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Typed view of the "app.*" settings in application.yml.
 * Spring fills this record at startup, so the rest of the code never reads raw strings.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, List<String> adminEmails, List<String> corsOrigins) {

    public record Jwt(String secret, Duration expiration) {
    }

    /** The ADMIN_EMAILS setting, lowercased, without blanks. */
    public Set<String> adminEmailSet() {
        return adminEmails == null ? Set.of()
                : adminEmails.stream().map(String::trim).filter(e -> !e.isEmpty())
                        .map(e -> e.toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet());
    }
}
