package com.ultikits.docs.timing;

import com.ultikits.ultitools.annotations.Scheduled;
import com.ultikits.ultitools.scheduling.Overlap;
import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.scheduling.StopSignal;

@Service
public class BackupService {
    private final ArenaStore store;

    public BackupService(ArenaStore store) {
        this.store = store;
    }

    // #region backup
    @Scheduled(config = BackupConfig.class,
            enabledKey = "backup.enabled",
            periodKey = "backup.interval",
            delayKey = "backup.interval",
            async = true, overlap = Overlap.SKIP)
    public void backUp(StopSignal stop) {
        for (String arena : store.names()) {
            if (stop.isCancelled()) {
                return;
            }
            store.write(arena);
        }
    }
    // #endregion backup
}
