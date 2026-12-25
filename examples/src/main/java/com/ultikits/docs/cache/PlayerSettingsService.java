package com.ultikits.docs.cache;

import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.PlayerCache;
import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.exceptions.DataAccessException;
import com.ultikits.ultitools.interfaces.DataOperator;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class PlayerSettingsService {

    @Autowired
    private UltiToolsPlugin plugin;

    // A read cache only. Nothing is ever written from it: the framework drops the entry when the
    // player quits, and a change is written at the moment it is made.
    @PlayerCache
    private final Map<UUID, PlayerSettings> settingsCache = new ConcurrentHashMap<>();

    public PlayerSettings getSettings(UUID playerId) {
        return settingsCache.computeIfAbsent(playerId, id -> {
            PlayerSettingsEntity stored = plugin.getDataOperator(PlayerSettingsEntity.class).getById(id.toString());
            return stored != null ? PlayerSettings.fromEntity(stored) : new PlayerSettings();
        });
    }

    public void setShowScoreboard(UUID playerId, boolean show) {
        DataOperator<PlayerSettingsEntity> operator = plugin.getDataOperator(PlayerSettingsEntity.class);
        String id = playerId.toString();
        // Read the stored row now, not the cache: another server may have created it.
        if (operator.getById(id) == null) {
            PlayerSettingsEntity created = new PlayerSettingsEntity();
            created.setId(id);
            created.setShowScoreboard(show);
            try {
                operator.insert(created);
            } catch (DataAccessException e) {
                // Another server may have inserted this player's row after the read above.
                if (operator.getById(id) == null) {
                    throw e;
                }
            }
        }
        // Runs after an insert too: if another writer inserted the row first, this still stores the change.
        // Write only the column that changed, so nothing else in the row is touched.
        operator.update("show_scoreboard", show, id);
        // Drop the cached copy; the next read loads what is stored.
        settingsCache.remove(playerId);
    }
}
