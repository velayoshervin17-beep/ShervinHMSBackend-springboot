package com.shervin_hms_project.hms.security.ratelimit;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RateLimiterTest {

    private static final Duration MINUTE = Duration.ofMinutes(1);

    private final TestClock clock = new TestClock();
    private final RateLimiter limiter = new RateLimiter(clock);

    @Test
    void refusesAfterTheLimitUntilTheWindowEnds() {
        assertEquals(0, limiter.acquire("a", 2, MINUTE));
        assertEquals(0, limiter.acquire("a", 2, MINUTE));
        assertEquals(60, limiter.acquire("a", 2, MINUTE));
        clock.now = clock.now.plusSeconds(45);
        assertEquals(15, limiter.acquire("a", 2, MINUTE));
        clock.now = clock.now.plusSeconds(15);
        assertEquals(0, limiter.acquire("a", 2, MINUTE));
    }

    @Test
    void countsEachKeySeparatelyAndResets() {
        assertEquals(0, limiter.acquire("a", 1, MINUTE));
        assertEquals(0, limiter.acquire("b", 1, MINUTE));
        assertEquals(60, limiter.acquire("a", 1, MINUTE));
        limiter.reset("a");
        assertEquals(0, limiter.acquire("a", 1, MINUTE));
    }

    private static final class TestClock extends Clock {
        private Instant now = Instant.parse("2026-12-23T00:00:00Z");

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }
}
