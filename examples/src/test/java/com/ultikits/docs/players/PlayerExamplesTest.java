package com.ultikits.docs.players;

import com.ultikits.docs.GuideModule;
import com.ultikits.docs.cache.HomeService;
import com.ultikits.docs.cache.PlaySessionEntity;
import com.ultikits.docs.cache.PlaySessionService;
import com.ultikits.docs.cache.RoundKills;
import com.ultikits.docs.cooldown.MentionLimiter;
import com.ultikits.docs.playerdata.PlayerProfile;
import com.ultikits.docs.playerdata.PointShop;
import com.ultikits.docs.playerdata.TitleService;
import com.ultikits.docs.requests.TeleportRequests;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.interfaces.DataOperator;
import com.ultikits.ultitools.testkit.time.TestTime;
import com.ultikits.ultitools.playerdata.PlayerData;
import com.ultikits.ultitools.playerdata.PlayerDataService;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import io.papermc.paper.entity.PlayerGiveResult;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.logging.Handler;
import java.util.logging.LogRecord;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/** Runs the examples of the player pages in the real framework on SQLite. */
@UltiToolsTest(GuideModule.class)
class PlayerExamplesTest {
    @Autowired
    private GuideModule module;
    @Autowired
    private TitleService titles;
    @Autowired
    private PointShop shop;
    @Autowired
    private MentionLimiter mentions;
    @Autowired
    private RoundKills kills;
    @Autowired
    private HomeService homes;
    @Autowired
    private PlaySessionService sessions;
    @Autowired
    private TeleportRequests requests;

    private static void tickUntil(ServerMock server, BooleanSupplier done) throws InterruptedException {
        for (int i = 0; i < 500; i++) {
            if (done.getAsBoolean()) {
                return;
            }
            new TestTime(server).advanceTicks(1);
            Thread.sleep(10);
        }
        fail("Nothing happened within 500 ticks");
    }

    private void givePoints(UUID player, int points) {
        PlayerProfile row = new PlayerProfile();
        row.setId(player.toString());
        row.setPoints(points);
        module.getDataOperator(PlayerProfile.class).insert(row);
    }

    private int points(UUID player) {
        return module.getDataOperator(PlayerProfile.class).getById(player.toString()).getPoints();
    }

    @Test
    void theTitleIsReadAfterTheJoinAndDroppedOnQuit(ServerMock server) throws Exception {
        PlayerMock player = server.addPlayer();
        UUID id = player.getUniqueId();
        tickUntil(server, () -> titles.titleOf(id).equals("Newcomer"));
        new TestTime(server).advanceUntil(titles.setTitle(id, "Miner"), Duration.ofSeconds(5));
        assertEquals("Miner", titles.titleOf(id));
        player.disconnect();
        assertEquals("...", titles.titleOf(id));
    }

    @Test
    void theJoinListenerGreetsWithTheStoredTitle(ServerMock server) throws Exception {
        PlayerMock player = server.addPlayer();
        var messages = new StringBuilder();
        tickUntil(server, () -> {
            messages.append(player.nextMessage());
            return messages.indexOf("Welcome, Newcomer!") >= 0;
        });
    }

    /** MockBukkit does not implement the method that the shop hands the item out with. */
    private static PlayerMock customer(ServerMock server) {
        PlayerMock player = new PlayerMock(server, "Customer" + server.getOnlinePlayers().size()) {
            @Override
            public PlayerGiveResult give(Collection<ItemStack> items, boolean dropIfFull) {
                items.forEach(item -> getInventory().addItem(item));
                return null; // Nobody in the example reads it.
            }
        };
        server.addPlayer(player);
        return player;
    }

    @Test
    void thePlayerPaysOnceForTheItem(ServerMock server) throws Exception {
        PlayerMock player = customer(server);
        UUID id = player.getUniqueId();
        givePoints(id, 10);
        shop.buy(player, new ItemStack(Material.DIAMOND), 7);
        tickUntil(server, () -> player.getInventory().contains(Material.DIAMOND));
        assertEquals(3, points(id));
        shop.buy(player, new ItemStack(Material.EMERALD), 7);
        tickUntil(server, () -> "You did not buy it.".equals(player.nextMessage()));
        assertFalse(player.getInventory().contains(Material.EMERALD));
        assertEquals(3, points(id));
    }

    @Test
    void thePriceIsGivenBackWhenThePlayerHasLeft(ServerMock server) throws Exception {
        PlayerMock player = server.addPlayer();
        UUID id = player.getUniqueId();
        givePoints(id, 10);
        var afterPaying = new AtomicInteger();
        shop.buy(player, new ItemStack(Material.DIAMOND), 7);
        module.getBeanRegistry().getBean(PlayerDataService.class).of(PlayerProfile.class)
                .change(id, row -> {
                    afterPaying.set(row.getPoints()); // Runs between the payment and the refund.
                    return false;
                });
        new TestTime(server).advanceTicks(1); // Starts the change. The item would follow on the next tick.
        for (int i = 0; i < 500 && afterPaying.get() == 0; i++) {
            Thread.sleep(10);
        }
        assertEquals(3, afterPaying.get());
        player.disconnect();
        tickUntil(server, () -> points(id) == 10);
        assertFalse(player.getInventory().contains(Material.DIAMOND));
    }

    /** Player data whose connection breaks, as with MySQL: every change may have been stored or not. */
    @SuppressWarnings("unchecked")
    private static PlayerDataService brokenConnection(AtomicInteger changes) {
        PlayerData<PlayerProfile> broken = (PlayerData<PlayerProfile>) Proxy.newProxyInstance(
                PlayerData.class.getClassLoader(), new Class<?>[] {PlayerData.class}, (proxy, method, args) -> {
                    assertEquals("change", method.getName());
                    changes.incrementAndGet();
                    return CompletableFuture.failedFuture(new IllegalStateException("connection lost"));
                });
        return (PlayerDataService) Proxy.newProxyInstance(PlayerDataService.class.getClassLoader(),
                new Class<?>[] {PlayerDataService.class}, (proxy, method, args) -> broken);
    }

    @Test
    void anUnknownPaymentIsLoggedWithTheAmountAndNotRefunded(ServerMock server) {
        PlayerMock player = server.addPlayer();
        var changes = new AtomicInteger();
        var logged = new ArrayList<String>();
        var handler = new Handler() {
            @Override
            public void publish(LogRecord line) {
                logged.add(line.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        Bukkit.getLogger().addHandler(handler);
        try {
            new PointShop(brokenConnection(changes), null).buy(player, new ItemStack(Material.DIAMOND), 7);
        } finally {
            Bukkit.getLogger().removeHandler(handler);
        }
        assertEquals(1, changes.get());
        assertTrue(logged.stream().anyMatch(line -> line.contains(player.getUniqueId().toString())
                && line.contains("7")), logged.toString());
    }

    @Test
    void aSecondMentionHasToWait(ServerMock server) {
        PlayerMock player = server.addPlayer();
        assertTrue(mentions.allow(player));
        assertFalse(mentions.allow(player));
    }

    @Test
    void killsEndWithTheVisit(ServerMock server) {
        PlayerMock player = server.addPlayer();
        kills.add(player.getUniqueId());
        kills.add(player.getUniqueId());
        assertEquals(2, kills.of(player.getUniqueId()));
        player.disconnect();
        assertEquals(0, kills.of(player.getUniqueId()));
    }

    @Test
    void aNewHomeIsInTheNextList(ServerMock server) {
        UUID id = server.addPlayer().getUniqueId();
        assertEquals(List.of(), homes.of(id));
        homes.add(id, "base");
        assertEquals("base", homes.of(id).getFirst().getName());
    }

    @Test
    void aVisitIsStoredOnQuit(ServerMock server) {
        DataOperator<PlaySessionEntity> stored = module.getDataOperator(PlaySessionEntity.class);
        PlayerMock player = server.addPlayer();
        String id = player.getUniqueId().toString();
        sessions.sessionStarted(player.getUniqueId());
        player.disconnect();
        assertEquals(1, stored.query().where("player_id").eq(id).list().size());
    }

    @Test
    void aRequestIsAnsweredOnceAndEndsWhenOneOfTheTwoLeaves(ServerMock server) {
        PlayerMock alex = server.addPlayer();
        PlayerMock robin = server.addPlayer();
        UUID from = alex.getUniqueId();
        UUID to = robin.getUniqueId();
        assertTrue(requests.offer(from, to));
        assertFalse(requests.offer(from, to));
        assertTrue(requests.take(from, to));
        assertFalse(requests.take(from, to));
        requests.offer(from, to);
        alex.disconnect();
        assertEquals(List.of(), requests.incoming(to));
    }
}
