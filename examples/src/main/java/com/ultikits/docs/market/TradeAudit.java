package com.ultikits.docs.market;

import com.ultikits.ultitools.annotations.ModuleEventHandler;
import com.ultikits.ultitools.annotations.Service;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class TradeAudit {
    private final List<String> lines = new CopyOnWriteArrayList<>();

    @ModuleEventHandler
    public void onTrade(TradeEvent event) {
        lines.add(event.getBuyer() + " bought " + event.getItem());
    }

    public List<String> lines() {
        return List.copyOf(lines);
    }
}
