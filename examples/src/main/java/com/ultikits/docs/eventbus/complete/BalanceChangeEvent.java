package com.ultikits.docs.eventbus.complete;

import com.ultikits.ultitools.events.ModuleEvent;
import lombok.Getter;

import java.util.UUID;

// In UltiEconomy module
public class BalanceChangeEvent extends ModuleEvent {
    @Getter private final UUID player;
    @Getter private final long oldBalanceCents;
    @Getter private final long newBalanceCents;

    public BalanceChangeEvent(UUID player, long oldBalanceCents, long newBalanceCents) {
        this.player = player;
        this.oldBalanceCents = oldBalanceCents;
        this.newBalanceCents = newBalanceCents;
    }
}
