package com.ultikits.docs.market;

import com.google.gson.Gson;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.utils.PurchaseResult;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.BlockFace;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@UltiToolsTest(MarketModule.class)
class MarketTest {
    @Autowired
    private MarketModule module;
    @Autowired
    private Shop shop;
    @Autowired
    private PriceFiles files;
    @Autowired
    private Trades trades;
    @Autowired
    private TradeAudit audit;

    @Test
    void picksTheHighestPriorityAndUsesFactories() {
        assertEquals(10, shop.price("map"));
        assertEquals(2, module.getBeanRegistry().getOrderedBeansOfType(Discount.class).size());
        assertNotNull(module.getBeanRegistry().getBean(Gson.class));
        assertTrue(module.getBeanRegistry().getBean(PriceFeed.class).isOpen());
    }

    @Test
    void returnsFallbacks(@TempDir Path folder) throws IOException {
        Path missing = folder.resolve("none.txt");
        assertEquals(List.of(), files.read(missing));
        assertEquals(List.of("bread 5", "map 20"), files.readOrDefault(missing));
        Path file = Files.writeString(folder.resolve("prices.txt"), "apple 3\n");
        assertEquals(List.of("apple 3"), files.read(file));
    }

    @Test
    void deliversEvents() {
        UUID buyer = UUID.randomUUID();
        trades.finish(buyer, "bread");
        assertEquals(List.of(buyer + " bought bread"), audit.lines());
        assertTrue(trades.mayTrade("bread"));
        assertFalse(trades.mayTrade("bedrock"));
    }

    @Test
    void listensOnceForABlock(ServerMock server) {
        PlayerMock player = server.addPlayer();
        StallPicker picker = module.getBeanRegistry().getBean(StallPicker.class);
        player.nextMessage();
        picker.pick(player);
        var block = player.getWorld().getBlockAt(0, 1, 0);
        var click = new PlayerInteractEvent(player, Action.LEFT_CLICK_BLOCK, null, block, BlockFace.UP);
        server.getPluginManager().callEvent(click);
        server.getPluginManager().callEvent(click);
        assertEquals("You chose this block.", player.nextMessage());
        assertNull(player.nextMessage());
        assertEquals(0, picker.waiting());
    }

    @Test
    void declinesWithoutAnEconomy(ServerMock server) {
        PlayerMock player = server.addPlayer();
        var result = module.getBeanRegistry().getBean(KitShop.class).buyKit(player);
        assertEquals(PurchaseResult.DECLINED, result.toCompletableFuture().join());
    }

    @Test
    void selectsNearbyPlayersOnTheServerThread(ServerMock server) {
        PlayerMock near = server.addPlayer();
        near.addAttachment(Bukkit.getPluginManager().getPlugins()[0], "market.news", true);
        PlayerMock far = server.addPlayer();
        far.addAttachment(Bukkit.getPluginManager().getPlugins()[0], "market.news", true);
        Location stall = near.getLocation();
        far.teleport(stall.clone().add(100, 0, 0));
        while (near.nextMessage() != null || far.nextMessage() != null) {
            // Skip the welcome messages.
        }
        Crier crier = module.getBeanRegistry().getBean(Crier.class);
        crier.call(stall);
        assertEquals("Fresh bread!", near.nextMessage());
        assertNull(far.nextMessage());
        var elsewhere = CompletableFuture.runAsync(() -> crier.call(stall));
        var failure = assertThrows(java.util.concurrent.CompletionException.class, elsewhere::join);
        assertTrue(failure.getCause() instanceof IllegalStateException);
    }

    @Test
    void sharesTheQuote() {
        QuoteBoard board = module.getBeanRegistry().getBean(QuoteBoard.class);
        assertEquals("Measure twice, cut once.", board.line());
        module.getBeanRegistry().getBean(QuoteService.class).withdraw();
        assertEquals("No quote today.", board.line());
    }

    @Test
    void showsNotices(ServerMock server) {
        PlayerMock player = server.addPlayer();
        MarketNotices notices = module.getBeanRegistry().getBean(MarketNotices.class);
        notices.open(player);
        notices.flash(player);
        notices.closing(player);
        server.getScheduler().performTicks(2);
        var bars = new ArrayList<BossBar>();
        player.activeBossBars().forEach(bars::add);
        assertEquals(1, bars.size());
        assertEquals("The market closes soon", PlainTextComponentSerializer.plainText()
                .serialize(bars.getFirst().name()));
        server.getScheduler().performTicks(200);
        assertFalse(player.activeBossBars().iterator().hasNext());
    }
}
