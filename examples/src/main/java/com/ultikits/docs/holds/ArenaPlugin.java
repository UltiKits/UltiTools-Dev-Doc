package com.ultikits.docs.holds;

import com.ultikits.ultitools.api.UltiToolsAPI;
import com.ultikits.ultitools.services.PlayerHolds;
import org.bukkit.plugin.java.JavaPlugin;

// #region plugin
public class ArenaPlugin extends JavaPlugin {
    private PlayerHolds holds;

    @Override
    public void onEnable() {
        UltiToolsAPI.connect(this);
        holds = UltiToolsAPI.getBeanRegistry(this)
                .getBean(PlayerHolds.class);
    }

    @Override
    public void onDisable() {
        UltiToolsAPI.disconnect(this);
    }
}
// #endregion plugin
