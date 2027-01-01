package com.ultikits.docs.market;

import com.ultikits.ultitools.events.Cancellable;
import com.ultikits.ultitools.events.ModuleEvent;

public class TradeRequestEvent extends ModuleEvent implements Cancellable {
    private final String item;
    private boolean cancelled;

    public TradeRequestEvent(String item) {
        this.item = item;
    }

    public String getItem() {
        return item;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }
}
