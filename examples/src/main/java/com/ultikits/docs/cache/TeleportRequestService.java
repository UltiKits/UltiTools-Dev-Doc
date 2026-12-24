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
public class TeleportRequestService {

    @Autowired
    private UltiToolsPlugin plugin;

    // Pending teleport requests: requester -> target. Held in memory only.
    @PlayerCache
    private final Map<UUID, UUID> pendingRequests = new ConcurrentHashMap<>();

    // Player's teleport settings: a read cache of the stored row, dropped on quit and never written back.
    @PlayerCache
    private final Map<UUID, TeleportPrefs> preferences = new ConcurrentHashMap<>();

    public void sendRequest(UUID from, UUID to) {
        pendingRequests.put(from, to);
    }

    public UUID getRequest(UUID from) {
        return pendingRequests.get(from);
    }

    public void acceptRequest(UUID from) {
        pendingRequests.remove(from);
    }

    public TeleportPrefs getPreferences(UUID playerId) {
        return preferences.computeIfAbsent(playerId, id -> {
            TeleportPrefsEntity stored = plugin.getDataOperator(TeleportPrefsEntity.class).getById(id.toString());
            return stored != null ? TeleportPrefs.fromEntity(stored) : new TeleportPrefs(false);
        });
    }

    public void setAutoAccept(UUID playerId, boolean autoAccept) {
        DataOperator<TeleportPrefsEntity> operator = plugin.getDataOperator(TeleportPrefsEntity.class);
        String id = playerId.toString();
        // Read the stored row now, not the cache: another server may have created it.
        if (operator.getById(id) == null) {
            TeleportPrefsEntity created = new TeleportPrefsEntity();
            created.setId(id);
            created.setAutoAccept(autoAccept);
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
        operator.update("auto_accept", autoAccept, id);
        preferences.remove(playerId);
    }
}
