package com.ultikits.docs.layout;

import com.ultikits.ultitools.ui.Ack;
import com.ultikits.ultitools.ui.Layout;
import com.ultikits.ultitools.ui.UiPage;
import com.ultikits.ultitools.ui.UiService;
import com.ultikits.ultitools.ui.UiSession;
import com.ultikits.ultitools.ui.layout.BuildScope;
import com.ultikits.ultitools.ui.layout.Controls;
import com.ultikits.ultitools.ui.layout.Node;
import com.ultikits.ultitools.ui.layout.PixelArt;
import com.ultikits.ultitools.ui.layout.UiComponent;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

import static com.ultikits.ultitools.text.Text.plain;

// #region stars
public record Stars(int score) implements UiComponent<Integer> {
    private static final String[] SHAPE = {
            "000010000", "000111000", "000111000", "111111111", "011111110",
            "001111100", "001101100", "011000110", "010000010"};

    @Override
    public Node<Integer> build(BuildScope scope) {
        List<Node<Integer>> stars = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            int color = i <= score ? 0xeab443 : 0x9faec3;
            int[][] pixels = new int[9][9];
            for (int y = 0; y < 9; y++) {
                for (int x = 0; x < 9; x++) {
                    pixels[y][x] = SHAPE[y].charAt(x) == '1' ? color : PixelArt.TRANSPARENT;
                }
            }
            var name = plain(i + "/5");
            stars.add(Node.target(name, i, new PixelArt<>(pixels, 3, name)).hint(name).key("star" + i));
        }
        return Node.column(6, Node.row(4, stars), Node.text(plain(score + " / 5")));
    }

    /** What players without the resource pack see. */
    @Override
    public Node<Integer> buildPlain(BuildScope scope) {
        List<Node<Integer>> buttons = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            buttons.add(Controls.button(plain(i + " / 5"), i));
        }
        return Node.column(2, buttons);
    }

    public static UiSession<Ack> open(UiService ui, Player player) {
        return UiPage.of(3)
                .<Integer>view(score -> Layout.<Integer>builder(plain("Rating"))
                        .root(new Stars(score)).build())
                .on((score, clicked) -> UiPage.next(clicked))
                .show(ui, player);
    }
}
// #endregion stars
