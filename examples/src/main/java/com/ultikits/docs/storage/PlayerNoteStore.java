package com.ultikits.docs.storage;

import com.ultikits.ultitools.entities.WhereCondition;
import com.ultikits.ultitools.interfaces.DataOperator;

import java.util.List;
import java.util.UUID;

public class PlayerNoteStore {
    private final DataOperator<PlayerNote> notes;

    public PlayerNoteStore(DataOperator<PlayerNote> notes) {
        this.notes = notes;
    }

    /** Stores a note and returns its ID. */
    public String add(UUID playerId, String text) {
        PlayerNote note = new PlayerNote();
        note.setPlayerId(playerId.toString());
        note.setText(text);
        notes.insert(note); // Fills in the ID.
        return note.getId();
    }

    public List<PlayerNote> notesOf(UUID playerId) {
        return notes.getAll(
                WhereCondition.eq("player_id", playerId.toString()));
    }

    public void edit(String noteId, String text) {
        notes.update("note_text", text, noteId);
    }

    public void remove(String noteId) {
        notes.delById(noteId);
    }
}
