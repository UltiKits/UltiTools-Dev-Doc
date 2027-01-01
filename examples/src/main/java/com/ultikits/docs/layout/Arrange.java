package com.ultikits.docs.layout;

import com.ultikits.ultitools.ui.UiIcon;
import com.ultikits.ultitools.ui.layout.Node.Alignment;
import com.ultikits.ultitools.ui.layout.Canvas;
import com.ultikits.ultitools.ui.layout.Node;
import com.ultikits.ultitools.ui.layout.Shape;
import com.ultikits.ultitools.ui.layout.Style;
import org.bukkit.Material;

import static com.ultikits.ultitools.text.Text.plain;
import static com.ultikits.ultitools.ui.layout.Node.box;
import static com.ultikits.ultitools.ui.layout.Node.column;
import static com.ultikits.ultitools.ui.layout.Node.grid;
import static com.ultikits.ultitools.ui.layout.Node.row;
import static com.ultikits.ultitools.ui.layout.Node.text;

/** The arrangement examples of the guide. */
final class Arrange {
    private Arrange() {}

    // #region card
    static Node<String> card(String name) {
        return box(Style.builder().width(82).height(32)
                .fill(0xffffff).border(0xbdd3ea).build(), text(plain(name)));
    }
    // #endregion card

    static Node<String> rowAndColumn() {
        // #region row
        Node<String> pair = row(4, card("A"), card("B"));
        Node<String> list = column(4, card("A"), card("C"));
        // #endregion row
        return row(4, pair, list);
    }

    static Node<String> gridOfCards() {
        // #region grid
        Node<String> cards = box(Style.builder().width(168).build(),
                grid(2, 4, card("A"), card("B"), card("C"), card("D")));
        // #endregion grid
        return cards;
    }

    static Node<String> fill() {
        // #region fill
        Node<String> body = row(6,
                Node.fill(grid(2, 4, card("A"), card("B"), card("C"), card("D"))),
                Node.space(114, 130));
        // #endregion fill
        return body;
    }

    static Node<String> flexible() {
        // #region flexible
        Node<String> bar = Shape.rectangle().width(24).height(10).fill(0x2165bf).build();
        Node<String> mark = Shape.rectangle().size(10).fill(0xe08336).build();
        Node<String> rows = box(Style.builder().width(100).build(), column(6,
                row(4, Node.fill(bar), mark),        // The mark is at the right edge.
                row(4, Node.flexible(bar), mark)));  // The mark follows the bar.
        // #endregion flexible
        return rows;
    }

    static Node<String> stretch() {
        // #region stretch
        Style style = Style.builder().padding(4).fill(0xeef4ff).textColor(0x132238)
                .textAlign(Alignment.CENTER).maxLines(2).build();
        Node<String> left = box(style, text(plain("North station and harbor")));
        Node<String> right = box(style, text(plain("East")));
        Node<String> cards = row(4, Node.fill(left).weight(2), Node.fill(right))
                .crossAxis(Alignment.STRETCH);
        // #endregion stretch
        return cards;
    }

    static Node<String> center() {
        // #region center
        Node<String> star = box(Style.builder().width(114).height(40).build(),
                Node.align(Alignment.CENTER, Alignment.CENTER,
                        Node.icon16(UiIcon.item(Material.NETHER_STAR))));
        // #endregion center
        return star;
    }

    static Node<String> canvas() {
        // #region canvas
        Node<String> body = Canvas.<String>builder(288, 148)
                .at(0, 18, card("A")).at(86, 18, card("B"))
                .at(174, 18, Node.space(114, 130)).build();
        // #endregion canvas
        return body;
    }

    static Node<String> target() {
        // #region target
        Node<String> pick = Node.target(plain("A"), "select", card("A")).key("a");
        // #endregion target
        return pick;
    }

    static Node<String> overlay() {
        // #region overlay
        Node<String> popup = Node.overlay(card("A"),
                Node.target(plain("Option"), "pick", card("Option")).key("pick"),
                plain("Close"), "close");
        // #endregion overlay
        return popup;
    }
}
