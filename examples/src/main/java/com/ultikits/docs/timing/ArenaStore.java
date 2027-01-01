package com.ultikits.docs.timing;

import com.ultikits.ultitools.annotations.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Stands for slow files or a database. */
@Service
public class ArenaStore {
    private final List<String> written = new CopyOnWriteArrayList<>();
    private final Map<UUID, Integer> coins = new ConcurrentHashMap<>();

    public List<String> names() {
        return List.of("desert", "forest");
    }

    public void write(String line) {
        written.add(line);
    }

    public List<String> written() {
        return List.copyOf(written);
    }

    public int coins(UUID player) {
        return coins.getOrDefault(player, 0);
    }

    public void addCoins(UUID player, int amount) {
        coins.merge(player, amount, Integer::sum);
    }
}
