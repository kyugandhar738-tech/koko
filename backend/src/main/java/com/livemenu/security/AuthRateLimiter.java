package com.livemenu.security;

import com.livemenu.config.LiveMenuProperties;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AuthRateLimiter {

    private final int maxAttempts;
    private final long windowMillis;
    private final Map<String, Deque<Long>> attemptsByIp = new ConcurrentHashMap<>();

    public AuthRateLimiter(LiveMenuProperties properties) {
        this.maxAttempts = properties.rateLimit().authMaxAttempts();
        this.windowMillis = properties.rateLimit().authWindowSeconds() * 1000L;
    }

    public boolean tryAcquire(String clientIp) {
        long now = Instant.now().toEpochMilli();
        Deque<Long> deque = attemptsByIp.computeIfAbsent(clientIp, k -> new ArrayDeque<>());
        synchronized (deque) {
            long cutoff = now - windowMillis;
            while (!deque.isEmpty() && deque.peekFirst() < cutoff) {
                deque.pollFirst();
            }
            if (deque.size() >= maxAttempts) {
                return false;
            }
            deque.addLast(now);
            return true;
        }
    }

    public void reset() {
        attemptsByIp.clear();
    }
}
