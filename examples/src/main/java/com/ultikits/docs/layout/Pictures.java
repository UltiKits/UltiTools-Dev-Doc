package com.ultikits.docs.layout;

import com.ultikits.ultitools.ui.Layout;
import com.ultikits.ultitools.ui.layout.Node;
import com.ultikits.ultitools.ui.layout.Skeleton;
import com.ultikits.ultitools.ui.layout.Spinner;
import com.ultikits.ultitools.ui.layout.SpinnerPart;
import com.ultikits.ultitools.ui.layout.Theme;

import java.time.Duration;

import static com.ultikits.ultitools.text.Text.plain;

/** The image and animation examples of the guide. */
final class Pictures {
    private Pictures() {}

    static Layout<String> image() {
        // #region image
        Layout<String> page = Layout.<String>builder(plain("Badge"))
                .root(Node.image("badge", 24, 24, plain("The gold badge")))
                .build();
        // #endregion image
        return page;
    }

    static Layout<String> background() {
        // #region background
        Layout<String> page = Layout.<String>builder(plain("Welcome"))
                .theme(Theme.DARK)
                .appearance(Layout.Appearance.FULL)
                .backgroundImage("sky")
                .contentFill(false)
                .root(Node.text(plain("Welcome to the harbor")))
                .build();
        // #endregion background
        return page;
    }

    static Layout<String> loading() {
        // #region loading
        Layout<String> page = Layout.<String>builder(plain("Orders"))
                .fadeIn(Duration.ofMillis(200))
                .root(Node.row(8,
                        Spinner.<String>of(plain("Loading orders"))
                                .style(SpinnerPart.INDICATOR, (style, state) ->
                                        style.width(16).height(16).textColor(0x2158b2)),
                        Skeleton.<String>of(plain("Loading totals")).width(80)))
                .build();
        // #endregion loading
        return page;
    }
}
