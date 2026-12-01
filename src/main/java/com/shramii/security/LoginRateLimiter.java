package com.shramii.security;

import com.shramii.common.TooManyRequestsException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Simple in-memory sliding window: max N login attempts per minute per client. */
@Component
public class LoginRateLimiter {
    private static final long WINDOW_MS = 60_000;
    private final Map<String, Deque<Long>> attempts = new ConcurrentHashMap<>();
    private final int max;

    public LoginRateLimiter(@Value("${app.login.max-attempts-per-minute}") int max) {
        this.max = max;
    }

    public void check(String clientKey) {
        long now = System.currentTimeMillis();
        Deque<Long> q = attempts.computeIfAbsent(clientKey, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && now - q.peekFirst() > WINDOW_MS) {
                q.pollFirst();
            }
            if (q.size() >= max) {
                throw new TooManyRequestsException("Too many login attempts. Try again in a minute.");
            }
            q.addLast(now);
        }
    }
}
