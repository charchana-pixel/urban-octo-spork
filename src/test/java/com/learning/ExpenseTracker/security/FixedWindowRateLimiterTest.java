package com.learning.ExpenseTracker.security;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

class FixedWindowRateLimiterTest {

    private final AtomicLong now = new AtomicLong(1_000_000);

    @Test
    void allowsCapacityThenRejectsUntilTheWindowResets() {
        FixedWindowRateLimiter limiter = new FixedWindowRateLimiter(3, 60_000, 100, now::get);

        assertThat(limiter.tryAcquire("1.2.3.4")).isZero();
        assertThat(limiter.tryAcquire("1.2.3.4")).isZero();
        assertThat(limiter.tryAcquire("1.2.3.4")).isZero();
        assertThat(limiter.tryAcquire("1.2.3.4")).isEqualTo(60);
        assertThat(limiter.tryAcquire("5.6.7.8")).isZero(); // other clients are unaffected

        now.addAndGet(59_500);
        assertThat(limiter.tryAcquire("1.2.3.4")).isEqualTo(1);

        now.addAndGet(500);
        assertThat(limiter.tryAcquire("1.2.3.4")).isZero();
    }

    @Test
    void memoryIsBoundedByMaxKeys() {
        FixedWindowRateLimiter limiter = new FixedWindowRateLimiter(1, 60_000, 50, now::get);

        for (int i = 0; i < 10_000; i++) {
            limiter.tryAcquire("10.0." + (i / 256) + "." + (i % 256));
        }

        assertThat(limiter.trackedKeys()).isEqualTo(50);
    }
}
