package com.ultikits.docs.town;

import com.ultikits.ultitools.abstracts.command.BaseCommandExecutor;
import com.ultikits.ultitools.annotations.command.CmdCD;
import com.ultikits.ultitools.annotations.command.CmdExecutor;
import com.ultikits.ultitools.annotations.command.CmdMapping;
import com.ultikits.ultitools.annotations.command.CmdParam;
import com.ultikits.ultitools.annotations.command.CmdSender;
import com.ultikits.ultitools.annotations.command.CmdTarget;
import com.ultikits.ultitools.selection.Players;
import org.bukkit.entity.Player;

import java.util.List;

@CmdTarget(CmdTarget.CmdTargetType.PLAYER)
@CmdExecutor(alias = {"callstaff"}, description = "Sends a message to the staff")
public class CallStaffCommand extends BaseCommandExecutor {
    // #region cooldown
    @CmdCD(config = TownConfig.class, key = "call-staff.cooldown")
    @CmdMapping(format = "<message...>")
    public void call(@CmdSender Player player,
                     @CmdParam("message") String message) {
        List<Player> staff = Players.withPermission("town.staff").toList();
        for (Player member : staff) {
            member.sendMessage(player.getName() + ": " + message);
        }
        player.sendMessage(staff.isEmpty() ? "No staff member is online."
                : "Your message was sent.");
    }
    // #endregion cooldown
}
