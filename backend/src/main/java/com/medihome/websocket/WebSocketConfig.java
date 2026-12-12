package com.medihome.websocket;

import com.medihome.config.AppProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final WebSocketAuthChannelInterceptor authInterceptor;
    private final AppProperties properties;

    public WebSocketConfig(WebSocketAuthChannelInterceptor authInterceptor, AppProperties properties) {
        this.authInterceptor = authInterceptor;
        this.properties = properties;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        java.util.Set<String> patterns = new java.util.LinkedHashSet<>(properties.getCors().getAllowedOrigins());
        String appUrl = System.getenv("APP_URL");
        if (appUrl != null && !appUrl.isBlank()) {
            patterns.add(appUrl.trim());
        }
        patterns.add("http://localhost:*");
        patterns.add("http://127.0.0.1:*");
        patterns.add("http://192.168.*:*");
        patterns.add("http://10.*:*");
        patterns.add("http://172.*:*");
        patterns.add("http://*.local:*");
        patterns.add("https://*.run.app");
        patterns.add("https://*.googleusercontent.com");
        String[] arr = patterns.toArray(new String[0]);
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns(arr)
                .withSockJS();
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns(arr);
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authInterceptor);
    }
}
