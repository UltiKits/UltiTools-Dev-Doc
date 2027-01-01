package com.ultikits.docs.market;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.services.NotificationService;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.title.Title;
import org.bukkit.entity.Player;

import java.time.Duration;

@Service
public class MarketNotices {
    private final NotificationService notifications;
    private final Messages messages;

    public MarketNotices(NotificationService notifications, Messages messages) {
        this.notifications = notifications;
        this.messages = messages;
    }

    // #region title
    public void open(Player player) {
        notifications.sendTitleNotification(player,
                messages.text("market.open.title"),
                messages.text("market.open.subtitle",
                        Arg.string("player", player.getName())));
    }
    // #endregion title

    // #region times
    public void flash(Player player) {
        notifications.sendTitleNotification(player,
                messages.text("market.open.title"),
                messages.text("market.sale"),
                null, // no sound
                Title.Times.times(Duration.ofMillis(200),
                        Duration.ofSeconds(3), Duration.ofMillis(500)));
    }
    // #endregion times

    // #region bar
    public void closing(Player player) {
        notifications.sendBossBarNotification(player,
                messages.text("market.closing"), Duration.ofSeconds(10),
                BossBar.Color.RED, BossBar.Overlay.NOTCHED_10, null);
    }
    // #endregion bar
}
