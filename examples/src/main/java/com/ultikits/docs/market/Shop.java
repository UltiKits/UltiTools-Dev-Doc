package com.ultikits.docs.market;

import com.ultikits.ultitools.annotations.Service;

@Service
public class Shop {
    private final Prices prices;
    private final Discount discount;

    public Shop(Prices prices, Discount discount) {
        this.prices = prices;
        this.discount = discount;
    }

    public long price(String item) {
        return discount.apply(prices.of(item));
    }
}
