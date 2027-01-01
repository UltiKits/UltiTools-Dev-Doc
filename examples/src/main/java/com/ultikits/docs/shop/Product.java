package com.ultikits.docs.shop;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

enum Product {
    DIAMOND(Material.DIAMOND, 40),
    GOLDEN_APPLE(Material.GOLDEN_APPLE, 25),
    ENDER_PEARL(Material.ENDER_PEARL, 15),
    EMERALD(Material.EMERALD, 10);

    final Material material;
    final int price;

    Product(Material material, int price) {
        this.material = material;
        this.price = price;
    }

    void give(Player player) {
        // One item cannot be partially delivered. Any remainder means a full refund.
        if (!player.getInventory().addItem(ItemStack.of(material)).isEmpty()) {
            throw new IllegalStateException("No room for " + material);
        }
    }
}
