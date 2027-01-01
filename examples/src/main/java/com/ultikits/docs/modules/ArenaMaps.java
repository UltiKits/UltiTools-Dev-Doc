package com.ultikits.docs.modules;

import com.ultikits.ultitools.annotations.Service;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ArenaMaps {
    private final Path file;
    private final Map<String, Integer> cache = new HashMap<>();
    private List<String> names = List.of();

    public ArenaMaps(Plugin plugin) {
        // In a module, the injected Plugin is UltiTools itself.
        file = plugin.getDataFolder().toPath().resolve("arena-maps.txt");
    }

    // #region load
    public void load() throws IOException {
        if (Files.notExists(file)) {
            throw new IOException(
                    "arena-maps.txt is missing. Create it in plugins/UltiTools, one map name per line.");
        }
        names = Files.readAllLines(file);
    }
    // #endregion load

    public List<String> names() {
        return names;
    }

    public void clearCache() {
        cache.clear();
    }

    public void close() {
        names = List.of();
        cache.clear();
    }
}
