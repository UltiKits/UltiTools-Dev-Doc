package com.ultikits.docs.town;

import com.ultikits.ultitools.abstracts.command.BaseCommandExecutor;
import com.ultikits.ultitools.annotations.command.CmdExecutor;
import com.ultikits.ultitools.annotations.command.CmdMapping;
import com.ultikits.ultitools.annotations.command.CmdParam;
import com.ultikits.ultitools.annotations.command.CmdSender;
import com.ultikits.ultitools.annotations.command.CmdTarget;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.List;

@CmdTarget(CmdTarget.CmdTargetType.PLAYER)
@CmdExecutor(alias = {"home", "h"},
        description = "Saves places to return to")
public class HomeCommand extends BaseCommandExecutor {
    private final HomeService homes;

    public HomeCommand(HomeService homes) {
        this.homes = homes;
    }

    @CmdMapping(format = "set <name>")
    public void set(@CmdSender Player player,
                    @CmdParam("name") String name) {
        homes.save(player, name);
        player.sendMessage("Saved home " + name);
    }

    @CmdMapping(format = "go <name>")
    public void go(@CmdSender Player player,
                   @CmdParam(value = "name", suggest = "names")
                   String name) {
        Location home = homes.find(player, name);
        player.teleportAsync(home).thenAccept(arrived -> {
            if (!arrived) {
                player.sendMessage("You could not be teleported.");
            }
        });
    }

    /** Tab completion for the name in "/home go". */
    public List<String> names(Player player) {
        return homes.names(player);
    }
}
