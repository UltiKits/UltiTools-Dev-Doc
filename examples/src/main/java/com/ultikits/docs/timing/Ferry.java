package com.ultikits.docs.timing;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.services.TeleportResult;
import com.ultikits.ultitools.services.TeleportService;
import com.ultikits.ultitools.services.TeleportWarmup;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.entity.Player;

@Service
public class Ferry {
    private final TeleportService teleports;
    private final ArenaStore store;

    public Ferry(TeleportService teleports, ArenaStore store) {
        this.teleports = teleports;
        this.store = store;
    }

    // #region now
    public void leave(Player player, Location island) {
        switch (teleports.teleportNow(player, island)) {
            case MOVED -> store.addCoins(player.getUniqueId(), -5);
            case REFUSED -> player.sendMessage("You could not leave.");
            default -> { }
        }
    }
    // #endregion now

    // #region warmup
    public void board(Player player, Location harbour) {
        TeleportWarmup warmup = teleports.startWarmup(player, harbour, 3, 0.5,
                left -> Title.title(Component.text("To the harbour"),
                        Component.text(left + " s")));
        warmup.result().thenAccept(result -> {
            if (result == TeleportResult.MOVED) {
                store.addCoins(player.getUniqueId(), -5);
            }
        });
    }
    // #endregion warmup
}
