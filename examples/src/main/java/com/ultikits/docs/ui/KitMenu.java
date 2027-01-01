package com.ultikits.docs.ui;

import com.ultikits.ultitools.item.ItemSpec;
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.Confirm;
import com.ultikits.ultitools.ui.Grid;
import com.ultikits.ultitools.ui.GridClick;
import com.ultikits.ultitools.ui.GridSession;
import com.ultikits.ultitools.ui.ShowOptions;
import com.ultikits.ultitools.ui.UiService;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.function.Consumer;

public class KitMenu {
    private final UiService ui;
    private final Consumer<Player> buyKit;

    public KitMenu(UiService ui, Consumer<Player> buyKit) {
        this.ui = ui;
        this.buyKit = buyKit;
    }

    // #region menu
    public GridSession open(Player player) {
        return ui.show(player, menu(0));
    }

    private Grid menu(int bought) {
        ItemSpec sword = ItemSpec.builder(Material.DIAMOND_SWORD)
                .name(Text.plain("Warrior kit"))
                .addLore(Text.plain("Bought: " + bought))
                .build();
        return Grid.builder(Text.plain("Kits"), 1)
                .set(0, 4, sword, click -> askToBuy(click, bought))
                .build();
    }
    // #endregion menu

    // #region ask
    private void askToBuy(GridClick click, int bought) {
        GridSession menu = click.session();
        Confirm question = Confirm.builder(Text.plain("Buy the warrior kit?")).build();
        ShowOptions options = ShowOptions.builder().timeout(Duration.ofMinutes(1)).build();
        menu.ask(question, options).result().thenAccept(result -> {
            if (result.isCompleted() && result.value()) {
                buyKit.accept(click.viewer()); // Check the balance here, not before asking.
                menu.update(menu(bought + 1));
            }
        });
    }
    // #endregion ask
}
