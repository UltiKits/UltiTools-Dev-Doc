package com.ultikits.docs.spawn;

import com.ultikits.ultitools.abstracts.command.BaseCommandExecutor;
import com.ultikits.ultitools.annotations.command.CmdExecutor;
import com.ultikits.ultitools.annotations.command.CmdMapping;
import com.ultikits.ultitools.annotations.command.CmdParam;
import com.ultikits.ultitools.annotations.command.CmdSender;
import com.ultikits.ultitools.config.ConfigEntryPresenceException;
import com.ultikits.ultitools.config.ConfigWriteRefusedException;
import com.ultikits.ultitools.config.EntryPresence;
import org.bukkit.command.CommandSender;

import java.io.IOException;
import java.util.List;

@CmdExecutor(alias = {"autoreply"}, permission = "autoreply.admin")
public class AutoReplyCommand extends BaseCommandExecutor {
    private final AutoReplyConfig config;

    public AutoReplyCommand(AutoReplyConfig config) {
        this.config = config;
    }

    // #region add
    @CmdMapping(format = "add <name> <answer...>")
    public void add(@CmdSender CommandSender sender,
                    @CmdParam("name") String name,
                    @CmdParam("answer") String answer) throws IOException {
        AutoReply reply = new AutoReply(List.of(name), answer, 100, null);
        try {
            config.putOperatorEntry("replies", name, reply,
                    EntryPresence.MUST_BE_ABSENT);
            sender.sendMessage("Added " + name);
        } catch (ConfigEntryPresenceException exists) {
            sender.sendMessage("The file already has " + name);
        } catch (ConfigWriteRefusedException refused) {
            sender.sendMessage("Not saved: " + refused.getReason());
        }
    }
    // #endregion add

    // #region remove
    @CmdMapping(format = "remove <name>")
    public void remove(@CmdSender CommandSender sender,
                       @CmdParam("name") String name) throws IOException {
        if (!config.getReplies().containsKey(name)) {
            sender.sendMessage("There is no reply named " + name);
            return;
        }
        try {
            config.removeOperatorEntry("replies", name);
            sender.sendMessage("Removed " + name);
        } catch (ConfigWriteRefusedException refused) {
            sender.sendMessage("Not saved: " + refused.getReason());
        }
    }
    // #endregion remove
}
