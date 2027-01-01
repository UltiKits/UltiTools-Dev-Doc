package com.ultikits.docs.holds;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.services.OwedItems;
import com.ultikits.ultitools.services.PlayerHolds;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

@Service
public class Prizes {
    private final PlayerHolds holds;
    private final OwedItems owed;

    public Prizes(PlayerHolds holds, OwedItems owed) {
        this.holds = holds;
        this.owed = owed;
    }

    // #region prize
    public void endGame(Player winner) {
        List<ItemStack> prize = List.of(new ItemStack(Material.DIAMOND, 3));
        owed.give(winner.getUniqueId(), prize, "arena prize");
        holds.giveBack(winner);
    }
    // #endregion prize
}
