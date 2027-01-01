package com.ultikits.docs.cooldown;

import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.services.Cooldowns;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.time.Duration;

@Service
public class MentionLimiter {
    private static final Duration WAIT = Duration.ofSeconds(30);

    @Autowired
    private Cooldowns cooldowns;

    public boolean allow(Player player) {
        if (cooldowns.tryStart(player, "mention", WAIT)) {
            return true;
        }
        Duration left = cooldowns.remaining(player, "mention");
        long seconds = left.toSeconds() + 1;
        player.sendMessage(Component.text("Wait " + seconds + " s."));
        return false;
    }
}
