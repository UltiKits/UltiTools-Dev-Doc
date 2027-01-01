package com.ultikits.docs.market;

import org.bukkit.Bukkit;

/** The only class in the other module that refers to Quotes. */
final class QuoteClient {
    private QuoteClient() {
    }

    static String quoteOrNull() {
        Quotes quotes = Bukkit.getServicesManager().load(Quotes.class);
        return quotes == null ? null : quotes.quoteOfTheDay();
    }
}
