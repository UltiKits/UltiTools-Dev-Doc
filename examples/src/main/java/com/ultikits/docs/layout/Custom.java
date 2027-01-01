package com.ultikits.docs.layout;

import com.ultikits.ultitools.ui.Choice;
import com.ultikits.ultitools.ui.Layout;
import com.ultikits.ultitools.ui.layout.ButtonPart;
import com.ultikits.ultitools.ui.layout.Controls;
import com.ultikits.ultitools.ui.layout.LayoutPart;
import com.ultikits.ultitools.ui.layout.Node;
import com.ultikits.ultitools.ui.layout.RadioPart;
import com.ultikits.ultitools.ui.layout.SelectCard;
import com.ultikits.ultitools.ui.layout.SelectCardPart;
import com.ultikits.ultitools.ui.layout.Shape;
import com.ultikits.ultitools.ui.layout.Style;
import com.ultikits.ultitools.ui.layout.Theme;
import com.ultikits.ultitools.ui.layout.TogglePart;

import java.util.List;

import static com.ultikits.ultitools.text.Text.plain;

/** The customisation examples of the guide. */
final class Custom {
    private Custom() {}

    static Layout<Boolean> styled() {
        // #region style
        Theme theme = Theme.LIGHT.toBuilder()
                .style(TogglePart.THUMB, (style, state) -> style.radius(0)) // Every switch.
                .build();
        Node<Boolean> music = Controls.toggle(plain("Music"), true, on -> on)
                .style(TogglePart.TRACK, (style, state) ->                  // Only this one.
                        style.radius(0).fill(state.on() ? 0xbb3247 : 0x64748b));
        Layout<Boolean> page = Layout.<Boolean>builder(plain("Audio"))
                .theme(theme).root(music).build();
        // #endregion style
        return page;
    }

    static Layout<Boolean> rendered() {
        // #region render
        Theme theme = Theme.LIGHT.toBuilder()
                .render(TogglePart.LABEL, part -> Node.row(3, part.content(),
                        Node.text(plain(part.state().on() ? "On" : "Off"))))
                .build();
        // #endregion render
        return Layout.<Boolean>builder(plain("Audio")).theme(theme)
                .root(Controls.toggle(plain("Music"), true, on -> on)).build();
    }

    static Node<Boolean> replaced() {
        // #region replace
        Node<Boolean> music = Controls.toggle(plain("Music"), true, on -> on)
                .render(TogglePart.THUMB, part -> part.state().on()
                        ? Node.box(Style.builder().width(8).height(8).fill(0x12294b).build(),
                                Node.space(0, 0))
                        : part.content());
        // #endregion replace
        return music;
    }

    static Node<String> plainVersion() {
        // #region plain
        Node<String> port = SelectCard.of(plain("Port"), "open")
                .render(SelectCardPart.TRAILING, part -> Controls.button(plain("Map"), "map"))
                .plain(scope -> Node.column(2,
                        Controls.button(plain("Port"), "open"),
                        Controls.button(plain("Map"), "map")));
        // #endregion plain
        return port;
    }

    static Node<Integer> arranged() {
        // #region arrange
        Node<Integer> ports = Controls.radio(List.of(plain("Lake"), plain("Bay")), 0, i -> i)
                .layout(part -> part.wrapBody(
                        Node.row(2, part.get(RadioPart.LABEL), part.get(RadioPart.MARK))))
                .items((scope, options) -> Node.column(4, options));
        // #endregion arrange
        return ports;
    }

    static Node<Integer> marks() {
        // #region marks
        Node<Integer> colors = Controls.radio(List.of(plain("Oak"), plain("Pine")), 0, i -> i)
                .style(RadioPart.MARK, (style, state) -> style.textColor(0xff0000).border(0xff0000));
        // #endregion marks
        return colors;
    }

    static Choice<String> window() {
        // #region window
        Theme theme = Theme.DARK.toBuilder()
                .style(LayoutPart.TITLE, (style, state) -> style.textColor(0xffdf85))
                .style(LayoutPart.PLATE, (style, state) -> style.fill(0x192537))
                .style(ButtonPart.BODY, (style, state) -> style.fill(0x245691).textColor(0xffffff))
                .style(LayoutPart.LEAVE, (style, state) -> style.fill(0x374151).textColor(0xffffff))
                .build();
        Choice<String> delivery = Choice.<String>builder(plain("Delivery")).theme(theme)
                .option("collect", plain("Collect"))
                .option("store", plain("Store"))
                .build();
        // #endregion window
        return delivery;
    }

    static Node<String> shapes() {
        // #region shapes
        Node<String> shapes = Node.row(4,
                Shape.circle().size(20).fill(0x2165bf).build(),
                Shape.ring().size(24).innerDiameter(16).start(270).sweep(180).build(),
                Shape.sector().size(24).start(0).sweep(90).build(),
                Shape.polyline().width(32).height(20).point(1, 18).point(30, 2).lineWidth(2).build());
        // #endregion shapes
        return shapes;
    }
}
