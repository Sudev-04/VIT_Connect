package com.vitconnect.auth;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.stereotype.Service;

import com.vitconnect.common.config.AppProperties;
import com.vitconnect.user.Role;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Creates and checks JWTs (signed with HMAC-SHA256).
 * The token carries the user id as its subject, so no session is stored on the server:
 * any server instance can verify a request on its own ("stateless" authentication).
 */
@Service
public class JwtService {

    private final SecretKey key;
    private final AppProperties.Jwt config;

    public JwtService(AppProperties props) {
        this.config = props.jwt();
        this.key = Keys.hmacShaKeyFor(config.secret().getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(Long userId, String email, Role role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("email", email)
                .claim("role", role.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(config.expiration())))
                .signWith(key)
                .compact();
    }

    /** @throws JwtException if the token is expired, tampered with, or malformed. */
    public AuthUser parse(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        String role = claims.get("role", String.class);
        return new AuthUser(Long.valueOf(claims.getSubject()), claims.get("email", String.class),
                role == null ? Role.STUDENT : Role.valueOf(role));
    }

    public long expirationSeconds() {
        return config.expiration().toSeconds();
    }
}
