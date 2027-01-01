package com.ultikits.docs.timing;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.scheduling.BatchRun;
import com.ultikits.ultitools.scheduling.Countdown;
import com.ultikits.ultitools.scheduling.PendingTasks;
import com.ultikits.ultitools.scheduling.Scheduler;
import com.ultikits.ultitools.scheduling.Ticks;
import com.ultikits.ultitools.scheduling.WhenUnavailable;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

/** One method for each way of using the scheduler that the guide explains. */
@Service
public class Arena {
    private final Scheduler scheduler;
    private final ArenaStore store;
    private final PendingTasks greetings;

    public Arena(Scheduler scheduler, ArenaStore store) {
        this.scheduler = scheduler;
        this.store = store;
        this.greetings = new PendingTasks(scheduler);
    }

    // #region later
    public void openGateSoon(Player player) {
        scheduler.entity(player).runLater(Duration.ofSeconds(5),
                () -> player.sendMessage("The gate is open."));
    }
    // #endregion later

    // #region load
    public void showCoins(Player player) {
        UUID id = player.getUniqueId();
        scheduler.async().supply(() -> store.coins(id))
                .thenAcceptAsync(coins -> player.sendMessage("Coins: " + coins),
                        scheduler.entity(player));
    }
    // #endregion load

    // #region serial
    public void saveResult(Player player, String result) {
        scheduler.serial("arena-results").run(() -> store.write(result));
    }
    // #endregion serial

    // #region deliver
    /** The player has already paid. */
    public void deliver(Player player, int price) {
        UUID id = player.getUniqueId();
        scheduler.entity(player).runOrElse(() -> giveBread(player),
                reason -> store.addCoins(id, price));
    }

    /** Whatever does not fit is dropped at the player's feet. */
    private static void giveBread(Player player) {
        player.getInventory().addItem(new ItemStack(Material.BREAD))
                .values().forEach(rest -> player.getWorld()
                        .dropItem(player.getLocation(), rest));
    }
    // #endregion deliver

    // #region greet
    public void greetSoon(Player player) {
        greetings.runLaterIfAbsent(player, Ticks.of(10),
                WhenUnavailable.DEFER,
                () -> player.sendMessage("Welcome to the arena!"));
    }
    // #endregion greet

    // #region batch
    public BatchRun<UUID> removeAll(List<UUID> entities) {
        return BatchRun.start(scheduler.global(), entities, 50, id -> {
            Entity entity = Bukkit.getEntity(id);
            // Check again: a player may have named it in the meantime.
            if (entity != null && entity.customName() == null) {
                entity.remove();
            }
        });
    }
    // #endregion batch

    // #region countdown
    public Countdown startRounds(Runnable newRound) {
        return Countdown.start(scheduler.global(), Duration.ofMinutes(10),
                List.of(Duration.ofSeconds(60), Duration.ofSeconds(10)),
                left -> Bukkit.broadcast(Component.text(
                        "New round in " + left.toSeconds() + " s")),
                newRound);
    }
    // #endregion countdown
}
