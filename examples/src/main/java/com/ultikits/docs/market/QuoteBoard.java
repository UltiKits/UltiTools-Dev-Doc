package com.ultikits.docs.market;

import com.ultikits.ultitools.annotations.Service;
import org.bukkit.Bukkit;

@Service
public class QuoteBoard {
    // #region use
    public String line() {
        boolean offered = Bukkit.getServicesManager().getKnownServices()
                .stream().anyMatch(type -> type.getName()
                        .equals("com.ultikits.docs.market.Quotes"));
        String quote = offered ? QuoteClient.quoteOrNull() : null;
        return quote == null ? "No quote today." : quote;
    }
    // #endregion use
}
