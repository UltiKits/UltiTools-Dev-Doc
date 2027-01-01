package com.ultikits.docs.items;

import com.ultikits.ultitools.utils.ItemSerializationException;
import com.ultikits.ultitools.utils.ItemStackUtils;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public final class SavedInventory {
    private SavedInventory() { }

    // #region save
    public static String save(Inventory inventory) throws ItemSerializationException {
        return ItemStackUtils.serializeItemsOrThrow(inventory.getContents());
    }
    // #endregion save

    // #region restore
    /** Returns false if nothing is stored. Changes nothing if the text is damaged. */
    public static boolean restore(Inventory inventory, String stored) throws ItemSerializationException {
        ItemStack[] items = ItemStackUtils.deserializeItemsOrThrow(stored); // Read first.
        if (items == null) {
            return false;
        }
        inventory.setContents(items); // Then replace.
        return true;
    }
    // #endregion restore
}
