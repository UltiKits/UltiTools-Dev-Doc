package com.ultikits.docs.expedition;

import com.ultikits.ultitools.abstracts.command.BaseCommandExecutor;
import com.ultikits.ultitools.annotations.command.CmdExecutor;
import com.ultikits.ultitools.annotations.command.CmdMapping;
import com.ultikits.ultitools.annotations.command.CmdSender;
import com.ultikits.ultitools.annotations.command.CmdTarget;
import com.ultikits.ultitools.text.Messages;
import com.ultikits.ultitools.ui.UiPage;
import com.ultikits.ultitools.ui.UiService;
import org.bukkit.entity.Player;

@CmdExecutor(alias = "expedition")
@CmdTarget(CmdTarget.CmdTargetType.PLAYER)
public class ExpeditionCommand extends BaseCommandExecutor {
    private final UiService ui;
    private final Messages messages;

    public ExpeditionCommand(UiService ui, Messages messages) {
        this.ui = ui;
        this.messages = messages;
    }

    @CmdMapping(format = "")
    public void open(@CmdSender Player player) {
        var pages = new ExpeditionPages(messages);
        UiPage.of(Trip.start()).<Trip.Action>view(pages::view)
                .on(Trip::next)
                .labels(UiPage.Labels.DEFAULT.withLeave(messages.text("expedition.leave")))
                .show(ui, player);
    }
}
