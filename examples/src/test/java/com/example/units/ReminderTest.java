package com.example.units;

import com.ultikits.ultitools.testkit.doubles.TestScheduler;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReminderTest {
    // #region reminder
    @Test
    void remindsAfterFiveMinutes() {
        var time = new TestScheduler();
        var reminders = new AtomicInteger();
        new Reminder(time.scheduler(), reminders::incrementAndGet).start();

        time.advance(Duration.ofMinutes(4));
        assertEquals(0, reminders.get());
        time.advance(Duration.ofMinutes(1));
        assertEquals(1, reminders.get());
    }
    // #endregion reminder
}
