package com.shervin_hms_project.hms.security.ratelimit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Counts attempts per key in a fixed time window.
 * Counts are kept in memory: they restart with the server, and each running server counts on its own.
 */
@Component
public class RateLimiter {

    private static final long CLEANUP_INTERVAL_MS = 60_000;

    private record Window(long endsAt, int count) {
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final AtomicLong nextCleanupAt = new AtomicLong();
    private final Clock clock;

    @Autowired
    public RateLimiter() {
        this(Clock.systemUTC());
    }

    RateLimiter(Clock clock) {
        this.clock = clock;
    }

    /** Counts this attempt. Returns 0 when it is allowed, otherwise the seconds to wait. */
    public long acquire(String key, int limit, Duration length) {
        long now = clock.millis();
        removeExpired(now);
        Window window = windows.compute(key, (ignored, current) -> {
            if (current == null || current.endsAt() <= now) {
                return new Window(now + length.toMillis(), 1);
            }
            return current.count() > limit ? current : new Window(current.endsAt(), current.count() + 1);
        });
        return window.count() <= limit ? 0 : Math.max(1, Math.ceilDiv(window.endsAt() - now, 1000L));
    }

    public void reset(String key) {
        windows.remove(key);
    }

    private void removeExpired(long now) {
        long due = nextCleanupAt.get();
        if (now >= due && nextCleanupAt.compareAndSet(due, now + CLEANUP_INTERVAL_MS)) {
            windows.values().removeIf(window -> window.endsAt() <= now);
        }
    }
}
