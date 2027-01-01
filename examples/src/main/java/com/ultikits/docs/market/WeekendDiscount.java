package com.ultikits.docs.market;

import com.ultikits.ultitools.annotations.Service;

@Service(priority = 10)
public class WeekendDiscount implements Discount {
    @Override
    public long apply(long price) {
        return price / 2;
    }
}
