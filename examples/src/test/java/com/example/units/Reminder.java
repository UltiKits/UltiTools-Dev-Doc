package com.example.units;

import com.ultikits.ultitools.scheduling.Scheduler;

import java.time.Duration;

/** Runs the reminder once, five minutes after the start. */
public class Reminder {
    private final Scheduler scheduler;
    private final Runnable reminder;

    public Reminder(Scheduler scheduler, Runnable reminder) {
        this.scheduler = scheduler;
        this.reminder = reminder;
    }

    public void start() {
        scheduler.global().runLater(Duration.ofMinutes(5), reminder);
    }
}
