package com.ultikits.docs.ui;

import com.ultikits.ultitools.item.ItemSpec;
import com.ultikits.ultitools.services.OwedItems;
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.BindingMode;
import com.ultikits.ultitools.ui.ContainerSpec;
import com.ultikits.ultitools.ui.ContainerState;
import com.ultikits.ultitools.ui.Disposition;
import com.ultikits.ultitools.ui.Grid;
import com.ultikits.ultitools.ui.GridSession;
import com.ultikits.ultitools.ui.SlotContainer;
import com.ultikits.ultitools.ui.UiService;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** One trade between two players. */
public class Trade {
    private static final ItemSpec CONFIRM = ItemSpec.builder(Material.LIME_DYE)
            .name(Text.plain("Confirm"))
            .build();

    private final UiService ui;
    private final OwedItems owed;
    private final Player first;
    private final Player second;
    private SlotContainer fromFirst;
    private SlotContainer fromSecond;

    public Trade(UiService ui, OwedItems owed, Player first, Player second) {
        this.ui = ui;
        this.owed = owed;
        this.first = first;
        this.second = second;
    }

    // #region trade
    /** Call on the server thread. */
    public void open() {
        fromFirst = offer();
        fromSecond = offer();
        GridSession left = ui.show(first, screen(fromFirst, fromSecond));
        GridSession right = ui.show(second, screen(fromSecond, fromFirst));
        Runnable stop = () -> { // If the items were swapped, both containers have already ended.
            fromFirst.end();
            fromSecond.end();
            left.close();
            right.close();
        };
        left.result().thenRun(stop);
        right.result().thenRun(stop);
    }

    private SlotContainer offer() {
        return ui.container(ContainerSpec.storage(9)
                .disposition(Disposition.RETURN_TO_CONTRIBUTORS)
                .endWhenUnviewed(false)
                .returnDuringQuit(true)
                .undelivered(owed.handler("trade"))
                .onChange(change -> { // Both players have to confirm again.
                    fromFirst.setReadOnly(false);
                    fromSecond.setReadOnly(false);
                })
                .build());
    }

    private Grid screen(SlotContainer own, SlotContainer other) {
        return Grid.builder(Text.plain("Trade"), 3)
                .bindRange(0, 0, 9, own, 0, BindingMode.EDITABLE)
                .bindRange(1, 0, 9, other, 0, BindingMode.VIEW)
                .set(2, 4, CONFIRM, click -> {
                    own.setReadOnly(true);
                    if (other.state() == ContainerState.READ_ONLY) {
                        swap();
                        click.session().close(); // Also closes the other screen.
                    }
                })
                .build();
    }

    private void swap() {
        List<ItemStack> forSecond = fromFirst.drain();
        List<ItemStack> forFirst = fromSecond.drain();
        owed.give(second.getUniqueId(), forSecond, "trade");
        owed.give(first.getUniqueId(), forFirst, "trade");
    }
    // #endregion trade
}
