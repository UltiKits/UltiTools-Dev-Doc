package com.example.server;

import com.ultikits.ultitools.testkit.server.RealServer;
import com.ultikits.ultitools.testkit.server.UltiToolsServerTest;
import org.junit.jupiter.api.Test;

// #region seed
@UltiToolsServerTest(seed = "src/test/resources/v1-server")
class UpgradeIT {
    @Test
    void loadsTheDataOfVersion1(RealServer server) {
        server.assertModuleLoaded("WelcomeModule");
        server.assertNoErrors();
    }
}
// #endregion seed
