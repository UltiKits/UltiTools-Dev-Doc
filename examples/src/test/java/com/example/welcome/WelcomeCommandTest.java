package com.example.welcome;

import com.ultikits.ultitools.testkit.UltiToolsTest;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;

@UltiToolsTest(WelcomeModule.class)
class WelcomeCommandTest {
    @Test
    void greetsThePlayer(ServerMock server) {
        var player = server.addPlayer("Alex");

        player.performCommand("welcome");

        assertEquals("§aWelcome, Alex!", player.nextMessage());
    }
}
