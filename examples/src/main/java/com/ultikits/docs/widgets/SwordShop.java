package com.ultikits.docs.widgets;

import com.ultikits.ultitools.ui.Layout;
import com.ultikits.ultitools.ui.layout.Node;

import static com.ultikits.ultitools.text.Text.plain;

/** A page of somebody who uses the library. */
final class SwordShop {
    private SwordShop() {}

    static Layout<String> page(int coins) {
        // #region use
        Node<String> sword = PriceTag
                .of(plain("Sword"), 100, coins >= 100, "buy-sword")
                .style(PriceTagPart.PRICE, (style, offer) -> style.bold(true))
                .render(PriceTagPart.NAME, part ->
                        Node.row(3, part.content(), Node.text(plain("(new)"))));

        Layout<String> page = Layout.<String>builder(plain("Shop"))
                .theme(WidgetThemes.SQUARE)
                .root(sword)
                .build();
        // #endregion use
        return page;
    }
}
