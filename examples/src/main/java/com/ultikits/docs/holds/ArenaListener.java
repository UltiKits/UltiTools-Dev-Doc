package com.ultikits.docs.holds;

import com.ultikits.ultitools.annotations.EventListener;
import com.ultikits.ultitools.annotations.PostConstruct;
import com.ultikits.ultitools.exceptions.Refusal;
import com.ultikits.ultitools.scheduling.Scheduler;
import com.ultikits.ultitools.services.PlayerHolds;
import com.ultikits.ultitools.services.PlayerHolds.Part;
import com.ultikits.ultitools.text.Messages;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;

@EventListener
public class ArenaListener implements Listener {
    private final PlayerHolds holds;
    private final Messages messages;
    private final Scheduler scheduler;
    private final ArenaMap map;

    public ArenaListener(PlayerHolds holds, Messages messages,
                         Scheduler scheduler, ArenaMap map) {
        this.holds = holds;
        this.messages = messages;
        this.scheduler = scheduler;
        this.map = map;
    }

    // #region events
    @EventHandler
    public void onSign(PlayerInteractEvent event) {
        if (!map.isJoinSign(event.getClickedBlock())) {
            return;
        }
        event.setCancelled(true); // Before take.
        try {
            holds.take(event.getPlayer(), Part.INVENTORY, Part.EXPERIENCE);
        } catch (Refusal refusal) {
            messages.send(event.getPlayer(), refusal.getText());
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (!holds.isHeld(player)) {
            return;
        }
        event.setCancelled(true); // Nothing leaves the arena.
        if (event.getItemDrop().getItemStack().getType() == Material.BARRIER) {
            // Dropping this item ends the game, on the next tick.
            scheduler.entity(player).run(() -> holds.giveBack(player));
        }
    }
    // #endregion events

    // #region death
    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        if (holds.isHeld(event.getPlayer())) {
            event.getDrops().clear(); // The items of the game stay in the game.
            event.setDroppedExp(0);
            holds.giveBack(event.getPlayer()); // Takes effect on the respawn.
        }
    }
    // #endregion death

    // #region replaced
    @PostConstruct
    public void endOldGames() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (holds.isHeld(player)) {
                holds.giveBack(player);
                player.teleportAsync(map.lobby());
            }
        }
    }
    // #endregion replaced

    // #region join
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (map.contains(event.getPlayer().getLocation())) {
            event.getPlayer().teleportAsync(map.lobby());
        }
    }
    // #endregion join
}
