package com.ultikits.docs.external;

import com.ultikits.ultitools.annotations.EventListener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

@EventListener
public class JoinListener implements Listener {
    private final GreetingService greetings;

    public JoinListener(GreetingService greetings) {
        this.greetings = greetings;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        greetings.greet(event.getPlayer());
    }
}
