package com.ultikits.docs.storage;

import com.ultikits.ultitools.api.UltiToolsAPI;
import org.bukkit.plugin.java.JavaPlugin;

public class NotesPlugin extends JavaPlugin {
    private PlayerNoteStore notes;

    @Override
    public void onEnable() {
        UltiToolsAPI.connect(this);
        notes = new PlayerNoteStore(
                UltiToolsAPI.getDataOperator(this, PlayerNote.class));
    }

    @Override
    public void onDisable() {
        UltiToolsAPI.disconnect(this);
    }

    public PlayerNoteStore notes() {
        return notes;
    }
}
