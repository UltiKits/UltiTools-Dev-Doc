package com.ultikits.docs.cache;

import com.ultikits.ultitools.abstracts.data.BaseDataEntity;
import com.ultikits.ultitools.annotations.Column;
import com.ultikits.ultitools.annotations.Table;
import lombok.Data;
import lombok.EqualsAndHashCode;

// Example domain type; not part of the framework. The id is the player's UUID, so a player has at most one row.
@Data
@EqualsAndHashCode(callSuper = true)
@Table("player_settings")
public class PlayerSettingsEntity extends BaseDataEntity<String> {
    @Column("show_scoreboard")
    private boolean showScoreboard;
}
