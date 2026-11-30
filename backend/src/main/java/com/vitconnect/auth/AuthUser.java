package com.vitconnect.auth;

import com.vitconnect.user.Role;

/**
 * Who is calling the API, taken from their JWT. Controllers receive it with
 * {@code @AuthenticationPrincipal AuthUser me}.
 */
public record AuthUser(Long id, String email, Role role) {

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
