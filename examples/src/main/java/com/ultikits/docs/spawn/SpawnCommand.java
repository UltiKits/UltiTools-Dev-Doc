package com.ultikits.docs.spawn;

import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.abstracts.command.BaseCommandExecutor;
import com.ultikits.ultitools.annotations.command.CmdExecutor;
import com.ultikits.ultitools.annotations.command.CmdMapping;
import com.ultikits.ultitools.annotations.command.CmdSender;
import com.ultikits.ultitools.annotations.command.CmdTarget;
import com.ultikits.ultitools.config.ConfigWriteRefusedException;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.io.IOException;

@CmdExecutor(alias = {"setspawn"}, permission = "spawn.admin")
public class SpawnCommand extends BaseCommandExecutor {
    private final SpawnConfig config;
    private final UltiToolsPlugin module;

    public SpawnCommand(SpawnConfig config, UltiToolsPlugin module) {
        this.config = config;
        this.module = module;
    }

    // #region set
    @CmdTarget(CmdTarget.CmdTargetType.PLAYER)
    @CmdMapping(format = "")
    public void set(@CmdSender Player player) {
        try {
            config.changeAndSave("location", player.getLocation());
            player.sendMessage("Spawn is now here.");
        } catch (ConfigWriteRefusedException refused) {
            player.sendMessage("Not saved: " + refused.getReason());
        } catch (IOException failure) {
            player.sendMessage("Not saved, see the console.");
            module.getLogger().error(failure, "Could not save the spawn");
        }
    }
    // #endregion set

    // #region reload
    @CmdMapping(format = "reload")
    public void reload(@CmdSender CommandSender sender) {
        module.reloadAndReply(sender);
    }
    // #endregion reload
}
