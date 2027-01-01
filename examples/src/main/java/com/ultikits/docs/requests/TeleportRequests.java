package com.ultikits.docs.requests;

import com.ultikits.ultitools.annotations.EventListener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Open requests from one player to another. Held in memory only; use it on the server thread only.
@EventListener
public class TeleportRequests implements Listener {

    private static final Duration TIMEOUT = Duration.ofSeconds(60);

    private record Pair(UUID from, UUID to) { }

    // Each open request and its deadline, a System.nanoTime() value. Oldest request first.
    private final Map<Pair, Long> open = new LinkedHashMap<>();

    /** Returns false if this player already has a request open to the same target. */
    public boolean offer(UUID from, UUID to) {
        dropExpired();
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        return open.putIfAbsent(new Pair(from, to), deadline) == null;
    }

    /** Call it to accept, deny or cancel. Returns false if the request is not open. */
    public boolean take(UUID from, UUID to) {
        dropExpired();
        return open.remove(new Pair(from, to)) != null;
    }

    /** The players whose requests to this player are open, oldest request first. */
    public List<UUID> incoming(UUID to) {
        dropExpired();
        return open.keySet().stream()
                .filter(pair -> pair.to().equals(to))
                .map(Pair::from)
                .toList();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID left = event.getPlayer().getUniqueId();
        open.keySet().removeIf(pair -> pair.from().equals(left) || pair.to().equals(left));
    }

    private void dropExpired() {
        long now = System.nanoTime();
        open.values().removeIf(deadline -> deadline - now <= 0);
    }
}
