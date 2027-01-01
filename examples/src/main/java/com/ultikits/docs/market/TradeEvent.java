package com.ultikits.docs.market;

import com.ultikits.ultitools.events.ModuleEvent;

import java.util.UUID;

public class TradeEvent extends ModuleEvent {
    private final UUID buyer;
    private final String item;

    public TradeEvent(UUID buyer, String item) {
        this.buyer = buyer;
        this.item = item;
    }

    public UUID getBuyer() {
        return buyer;
    }

    public String getItem() {
        return item;
    }
}
