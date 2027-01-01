package com.ultikits.docs.toggles;

import com.ultikits.ultitools.api.UltiToolsAPI;
import com.ultikits.ultitools.services.PlayerToggle;
import com.ultikits.ultitools.services.PlayerToggles;
import com.ultikits.ultitools.text.Messages;
import org.bukkit.plugin.java.JavaPlugin;

public class BoardPlugin extends JavaPlugin {
    private PlayerToggle board;

    // #region enable
    @Override
    public void onEnable() {
        saveDefaultConfig();
        UltiToolsAPI.connect(this);
        var beans = UltiToolsAPI.getBeanRegistry(this);
        Messages messages = beans.getBean(Messages.class);
        board = beans.getBean(PlayerToggles.class).define("scoreboard",
                messages.text("toggle.scoreboard"),
                () -> getConfig().getBoolean("scoreboard", true)).register();
    }
    // #endregion enable

    @Override
    public void onDisable() {
        UltiToolsAPI.disconnect(this);
    }
}
