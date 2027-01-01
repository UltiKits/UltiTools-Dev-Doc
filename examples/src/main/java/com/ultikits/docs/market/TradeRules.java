package com.ultikits.docs.market;

import com.ultikits.ultitools.annotations.ModuleEventHandler;
import com.ultikits.ultitools.annotations.Service;

@Service
public class TradeRules {
    // #region rule
    @ModuleEventHandler
    public void onRequest(TradeRequestEvent event) {
        if (event.getItem().equals("bedrock")) {
            event.setCancelled(true);
        }
    }
    // #endregion rule
}
