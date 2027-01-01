package com.example.server;

import com.ultikits.ultitools.testkit.server.RealServer;
import com.ultikits.ultitools.testkit.server.UltiToolsServerTest;
import org.junit.jupiter.api.Test;

@UltiToolsServerTest
class WelcomeServerIT {
    @Test
    void loadsThePackagedModule(RealServer server) {
        server.assertModuleLoaded("WelcomeModule");
        server.assertCommandRegistered("welcome");
        server.assertNoErrors();
    }
}
