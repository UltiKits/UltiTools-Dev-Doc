package com.ultikits.docs.market;

import com.ultikits.ultitools.annotations.Service;

import java.util.Map;

@Service
public class Prices {
    private final Map<String, Long> prices =
            Map.of("bread", 5L, "map", 20L);

    /** Returns 0 for an item that is not for sale. */
    public long of(String item) {
        return prices.getOrDefault(item, 0L);
    }
}
