package com.ultikits.docs.widgets;

import com.ultikits.ultitools.ui.layout.Part;

// #region parts
public enum PriceTagPart implements Part<PriceTagPart.Offer> {
    BODY, NAME, PRICE;

    /** What style and render callbacks can look at. */
    public record Offer(int price, boolean affordable) {}
}
// #endregion parts
