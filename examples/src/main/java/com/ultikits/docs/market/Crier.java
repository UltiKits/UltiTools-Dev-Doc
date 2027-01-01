package com.ultikits.docs.market;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.scheduling.Scheduler;
import com.ultikits.ultitools.selection.Players;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

@Service
public class Crier {
    private static final Logger LOGGER = Logger.getLogger("Market");

    private final Scheduler scheduler;

    public Crier(Scheduler scheduler) {
        this.scheduler = scheduler;
    }

    // #region near
    public void call(Location stall) {
        Players.near(stall, 10)
                .filter(player -> player.hasPermission("market.news"))
                .limit(5)
                .forEach(player -> player.sendMessage("Fresh bread!"));
    }
    // #endregion near

    // #region background
    public void count(Location stall) {
        // On the server thread: keep plain data, not the players.
        List<UUID> visitors = Players.near(stall, 10).toList().stream()
                .map(Player::getUniqueId).toList();
        scheduler.async().run(() ->
                LOGGER.info("Visitors: " + visitors.size()));
    }
    // #endregion background
}
