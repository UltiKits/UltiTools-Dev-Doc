package com.ultikits.docs.external;

import com.ultikits.ultitools.annotations.Service;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

@Service
public class GreetingService {
    private final Plugin plugin;

    public GreetingService(Plugin plugin) { // your own plugin
        this.plugin = plugin;
    }

    public void greet(Player player) {
        player.sendPlainMessage("Welcome! " + plugin.getName() + " is running.");
    }
}
