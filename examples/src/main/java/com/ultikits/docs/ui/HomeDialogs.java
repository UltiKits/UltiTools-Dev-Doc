package com.ultikits.docs.ui;

import com.ultikits.ultitools.scheduling.Scheduler;
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.Choice;
import com.ultikits.ultitools.ui.Confirm;
import com.ultikits.ultitools.ui.Notice;
import com.ultikits.ultitools.ui.Tone;
import com.ultikits.ultitools.ui.UiService;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.function.BiConsumer;

public class HomeDialogs {
    private final UiService ui;
    private final Scheduler scheduler;
    private final BiConsumer<Player, String> delete;

    public HomeDialogs(UiService ui, Scheduler scheduler, BiConsumer<Player, String> delete) {
        this.ui = ui;
        this.scheduler = scheduler;
        this.delete = delete;
    }

    // #region confirm
    public void askDelete(Player player, String home) {
        Confirm question = Confirm.builder(Text.plain("Delete this home?"))
                .addBody(Text.plain(home))
                .yesTone(Tone.DANGER)
                .build();
        ui.show(player, question).result().thenAcceptAsync(result -> {
            if (result.isCompleted() && result.value()) {
                delete.accept(player, home);
            }
        }, scheduler.entity(player));
    }
    // #endregion confirm

    // #region notice
    public void showRules(Player player) {
        ui.show(player, Notice.builder(Text.plain("Rules"))
                .addBody(Text.plain("Do not build within 50 blocks of spawn."))
                .build());
    }
    // #endregion notice

    // #region choice
    public void pickHome(Player player, List<String> homes) {
        Choice.Builder<String> menu = Choice.<String>builder(Text.plain("Delete which home?"))
                .columns(2)
                .emptyMessage(Text.plain("You have no homes yet."));
        homes.forEach(home -> menu.option(home, Text.plain(home)));
        ui.show(player, menu.build()).result().thenAcceptAsync(result -> {
            if (result.isCompleted()) {
                askDelete(player, result.value());
            }
        }, scheduler.entity(player));
    }
    // #endregion choice
}
