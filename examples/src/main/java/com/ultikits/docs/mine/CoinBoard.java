package com.ultikits.docs.mine;

import com.ultikits.ultitools.annotations.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Keeps in memory what the placeholders show. */
@Service
public class CoinBoard {
    private final Map<UUID, Long> coins = new ConcurrentHashMap<>();
    private volatile List<String> top = List.of();

    public void update(UUID player, long amount, List<String> ranking) {
        coins.put(player, amount);
        top = List.copyOf(ranking);
    }

    public long coins(UUID player) {
        return coins.getOrDefault(player, 0L);
    }

    public String nameAtRank(int rank) {
        return rank >= 1 && rank <= top.size() ? top.get(rank - 1) : "";
    }

    public String title(UUID player) {
        return coins(player) >= 1000 ? "Rich" : "Miner";
    }
}
