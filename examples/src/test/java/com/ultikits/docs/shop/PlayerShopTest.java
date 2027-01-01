package com.ultikits.docs.shop;

import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.doubles.TestEconomy;
import com.ultikits.ultitools.utils.PurchaseResult;
import com.ultikits.ultitools.scheduling.Scheduler;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.*;

@UltiToolsTest(ShopModule.class)
class PlayerShopTest {
    @Autowired private ShopModule module;
    @Autowired private PlayerShop shop;
    @Autowired private Scheduler scheduler;
    private PlayerMock player;
    private TestEconomy economy;

    @BeforeEach
    void setup(ServerMock server) {
        player = server.addPlayer();
        economy = new TestEconomy().install(server);
        economy.setBalance(player, 100);
    }

    private java.util.List<Receipt> receipts() {
        return module.getDataOperator(Receipt.class).getAll().stream()
                .filter(row -> row.getPlayerId().equals(player.getUniqueId().toString()))
                .toList();
    }

    @Test
    void insufficientFunds() {
        economy.setBalance(player, 1);
        var order = shop.buy(player, Product.DIAMOND).toCompletableFuture();
        assertEquals(PurchaseResult.DECLINED, order.getNow(null));
        assertEquals(1, economy.balanceOf(player));
        assertFalse(player.getInventory().contains(Material.DIAMOND));
        assertTrue(receipts().isEmpty());
    }

    @Test
    void recordsOnlyAfterDelivery(ServerMock server) throws Exception {
        var writes = scheduler.serial("shop-receipts");
        var release = new CompletableFuture<Void>();
        writes.run(release::join);
        var order = shop.buy(player, Product.DIAMOND).toCompletableFuture();
        assertEquals(60, economy.balanceOf(player));
        assertFalse(player.getInventory().contains(Material.DIAMOND));
        assertTrue(receipts().isEmpty());
        try {
            server.getScheduler().performOneTick();
            assertTrue(receipts().isEmpty(), "Writes must wait for the receipt queue");
        } finally {
            release.complete(null);
        }
        var rows = writes.supply(this::receipts).get(5, TimeUnit.SECONDS);
        assertEquals(PurchaseResult.DELIVERED, order.getNow(null));
        assertEquals(1, player.getInventory().getItem(0).getAmount());
        assertEquals(Material.DIAMOND, player.getInventory().getItem(0).getType());
        assertEquals(1, rows.size());
        assertEquals(player.getUniqueId().toString(), rows.getFirst().getPlayerId());
        assertEquals("DIAMOND", rows.getFirst().getItem());
        assertEquals(40, rows.getFirst().getPrice());
    }

    @Test
    void fullInventoryRefunds(ServerMock server) {
        var order = shop.buy(player, Product.DIAMOND).toCompletableFuture();
        assertEquals(60, economy.balanceOf(player));
        for (int i = 0; i < player.getInventory().getSize(); i++) {
            player.getInventory().setItem(i, ItemStack.of(Material.STONE, 64));
        }
        server.getScheduler().performOneTick();
        assertEquals(PurchaseResult.REFUNDED, order.getNow(null));
        assertEquals(100, economy.balanceOf(player));
        assertFalse(player.getInventory().contains(Material.DIAMOND));
        assertTrue(receipts().isEmpty());
    }
}
