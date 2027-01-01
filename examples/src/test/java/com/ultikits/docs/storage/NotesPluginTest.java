package com.ultikits.docs.storage;

import com.ultikits.ultitools.testkit.UltiToolsTest;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The external plugin of the guide connects to the framework and opens its store. */
@UltiToolsTest(externalPlugins = NotesPlugin.class)
class NotesPluginTest {
    @Test
    void storesANote(ServerMock server) {
        var plugin = (NotesPlugin) server.getPluginManager().getPlugin("NotesPlugin");
        UUID player = UUID.randomUUID();
        plugin.notes().add(player, "hello");
        assertEquals("hello", plugin.notes().notesOf(player).getFirst().getText());
    }
}
