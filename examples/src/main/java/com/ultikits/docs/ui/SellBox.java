package com.ultikits.docs.ui;

import com.ultikits.ultitools.item.ItemSpec;
import com.ultikits.ultitools.services.OwedItems;
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.BindingMode;
import com.ultikits.ultitools.ui.ContainerSpec;
import com.ultikits.ultitools.ui.ContainerState;
import com.ultikits.ultitools.ui.Disposition;
import com.ultikits.ultitools.ui.Grid;
import com.ultikits.ultitools.ui.GridClick;
import com.ultikits.ultitools.ui.SlotContainer;
import com.ultikits.ultitools.ui.UiService;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.BiConsumer;

public class SellBox {
    private static final ItemSpec SELL = ItemSpec.builder(Material.EMERALD)
            .name(Text.plain("Sell everything"))
            .build();

    private final UiService ui;
    private final OwedItems owed;
    private final BiConsumer<Player, List<ItemStack>> buyer;

    public SellBox(UiService ui, OwedItems owed, BiConsumer<Player, List<ItemStack>> buyer) {
        this.ui = ui;
        this.owed = owed;
        this.buyer = buyer;
    }

    // #region sell
    /** Call on the server thread. */
    public void open(Player player) {
        SlotContainer box = ui.container(ContainerSpec.storage(27)
                .disposition(Disposition.RETURN_TO_CONTRIBUTORS)
                .returnDuringQuit(true)
                .undelivered(owed.handler("sell box"))
                .build());
        ui.show(player, Grid.builder(Text.plain("Sell items"), 4)
                .bindRange(0, 0, 27, box, 0, BindingMode.EDITABLE)
                .set(3, 4, SELL, click -> sell(click, box))
                .build());
    }

    private void sell(GridClick click, SlotContainer box) {
        if (box.state() != ContainerState.EDITABLE) {
            return;
        }
        List<ItemStack> sold = box.drain(); // The items are yours from here on.
        buyer.accept(click.viewer(), sold);
        click.session().close();
    }
    // #endregion sell
}
