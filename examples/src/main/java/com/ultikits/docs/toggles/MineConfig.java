package com.ultikits.docs.toggles;

import com.ultikits.ultitools.abstracts.AbstractConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntry;
import lombok.Getter;
import lombok.Setter;

/** What applies to players who never chose. */
@Getter
@Setter
@ConfigEntity("mine.yml")
public class MineConfig extends AbstractConfigEntity {
    @ConfigEntry(path = "scoreboard")
    private boolean scoreboardShown = true;
    @ConfigEntry(path = "auto-sell")
    private boolean autoSell = false;
    @ConfigEntry(path = "auto-lock")
    private boolean autoLock = false;

    public MineConfig(String configFilePath) {
        super(configFilePath);
    }
}
