package com.ultikits.docs.menus;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.ultikits.ultitools.command.BrigadierCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.entity.Player;

/** One label from the operator's list. Created by the module, so it has no annotation. */
public final class MenuLabel implements BrigadierCommand {
    private final String label;
    private final MenuService menus;

    public MenuLabel(String label, MenuService menus) {
        this.label = label;
        this.menus = menus;
    }

    @Override
    public LiteralCommandNode<CommandSourceStack> node() {
        return Commands.literal(label)
                // Checked on every use: a label removed from the list stops working at once.
                .requires(source -> source.getSender() instanceof Player && menus.names().contains(label))
                .executes(context -> {
                    menus.open((Player) context.getSource().getSender(), label);
                    return Command.SINGLE_SUCCESS;
                })
                .build();
    }
}
