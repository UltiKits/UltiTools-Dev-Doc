package com.ultikits.docs.menus;

import com.ultikits.ultitools.abstracts.command.BaseCommandExecutor;
import com.ultikits.ultitools.annotations.command.CmdExecutor;
import com.ultikits.ultitools.annotations.command.CmdMapping;
import com.ultikits.ultitools.annotations.command.CmdParam;
import com.ultikits.ultitools.annotations.command.CmdSender;
import com.ultikits.ultitools.annotations.command.CmdTarget;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

@CmdExecutor(alias = {"menu"}, description = "Opens a menu")
public class MenuCommand extends BaseCommandExecutor {
    private final MenuService menus;

    public MenuCommand(MenuService menus) {
        this.menus = menus;
    }

    @CmdTarget(CmdTarget.CmdTargetType.PLAYER)
    @CmdMapping(format = "open <name>")
    public void open(@CmdSender Player player,
                     @CmdParam(value = "name", suggest = "names")
                     String name) {
        if (!menus.names().contains(name)) {
            player.sendMessage("There is no menu named " + name);
            return;
        }
        menus.open(player, name);
    }

    public List<String> names() {
        return menus.names();
    }

    @Override
    protected void handleHelp(CommandSender sender) {
        sender.sendMessage("/menu open <name>");
    }
}
