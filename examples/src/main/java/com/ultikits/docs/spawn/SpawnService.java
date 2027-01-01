package com.ultikits.docs.spawn;

import com.ultikits.ultitools.annotations.Service;
import org.bukkit.Location;
import org.bukkit.entity.Player;

@Service
public class SpawnService {
    private final SpawnConfig config;

    public SpawnService(SpawnConfig config) {
        this.config = config;
    }

    public void welcome(Player player) {
        // Read it every time, so a reload applies.
        Location spawn = config.getLocation();
        if (config.isTeleportOnJoin() && spawn != null) {
            player.teleportAsync(spawn);
        }
    }
}
