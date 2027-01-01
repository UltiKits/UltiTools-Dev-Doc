package com.ultikits.docs.players;

import com.ultikits.docs.GuideModule;
import com.ultikits.docs.holds.ArenaCommand;
import com.ultikits.docs.toggles.BoardToggle;
import com.ultikits.docs.toggles.MineToggles;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs the examples of the pages on holds and toggles. */
@UltiToolsTest(GuideModule.class)
class HoldsAndTogglesTest {
    @Autowired
    private ArenaCommand arena;
    @Autowired
    private BoardToggle board;
    @Autowired
    private MineToggles mine;

    @Test
    void theInventoryIsBackAfterTheGame(ServerMock server) {
        PlayerMock player = server.addPlayer();
        player.getInventory().setItem(5, new ItemStack(Material.DIAMOND, 7));
        player.setLevel(4);
        arena.join(player);
        arena.join(player);
        assertEquals(new ItemStack(Material.WOODEN_SWORD), player.getInventory().getItem(0));
        assertFalse(player.getInventory().contains(Material.DIAMOND));
        assertEquals(0, player.getLevel());
        arena.leave(player);
        assertEquals(new ItemStack(Material.DIAMOND, 7), player.getInventory().getItem(5));
        assertFalse(player.getInventory().contains(Material.WOODEN_SWORD));
        assertEquals(4, player.getLevel());
    }

    @Test
    void unknownChoicesUseTheSafeAnswer(ServerMock server) {
        PlayerMock player = server.addPlayer();
        assertFalse(mine.locks(player)); // Read during the login: the default of a player who never chose.
        board.refresh(player);
        player.disconnect(); // From now on the choice is unknown.
        assertFalse(mine.sells(player));
        assertTrue(mine.locks(player));
    }
}
