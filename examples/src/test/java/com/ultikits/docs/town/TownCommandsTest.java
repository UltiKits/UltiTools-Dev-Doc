package com.ultikits.docs.town;

import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Difficulty;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs the commands shown in the command guide. */
@UltiToolsTest(TownModule.class)
class TownCommandsTest {
    @Autowired
    private WarpService warps;
    @Autowired
    private HomeService homes;
    @Autowired
    private VoteRewards rewards;

    @Test
    void savesAHomeAndCompletesItsName(ServerMock server) {
        PlayerMock player = server.addPlayer();
        assertEquals(List.of("Saved home base"), replies(player, "home set base"));
        assertEquals(List.of("base"), server.getCommandMap().tabComplete(player, "home go "));
    }

    @Test
    void refusesAFourthHome(ServerMock server) {
        PlayerMock player = server.addPlayer();
        for (String name : List.of("a", "b", "c")) {
            replies(player, "home set " + name);
        }
        assertEquals(List.of("You can have at most 3 homes."), replies(player, "home set d"));
        assertEquals(3, homes.names(player).size());
    }

    @Test
    void aCooldownEndsWhenThePlayerLeaves(ServerMock server) {
        PlayerMock player = server.addPlayer();
        assertEquals(List.of("Your message was sent."), replies(player, "callstaff griefing at spawn"));
        assertTrue(replies(player, "callstaff griefing at spawn").getFirst().startsWith("Frequent operations"));

        player.disconnect();
        player.reconnect();
        assertEquals(List.of("Your message was sent."), replies(player, "callstaff griefing at spawn"));
    }

    @Test
    void theParserExplainsAnUnknownWarp(ServerMock server) {
        PlayerMock player = server.addPlayer();
        assertEquals(List.of("There is no warp named nowhere."), replies(player, "warp go nowhere"));
    }

    @Test
    void theConsoleConfirmsByRepeating(ServerMock server) {
        warps.save("old", server.addSimpleWorld("old_world").getSpawnLocation());
        CommandSender console = server.getConsoleSender();
        server.dispatchCommand(console, "warp delete old");
        assertTrue(warps.find("old").isPresent());
        server.dispatchCommand(console, "warp delete old");
        assertTrue(warps.find("old").isPresent(), "a repeat in the same tick does not confirm");
        server.getScheduler().performOneTick();
        server.dispatchCommand(console, "warp delete old");
        assertFalse(warps.find("old").isPresent());
    }

    @Test
    void theValidatorBlocksAWorld(ServerMock server) {
        PlayerMock player = server.addPlayer();
        warps.save("spawn", player.getLocation());
        player.teleport(server.addSimpleWorld("world_nether").getSpawnLocation());
        assertEquals(List.of("You cannot do this in this world."), replies(player, "warp go spawn"));
    }

    @Test
    void readsOptionalEnumAndDurationArguments(ServerMock server) {
        PlayerMock staff = server.addPlayer();
        staff.setOp(true);
        staff.setHealth(5);
        replies(staff, "staff heal");
        assertEquals(20, staff.getHealth());

        replies(staff, "staff difficulty HARD");
        assertEquals(Difficulty.HARD, staff.getWorld().getDifficulty());
        assertTrue(replies(staff, "staff difficulty nope").getFirst().contains("peaceful"));
        assertTrue(replies(staff, "staff tempban " + staff.getName() + " 30 spam").getFirst().contains("30"));

        staff.getWorld().setStorm(true);
        replies(staff, "staff stoprain " + staff.getWorld().getName().toUpperCase());
        assertFalse(staff.getWorld().hasStorm());
        assertEquals(List.of("hello there all"), replies(staff, "staff announce hello there all"));
    }

    @Test
    void reportsConfiguredLinesThatDidNotRun(ServerMock server) throws Exception {
        Player player = server.addPlayer("Alex");
        var result = rewards.give(player);
        server.getScheduler().performTicks(2);
        var report = result.get(5, TimeUnit.SECONDS);
        assertEquals(1, report.accepted().size() + report.notRun().size());
    }

    private static List<String> replies(PlayerMock player, String command) {
        drain(player);
        player.performCommand(command);
        return drain(player);
    }

    private static List<String> drain(PlayerMock player) {
        List<String> lines = new ArrayList<>();
        for (Component line; (line = player.nextComponentMessage()) != null; ) {
            lines.add(PlainTextComponentSerializer.plainText().serialize(line));
        }
        return lines;
    }
}
