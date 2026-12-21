package com.ultikits.docs.scheduled;

import com.ultikits.ultitools.annotations.*;
import org.bukkit.Bukkit;

@Service
public class AutoSaveService {

    @Scheduled(period = 6000) // Every 5 minutes (6000 ticks)
    public void autoSave() {
        // This method is called automatically by the framework
        Bukkit.getLogger().info("Auto-saving data...");
    }
}
