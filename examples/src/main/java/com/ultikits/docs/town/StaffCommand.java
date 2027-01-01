package com.ultikits.docs.town;

import com.ultikits.ultitools.abstracts.command.BaseCommandExecutor;
import com.ultikits.ultitools.annotations.command.CmdExecutor;
import com.ultikits.ultitools.annotations.command.CmdMapping;
import com.ultikits.ultitools.annotations.command.CmdParam;
import com.ultikits.ultitools.annotations.command.CmdSender;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.Date;

/** One method for each kind of argument the guide explains. */
@CmdExecutor(alias = {"staff"}, permission = "town.staff", description = "Staff tools")
public class StaffCommand extends BaseCommandExecutor {
    // #region optional
    @CmdMapping(format = "heal [player]")
    public void heal(@CmdSender CommandSender sender,
                     @CmdParam("player") Player target) {
        Player healed = target != null ? target
                : sender instanceof Player self ? self : null;
        if (healed == null) {
            sender.sendMessage("Name a player.");
            return;
        }
        healed.setHealth(20);
        sender.sendMessage("Healed " + healed.getName());
    }
    // #endregion optional

    // #region rest
    @CmdMapping(format = "announce <text...>")
    public void announce(@CmdSender CommandSender sender,
                         @CmdParam("text") String text) {
        Bukkit.broadcast(Component.text(text));
    }
    // #endregion rest

    // #region world
    @CmdMapping(format = "stoprain <world>")
    public void stopRain(@CmdSender CommandSender sender,
                         @CmdParam(value = "world", byName = true)
                         World world) {
        world.setStorm(false);
        sender.sendMessage(world.hasStorm() ? "It is still raining."
                : "The rain has stopped.");
    }
    // #endregion world

    // #region enum
    @CmdMapping(format = "difficulty <level>")
    public void difficulty(@CmdSender Player player,
                           @CmdParam("level") Difficulty level) {
        World world = player.getWorld();
        world.setDifficulty(level);
        player.sendMessage("Difficulty: " + world.getDifficulty());
    }
    // #endregion enum

    // #region duration
    @CmdMapping(format = "tempban <player> <time> <reason...>")
    public void tempban(@CmdSender CommandSender sender,
                        @CmdParam("player") OfflinePlayer target,
                        @CmdParam("time") Duration time,
                        @CmdParam("reason") String reason) {
        Date until = new Date(System.currentTimeMillis() + time.toMillis());
        target.ban(reason, until, sender.getName());
        sender.sendMessage(target.isBanned() ? "Banned until " + until
                : "The player was not banned.");
    }
    // #endregion duration
}
