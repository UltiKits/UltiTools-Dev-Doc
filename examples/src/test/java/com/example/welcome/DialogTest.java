package com.example.welcome;

import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.time.TestTime;
import com.ultikits.ultitools.testkit.ui.TestDialogs;
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.Form;
import com.ultikits.ultitools.ui.TextInput;
import com.ultikits.ultitools.ui.UiService;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;

import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

@UltiToolsTest(WelcomeModule.class)
class DialogTest {
    // #region dialog
    @Autowired
    private UiService ui;

    @Test
    void asksAgainForAMissingName(ServerMock server, TestDialogs dialogs) {
        var time = new TestTime(server);
        var player = server.addPlayer();
        var name = TextInput.builder("name", Text.plain("Name")).build();
        var form = Form.builder(Text.plain("Order")).input(name)
                .required(name, Text.plain("Missing")).build();

        var result = ui.show(player, form).result().toCompletableFuture();
        time.advanceTicks(4); // The form opens.
        dialogs.submit(player, Map.of("name", ""));
        time.advance(Duration.ofSeconds(1)); // The form opens again and accepts input.
        assertEquals("Missing", dialogs.current(player).orElseThrow().body().getFirst());

        dialogs.submit(player, Map.of("name", "Alex"));
        time.advanceTicks(4);
        assertEquals("Alex", result.join().value().get(name));
    }
    // #endregion dialog
}
