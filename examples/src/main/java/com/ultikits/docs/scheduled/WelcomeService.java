package com.ultikits.docs.scheduled;

import com.ultikits.ultitools.annotations.*;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;

@Service
public class WelcomeService {

    @Scheduled(delay = 100) // Run once, 5 seconds after plugin loads
    public void sendWelcomeMessage() {
        Bukkit.broadcast(Component.text("Plugin loaded successfully!"));
    }
}
