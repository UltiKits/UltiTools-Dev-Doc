package com.ultikits.docs.modules;

import com.ultikits.ultitools.bootstrap.ModuleBootstrap;
import com.ultikits.ultitools.bootstrap.ModuleBootstrapContext;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.data.EnchantmentRegistryEntry;
import io.papermc.paper.registry.set.RegistrySet;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.EquipmentSlotGroup;

import java.util.List;

public final class FrostBootstrap implements ModuleBootstrap {
    @Override
    public void bootstrap(ModuleBootstrapContext context) {
        Key edge = Key.key("mymodule:frost_edge");
        Key sword = Key.key("minecraft:diamond_sword");

        // 1. A custom enchantment
        context.enchantments().register(edge, (builder, tags) -> builder
                .description(Component.text("Frost Edge"))
                .supportedItems(RegistrySet.keySet(RegistryKey.ITEM,
                        RegistryKey.ITEM.typedKey(sword)))
                .weight(5)
                .maxLevel(3)
                .minimumCost(EnchantmentRegistryEntry.EnchantmentCost.of(1, 10))
                .maximumCost(EnchantmentRegistryEntry.EnchantmentCost.of(21, 10))
                .anvilCost(2)
                .activeSlots(EquipmentSlotGroup.MAINHAND));

        // 2. Tags: offer it at the enchanting table, and create an item tag
        context.tags().addToTag(RegistryKey.ENCHANTMENT,
                Key.key("minecraft:in_enchanting_table"), List.of(edge));
        context.tags().setTag(RegistryKey.ITEM,
                Key.key("mymodule:frost_weapons"), List.of(sword));

        // 3. The data pack in datapacks/frost/ of this JAR
        context.datapacks().embedded("frost");
    }
}
