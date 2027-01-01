package com.ultikits.docs.layout;

import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.Ack;
import com.ultikits.ultitools.ui.Layout;
import com.ultikits.ultitools.ui.UiPage;
import com.ultikits.ultitools.ui.UiService;
import com.ultikits.ultitools.ui.UiSession;
import com.ultikits.ultitools.ui.layout.Controls;
import com.ultikits.ultitools.ui.layout.Node;
import com.ultikits.ultitools.ui.layout.PagedBody;
import com.ultikits.ultitools.ui.layout.UiComponent;
import org.bukkit.entity.Player;

public class Reader {
    // #region reader
    public static UiSession<Ack> open(UiService ui, Player player, Text letter) {
        return UiPage.of(0).<Integer>view(start -> {
            UiComponent<Integer> body = scope -> {
                PagedBody<Integer> page = PagedBody.of(scope.withSize(scope.width(), 100), letter, start);
                var next = page.nextStart();
                return next.isEmpty() ? page
                        : Node.column(2, page, Controls.button(Text.plain("Next"), next.getAsInt()));
            };
            return Layout.<Integer>builder(Text.plain("Letter")).root(body).build();
        }).on((start, next) -> UiPage.next(next)).show(ui, player);
    }
    // #endregion reader
}
