package com.ultikits.docs.toggles;

import com.ultikits.ultitools.services.PlayerToggle;
import com.ultikits.ultitools.text.Messages;
import org.bukkit.entity.Player;

/** A command of your own can call this. */
public class HideBoard {
    private final PlayerToggle board;
    private final Messages messages;

    public HideBoard(PlayerToggle board, Messages messages) {
        this.board = board;
        this.messages = messages;
    }

    // #region choose
    public void hide(Player player) {
        board.choose(player.getUniqueId(), false)
                .whenComplete((done, failure) -> {
                    boolean ok = failure == null;
                    messages.sendPath(player,
                            ok ? "board.hidden" : "board.not-changed");
                });
    }
    // #endregion choose
}
