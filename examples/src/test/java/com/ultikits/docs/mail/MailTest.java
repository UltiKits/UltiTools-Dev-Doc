package com.ultikits.docs.mail;

import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.text.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Sends the messages shown in the guide. */
@UltiToolsTest(MailModule.class)
class MailTest {
    @Autowired
    private Mailbox mailbox;
    @Autowired
    private Greeting greeting;
    @Autowired
    private Messages messages;

    @Test
    void everyPlayerReadsTheirOwnLanguage(ServerMock server) {
        PlayerMock steve = server.addPlayer("Steve");
        PlayerMock alex = server.addPlayer("Alex");
        alex.setLocale(Locale.SIMPLIFIED_CHINESE);
        drain(steve);
        drain(alex);
        mailbox.deliver(alex, steve, "<red>hi");
        mailbox.deliver(steve, alex, "hi");
        assertEquals(List.of("Alex sent you a letter: <red>hi"), drain(steve));
        assertEquals(List.of("Steve 给你写了一封信：hi"), drain(alex));
    }

    @Test
    void formatsDatesAndDurations(ServerMock server) {
        PlayerMock steve = server.addPlayer();
        drain(steve);
        mailbox.describe(steve, LocalDate.of(2026, 5, 4), Duration.ofMinutes(90));
        String line = drain(steve).getFirst();
        assertTrue(line.startsWith("Sent on 4 May 2026, opens in 1"), line);
        assertEquals("Loaded 1,200 letters.", mailbox.summary(1200));
    }

    @Test
    void showsOnePageOfAList(ServerMock server) {
        PlayerMock steve = server.addPlayer();
        drain(steve);
        mailbox.list(steve, IntStream.rangeClosed(1, 10).mapToObj(i -> "Letter " + i).toList(), 2);
        List<String> lines = drain(steve);
        assertEquals("9. Letter 9", lines.getFirst());
        assertEquals(3, lines.size());
        assertTrue(lines.getLast().contains("2/2"), lines.toString());
    }

    @Test
    void anEmptySettingUsesTheLanguageFile(ServerMock server) {
        PlayerMock steve = server.addPlayer("Steve");
        drain(steve);
        greeting.greet(steve, 3);
        assertEquals(List.of("Welcome, Steve!"), drain(steve));
        assertEquals("Welcome, Steve!", messages.plain(greeting.welcome(steve)));
    }

    private static List<String> drain(PlayerMock player) {
        List<String> lines = new ArrayList<>();
        for (Component line; (line = player.nextComponentMessage()) != null; ) {
            lines.add(PlainTextComponentSerializer.plainText().serialize(line));
        }
        return lines;
    }
}
