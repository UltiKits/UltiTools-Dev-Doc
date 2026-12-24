package com.ultikits.docs.eventbus;

import com.ultikits.ultitools.events.ModuleEvent;
import lombok.Getter;

import java.util.UUID;

public class BalanceChangeEvent extends ModuleEvent {
    @Getter private final UUID player;
    @Getter private final long amountCents;

    public BalanceChangeEvent(UUID player, long amountCents) {
        this.player = player;
        this.amountCents = amountCents;
    }
}
