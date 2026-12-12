package com.medihome.websocket;

import com.medihome.exception.ForbiddenException;
import com.medihome.exception.UnauthorizedException;
import com.medihome.security.JwtService;
import com.medihome.security.MediHomeUserDetails;
import com.medihome.security.MediHomeUserDetailsService;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
public class WebSocketAuthChannelInterceptor implements ChannelInterceptor {

    private final JwtService jwtService;
    private final MediHomeUserDetailsService userDetailsService;

    public WebSocketAuthChannelInterceptor(JwtService jwtService, MediHomeUserDetailsService userDetailsService) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) return message;

        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            String authHeader = accessor.getFirstNativeHeader("Authorization");
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                throw new UnauthorizedException("Missing WebSocket Authorization token");
            }
            String token = authHeader.substring(7);
            if (!jwtService.isTokenValid(token)) {
                throw new UnauthorizedException("Invalid WebSocket token");
            }
            String email = jwtService.extractEmail(token);
            MediHomeUserDetails details = (MediHomeUserDetails) userDetailsService.loadUserByUsername(email);
            UsernamePasswordAuthenticationToken auth =
                    new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities());
            accessor.setUser(auth);
        } else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            String dest = accessor.getDestination();
            if (accessor.getUser() instanceof UsernamePasswordAuthenticationToken auth
                    && auth.getPrincipal() instanceof MediHomeUserDetails details && dest != null) {
                boolean isAdmin = "admin".equalsIgnoreCase(details.getRole());
                if (dest.startsWith("/topic/admin") && !isAdmin) {
                    throw new ForbiddenException("Only admins can subscribe to admin chat channel");
                }
                if (dest.startsWith("/topic/user.") && !isAdmin) {
                    String expected = "/topic/user." + details.getId();
                    if (!dest.equals(expected)) {
                        throw new ForbiddenException("Cannot subscribe to another user's chat channel");
                    }
                }
            } else {
                throw new UnauthorizedException("Unauthenticated STOMP subscription");
            }
        }
        return message;
    }
}
