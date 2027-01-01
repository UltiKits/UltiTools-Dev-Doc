package com.ultikits.docs.town;

import com.ultikits.ultitools.abstracts.command.CommandContext;
import com.ultikits.ultitools.abstracts.command.validation.CommandValidator;

import com.ultikits.ultitools.text.Text;

import java.util.Set;

/** Blocks the commands of one executor in some worlds. */
public final class WorldRestriction implements CommandValidator {
    private final Set<String> blocked;

    public WorldRestriction(String... blocked) {
        this.blocked = Set.of(blocked);
    }

    @Override
    public ValidationResult validate(CommandContext context) {
        if (context.isPlayer()
                && blocked.contains(
                        context.getPlayer().getWorld().getName())) {
            return ValidationResult.failure(
                    Text.plain("You cannot do this in this world."),
                    "town.blocked_world");
        }
        return ValidationResult.success();
    }

    @Override
    public int getOrder() {
        // After the permission check (200), before the lock (250).
        return 210;
    }

    @Override
    public String getName() {
        return "WorldRestriction";
    }
}
