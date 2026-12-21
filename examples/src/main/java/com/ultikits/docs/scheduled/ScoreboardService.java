package com.ultikits.docs.scheduled;

import com.ultikits.ultitools.annotations.*;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

@Service
public class ScoreboardService {

    @Scheduled(delay = 20, period = 200) // Start after 1 second, repeat every 10 seconds
    public void updateScoreboard() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            // Update each player's scoreboard
        }
    }
}
