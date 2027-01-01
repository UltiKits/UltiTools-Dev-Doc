package com.ultikits.docs.cache;

import com.ultikits.ultitools.annotations.PlayerCache;
import com.ultikits.ultitools.annotations.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RoundKills {
    @PlayerCache
    private final Map<UUID, Integer> kills = new ConcurrentHashMap<>();

    public void add(UUID player) {
        kills.merge(player, 1, Integer::sum);
    }

    public int of(UUID player) {
        return kills.getOrDefault(player, 0);
    }
}
