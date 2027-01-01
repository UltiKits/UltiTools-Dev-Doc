package com.ultikits.docs.requests;

import com.ultikits.ultitools.abstracts.command.BaseCommandExecutor;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.command.*;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

@CmdExecutor(alias = {"tpask"}, permission = "myplugin.tpask",
        description = "Ask to teleport to a player")
@CmdTarget(CmdTarget.CmdTargetType.PLAYER)
public class TeleportRequestCommand extends BaseCommandExecutor {

    @Autowired
    private TeleportRequests requests;

    @CmdMapping(format = "to <player>")
    public void ask(@CmdSender Player sender,
                    @CmdParam("player") Player target) {
        if (sender.equals(target)) {
            sender.sendMessage(Component.text("You cannot ask yourself."));
        } else if (requests.offer(sender.getUniqueId(), target.getUniqueId())) {
            target.sendMessage(Component.text(
                    sender.getName() + " wants to teleport to you."));
        } else {
            sender.sendMessage(Component.text("You already asked."));
        }
    }

    @CmdMapping(format = "accept <player>")
    public void accept(@CmdSender Player target,
                       @CmdParam("player") Player sender) {
        // Close the request before acting on it, so it cannot be accepted twice.
        if (requests.take(sender.getUniqueId(), target.getUniqueId())) {
            sender.teleport(target.getLocation());
        } else {
            target.sendMessage(Component.text("This player did not ask you."));
        }
    }

    @Override
    protected void handleHelp(CommandSender sender) { }
}
