package com.ultikits.docs.modules;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArenaMapsTest {
    private Path folder;
    private ArenaMaps maps;

    @BeforeEach
    void start() {
        MockBukkit.mock();
        var plugin = MockBukkit.createMockPlugin();
        folder = plugin.getDataFolder().toPath();
        maps = new ArenaMaps(plugin);
    }

    @AfterEach
    void stop() {
        MockBukkit.unmock();
    }

    @Test
    void saysWhatToDoWhenTheFileIsMissing() {
        var failure = assertThrows(IOException.class, maps::load);
        assertTrue(failure.getMessage().contains("Create it in plugins/UltiTools"));
    }

    @Test
    void readsTheMapNames() throws IOException {
        Files.createDirectories(folder);
        Files.write(folder.resolve("arena-maps.txt"), List.of("desert", "castle"));
        maps.load();
        assertEquals(List.of("desert", "castle"), maps.names());
    }
}
