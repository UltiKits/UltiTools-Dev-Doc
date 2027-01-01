package com.ultikits.docs.cache;

import com.ultikits.docs.storage.PlayerHome;
import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.PlayerCache;
import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.interfaces.DataOperator;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class HomeService {
    @PlayerCache
    private final Map<UUID, List<PlayerHome>> cache = new ConcurrentHashMap<>();
    private final DataOperator<PlayerHome> homes;

    public HomeService(UltiToolsPlugin plugin) {
        homes = plugin.getDataOperator(PlayerHome.class);
    }

    // #region cache
    /** Reads the database on the first call for a player. */
    public List<PlayerHome> of(UUID player) {
        return cache.computeIfAbsent(player, id -> homes.query()
                .where("player_id").eq(id.toString())
                .list());
    }

    public void add(UUID player, String name) {
        PlayerHome home = new PlayerHome();
        home.setPlayerId(player.toString());
        home.setName(name);
        homes.insert(home);
        cache.remove(player); // The next call reads the new list.
    }
    // #endregion cache
}
