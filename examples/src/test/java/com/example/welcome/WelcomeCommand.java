package com.example.welcome;

import com.ultikits.ultitools.abstracts.command.BaseCommandExecutor;
import com.ultikits.ultitools.annotations.command.CmdExecutor;
import com.ultikits.ultitools.annotations.command.CmdMapping;
import com.ultikits.ultitools.annotations.command.CmdSender;
import com.ultikits.ultitools.annotations.command.CmdTarget;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import org.bukkit.entity.Player;

@CmdExecutor(alias = "welcome")
@CmdTarget(CmdTarget.CmdTargetType.PLAYER)
public class WelcomeCommand extends BaseCommandExecutor {
    private final Messages messages;
    private final Weather weather;

    public WelcomeCommand(Messages messages, Weather weather) {
        this.messages = messages;
        this.weather = weather;
    }

    @CmdMapping(format = "")
    public void welcome(@CmdSender Player player) {
        messages.send(player, messages.key("welcome.greeting"), Arg.string("player", player.getName()));
    }

    @CmdMapping(format = "weather")
    public void weather(@CmdSender Player player) {
        messages.send(player, messages.key("welcome.weather"), Arg.string("weather", weather.today()));
    }
}
