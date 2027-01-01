package com.ultikits.docs.expedition;

import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.layout.*;
import com.ultikits.ultitools.ui.layout.Node.Alignment;

import static com.ultikits.docs.expedition.Trip.Action;
import static com.ultikits.ultitools.ui.layout.Node.*;

final class ExpeditionTheme {
    private ExpeditionTheme() {}

    static final int INK = 0x0C1B31, WHITE = 0xF3F9FF, MUTED = 0xB5CBE6;
    static final int MINT = 0x78F2DD, GOLD = 0xFFCE73, BLUE = 0x233E60;
    static final Theme NIGHT = Theme.DARK.toBuilder()
            .background(INK).surface(INK).border(0x496384).text(WHITE).accent(MINT).build();

    static Node<Action> block(int w, int h, int color) {
        return Shape.rectangle().width(w).height(h).fill(color).build();
    }

    static Node<Action> label(Text value, int color, int width, Alignment alignment) {
        return box(Style.builder().width(width).textAlign(alignment).build(),
                Node.<Action>text(value).color(color).overflow(Overflow.ELLIPSIS));
    }

    static Node<Action> bar(int w, int h, double fraction) {
        return ProgressBar.<Action>of(fraction)
                .style(ProgressBarPart.TRACK, (s, _) -> s.width(w).height(h).radius(0).fill(BLUE))
                .style(ProgressBarPart.FILL, (s, _) -> s.radius(0).fill(MINT));
    }

    static Node<Action> marker(Text name, int width, boolean selected) {
        var badge = Canvas.<Action>builder(width, 16)
                .at(0, 0, block(width, 16, selected ? GOLD : MINT));
        if (!selected) badge.at(1, 1, block(width - 2, 14, INK));
        return badge.at(4, 4, selected ? image("check", 8, 8, name) : image("tent", 9, 8, name))
                .at(15, 4, label(name, selected ? INK : WHITE, width - 18, Alignment.CENTER))
                .build();
    }

    static Node<Action> button(Text name, Trip.Navigation action, int width) {
        boolean back = action == Trip.Navigation.MAP;
        boolean done = action == Trip.Navigation.DONE;
        int height = done ? 20 : 23;
        var face = Canvas.<Action>builder(width, height)
                .at(0, 0, block(width, height, back ? 0x6797BC : MINT));
        if (back) face.at(1, 1, block(width - 2, height - 2, BLUE));
        if (!done) face.at(back ? 6 : width - 12, 8, image(back ? "left" : "right", 6, 7, name));
        face.at(back ? 10 : 0, (height - 8) / 2,
                label(name, back ? WHITE : INK, done ? width : width - 10, Alignment.CENTER));
        return target(name, action, face.build());
    }
}
