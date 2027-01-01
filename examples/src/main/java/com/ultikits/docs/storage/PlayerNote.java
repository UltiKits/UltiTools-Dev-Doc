package com.ultikits.docs.storage;

import com.ultikits.ultitools.abstracts.data.BaseDataEntity;
import com.ultikits.ultitools.annotations.Column;
import com.ultikits.ultitools.annotations.Table;

@Table("my_module_notes")
public class PlayerNote extends BaseDataEntity<String> {
    @Column("player_id")
    private String playerId;

    @Column("note_text")
    private String text;

    public String getPlayerId() {
        return playerId;
    }

    public void setPlayerId(String playerId) {
        this.playerId = playerId;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }
}
