package com.ultikits.docs.timing;

import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs the scheduling examples of the guide. */
@UltiToolsTest(TimingModule.class)
class TimingTest {
    @Autowired
    private Arena arena;
    @Autowired
    private ArenaStore store;
    @Autowired
    private BackupService backups;
    @Autowired
    private Ferry ferry;

    @Test
    void remindsEveryTenMinutes(ServerMock server) {
        PlayerMock player = server.addPlayer();
        server.getScheduler().performTicks(20 * 60 * 10);
        assertEquals(1, messages(player).stream().filter("Vote for us with /vote"::equals).count());
    }

    @Test
    void aStoppedBackupWritesNothingMore() {
        int before = store.written().size();
        backups.backUp(() -> true);
        assertEquals(before, store.written().size());
        backups.backUp(() -> false);
        assertTrue(store.written().containsAll(store.names()));
    }

    @Test
    void opensTheGateAfterFiveSeconds(ServerMock server) {
        PlayerMock player = server.addPlayer();
        messages(player);
        arena.openGateSoon(player);
        server.getScheduler().performTicks(99);
        assertFalse(messages(player).contains("The gate is open."));
        server.getScheduler().performTicks(2);
        assertTrue(messages(player).contains("The gate is open."));
    }

    @Test
    void loadsCoinsAndReturnsToThePlayer(ServerMock server) throws Exception {
        PlayerMock player = server.addPlayer();
        store.addCoins(player.getUniqueId(), 12);
        arena.showCoins(player);
        List<String> seen = new ArrayList<>();
        for (int i = 0; i < 200 && !seen.contains("Coins: 12"); i++) {
            Thread.sleep(10);
            server.getScheduler().performOneTick();
            seen.addAll(messages(player));
        }
        assertTrue(seen.contains("Coins: 12"), seen.toString());
    }

    @Test
    void refundsAPlayerWhoLeft(ServerMock server) {
        PlayerMock player = server.addPlayer();
        arena.deliver(player, 5);
        server.getScheduler().performTicks(2);
        assertTrue(player.getInventory().contains(Material.BREAD));
        assertEquals(0, store.coins(player.getUniqueId()));

        player.disconnect();
        arena.deliver(player, 5);
        server.getScheduler().performTicks(2);
        assertEquals(5, store.coins(player.getUniqueId()));
    }

    @Test
    void dropsTheItemWhenTheInventoryIsFull(ServerMock server) {
        PlayerMock player = server.addPlayer();
        // MockBukkit also puts items into the armor slots and the off hand, so fill those too.
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            player.getInventory().setItem(slot, new ItemStack(Material.STONE, 64));
        }
        arena.deliver(player, 5);
        server.getScheduler().performTicks(2);
        assertFalse(player.getInventory().contains(Material.BREAD));
        List<Material> dropped = player.getWorld().getEntitiesByClass(Item.class).stream()
                .map(item -> item.getItemStack().getType()).toList();
        assertEquals(List.of(Material.BREAD), dropped);
        assertEquals(0, store.coins(player.getUniqueId()));
    }

    @Test
    void greetsOnlyOnce(ServerMock server) {
        PlayerMock player = server.addPlayer();
        messages(player);
        arena.greetSoon(player);
        arena.greetSoon(player);
        server.getScheduler().performTicks(12);
        assertEquals(1, messages(player).stream().filter("Welcome to the arena!"::equals).count());
    }

    @Test
    void removesOnlyUnnamedEntities(ServerMock server) {
        Location place = server.addSimpleWorld("batch").getSpawnLocation();
        Entity plain = place.getWorld().spawnEntity(place, EntityType.COW);
        Entity named = place.getWorld().spawnEntity(place, EntityType.COW);
        named.customName(net.kyori.adventure.text.Component.text("Bella"));
        var run = arena.removeAll(List.of(plain.getUniqueId(), named.getUniqueId()));
        server.getScheduler().performTicks(3);
        assertEquals(2, run.processed());
        assertFalse(plain.isValid());
        assertTrue(named.isValid());
    }

    @Test
    void countsDownToANewRound(ServerMock server) {
        PlayerMock player = server.addPlayer();
        messages(player);
        AtomicInteger rounds = new AtomicInteger();
        var countdown = arena.startRounds(rounds::incrementAndGet);
        server.getScheduler().performTicks(20 * 601);
        assertEquals(1, rounds.get());
        List<String> seen = messages(player);
        assertTrue(seen.contains("New round in 60 s") && seen.contains("New round in 10 s"), seen.toString());
        assertTrue(countdown.cancel());
    }

    @Test
    void chargesOnlyForAMove(ServerMock server) {
        PlayerMock player = server.addPlayer();
        Location island = server.addSimpleWorld("island").getSpawnLocation();
        ferry.leave(player, island);
        assertEquals(island.getWorld(), player.getWorld());
        assertEquals(-5, store.coins(player.getUniqueId()));
    }

    private static List<String> messages(PlayerMock player) {
        List<String> lines = new ArrayList<>();
        for (String line; (line = player.nextMessage()) != null; ) {
            lines.add(line);
        }
        return lines;
    }
}
