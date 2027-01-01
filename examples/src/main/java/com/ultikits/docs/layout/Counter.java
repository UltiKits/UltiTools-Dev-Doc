package com.ultikits.docs.layout;

import com.ultikits.ultitools.ui.Ack;
import com.ultikits.ultitools.ui.Layout;
import com.ultikits.ultitools.ui.Tone;
import com.ultikits.ultitools.ui.UiPage;
import com.ultikits.ultitools.ui.UiService;
import com.ultikits.ultitools.ui.UiSession;
import com.ultikits.ultitools.ui.layout.Controls;
import org.bukkit.entity.Player;

import static com.ultikits.ultitools.text.Text.plain;

// #region counter
public class Counter {
    public static UiSession<Ack> open(UiService ui, Player player) {
        return UiPage.of(0)
                .<Integer>view(count -> Layout.<Integer>builder(plain("Count " + count))
                        .root(Controls.button(plain("Add"), 1, Tone.PRIMARY).key("add"))
                        .build())
                .on((count, step) -> UiPage.next(count + step))
                .show(ui, player);
    }
}
// #endregion counter
