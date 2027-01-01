package com.ultikits.docs.items;

import com.ultikits.ultitools.item.ItemRenderer;
import com.ultikits.ultitools.item.ItemSpec;
import com.ultikits.ultitools.services.OwedItems;
import com.ultikits.ultitools.text.Text;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

public class ShopItems {
    // #region describe
    public static final ItemSpec GIFT = ItemSpec.builder(Material.DIAMOND)
            .amount(3)
            .name(Text.plain("Welcome gift"))
            .addLore(Text.plain("Thank you for joining!"))
            .glint(true)
            .build();
    // #endregion describe

    private final ItemRenderer renderer;
    private final OwedItems owed;

    public ShopItems(ItemRenderer renderer, OwedItems owed) {
        this.renderer = renderer;
        this.owed = owed;
    }

    // #region give
    public void give(Player player, ItemSpec spec) {
        ItemStack item = renderer.render(spec, player); // In the player's language.
        owed.give(player.getUniqueId(), List.of(item), "welcome gift");
    }
    // #endregion give
}
