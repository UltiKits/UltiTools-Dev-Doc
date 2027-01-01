package com.ultikits.docs.spawn;

import com.ultikits.ultitools.abstracts.ReloadReport;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.config.ConfigWriteRefusedException;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import org.bukkit.Sound;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs the configuration classes shown in the configuration guide. */
@UltiToolsTest(SpawnModule.class)
class SpawnConfigTest {
    @Autowired
    private SpawnModule module;
    @Autowired
    private SpawnConfig spawn;
    @Autowired
    private AutoReplyConfig replies;
    @Autowired
    private TypesConfig types;
    @Autowired
    private ReplyIndex index;

    private Path replyFile;
    private String original;

    @BeforeEach
    void remember(ServerMock server) throws IOException {
        replyFile = file(server, "auto-reply.yml");
        original = Files.readString(replyFile);
    }

    @AfterEach
    void restore() throws IOException {
        Files.writeString(replyFile, original);
        module.reloadWithReport();
    }

    @Test
    void writesTheDefaultsAndComments(ServerMock server) throws IOException {
        String text = Files.readString(file(server, "spawn.yml"));
        assertTrue(text.contains("# Send players to spawn when they join"), text);
        assertTrue(text.contains("on-join: true"), text);
    }

    @Test
    void setSpawnSavesTheLocation(ServerMock server) throws IOException {
        PlayerMock player = server.addPlayer();
        player.setOp(true);
        player.performCommand("setspawn");
        assertEquals(player.getLocation(), spawn.getLocation());
        assertTrue(Files.readString(file(server, "spawn.yml")).contains("world_key"));
    }

    @Test
    void addsAndRemovesOneEntry(ServerMock server) throws IOException {
        server.dispatchCommand(server.getConsoleSender(), "autoreply add shop Use /shop");
        assertEquals("Use /shop", replies.getReplies().get("shop").answer());
        assertTrue(Files.readString(replyFile).contains("ip:"), "other entries stay");
        server.dispatchCommand(server.getConsoleSender(), "autoreply remove shop");
        assertNull(replies.getReplies().get("shop"));
    }

    @Test
    void removingAnUnknownEntryDoesNotReportSuccess(ServerMock server) throws IOException {
        PlayerMock admin = server.addPlayer();
        admin.setOp(true);
        while (admin.nextMessage() != null) { } // The join messages
        String before = Files.readString(replyFile);
        admin.performCommand("autoreply remove typo");
        assertEquals("There is no reply named typo", admin.nextMessage());
        assertEquals(before, Files.readString(replyFile));
    }

    @Test
    void saveKeepsAnOperatorsEditAndWarnsOnly() throws IOException {
        Files.writeString(replyFile, original.replace("max-per-minute: 3", "max-per-minute: 7"));
        replies.setMaxPerMinute(5);
        replies.save();
        assertTrue(Files.readString(replyFile).contains("max-per-minute: 7"));
    }

    @Test
    void saveDoesNothingAfterAFailedLoadButChangeAndSaveThrows() throws IOException {
        Files.writeString(replyFile, "replies: [");
        assertThrows(RuntimeException.class, module::reloadWithReport);
        replies.setMaxPerMinute(5);
        replies.save(); // No exception, and nothing is written.
        assertEquals("replies: [", Files.readString(replyFile));
        assertThrows(ConfigWriteRefusedException.class, () -> replies.changeAndSave("max-per-minute", 4));
        replies.setMaxPerMinute(3);
    }

    @Test
    void checkRefusesAReloadAndKeepsTheRunningValues() throws IOException {
        int before = index.reloads();
        Files.writeString(replyFile, original.replaceAll("default-reply: .*", "default-reply: nobody"));
        assertThrows(RuntimeException.class, module::reloadWithReport);
        assertEquals(before, index.reloads(), "@OnReload does not run after a failed reload");
        assertNotNull(replies.getReplies().get("ip"));
    }

    @Test
    void useDefaultKeepsTheReloadGoing() throws IOException {
        Files.writeString(replyFile, original.replaceAll("prefix: .*", "prefix: 'much longer than sixteen'"));
        ReloadReport report = module.reloadWithReport();
        assertTrue(report.isPartial());
        assertEquals("[Bot]", replies.getPrefix());
    }

    @Test
    void anEmptiedMapIsReadAsEmptyAndCanBeFilledAgain(ServerMock server) throws IOException {
        Files.writeString(replyFile, "enabled: true\nreplies:\n");
        module.reloadWithReport();
        assertTrue(replies.getReplies().isEmpty());
        server.dispatchCommand(server.getConsoleSender(), "autoreply add shop Use /shop");
        assertEquals("Use /shop", replies.getReplies().get("shop").answer());
    }

    @Test
    void aReloadRebuildsTheIndex() throws IOException {
        Files.writeString(replyFile, original.replace("- address", "- website"));
        module.reloadWithReport();
        assertNotNull(index.find("website"));
        assertNull(index.find("address"));
    }

    @Test
    void enabledByStopsTheListenerAfterAReload(ServerMock server) throws IOException {
        assertNotNull(server.addPlayer().nextMessage());
        Files.writeString(replyFile, original.replace("enabled: true", "enabled: false"));
        module.reloadWithReport();
        PlayerMock player = server.addPlayer();
        for (String line; (line = player.nextMessage()) != null; ) {
            assertFalse(line.contains("Ask me"));
        }
    }

    @Test
    void readsEveryType(ServerMock server) throws IOException {
        Path file = file(server, "types.yml");
        String text = Files.readString(file);
        assertTrue(text.contains("warmup: 5s"), text);
        assertTrue(text.contains("10,64,-20"), text);
        assertTrue(text.contains("minecraft:block.chest.open"), text);
        Files.writeString(file, text.replaceAll("cooldown: .*", "cooldown: 90")
                .replaceAll("portal: .*", "portal: '1, 2, 3'").replaceAll("open-sound: .*", "open-sound: BLOCK_ANVIL_LAND"));
        module.reloadWithReport();
        assertEquals(Duration.ofSeconds(90), types.getCooldown());
        assertEquals(new BlockPoint(1, 2, 3), types.getPortal());
        assertEquals(Sound.BLOCK_ANVIL_LAND, types.getOpenSound());
    }

    private static Path file(ServerMock server, String name) throws IOException {
        Plugin framework = server.getPluginManager().getPlugin("UltiTools");
        try (Stream<Path> files = Files.walk(framework.getDataFolder().toPath())) {
            return files.filter(path -> path.endsWith(Path.of("config", name))).findFirst().orElseThrow();
        }
    }
}
