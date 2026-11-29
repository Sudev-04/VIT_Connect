package com.vitconnect.auth;

import com.vitconnect.user.UserProfileResponse;

/** Returned after sign-up or login. The app stores the token and sends it on every request. */
public record AuthResponse(String token, String tokenType, long expiresInSeconds, UserProfileResponse user) {
}
