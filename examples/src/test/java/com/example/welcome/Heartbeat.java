package com.example.welcome;

import com.ultikits.ultitools.annotations.Scheduled;
import com.ultikits.ultitools.annotations.Service;

@Service
public class Heartbeat {
    private int beats;

    @Scheduled(delay = 20, period = 20)
    public void beat() {
        beats++;
    }

    public int beats() {
        return beats;
    }
}
