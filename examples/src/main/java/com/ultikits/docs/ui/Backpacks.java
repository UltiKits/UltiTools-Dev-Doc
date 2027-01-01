package com.ultikits.docs.ui;

import com.ultikits.ultitools.services.OwedItems;
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.BindingMode;
import com.ultikits.ultitools.ui.ContainerSpec;
import com.ultikits.ultitools.ui.Disposition;
import com.ultikits.ultitools.ui.Grid;
import com.ultikits.ultitools.ui.SlotContainer;
import com.ultikits.ultitools.ui.UiService;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;

public class Backpacks {
    private static final int SIZE = 27;

    private final UiService ui;
    private final OwedItems owed;
    private final BackpackStore store;

    public Backpacks(UiService ui, OwedItems owed, BackpackStore store) {
        this.ui = ui;
        this.owed = owed;
        this.store = store;
    }

    // #region open
    /** Call on the server thread. */
    public void open(Player player, UUID owner) {
        ui.container("backpack:" + owner, () -> store.load(owner, SIZE)
                .thenApply(items -> spec(owner, items)))
                .whenComplete((backpack, failure) -> {
                    if (failure != null) {
                        player.sendMessage("The backpack cannot be opened now. Try again later.");
                        return;
                    }
                    show(player, backpack);
                });
    }

    private ContainerSpec spec(UUID owner, List<ItemStack> items) {
        return ContainerSpec.storage(SIZE)
                .baseline(items)
                .disposition(Disposition.COMMIT)
                .store(snapshot -> store.save(owner, snapshot))
                .undelivered(owed.handler("backpack"))
                .build();
    }

    private void show(Player player, SlotContainer backpack) {
        Grid grid = Grid.builder(Text.plain("Backpack"), 3)
                .bindRange(0, 0, SIZE, backpack, 0, BindingMode.EDITABLE)
                .build();
        ui.show(player, grid).result().thenRun(() -> {
            if (!backpack.isViewed()) {
                backpack.end(); // The player may have left before the screen opened.
            }
        });
    }
    // #endregion open
}
