package com.ultikits.docs.spawn;

import com.ultikits.ultitools.annotations.EnabledBy;
import com.ultikits.ultitools.annotations.EventListener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

@EventListener
@EnabledBy(config = AutoReplyConfig.class, key = "enabled")
public class AutoReplyListener implements Listener {
    private final AutoReplyConfig config;

    public AutoReplyListener(AutoReplyConfig config) {
        this.config = config;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        event.getPlayer().sendMessage(config.getPrefix()
                + " Ask me about " + config.getReplies().keySet());
    }
}
