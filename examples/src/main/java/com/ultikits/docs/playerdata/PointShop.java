package com.ultikits.docs.playerdata;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.entities.ModifyResult;
import com.ultikits.ultitools.playerdata.PlayerData;
import com.ultikits.ultitools.playerdata.PlayerDataService;
import com.ultikits.ultitools.scheduling.Scheduler;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;
import java.util.logging.Level;

@Service
public class PointShop {
    private final PlayerData<PlayerProfile> profiles;
    private final Scheduler scheduler;

    public PointShop(PlayerDataService players, Scheduler scheduler) {
        this.profiles = players.of(PlayerProfile.class);
        this.scheduler = scheduler;
    }

    // #region buy
    public void buy(Player player, ItemStack item, int price) {
        UUID id = player.getUniqueId();
        profiles.change(id, row -> {
            if (row.getPoints() < price) {
                return false; // Nothing is stored.
            }
            row.setPoints(row.getPoints() - price);
            return true;
        }).whenComplete((result, failure) -> {
            if (failure != null) { // The points may be gone or not: no refund.
                Bukkit.getLogger().log(Level.WARNING,
                        "Check points of " + id + ", price " + price, failure);
                return;
            }
            boolean paid = result == ModifyResult.WRITTEN;
            scheduler.entity(player).runOrElse(
                    () -> finish(player, item, paid),
                    reason -> {
                        if (paid) {
                            refund(id, price);
                        }
                    });
        });
    }

    private void finish(Player player, ItemStack item, boolean paid) {
        if (paid) {
            player.give(item);
        } else {
            player.sendMessage(Component.text("You did not buy it."));
        }
    }

    private void refund(UUID id, int price) {
        profiles.change(id, row -> {
            row.setPoints(row.getPoints() + price);
            return true;
        }).whenComplete((result, failure) -> {
            if (result != ModifyResult.WRITTEN) {
                Bukkit.getLogger().log(Level.WARNING,
                        "Check refund of " + id + ", price " + price, failure);
            }
        });
    }
    // #endregion buy
}
