package com.ultikits.docs.spawn;

import com.ultikits.ultitools.abstracts.AbstractConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntry;
import org.bukkit.Location;

@ConfigEntity("config/spawn.yml")
public class SpawnConfig extends AbstractConfigEntity {
    @ConfigEntry(path = "teleport.on-join",
            comment = "Send players to spawn when they join")
    private boolean teleportOnJoin = true;

    @ConfigEntry(path = "teleport.sound-volume",
            comment = "From 0 (silent) to 1")
    private double soundVolume = 0.5;

    @ConfigEntry(path = "location", comment = "Set with /setspawn")
    private Location location;

    public SpawnConfig(String configFilePath) {
        super(configFilePath);
    }

    public boolean isTeleportOnJoin() {
        return teleportOnJoin;
    }

    public double getSoundVolume() {
        return soundVolume;
    }

    public Location getLocation() {
        return location;
    }
}
