package com.example.server;

import com.ultikits.ultitools.testkit.server.RealServer;
import com.ultikits.ultitools.testkit.server.TestPlayer;
import com.ultikits.ultitools.testkit.server.UltiToolsServerTest;
import org.junit.jupiter.api.Test;

@UltiToolsServerTest
class ShopPlayerIT {
    @Test
    void survivesAPlayerWhoLeavesWhileBuying(RealServer server) {
        TestPlayer player = server.join("Alex");
        player.command("shop");
        player.awaitScreen("Shop");
        player.clickAndDisconnect(4);
        server.assertNoErrors();
    }
}
