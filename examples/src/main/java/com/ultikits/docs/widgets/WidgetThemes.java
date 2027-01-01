package com.ultikits.docs.widgets;

import com.ultikits.ultitools.ui.layout.CardPart;
import com.ultikits.ultitools.ui.layout.Theme;

// #region theme
public final class WidgetThemes {
    private WidgetThemes() {}

    /** Square corners for the framework's cards and for price tags. */
    public static final Theme SQUARE = Theme.DARK.toBuilder()
            .accent(0xFFB454)
            .style(CardPart.BODY, (style, state) -> style.radius(0))
            .style(PriceTagPart.BODY, (style, offer) -> style.radius(0))
            .build();
}
// #endregion theme
