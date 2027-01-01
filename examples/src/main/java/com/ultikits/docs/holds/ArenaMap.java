package com.ultikits.docs.holds;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.jetbrains.annotations.Nullable;

/** Stands for a component of your own that knows the places of the arena. */
public interface ArenaMap {
    boolean isJoinSign(@Nullable Block block);

    boolean contains(Location location);

    Location lobby();
}
