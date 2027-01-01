package com.ultikits.docs.timing;

import com.ultikits.ultitools.abstracts.AbstractConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntry;

import java.time.Duration;

@ConfigEntity("config/backup.yml")
public class BackupConfig extends AbstractConfigEntity {
    // #region settings
    @ConfigEntry(path = "backup.enabled", comment = "Back up the arenas")
    private boolean enabled = true;

    @ConfigEntry(path = "backup.interval",
            comment = "Time between two backups, such as 30m or 1h30m")
    private Duration interval = Duration.ofHours(1);
    // #endregion settings

    public BackupConfig(String configFilePath) {
        super(configFilePath);
    }
}
