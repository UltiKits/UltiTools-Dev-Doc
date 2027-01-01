package com.example.units;

import com.ultikits.docs.storage.PlayerNote;
import com.ultikits.docs.storage.PlayerNoteStore;
import com.ultikits.ultitools.testkit.doubles.TestDatabase;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NoteStoreTest {
    // #region database
    @Test
    void storesANote() {
        try (var database = new TestDatabase()) {
            var notes = new PlayerNoteStore(database.operator(PlayerNote.class));
            UUID player = UUID.randomUUID();

            notes.add(player, "hello");

            assertEquals("hello", notes.notesOf(player).getFirst().getText());
        }
    }
    // #endregion database
}
