package com.ultikits.docs.town;

import com.ultikits.ultitools.abstracts.command.BaseCommandExecutor;
import com.ultikits.ultitools.annotations.command.CmdExecutor;
import com.ultikits.ultitools.annotations.command.CmdMapping;
import com.ultikits.ultitools.annotations.command.CmdSender;
import com.ultikits.ultitools.annotations.command.CmdTarget;
import com.ultikits.ultitools.annotations.command.RunAsync;
import com.ultikits.ultitools.annotations.command.UsageLimit;
import com.ultikits.ultitools.scheduling.Scheduler;
import org.bukkit.entity.Player;

@CmdTarget(CmdTarget.CmdTargetType.PLAYER)
@CmdExecutor(alias = {"townreport"}, description = "Shows a slow report")
public class ReportCommand extends BaseCommandExecutor {
    private final ReportService reports;
    private final Scheduler scheduler;

    public ReportCommand(ReportService reports, Scheduler scheduler) {
        this.reports = reports;
        this.scheduler = scheduler;
    }

    // #region async
    @RunAsync
    @UsageLimit(UsageLimit.LimitType.SENDER)
    @CmdMapping(format = "")
    public void report(@CmdSender Player player) {
        int level = player.getLevel();
        // Slow, and touches no world or entity.
        String report = reports.build(level);
        scheduler.entity(player).run(() -> {
            player.sendMessage(report);
            player.giveExp(1);
        });
    }
    // #endregion async
}
