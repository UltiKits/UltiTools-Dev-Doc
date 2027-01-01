package com.ultikits.docs.items;

import com.ultikits.docs.storage.NotesPlugin;
import com.ultikits.ultitools.api.UltiToolsAPI;
import com.ultikits.ultitools.item.ItemRenderer;
import com.ultikits.ultitools.services.OwedItems;
import com.ultikits.ultitools.services.RecipeService;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.utils.ItemSerializationException;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs the item examples of the guide with the services a connected plugin receives. */
@UltiToolsTest(externalPlugins = NotesPlugin.class)
class ItemExamplesTest {
    private OwedItems owed;
    private ItemRenderer renderer;
    private RecipeService recipes;

    @BeforeEach
    void connect(ServerMock server) {
        var beans = UltiToolsAPI.getBeanRegistry(
                (NotesPlugin) server.getPluginManager().getPlugin("NotesPlugin"));
        owed = beans.getBean(OwedItems.class);
        renderer = beans.getBean(ItemRenderer.class);
        recipes = beans.getBean(RecipeService.class);
    }

    @Test
    void theGiftReachesThePlayer(ServerMock server) throws Exception {
        var player = server.addPlayer();
        new ShopItems(renderer, owed).give(player, ShopItems.GIFT);
        for (int i = 0; i < 1000 && !player.getInventory().contains(Material.DIAMOND); i++) {
            server.getScheduler().performOneTick();
            Thread.sleep(5);
        }
        assertTrue(player.getInventory().contains(Material.DIAMOND, 3));
    }

    @Test
    void aPrizeForAnAbsentPlayerWaits() throws Exception {
        var result = new Prizes(owed).award(UUID.randomUUID(), List.of(new ItemStack(Material.DIAMOND)));
        assertEquals(Prizes.Result.LATER, result.toCompletableFuture().get(10, TimeUnit.SECONDS));
    }

    @Test
    void damagedTextLeavesTheInventoryAlone() throws Exception {
        Inventory inventory = Bukkit.createInventory(null, InventoryType.CHEST);
        inventory.setItem(3, new ItemStack(Material.DIAMOND, 5));
        String stored = SavedInventory.save(inventory);

        assertThrows(ItemSerializationException.class,
                () -> SavedInventory.restore(inventory, stored.substring(0, stored.length() - 8)));
        assertTrue(inventory.contains(Material.DIAMOND, 5));
        assertFalse(SavedInventory.restore(inventory, ""));

        inventory.clear();
        assertTrue(SavedInventory.restore(inventory, stored));
        assertEquals(new ItemStack(Material.DIAMOND, 5), inventory.getItem(3));
    }

    @Test
    void theRecipeIsRegisteredOnce() {
        new CompassRecipe(recipes);
        assertTrue(Bukkit.getServer().getRecipe(CompassRecipe.KEY) != null);
        assertThrows(IllegalStateException.class, () -> new CompassRecipe(recipes));
        assertTrue(recipes.unregister(CompassRecipe.KEY));
    }
}
