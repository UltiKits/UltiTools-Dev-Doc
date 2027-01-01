package com.example.welcome;

import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.time.TestTime;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@UltiToolsTest(WelcomeModule.class)
class TimeTest {
    @Autowired
    private Heartbeat heartbeat;
    @Autowired
    private Sessions sessions;
    @Autowired
    private Visits visits;

    // #region ticks
    @Test
    void beatsOnceASecond(ServerMock server) {
        int before = heartbeat.beats();
        new TestTime(server).advance(Duration.ofSeconds(3));
        assertEquals(before + 3, heartbeat.beats());
    }
    // #endregion ticks

    // #region clock
    @Test
    void endsTheSessionAfterFiveMinutes(ServerMock server) {
        var end = sessions.open();
        assertFalse(sessions.expired(end));
        new TestTime(server).advance(Duration.ofMinutes(5));
        assertTrue(sessions.expired(end));
    }
    // #endregion clock

    @Test
    void countsInTheBackground(ServerMock server) {
        // #region until
        int count = new TestTime(server).advanceUntil(visits.count(), Duration.ofSeconds(5));
        // #endregion until
        assertEquals(0, count);
    }
}
