package com.vitconnect.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import com.vitconnect.auth.StompAuthInterceptor;

/**
 * Real-time messaging over WebSocket using STOMP (a simple text protocol with SEND / SUBSCRIBE frames).
 *
 * - The app connects to ws://host:8080/ws and sends "Authorization: Bearer <jwt>" in the CONNECT frame.
 * - It sends chat messages to /app/chat.send.
 * - It receives its own messages on /user/queue/messages and notifications on /user/queue/notifications.
 *   "/user/..." destinations are private: Spring delivers them only to that student's connections.
 *
 * The broker is Spring's in-memory one, so it works for a single server. Running several servers
 * would need an external broker (e.g. RabbitMQ) via enableStompBrokerRelay, without code changes elsewhere.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final StompAuthInterceptor authInterceptor;

    public WebSocketConfig(StompAuthInterceptor authInterceptor) {
        this.authInterceptor = authInterceptor;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // Native apps don't send browser Origin headers the way websites do, so any origin is allowed;
        // the JWT check on CONNECT is what protects the connection.
        registry.addEndpoint("/ws").setAllowedOriginPatterns("*");
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/queue", "/topic");
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authInterceptor);
    }
}
