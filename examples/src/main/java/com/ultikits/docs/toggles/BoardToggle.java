// #region example
package com.ultikits.docs.toggles;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.services.PlayerToggle;
import com.ultikits.ultitools.services.PlayerToggles;
import com.ultikits.ultitools.text.Messages;
import org.bukkit.entity.Player;

@Service
public class BoardToggle {
    private final PlayerToggle board;

    public BoardToggle(PlayerToggles toggles, Messages messages,
                       MineConfig config) {
        // #region homepage
        board = toggles.define("scoreboard",
                messages.text("toggle.scoreboard"),
                config::isScoreboardShown).register();
        // #endregion homepage
    }

    public void refresh(Player player) {
        if (board.isOn(player)) {
            // Show or update the scoreboard.
        } else {
            // Hide it, if it is shown.
        }
    }
}
// #endregion example
