package com.ultikits.docs.market;

import com.ultikits.ultitools.api.UltiToolsAPI;
import com.ultikits.ultitools.annotations.Service;

import java.util.UUID;

@Service
public class Trades {
    // #region publish
    public void finish(UUID buyer, String item) {
        TradeEvent event = new TradeEvent(buyer, item);
        event.setSourceModule("Market");
        UltiToolsAPI.getEventBus().publish(event);
    }
    // #endregion publish

    // #region ask
    /** Returns false if another module does not allow the trade. */
    public boolean mayTrade(String item) {
        TradeRequestEvent request = new TradeRequestEvent(item);
        UltiToolsAPI.getEventBus().publish(request);
        return !request.isCancelled();
    }
    // #endregion ask
}
