package com.example.server;

import com.ultikits.ultitools.testkit.server.RealServer;
import com.ultikits.ultitools.testkit.server.UltiToolsServerTest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

@UltiToolsServerTest
class GuildRestartIT {
    @Test
    void keepsAGuildAfterACrash(RealServer server) {
        server.console("guild create Owls");
        server.assertNoErrors();
        server.kill();
        server.start();
        assertTrue(server.console("guild list").contains("Owls"));
        server.assertNoErrors();
    }
}
