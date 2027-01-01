package com.ultikits.docs.shop;

import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.abstracts.command.BaseCommandExecutor;
import com.ultikits.ultitools.annotations.command.CmdExecutor;
import com.ultikits.ultitools.annotations.command.CmdMapping;
import com.ultikits.ultitools.annotations.command.CmdSender;
import com.ultikits.ultitools.annotations.command.CmdTarget;
import com.ultikits.ultitools.scheduling.Scheduler;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.Choice;
import com.ultikits.ultitools.ui.Layout;
import com.ultikits.ultitools.ui.Tone;
import com.ultikits.ultitools.ui.UiIcon;
import com.ultikits.ultitools.ui.UiPage;
import com.ultikits.ultitools.ui.UiService;
import com.ultikits.ultitools.ui.layout.Controls;
import com.ultikits.ultitools.ui.layout.Node;
import com.ultikits.ultitools.ui.layout.Style;
import com.ultikits.ultitools.ui.layout.Theme;
import com.ultikits.ultitools.utils.EconomyUtils;
import com.ultikits.ultitools.utils.FailedDelivery;
import com.ultikits.ultitools.utils.PurchaseResult;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Locale;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.RejectedExecutionException;

import static com.ultikits.ultitools.ui.layout.Node.*;
import static com.ultikits.ultitools.utils.PurchaseResult.DELIVERED;

// #region shop
@CmdExecutor(alias = "shop")
@CmdTarget(CmdTarget.CmdTargetType.PLAYER)
public class PlayerShop extends BaseCommandExecutor {
    @CmdMapping(format = "")
    public void open(@CmdSender Player player) {
        UiPage.of(messages.text("shop.welcome"))
                .<Product>view(status -> panel(player, status))
                .onAsync((status, item) -> buy(player, item)
                        .thenApply(result -> UiPage.next(feedback(result))))
                .show(ui, player);
    }

    CompletionStage<PurchaseResult> buy(Player player, Product item) {
        return EconomyUtils.purchase(scheduler, player, item.price,
                FailedDelivery.REFUND, () -> item.give(player))
                .whenComplete((result, failure) -> {
                    if (result == DELIVERED) saveReceipt(player, item);
                });
    }
    // #endregion shop

    private final UltiToolsPlugin module;
    private final Scheduler scheduler;
    private final UiService ui;
    private final Messages messages;

    public PlayerShop(UltiToolsPlugin module, Scheduler scheduler, UiService ui, Messages messages) {
        this.module = module;
        this.scheduler = scheduler;
        this.ui = ui;
        this.messages = messages;
    }

    private void saveReceipt(Player player, Product item) {
        var receipt = new Receipt(player.getUniqueId(), item);
        var recipient = scheduler.entity(player);
        try {
            scheduler.serial("shop-receipts").run(() -> {
                try {
                    module.getDataOperator(Receipt.class).insert(receipt);
                } catch (RuntimeException failure) {
                    missingReceipt(receipt, item, failure);
                    recipient.run(() -> messages.sendPath(player, "shop.missing_receipt"));
                }
            });
        } catch (RejectedExecutionException unloading) {
            // The owner's entity scheduler also refuses work during unload.
            missingReceipt(receipt, item, unloading);
        }
    }

    private void missingReceipt(Receipt receipt, Product item, RuntimeException failure) {
        // Delivery is final. Never refund an item the player already has.
        module.getLogger().error(failure, "Missing receipt " + receipt.getId()
                + " for " + receipt.getPlayerId() + ": " + item + " at " + item.price);
    }

    private Text feedback(PurchaseResult result) {
        return messages.text(switch (result) {
            case DELIVERED -> "shop.delivered";
            case DECLINED -> "shop.declined";
            case REFUNDED -> "shop.refunded";
            default -> "shop.unknown";
        });
    }

    private Layout<Product> panel(Player player, Text status) {
        Text title = messages.text("shop.title");
        Text balance = messages.text("shop.balance",
                Arg.number("amount", EconomyUtils.getBalance(player)));
        var plain = Choice.<Product>builder(title).addBody(balance).addBody(status);
        var rows = new ArrayList<Node<Product>>();
        rows.add(row(6, fill(text(balance)), text(status)));
        for (Product item : Product.values()) {
            Text name = messages.text("shop." + item.name().toLowerCase(Locale.ROOT));
            Arg price = Arg.number("price", item.price);
            plain.option(item, messages.text("shop.offer", Arg.text("item", name), price));
            rows.add(box(Style.builder().fill(0x193451).padding(3).radius(3).build(),
                    row(8, icon16(UiIcon.item(item.material)), fill(text(name)),
                            text(messages.text("shop.price", price)),
                            Controls.button(messages.text("shop.buy"), item, Tone.PRIMARY))));
        }
        return Layout.<Product>builder(title).theme(Theme.DARK)
                .root(column(4, rows)).fallback(plain.build()).build();
    }
}
