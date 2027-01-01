package com.ultikits.docs.ui;

import com.ultikits.docs.storage.NotesPlugin;
import com.ultikits.ultitools.api.UltiToolsAPI;
import com.ultikits.ultitools.services.OwedItems;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.doubles.TestDatabase;
import com.ultikits.ultitools.ui.UiService;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Opens the container examples of the guide through the framework's own UI service. */
@UltiToolsTest(externalPlugins = NotesPlugin.class)
class ContainerExamplesTest {
    private final TestDatabase database = new TestDatabase();
    private ServerMock server;
    private UiService ui;
    private OwedItems owed;
    private PlayerMock player;

    @BeforeEach
    void connect(ServerMock server) {
        this.server = server;
        var beans = UltiToolsAPI.getBeanRegistry(
                (NotesPlugin) server.getPluginManager().getPlugin("NotesPlugin"));
        ui = beans.getBean(UiService.class);
        owed = beans.getBean(OwedItems.class);
        player = server.addPlayer();
    }

    @AfterEach
    void close() {
        database.close();
    }

    private boolean screenIsOpen() {
        var top = player.getOpenInventory().getTopInventory();
        return top != null && ui.owns(top);
    }

    private void click(int rawSlot, ClickType click, InventoryAction action) {
        new InventoryClickEvent(player.getOpenInventory(), InventoryType.SlotType.CONTAINER,
                rawSlot, click, action).callEvent();
    }

    private void waitUntil(BooleanSupplier done) throws InterruptedException {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!done.getAsBoolean()) {
            assertTrue(System.nanoTime() < end, "timed out");
            server.getScheduler().performOneTick();
            Thread.sleep(5);
        }
    }

    @Test
    void aBackpackKeepsWhatThePlayerPutIn() throws Exception {
        var store = new BackpackStore(database.operator(Backpack.class));
        var backpacks = new Backpacks(ui, owed, store);
        UUID owner = player.getUniqueId();
        player.getInventory().setItem(9, new ItemStack(Material.DIAMOND, 5));

        backpacks.open(player, owner);
        waitUntil(this::screenIsOpen);
        click(27, ClickType.SHIFT_LEFT, InventoryAction.MOVE_TO_OTHER_INVENTORY);
        player.closeInventory();
        waitUntil(() -> ui.findContainer("backpack:" + owner).isEmpty());

        List<ItemStack> stored = store.load(owner, 27).toCompletableFuture().get(10, TimeUnit.SECONDS);
        assertEquals(5, stored.stream().filter(item -> item.getType() == Material.DIAMOND)
                .mapToInt(ItemStack::getAmount).sum());
        assertFalse(player.getInventory().contains(Material.DIAMOND));
    }

    @Test
    void closingTheSellBoxReturnsTheItems() throws Exception {
        List<ItemStack> sold = new ArrayList<>();
        new SellBox(ui, owed, (seller, items) -> sold.addAll(items)).open(player);
        player.getInventory().setItem(9, new ItemStack(Material.DIAMOND, 5));
        waitUntil(this::screenIsOpen);

        click(36, ClickType.SHIFT_LEFT, InventoryAction.MOVE_TO_OTHER_INVENTORY);
        assertFalse(player.getInventory().contains(Material.DIAMOND));
        player.closeInventory();
        waitUntil(() -> player.getInventory().contains(Material.DIAMOND, 5));
        assertTrue(sold.isEmpty());
    }

    @Test
    void sellingHandsTheItemsToTheBuyer() throws Exception {
        List<ItemStack> sold = new ArrayList<>();
        new SellBox(ui, owed, (seller, items) -> sold.addAll(items)).open(player);
        player.getInventory().setItem(9, new ItemStack(Material.DIAMOND, 5));
        waitUntil(this::screenIsOpen);

        click(36, ClickType.SHIFT_LEFT, InventoryAction.MOVE_TO_OTHER_INVENTORY);
        click(31, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        waitUntil(() -> !screenIsOpen());
        assertEquals(5, sold.stream().mapToInt(ItemStack::getAmount).sum());
        assertFalse(player.getInventory().contains(Material.DIAMOND));
    }
}
