package com.example.greet;

import com.ultikits.ultitools.testkit.UltiToolsTest;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;

@UltiToolsTest(externalPlugins = MyExternalPlugin.class)
class GreetCommandTest {
    @Test
    void greetsThePlayer(ServerMock server) {
        var player = server.addPlayer("Alex");
        player.setOp(true); // The command needs a permission.

        player.performCommand("greet");

        assertEquals("Welcome! MyExternalPlugin is running.", player.nextMessage());
    }
}
