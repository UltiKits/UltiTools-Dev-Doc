package com.ultikits.docs.items;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.services.RecipeService;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapelessRecipe;

@Service
public class CompassRecipe {
    public static final NamespacedKey KEY = new NamespacedKey("my_module", "cheap_compass");

    public CompassRecipe(RecipeService recipes) {
        recipes.register(new ShapelessRecipe(KEY, ItemStack.of(Material.COMPASS))
                .addIngredient(Material.IRON_INGOT)
                .addIngredient(Material.REDSTONE));
    }
}
