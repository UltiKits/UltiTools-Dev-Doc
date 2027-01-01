package com.ultikits.docs.town;

import com.ultikits.ultitools.annotations.Service;
import org.bukkit.Location;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Keeps the warps in memory, so a parser may ask it on every key press. */
@Service
public class WarpService {
    private final Map<String, Warp> warps = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    public void save(String name, Location location) {
        warps.put(name, new Warp(name, location));
    }

    public Optional<Warp> find(String name) {
        return Optional.ofNullable(warps.get(name));
    }

    public boolean delete(Warp warp) {
        return warps.remove(warp.name(), warp);
    }

    public List<String> names() {
        return warps.values().stream().map(Warp::name).toList();
    }
}
