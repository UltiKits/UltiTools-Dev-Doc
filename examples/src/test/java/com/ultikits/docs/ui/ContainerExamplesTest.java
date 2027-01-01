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
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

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

    /** Puts five diamonds into the sell box and clicks the button. */
    private void sellDiamonds(SellBox.Buyer buyer) throws Exception {
        new SellBox(ui, owed, buyer).open(player);
        player.getInventory().setItem(9, new ItemStack(Material.DIAMOND, 5));
        waitUntil(this::screenIsOpen);
        click(36, ClickType.SHIFT_LEFT, InventoryAction.MOVE_TO_OTHER_INVENTORY);
        assertFalse(player.getInventory().contains(Material.DIAMOND));
        click(31, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        waitUntil(() -> !screenIsOpen());
    }

    private void settle() throws InterruptedException {
        for (int i = 0; i < 40; i++) {
            server.getScheduler().performOneTick();
            Thread.sleep(5);
        }
    }

    @Test
    void aBuyerThatDidNotPayGivesTheItemsBack() throws Exception {
        sellDiamonds((seller, items) -> false);
        waitUntil(() -> player.getInventory().contains(Material.DIAMOND, 5));
    }

    @Test
    void aFailedPaymentIsLoggedAndReturnsNothing() throws Exception {
        List<LogRecord> logged = new CopyOnWriteArrayList<>();
        Handler listener = new Handler() {
            @Override public void publish(LogRecord entry) { logged.add(entry); }
            @Override public void flush() { }
            @Override public void close() { }
        };
        Logger logger = Logger.getLogger(SellBox.class.getName());
        logger.addHandler(listener);
        try {
            sellDiamonds((seller, items) -> { throw new IllegalStateException("bank offline"); });
            settle();
        } finally {
            logger.removeHandler(listener);
        }
        assertFalse(player.getInventory().contains(Material.DIAMOND));
        assertEquals(1, logged.size());
        assertTrue(logged.getFirst().getMessage().contains("DIAMOND"));
    }

    @Test
    void anEmptySellBoxIsNotSold() throws Exception {
        new SellBox(ui, owed, (seller, items) -> { throw new AssertionError("nothing to sell"); }).open(player);
        waitUntil(this::screenIsOpen);
        click(31, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        waitUntil(() -> !screenIsOpen());
    }

    private static boolean sees(PlayerMock viewer, UiService ui) {
        var top = viewer.getOpenInventory().getTopInventory();
        return top != null && ui.owns(top);
    }

    private static void click(PlayerMock viewer, int rawSlot, ClickType click, InventoryAction action) {
        new InventoryClickEvent(viewer.getOpenInventory(), InventoryType.SlotType.CONTAINER,
                rawSlot, click, action).callEvent();
    }

    /** Opens a trade in which the first player offers diamonds and the second one gold. */
    private PlayerMock offers() throws Exception {
        PlayerMock other = server.addPlayer();
        player.getInventory().setItem(9, new ItemStack(Material.DIAMOND, 5));
        other.getInventory().setItem(9, new ItemStack(Material.GOLD_INGOT, 3));
        new Trade(ui, owed, player, other).open();
        waitUntil(() -> sees(player, ui) && sees(other, ui));
        click(player, 27, ClickType.SHIFT_LEFT, InventoryAction.MOVE_TO_OTHER_INVENTORY);
        click(other, 27, ClickType.SHIFT_LEFT, InventoryAction.MOVE_TO_OTHER_INVENTORY);
        assertFalse(player.getInventory().contains(Material.DIAMOND));
        assertFalse(other.getInventory().contains(Material.GOLD_INGOT));
        return other;
    }

    @Test
    void aTradeSwapsTheItemsAfterBothConfirm() throws Exception {
        PlayerMock other = offers();
        click(player, 22, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        settle();
        assertTrue(sees(player, ui));
        click(other, 22, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        waitUntil(() -> player.getInventory().contains(Material.GOLD_INGOT, 3)
                && other.getInventory().contains(Material.DIAMOND, 5));
        assertFalse(sees(player, ui));
        assertFalse(sees(other, ui));
        settle();
        assertFalse(player.getInventory().contains(Material.DIAMOND));
        assertFalse(other.getInventory().contains(Material.GOLD_INGOT));
    }

    @Test
    void aChangedOfferHasToBeConfirmedAgain() throws Exception {
        PlayerMock other = offers();
        click(player, 22, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        settle();
        click(other, 0, ClickType.SHIFT_LEFT, InventoryAction.MOVE_TO_OTHER_INVENTORY); // Takes the gold back.
        settle();
        click(other, 22, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        settle();
        assertTrue(sees(player, ui));
        assertFalse(other.getInventory().contains(Material.DIAMOND));
    }

    @Test
    void closingATradeReturnsBothOffers() throws Exception {
        PlayerMock other = offers();
        player.closeInventory();
        waitUntil(() -> player.getInventory().contains(Material.DIAMOND, 5)
                && other.getInventory().contains(Material.GOLD_INGOT, 3));
        assertFalse(sees(other, ui));
    }

    @Test
    void quittingATradeReturnsTheItemsBeforeTheServerSaves() throws Exception {
        PlayerMock other = offers();
        player.disconnect();
        assertTrue(player.getInventory().contains(Material.DIAMOND, 5)); // No tick has passed.
        waitUntil(() -> other.getInventory().contains(Material.GOLD_INGOT, 3));
        assertFalse(sees(other, ui));
    }
}
