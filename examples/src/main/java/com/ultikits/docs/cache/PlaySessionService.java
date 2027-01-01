package com.ultikits.docs.cache;

import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.PlayerCache;
import com.ultikits.ultitools.annotations.PlayerCacheSaver;
import com.ultikits.ultitools.annotations.PreDestroy;
import com.ultikits.ultitools.annotations.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class PlaySessionService implements PlayerCacheSaver {
    @Autowired
    private UltiToolsPlugin plugin;

    @PlayerCache(saveBeforeRemove = true)
    private final Map<UUID, Long> joinedAt = new ConcurrentHashMap<>();

    // Called from a join listener.
    public void sessionStarted(UUID playerId) {
        joinedAt.put(playerId, System.currentTimeMillis());
    }

    @Override
    public void savePlayerData(UUID playerId) {
        Long start = joinedAt.get(playerId);
        if (start == null) {
            return;
        }
        PlaySessionEntity session = new PlaySessionEntity();
        session.setPlayerId(playerId.toString());
        session.setDurationMillis(System.currentTimeMillis() - start);
        plugin.getDataOperator(PlaySessionEntity.class).insert(session);
    }

    // The framework does not call savePlayerData when the server stops.
    @PreDestroy
    public void saveOpenSessions() {
        joinedAt.keySet().forEach(this::savePlayerData);
        joinedAt.clear();
    }
}
