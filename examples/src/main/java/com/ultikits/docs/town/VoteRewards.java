package com.ultikits.docs.town;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.command.ConfiguredCommands;
import com.ultikits.ultitools.scheduling.Scheduler;
import org.bukkit.entity.Player;

import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

@Service
public class VoteRewards {
    private static final Logger LOGGER = Logger.getLogger("TownRewards");

    private final TownConfig config;
    private final Scheduler scheduler;

    public VoteRewards(TownConfig config, Scheduler scheduler) {
        this.config = config;
        this.scheduler = scheduler;
    }

    // #region run
    public CompletableFuture<ConfiguredCommands.Report> give(Player player) {
        return ConfiguredCommands.of(config.getVoteCommands())
                .with("player", player.getName())
                .runAsConsole(scheduler)
                .whenComplete((report, failure) -> {
                    if (failure != null) {
                        LOGGER.warning("Rewards did not run: " + failure);
                        return;
                    }
                    for (ConfiguredCommands.NotRun line : report.notRun()) {
                        LOGGER.warning(line.command()
                                + " did not run: " + line.message());
                    }
                });
    }
    // #endregion run
}
