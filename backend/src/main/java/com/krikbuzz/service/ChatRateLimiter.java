package com.krikbuzz.service;

import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ChatRateLimiter {

    public static final int MAX_MESSAGES = 5;
    public static final long WINDOW_MS = 10_000L;

    public record RateLimitResult(boolean allowed, int remaining, long retryAfterMs) {}

    private final ConcurrentHashMap<String, Deque<Long>> windows = new ConcurrentHashMap<>();

    public RateLimitResult checkAndConsume(String userKey) {
        return checkAndConsume(userKey, System.currentTimeMillis());
    }

    public RateLimitResult checkAndConsume(String userKey, long nowMs) {
        Deque<Long> timestamps = windows.computeIfAbsent(userKey, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            long cutoff = nowMs - WINDOW_MS;
            while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) {
                timestamps.pollFirst();
            }

            if (timestamps.size() >= MAX_MESSAGES) {
                long oldest = timestamps.peekFirst();
                long retryAfterMs = Math.max(100L, (oldest + WINDOW_MS) - nowMs);
                return new RateLimitResult(false, 0, retryAfterMs);
            }

            timestamps.addLast(nowMs);
            return new RateLimitResult(true, MAX_MESSAGES - timestamps.size(), 0L);
        }
    }

    public void reset() {
        windows.clear();
    }

    public void reset(String userKey) {
        windows.remove(userKey);
    }
}
