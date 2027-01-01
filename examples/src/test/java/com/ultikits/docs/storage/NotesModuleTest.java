package com.ultikits.docs.storage;

import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The module entry point of the guide opens its store while the framework loads it. */
@UltiToolsTest(NotesModule.class)
class NotesModuleTest {
    @Autowired
    private NotesModule module;

    @Test
    void storesANote() {
        UUID player = UUID.randomUUID();
        module.notes().add(player, "hello");
        assertEquals("hello", module.notes().notesOf(player).getFirst().getText());
    }
}
