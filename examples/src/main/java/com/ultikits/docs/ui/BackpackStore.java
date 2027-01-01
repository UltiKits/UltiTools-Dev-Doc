package com.ultikits.docs.ui;

import com.ultikits.ultitools.interfaces.DataOperator;
import com.ultikits.ultitools.ui.ContainerSnapshot;
import com.ultikits.ultitools.ui.StoreAnswer;
import com.ultikits.ultitools.utils.ItemSerializationException;
import com.ultikits.ultitools.utils.ItemStackUtils;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

public class BackpackStore {
    private static final Logger LOGGER = Logger.getLogger(BackpackStore.class.getName());

    private final DataOperator<Backpack> backpacks;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public BackpackStore(DataOperator<Backpack> backpacks) {
        this.backpacks = backpacks;
    }

    // #region load
    /** Fails if the stored items cannot be read, so the backpack does not open. */
    public CompletionStage<List<ItemStack>> load(UUID owner, int size) {
        return CompletableFuture.supplyAsync(() -> {
            Backpack stored = backpacks.getById(owner.toString());
            if (stored == null) {
                return ItemStackUtils.toSlots(new ItemStack[0], size);
            }
            try {
                ItemStack[] items = ItemStackUtils.deserializeItemsOrThrow(stored.getContents());
                return ItemStackUtils.toSlots(items == null ? new ItemStack[0] : items, size);
            } catch (ItemSerializationException damaged) {
                throw new CompletionException(damaged);
            }
        }, executor);
    }
    // #endregion load

    // #region save
    public CompletionStage<StoreAnswer> save(UUID owner, ContainerSnapshot snapshot) {
        String text;
        try {
            text = ItemStackUtils.serializeItemsOrThrow(
                    snapshot.contents().toArray(ItemStack[]::new));
        } catch (ItemSerializationException failure) {
            // Nothing was written, so the store still holds the baseline.
            LOGGER.log(Level.SEVERE, "Could not save the backpack of " + owner, failure);
            return CompletableFuture.completedFuture(StoreAnswer.refused(snapshot.baseline()));
        }
        return CompletableFuture.supplyAsync(() -> {
            write(owner, text);
            return StoreAnswer.written();
        }, executor).exceptionally(failure -> {
            // The write may have arrived. Keep the items in the log for an administrator.
            LOGGER.log(Level.SEVERE, "The backpack of " + owner + " may not be saved: " + text, failure);
            return StoreAnswer.unknown(failure);
        });
    }
    // #endregion save

    private void write(UUID owner, String text) {
        if (backpacks.getById(owner.toString()) != null) {
            backpacks.update("contents", text, owner.toString());
            return;
        }
        Backpack row = new Backpack(); // The first save of this backpack.
        row.setId(owner.toString());
        row.setContents(text);
        backpacks.insert(row);
    }
}
