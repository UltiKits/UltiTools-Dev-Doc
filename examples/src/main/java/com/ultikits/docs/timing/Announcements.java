package com.ultikits.docs.timing;

import com.ultikits.ultitools.annotations.Scheduled;
import com.ultikits.ultitools.annotations.Service;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;

@Service
public class Announcements {
    /** Every ten minutes. 20 ticks are one second. */
    @Scheduled(delay = 20 * 60, period = 20 * 60 * 10)
    public void remind() {
        Bukkit.broadcast(Component.text("Vote for us with /vote"));
    }
}
