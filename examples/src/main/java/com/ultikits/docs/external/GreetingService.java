package com.ultikits.docs.external;

import com.ultikits.ultitools.annotations.*;
import com.ultikits.ultitools.annotations.command.*;
import org.bukkit.entity.Player;

@Service
public class GreetingService {

    @Autowired
    private StatsService statsService; // Injected by the IoC container

    public void greetPlayer(Player player) {
        player.sendMessage("Welcome! You have " + statsService.getVisits(player) + " visits.");
    }
}
