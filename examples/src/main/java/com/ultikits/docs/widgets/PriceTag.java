package com.ultikits.docs.widgets;

import com.ultikits.docs.widgets.PriceTagPart.Offer;
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.layout.Node;
import com.ultikits.ultitools.ui.layout.PartComponent;
import com.ultikits.ultitools.ui.layout.Style;

import java.util.Map;

import static com.ultikits.docs.widgets.PriceTagPart.BODY;
import static com.ultikits.docs.widgets.PriceTagPart.NAME;
import static com.ultikits.docs.widgets.PriceTagPart.PRICE;
import static com.ultikits.ultitools.text.Text.plain;

// #region component
public final class PriceTag {
    private PriceTag() {}

    /** A price that can be clicked while the player can afford it. */
    public static <A> PartComponent<A, PriceTagPart, Offer> of(
            Text name, int price, boolean affordable, A buy) {
        var offer = new Offer(price, affordable);
        A action = affordable ? buy : null;
        return PartComponent.<A, PriceTagPart, Offer>builder("PriceTag")
                .arrangeable()
                .targets()
                .packed((scope, parts) -> {
                    var theme = scope.theme();
                    var nameStyle = Style.builder().textColor(theme.text()).build();
                    var priceStyle = Style.builder()
                            .textColor(affordable ? theme.success() : theme.danger()).build();
                    var boxStyle = Style.builder().width(scope.defaultWidth())
                            .padding(4).radius(3).fill(theme.surface()).build();

                    Node<A> label = parts.part(NAME, offer, affordable, nameStyle,
                            Node.text(name));
                    Node<A> cost = parts.part(PRICE, offer, affordable, priceStyle,
                            Node.text(plain(String.valueOf(price))));
                    Node<A> row = parts.arrange(scope, offer, affordable,
                            Map.of(NAME, label, PRICE, cost),
                            () -> Node.row(6, label, cost));
                    return parts.target(name, action,
                            parts.part(BODY, offer, affordable, boxStyle, row));
                })
                .plain((scope, parts) -> {
                    Text text = plain(scope.plain(name) + ": " + price);
                    return parts.target(text, action, Node.text(text));
                })
                .build();
    }
}
// #endregion component
