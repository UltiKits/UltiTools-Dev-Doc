package com.ultikits.docs.ui;

import com.ultikits.ultitools.item.ItemSpec;
import com.ultikits.ultitools.scheduling.Scheduler;
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.Grid;
import com.ultikits.ultitools.ui.GridItem;
import com.ultikits.ultitools.ui.GridSession;
import com.ultikits.ultitools.ui.GridSlot;
import com.ultikits.ultitools.ui.PagedGrid;
import com.ultikits.ultitools.ui.UiService;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.function.BiConsumer;

public class WarpList {
    private final UiService ui;
    private final Scheduler scheduler;
    private final BiConsumer<Player, String> teleport;

    public WarpList(UiService ui, Scheduler scheduler, BiConsumer<Player, String> teleport) {
        this.ui = ui;
        this.scheduler = scheduler;
        this.teleport = teleport;
    }

    // #region paged
    public GridSession open(Player player, List<String> warps) {
        return ui.show(player, menu(warps).page(1));
    }

    private PagedGrid<String> menu(List<String> warps) {
        Grid frame = Grid.builder(Text.plain("Warps"), 6).build(); // The same on every page.
        return PagedGrid.builder(frame, warps)
                .area(1, 1, 4, 7)
                .item(warp -> GridItem.of(icon(Material.ENDER_PEARL, warp),
                        click -> teleport.accept(click.viewer(), warp)))
                .previous(GridSlot.of(5, 0), icon(Material.ARROW, "Previous page"))
                .next(GridSlot.of(5, 8), icon(Material.ARROW, "Next page"))
                .indicator(GridSlot.of(5, 4),
                        (page, pages) -> icon(Material.PAPER, page + " / " + pages))
                .build();
    }

    private static ItemSpec icon(Material material, String name) {
        return ItemSpec.builder(material).name(Text.plain(name)).build();
    }
    // #endregion paged

    // #region refresh
    public void refresh(Player player, GridSession session, List<String> warps) {
        scheduler.entity(player).run(() -> {
            int page = PagedGrid.pageOf(session.current());
            session.update(menu(warps).page(page));
        });
    }
    // #endregion refresh
}
