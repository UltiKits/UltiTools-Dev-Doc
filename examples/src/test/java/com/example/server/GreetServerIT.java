package com.example.server;

import com.ultikits.ultitools.testkit.server.RealServer;
import com.ultikits.ultitools.testkit.server.UltiToolsServerTest;
import com.ultikits.ultitools.testkit.server.UltiToolsServerTest.ProjectKind;
import org.junit.jupiter.api.Test;

@UltiToolsServerTest(projectKind = ProjectKind.EXTERNAL_PLUGIN)
class GreetServerIT {
    @Test
    void connectsThePackagedPlugin(RealServer server) {
        server.assertExternalPluginConnected();
        server.assertCommandRegistered("greet");
        server.assertNoErrors();
    }
}
