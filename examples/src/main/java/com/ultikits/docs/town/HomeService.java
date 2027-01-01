package com.ultikits.docs.town;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.exceptions.Refusal;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class HomeService {
    private static final int MAX_HOMES = 3;

    private final Map<UUID, Map<String, Location>> homes = new ConcurrentHashMap<>();
    private final Messages messages;

    public HomeService(Messages messages) {
        this.messages = messages;
    }

    // #region refuse
    public void save(Player player, String name) {
        Map<String, Location> own = homesOf(player);
        if (!own.containsKey(name) && own.size() >= MAX_HOMES) {
            throw Refusal.of(messages.text("home.limit_reached",
                    Arg.number("max", MAX_HOMES)));
        }
        own.put(name, player.getLocation());
    }
    // #endregion refuse

    public Location find(Player player, String name) {
        Location home = homesOf(player).get(name);
        if (home == null) {
            throw Refusal.of(messages.text("home.not_found",
                    Arg.string("home", name)));
        }
        return home;
    }

    public void deleteAll(Player player) {
        homes.remove(player.getUniqueId());
    }

    public List<String> names(Player player) {
        return List.copyOf(homesOf(player).keySet());
    }

    private Map<String, Location> homesOf(Player player) {
        return homes.computeIfAbsent(player.getUniqueId(), id -> new TreeMap<>());
    }
}
