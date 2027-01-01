package com.ultikits.docs.market;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.scheduling.Scheduler;
import com.ultikits.ultitools.utils.EconomyUtils;
import com.ultikits.ultitools.utils.FailedDelivery;
import com.ultikits.ultitools.utils.PurchaseResult;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.concurrent.CompletionStage;

@Service
public class KitShop {
    private final Scheduler scheduler;

    public KitShop(Scheduler scheduler) {
        this.scheduler = scheduler;
    }

    // #region buy
    public CompletionStage<PurchaseResult> buyKit(Player player) {
        return EconomyUtils.purchase(scheduler, player, 100,
                FailedDelivery.REFUND, () -> giveKit(player))
                .whenComplete((result, failure) ->
                        player.sendMessage(describe(result)));
    }

    private static String describe(PurchaseResult result) {
        return switch (result) {
            case DELIVERED -> "Enjoy your kit.";
            case DECLINED -> "You cannot pay for this kit.";
            case REFUNDED -> "The kit was not delivered. Your money is back.";
            default -> "Something went wrong. Please contact an admin.";
        };
    }
    // #endregion buy

    private static void giveKit(Player player) {
        player.getInventory().addItem(ItemStack.of(Material.BREAD, 16))
                .values().forEach(rest -> player.getWorld()
                        .dropItem(player.getLocation(), rest));
    }
}
