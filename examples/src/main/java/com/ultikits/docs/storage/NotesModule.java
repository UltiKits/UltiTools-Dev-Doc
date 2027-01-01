package com.ultikits.docs.storage;

import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.UltiToolsModule;

@UltiToolsModule
public class NotesModule extends UltiToolsPlugin {
    private PlayerNoteStore notes;

    @Override
    public boolean registerSelf() {
        notes = new PlayerNoteStore(getDataOperator(PlayerNote.class));
        return true;
    }

    public PlayerNoteStore notes() {
        return notes;
    }
}
