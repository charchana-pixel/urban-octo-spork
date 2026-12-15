package com.learning.ExpenseTracker.security;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Fixed-window request counter per key (client address). Memory is bounded: at most {@code maxKeys}
 * windows are kept, least recently used first out. Suitable for a single application instance.
 */
public class FixedWindowRateLimiter {

    private final int capacity;
    private final long windowMillis;
    private final LongSupplier clock;
    private final Map<String, Window> windows;

    private static final class Window {
        private final long start;
        private int count;

        private Window(long start) {
            this.start = start;
        }
    }

    public FixedWindowRateLimiter(int capacity, long windowMillis, int maxKeys, LongSupplier clock) {
        if (capacity < 1 || windowMillis < 1 || maxKeys < 1) {
            throw new IllegalArgumentException("Rate limit capacity, window and max keys must be positive");
        }
        this.capacity = capacity;
        this.windowMillis = windowMillis;
        this.clock = clock;
        this.windows = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Window> eldest) {
                return size() > maxKeys;
            }
        };
    }

    /** @return 0 if the request is allowed, otherwise the number of seconds until the window resets */
    public synchronized long tryAcquire(String key) {
        long now = clock.getAsLong();
        Window window = windows.get(key);
        if (window == null || now - window.start >= windowMillis) {
            window = new Window(now);
            windows.put(key, window);
        }
        if (window.count < capacity) {
            window.count++;
            return 0;
        }
        long remainingMillis = window.start + windowMillis - now;
        return Math.max(1, (remainingMillis + 999) / 1000);
    }

    public synchronized int trackedKeys() {
        return windows.size();
    }
}
