package com.shramii.tracking;

import com.shramii.order.OrderService;
import com.shramii.security.JwtService;
import com.shramii.security.UserPrincipal;
import com.shramii.user.Role;
import io.jsonwebtoken.JwtException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;


@Component
@RequiredArgsConstructor
public class StompAuthInterceptor implements ChannelInterceptor {
    private static final Pattern ORDER_TOPIC = Pattern.compile("^/topic/order/(\\d+)$");

    private final JwtService jwtService;
    private final OrderService orderService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor acc = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (acc == null || acc.getCommand() == null) {
            return message;
        }
        switch (acc.getCommand()) {
            case CONNECT -> authenticate(acc);
            case SUBSCRIBE -> checkSubscribe(acc);
            case SEND -> checkSend(acc);
            default -> { }
        }
        return message;
    }

    private void authenticate(StompHeaderAccessor acc) {
        String header = acc.getFirstNativeHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new MessagingException("Missing token");
        }
        try {
            acc.setUser(jwtService.parse(header.substring(7)).toAuthentication());
        } catch (JwtException | IllegalArgumentException e) {
            throw new MessagingException("Invalid or expired token");
        }
    }

    private void checkSubscribe(StompHeaderAccessor acc) {
        UserPrincipal user = principal(acc);
        Matcher m = ORDER_TOPIC.matcher(String.valueOf(acc.getDestination()));
        if (!m.matches() || !orderService.canAccess(user, Long.valueOf(m.group(1)))) {
            throw new MessagingException("Not allowed to subscribe to " + acc.getDestination());
        }
    }

    private void checkSend(StompHeaderAccessor acc) {
        UserPrincipal user = principal(acc);
        if (user.role() != Role.AGENT || !"/app/location".equals(acc.getDestination())) {
            throw new MessagingException("Only agents can send locations");
        }
    }

    private UserPrincipal principal(StompHeaderAccessor acc) {
        if (acc.getUser() instanceof Authentication auth && auth.getPrincipal() instanceof UserPrincipal p) {
            return p;
        }
        throw new MessagingException("Not authenticated");
    }
}
