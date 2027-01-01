package com.ultikits.docs.toggles;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.services.PlayerToggle;
import com.ultikits.ultitools.services.PlayerToggles;
import com.ultikits.ultitools.text.Messages;
import org.bukkit.entity.Player;

@Service
public class MineToggles {
    private final PlayerToggle autoSell;
    private final PlayerToggle autoLock;
    private final Messages messages;

    // #region safe
    public MineToggles(PlayerToggles toggles, Messages messages,
                       MineConfig config) {
        this.messages = messages;
        // A sold item is gone, so do not sell while the choice is unknown.
        autoSell = toggles.define("auto-sell",
                        messages.text("toggle.auto-sell"), config::isAutoSell)
                .permission("mine.autosell")
                .whenUnavailable(false)
                .register();
        // An open chest can be emptied, so lock it meanwhile.
        autoLock = toggles.define("auto-lock",
                        messages.text("toggle.auto-lock"), config::isAutoLock)
                .whenUnavailable(true)
                .register();
    }
    // #endregion safe

    public boolean sells(Player player) {
        return autoSell.isOn(player);
    }

    public boolean locks(Player player) {
        return autoLock.isOn(player);
    }

    // #region reason
    public void explain(Player player) {
        switch (autoSell.reason(player)) {
            case NO_PERMISSION ->
                    messages.sendPath(player, "auto-sell.no-permission");
            case FIXED -> messages.sendPath(player, "auto-sell.fixed");
            case UNAVAILABLE ->
                    messages.sendPath(player, "auto-sell.try-later");
            default -> messages.sendPath(player, "auto-sell.off");
        }
    }
    // #endregion reason
}
