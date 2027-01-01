package com.ultikits.docs.external;

import com.ultikits.ultitools.abstracts.command.BaseCommandExecutor;
import com.ultikits.ultitools.annotations.command.CmdExecutor;
import com.ultikits.ultitools.annotations.command.CmdMapping;
import com.ultikits.ultitools.annotations.command.CmdSender;
import com.ultikits.ultitools.annotations.command.CmdTarget;
import org.bukkit.entity.Player;

@CmdExecutor(alias = "greet", permission = "myplugin.greet")
@CmdTarget(CmdTarget.CmdTargetType.PLAYER)
public class GreetCommand extends BaseCommandExecutor {
    private final GreetingService greetings;

    public GreetCommand(GreetingService greetings) {
        this.greetings = greetings;
    }

    @CmdMapping(format = "")
    public void greet(@CmdSender Player player) {
        greetings.greet(player);
    }
}
