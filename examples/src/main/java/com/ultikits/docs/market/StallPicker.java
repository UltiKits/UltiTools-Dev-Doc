package com.ultikits.docs.market;

import com.ultikits.ultitools.annotations.PreDestroy;
import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.interfaces.TempListener;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class StallPicker {
    private final Map<UUID, TempListener> waiting = new ConcurrentHashMap<>();

    // #region pick
    /** Waits until the player clicks a block. */
    public void pick(Player player) {
        cancel(player.getUniqueId());
        TempListener listener = TempListener
                .common(PlayerInteractEvent.class)
                .filter(event -> event.getPlayer().equals(player)
                        && event.getClickedBlock() != null)
                .eventHandler(event -> {
                    waiting.remove(player.getUniqueId());
                    player.sendMessage("You chose this block.");
                    return true; // Stop listening.
                })
                .build();
        waiting.put(player.getUniqueId(), listener);
        listener.register();
    }

    /** Call this when the player leaves or gives up. */
    public void cancel(UUID player) {
        TempListener listener = waiting.remove(player);
        if (listener != null) {
            listener.unregister();
        }
    }

    @PreDestroy
    public void cancelAll() {
        waiting.keySet().forEach(this::cancel);
    }
    // #endregion pick

    int waiting() {
        return waiting.size();
    }
}
