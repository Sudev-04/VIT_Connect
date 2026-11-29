package com.vitconnect.auth;

/**
 * Who is calling the API, taken from their JWT. Controllers receive it with
 * {@code @AuthenticationPrincipal AuthUser me}.
 */
public record AuthUser(Long id, String email) {
}
