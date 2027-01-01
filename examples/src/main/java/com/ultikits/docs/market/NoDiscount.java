package com.ultikits.docs.market;

import com.ultikits.ultitools.annotations.Service;

@Service
public class NoDiscount implements Discount {
    @Override
    public long apply(long price) {
        return price;
    }
}
