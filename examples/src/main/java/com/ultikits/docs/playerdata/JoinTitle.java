package com.ultikits.docs.playerdata;

import com.ultikits.ultitools.annotations.EventListener;
import com.ultikits.ultitools.playerdata.PlayerData;
import com.ultikits.ultitools.playerdata.PlayerDataService;
import com.ultikits.ultitools.playerdata.PlayerRow;
import com.ultikits.ultitools.scheduling.Scheduler;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

@EventListener
public class JoinTitle implements Listener {
    private final PlayerData<PlayerProfile> profiles;
    private final Scheduler scheduler;

    public JoinTitle(PlayerDataService players, Scheduler scheduler) {
        this.profiles = players.of(PlayerProfile.class);
        this.scheduler = scheduler;
    }

    // #region join
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        profiles.load(player.getUniqueId())
                .thenAcceptAsync(stored -> greet(player, stored),
                        scheduler.entity(player));
    }
    // #endregion join

    private void greet(Player player, PlayerRow<PlayerProfile> stored) {
        String title = stored.row().map(PlayerProfile::getTitle).orElse("Newcomer");
        player.sendMessage(Component.text("Welcome, " + title + "!"));
    }
}
