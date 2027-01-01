package com.example.welcome;

import com.ultikits.ultitools.annotations.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Service
public class Sessions {
    private final Clock clock;

    public Sessions(Clock clock) { // provided by the framework
        this.clock = clock;
    }

    public Instant open() {
        return clock.instant().plus(Duration.ofMinutes(5));
    }

    public boolean expired(Instant end) {
        return !clock.instant().isBefore(end);
    }
}
