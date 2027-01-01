// #region example
package com.ultikits.docs.mine;

import com.ultikits.ultitools.annotations.Placeholder;
import com.ultikits.ultitools.annotations.Service;
import org.bukkit.OfflinePlayer;

@Service
public class CoinPlaceholders {
    private final CoinBoard board;

    public CoinPlaceholders(CoinBoard board) {
        this.board = board;
    }

    // #region homepage
    @Placeholder("coins")
    long coins(OfflinePlayer player) {
        return board.coins(player.getUniqueId());
    }
    // #endregion homepage

    @Placeholder("top_{rank}")
    String top(int rank) {
        return board.nameAtRank(rank);
    }

    @Placeholder(value = "title", anyThread = true)
    String title(OfflinePlayer player) {
        return board.title(player.getUniqueId());
    }
}
// #endregion example
