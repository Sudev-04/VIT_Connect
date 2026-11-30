package com.vitconnect.auth;

import java.security.Principal;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.JwtException;

/**
 * Checks the JWT when a WebSocket client sends its STOMP CONNECT frame. Browsers and React Native
 * can't set headers on the WebSocket handshake itself, so the token travels in the CONNECT frame.
 * A connection without a valid token is refused before it can subscribe or send anything.
 * Banned accounts are refused too, and an already-open connection stops working once its user is banned.
 */
@Component
public class StompAuthInterceptor implements ChannelInterceptor {

    private static final String PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final AccountGuard accountGuard;

    public StompAuthInterceptor(JwtService jwtService, AccountGuard accountGuard) {
        this.jwtService = jwtService;
        this.accountGuard = accountGuard;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            return message;
        }
        if (accessor.getUser() instanceof StompPrincipal p && accountGuard.isBlocked(p.userId())) {
            throw new MessagingException("Account suspended");
        }
        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            String header = accessor.getFirstNativeHeader("Authorization");
            if (header == null || !header.startsWith(PREFIX)) {
                throw new MessagingException("Missing token");
            }
            try {
                AuthUser user = jwtService.parse(header.substring(PREFIX.length()));
                if (accountGuard.isBlocked(user.id())) {
                    throw new MessagingException("Account suspended");
                }
                accessor.setUser(new StompPrincipal(user.id()));
            } catch (JwtException | IllegalArgumentException ex) {
                throw new MessagingException("Invalid token");
            }
        }
        return message;
    }

    /**
     * The WebSocket session's user. Its name is the user id, because Spring routes
     * "/user/{name}/queue/..." messages by this name.
     */
    public record StompPrincipal(Long userId) implements Principal {

        @Override
        public String getName() {
            return String.valueOf(userId);
        }
    }
}
