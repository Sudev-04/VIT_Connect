package com.vitconnect.auth;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Runs once per HTTP request. If the request has "Authorization: Bearer &lt;token&gt;"
 * and the token is valid, it marks the request as authenticated.
 * If the token is missing or invalid, or the account has been banned or deleted, it does nothing,
 * and Spring Security rejects the request later with 401 when it reaches a protected endpoint.
 * The token's role becomes a Spring authority (ROLE_STUDENT / ROLE_ADMIN) for URL rules.
 */
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final String PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final AccountGuard accountGuard;

    public JwtAuthFilter(JwtService jwtService, AccountGuard accountGuard) {
        this.jwtService = jwtService;
        this.accountGuard = accountGuard;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(PREFIX)) {
            try {
                AuthUser user = jwtService.parse(header.substring(PREFIX.length()));
                if (!accountGuard.isBlocked(user.id())) {
                    var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + user.role().name()));
                    var auth = new UsernamePasswordAuthenticationToken(user, null, authorities);
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            } catch (JwtException | IllegalArgumentException ex) {
                SecurityContextHolder.clearContext();
            }
        }
        chain.doFilter(request, response);
    }
}
