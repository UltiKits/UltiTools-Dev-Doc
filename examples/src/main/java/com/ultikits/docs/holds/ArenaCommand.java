package com.ultikits.docs.holds;

import com.ultikits.ultitools.abstracts.command.BaseCommandExecutor;
import com.ultikits.ultitools.annotations.command.CmdExecutor;
import com.ultikits.ultitools.annotations.command.CmdMapping;
import com.ultikits.ultitools.annotations.command.CmdSender;
import com.ultikits.ultitools.annotations.command.CmdTarget;
import com.ultikits.ultitools.services.PlayerHolds;
import com.ultikits.ultitools.services.PlayerHolds.Part;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

@CmdExecutor(alias = {"arena"}, permission = "arena.play",
        description = "Play in the arena")
@CmdTarget(CmdTarget.CmdTargetType.PLAYER)
public class ArenaCommand extends BaseCommandExecutor {
    private final PlayerHolds holds;

    public ArenaCommand(PlayerHolds holds) {
        this.holds = holds;
    }

    @CmdMapping(format = "join")
    public void join(@CmdSender Player player) {
        if (holds.isHeld(player)) {
            return; // Already in the game. Do not give a second sword.
        }
        // Takes everything, or refuses and ends this method here.
        holds.take(player, Part.INVENTORY, Part.EXPERIENCE);
        player.getInventory().addItem(new ItemStack(Material.WOODEN_SWORD));
    }

    @CmdMapping(format = "leave")
    public void leave(@CmdSender Player player) {
        holds.giveBack(player);
    }

    @Override
    protected void handleHelp(CommandSender sender) { }
}
