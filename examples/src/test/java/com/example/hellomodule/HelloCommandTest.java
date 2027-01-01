package com.example.hellomodule;

import com.ultikits.ultitools.testkit.UltiToolsTest;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The module of the quick start answers in the player's language. */
@UltiToolsTest(HelloModule.class)
class HelloCommandTest {
    @Test
    void answersInTheLanguageOfThePlayer(ServerMock server) {
        var player = server.addPlayer();
        player.setLocale(Locale.ENGLISH);
        player.performCommand("hellomodule hello");
        assertEquals("§aHello from HelloModule!", player.nextMessage());
        player.setLocale(Locale.SIMPLIFIED_CHINESE);
        player.performCommand("hellomodule hello");
        assertEquals("§aHelloModule 向你问好！", player.nextMessage());
    }
}
