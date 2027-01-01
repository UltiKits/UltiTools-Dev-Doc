package com.ultikits.docs.panel;

import com.ultikits.ultitools.annotations.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Stands for the storage of a module. */
@Service
public class CoinStore {
    private final Map<UUID, Long> coins = new ConcurrentHashMap<>();

    public void set(UUID player, long amount) {
        coins.put(player, amount);
    }

    public long read(UUID player) {
        Long amount = coins.get(player);
        if (amount == null) {
            throw new IllegalStateException("no row in " + player + ".json");
        }
        return amount;
    }
}
