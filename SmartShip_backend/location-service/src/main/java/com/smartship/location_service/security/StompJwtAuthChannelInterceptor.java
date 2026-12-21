package com.smartship.location_service.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;

@Slf4j
@Component
public class StompJwtAuthChannelInterceptor implements ChannelInterceptor {

    private static final Pattern ALLOWED_TOPIC = Pattern.compile("^/topic/driver/[0-9]+$");
    private final SecretKey signingKey;

    public StompJwtAuthChannelInterceptor(@Value("${jwt.secret}") String jwtSecret) {
        if (jwtSecret == null || jwtSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("jwt.secret must be at least 32 bytes long");
        }
        this.signingKey = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            return message;
        }

        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            String authHeader = accessor.getFirstNativeHeader("Authorization");
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                throw new MessagingException("Missing Authorization header on STOMP CONNECT");
            }
            String token = authHeader.substring(7).trim();
            try {
                Claims claims = Jwts.parserBuilder()
                        .setSigningKey(signingKey)
                        .build()
                        .parseClaimsJws(token)
                        .getBody();
                if (!"ACCESS".equals(claims.get("type", String.class))) {
                    throw new MessagingException("Invalid token type");
                }
                Long userId = Long.parseLong(String.valueOf(claims.get("uid")));
                String role = claims.get("role", String.class);
                UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                        new SmartShipPrincipal(userId, claims.getSubject(), role),
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + role.toUpperCase())));
                accessor.setUser(auth);
            } catch (JwtException | IllegalArgumentException ex) {
                log.warn("Rejected STOMP CONNECT with invalid JWT");
                throw new MessagingException("Invalid or expired JWT token");
            }
        } else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            if (accessor.getUser() == null) {
                throw new MessagingException("Unauthenticated STOMP SUBSCRIBE rejected");
            }
            String destination = accessor.getDestination();
            if (destination == null || !ALLOWED_TOPIC.matcher(destination).matches()) {
                throw new MessagingException("Invalid subscription topic: " + destination);
            }
        }

        return message;
    }
}
