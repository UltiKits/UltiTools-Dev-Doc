package com.example.welcome;

import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.log.CapturedLog;
import com.ultikits.ultitools.testkit.text.MessageAssertions;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;

@UltiToolsTest(WelcomeModule.class)
class MessagesTest {
    // #region message
    @Autowired
    private Messages messages;

    @Test
    void sendsTheGreeting(ServerMock server) {
        var player = server.addPlayer("Alex");
        player.performCommand("welcome");
        new MessageAssertions(messages).assertMessage(player,
                messages.key("welcome.greeting"), Arg.string("player", "Alex"));
    }
    // #endregion message

    @Autowired
    private Kits kits;

    // #region log
    @Test
    void warnsAboutAnUnknownKit(CapturedLog log) {
        log.clear(); // Drops what was logged during startup.
        kits.give("missing");
        log.assertWarning(messages.key("kit.unknown"), Arg.string("kit", "missing"));
    }
    // #endregion log
}
