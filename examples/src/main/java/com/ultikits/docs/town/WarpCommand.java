package com.ultikits.docs.town;

import com.ultikits.ultitools.abstracts.command.BaseCommandExecutor;
import com.ultikits.ultitools.annotations.command.CmdConfirm;
import com.ultikits.ultitools.annotations.command.CmdExecutor;
import com.ultikits.ultitools.annotations.command.CmdMapping;
import com.ultikits.ultitools.annotations.command.CmdParam;
import com.ultikits.ultitools.annotations.command.CmdSender;
import com.ultikits.ultitools.annotations.command.CmdTarget;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

@CmdExecutor(alias = {"warp"}, description = "Travels to public places")
public class WarpCommand extends BaseCommandExecutor {
    private final WarpService warps;

    public WarpCommand(WarpService warps) {
        this.warps = warps;
        addValidator(new WorldRestriction("world_nether", "world_the_end"));
    }

    // #region go
    @CmdTarget(CmdTarget.CmdTargetType.PLAYER)
    @CmdMapping(format = "go <warp>")
    public void go(@CmdSender Player player, @CmdParam("warp") Warp warp) {
        player.teleportAsync(warp.location()).thenAccept(arrived -> {
            if (!arrived) {
                player.sendMessage("You could not be teleported.");
            }
        });
    }
    // #endregion go

    // #region confirm
    @CmdConfirm(message = "town:warp.delete.confirm")
    @CmdMapping(format = "delete <warp>", permission = "town.warp.delete")
    public void delete(@CmdSender CommandSender sender,
                       @CmdParam("warp") Warp warp) {
        // Check again: the warp may have changed in the meantime.
        if (warps.delete(warp)) {
            sender.sendMessage("Deleted " + warp.name());
        } else {
            sender.sendMessage(warp.name() + " has changed or is gone.");
        }
    }
    // #endregion confirm
}
