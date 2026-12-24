package com.ultikits.docs.menus;

import com.ultikits.ultitools.annotations.Service;
import org.bukkit.entity.Player;

import java.util.List;

@Service
public class MenuService {
    private final MenuConfig config;

    public MenuService(MenuConfig config) {
        this.config = config;
    }

    /** Read on every call, so a configuration reload takes effect at once. */
    public List<String> names() {
        return config.getMenus();
    }

    public void open(Player player, String name) {
        // Show the menu here.
        player.sendMessage("Opened " + name);
    }
}
