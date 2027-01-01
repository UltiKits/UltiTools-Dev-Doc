package com.ultikits.docs.town;

import com.ultikits.ultitools.abstracts.command.BaseCommandExecutor;
import com.ultikits.ultitools.annotations.command.CmdCD;
import com.ultikits.ultitools.annotations.command.CmdExecutor;
import com.ultikits.ultitools.annotations.command.CmdMapping;
import com.ultikits.ultitools.annotations.command.CmdParam;
import com.ultikits.ultitools.annotations.command.CmdSender;
import com.ultikits.ultitools.annotations.command.CmdTarget;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

@CmdTarget(CmdTarget.CmdTargetType.PLAYER)
@CmdExecutor(alias = {"callstaff"}, description = "Sends a message to the staff")
public class CallStaffCommand extends BaseCommandExecutor {
    // #region cooldown
    @CmdCD(config = TownConfig.class, key = "call-staff.cooldown")
    @CmdMapping(format = "<message...>")
    public void call(@CmdSender Player player,
                     @CmdParam("message") String message) {
        Bukkit.broadcast(Component.text(player.getName() + ": " + message),
                "town.staff");
        player.sendMessage("Your message was sent.");
    }
    // #endregion cooldown
}
