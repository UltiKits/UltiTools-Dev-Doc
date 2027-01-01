package com.ultikits.docs.layout;

import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.Ack;
import com.ultikits.ultitools.ui.Layout;
import com.ultikits.ultitools.ui.Tone;
import com.ultikits.ultitools.ui.UiPage;
import com.ultikits.ultitools.ui.UiService;
import com.ultikits.ultitools.ui.UiSession;
import com.ultikits.ultitools.ui.layout.Accordion;
import com.ultikits.ultitools.ui.layout.Alert;
import com.ultikits.ultitools.ui.layout.Badge;
import com.ultikits.ultitools.ui.layout.BarChart;
import com.ultikits.ultitools.ui.layout.ButtonGroup;
import com.ultikits.ultitools.ui.layout.Card;
import com.ultikits.ultitools.ui.layout.Chart;
import com.ultikits.ultitools.ui.layout.Controls;
import com.ultikits.ultitools.ui.layout.DatePicker;
import com.ultikits.ultitools.ui.layout.EmptyState;
import com.ultikits.ultitools.ui.layout.GroupItem;
import com.ultikits.ultitools.ui.layout.Node;
import com.ultikits.ultitools.ui.layout.Node.Overflow;
import com.ultikits.ultitools.ui.layout.PixelArt;
import com.ultikits.ultitools.ui.layout.PopupMenu;
import com.ultikits.ultitools.ui.layout.ProgressBar;
import com.ultikits.ultitools.ui.layout.SelectCard;
import com.ultikits.ultitools.ui.layout.Separator;
import com.ultikits.ultitools.ui.layout.StepBar;
import com.ultikits.ultitools.ui.layout.Style;
import com.ultikits.ultitools.ui.layout.Table;
import com.ultikits.ultitools.ui.layout.Tooltip;
import com.ultikits.ultitools.ui.layout.TreeList;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;

import java.awt.image.BufferedImage;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static com.ultikits.ultitools.text.Text.plain;
import static com.ultikits.ultitools.ui.layout.Node.box;
import static com.ultikits.ultitools.ui.layout.Node.column;
import static com.ultikits.ultitools.ui.layout.Node.grid;
import static com.ultikits.ultitools.ui.layout.Node.row;
import static com.ultikits.ultitools.ui.layout.Node.text;

/** The component examples of the guide. */
final class Components {
    private Components() {}

    static Node<String> content() {
        // #region card
        Node<String> trip = Card.<String>builder().title(plain("Ferry"))
                .description(plain("Pier 2"))
                .content(text(plain("09:00")))
                .build();
        // #endregion card
        // #region badge
        Node<String> ready = Badge.of(plain("Ready"), Tone.SUCCESS);
        // #endregion badge
        // #region separator
        Node<String> today = Separator.horizontal(plain("Today"));
        // #endregion separator
        return column(4, trip, ready, today);
    }

    static Node<String> messages() {
        // #region alert
        Node<String> delay = Alert.<String>builder(plain("Departure delayed"))
                .tone(Tone.WARNING).action(plain("Details"), "details").build();
        // #endregion alert
        // #region empty
        Node<String> empty = EmptyState.<String>builder(plain("No bookings"))
                .action(plain("Book a trip"), "book").build();
        // #endregion empty
        return column(4, delay, empty);
    }

    // #region accordion
    static UiSession<Ack> questions(UiService ui, Player player) {
        var pier = GroupItem.of("pier", plain("Where is the pier?"), "pier");
        var time = GroupItem.of("time", plain("When does it leave?"), "time");
        var faq = Accordion.of(List.of(
                Accordion.Section.of(pier, text(plain("Gate 2"))),
                Accordion.Section.of(time, text(plain("09:00")))));
        return UiPage.of(Set.<String>of())
                .<String>view(open -> Layout.<String>builder(plain("Questions"))
                        .root(faq.expanded(open)).build())
                .on((open, id) -> UiPage.next(faq.expanded(open).toggle(id)))
                .show(ui, player);
    }
    // #endregion accordion

    // #region group
    static UiSession<Ack> views(UiService ui, Player player) {
        var views = ButtonGroup.of(List.of(
                GroupItem.of("list", plain("List"), "list"),
                GroupItem.of("grid", plain("Grid"), "grid")));
        return UiPage.of("list")
                .<String>view(selected -> Layout.<String>builder(plain("View"))
                        .root(views.single(selected)).build())
                .on((selected, clicked) -> UiPage.next(clicked))
                .show(ui, player);
    }
    // #endregion group

    static Node<String> buttons() {
        // #region buttons
        Node<String> actions = grid(2, 4,
                Controls.button(plain("Cancel"), "cancel"),
                Controls.button(plain("Go"), "go", Tone.PRIMARY),
                Controls.button(plain("Sold out"), null)); // null: disabled.
        // #endregion buttons
        return actions;
    }

    static Node<String> controls() {
        var names = List.of(plain("Home"), plain("Shop"));
        return column(2,
                Controls.tabs(names, 0, i -> "tab" + i),
                Controls.pages(1, 5, page -> "page" + page),
                Controls.stepper(plain("Tickets"), 2, 1, 5, n -> "step" + n),
                Controls.quantityBar(plain("Tickets"), 2, 1, 5, n -> "count" + n),
                Controls.toggle(plain("Music"), true, on -> "music" + on),
                Controls.checkbox(plain("Gift"), false, on -> "gift" + on),
                Controls.radio(names, 1, i -> "radio" + i));
    }

    static Node<String> selectCards() {
        // #region select
        Node<String> ports = SelectCard.list(List.of(
                SelectCard.of(plain("Lake"), "lake").trailing(text(plain("Open"))),
                SelectCard.of(plain("Bay"), "bay").selected(true),
                SelectCard.<String>of(plain("Sea"), null).hint(plain("Needs a pass"))));
        // #endregion select
        return ports;
    }

    static Node<String> menu(boolean open) {
        // #region menu
        var day = SelectCard.of(plain("Day"), "day").selected(true);
        var night = SelectCard.of(plain("Night"), "night");
        var menu = PopupMenu.builder(plain("Day"), List.of(day, night))
                .open(open)                      // From your page state.
                .openAction("open")              // The player clicked the button.
                .dismiss(plain("Close"), "close") // The player clicked outside.
                .build();
        Node<String> dropdown = box(Style.builder().width(105).build(), menu);
        // #endregion menu
        return dropdown;
    }

    static Node<String> tooltip() {
        // #region tooltip
        Node<String> help = Tooltip.of(plain("Help"), plain("Pick one port"), text(plain("Help")));
        // #endregion tooltip
        return help;
    }

    static Node<String> labels() {
        // #region text
        var words = Component.text("Blue ", TextColor.color(0x2165bf))
                .append(Component.text("Orange", TextColor.color(0xf48923), TextDecoration.BOLD));
        Node<String> colored = text(Text.literal(words));
        Node<String> shortened = box(Style.builder().width(64).build(),
                Node.<String>text(plain("Monday Tuesday Wednesday")).overflow(Overflow.ELLIPSIS));
        // #endregion text
        return column(4, colored, shortened);
    }

    static Node<String> pixels() {
        // #region pixels
        int o = PixelArt.TRANSPARENT;
        int r = 0xd94848;
        int[][] heart = {
                {o, r, o, r, o},
                {r, r, r, r, r},
                {o, r, r, r, o},
                {o, o, r, o, o}};
        Node<String> art = new PixelArt<>(heart, 4, plain("A red heart"));
        // #endregion pixels
        return art;
    }

    // #region image-pixels
    static int[][] pixels(BufferedImage image) {
        int[][] cells = new int[image.getHeight()][image.getWidth()];
        for (int y = 0; y < cells.length; y++) {
            for (int x = 0; x < cells[y].length; x++) {
                int argb = image.getRGB(x, y);
                cells[y][x] = argb >>> 24 == 0 ? PixelArt.TRANSPARENT : argb & 0xffffff;
            }
        }
        return cells;
    }
    // #endregion image-pixels

    static Node<String> tree() {
        // #region tree
        var notes = TreeList.Entry.of("notes", plain("Notes"), "select notes", List.of());
        var files = TreeList.Entry.of("files", plain("Files"), "toggle files", List.of(notes));
        Node<String> tree = TreeList.of(List.of(files), 6) // Up to 6 lines on a page.
                .expanded(Set.of("files")).selected("notes").page(1);
        // #endregion tree
        return tree;
    }

    static Node<String> date() {
        // #region date
        LocalDate today = LocalDate.of(2026, 9, 1);
        Node<String> dates = DatePicker.builder(today, d -> "pick " + d, d -> "browse " + d)
                .weekStart(DayOfWeek.MONDAY)
                .today(today)
                .selected(today.plusDays(1))
                .min(today).max(today.plusMonths(1))
                .disabled(Set.of(today.plusDays(2)))
                .build();
        // #endregion date
        return dates;
    }

    static Node<String> table() {
        // #region table
        Node<String> table = Table.of(
                List.of(Table.Column.fixed(plain("Port"), 50),
                        Table.Column.weighted(plain("Trips"), 1)),
                List.of(Table.Row.of(plain("Oak"), List.of(plain("Oak"), plain("2")), "oak", true),
                        Table.Row.of(plain("Pine"), List.of(plain("Pine"), plain("4")), null, false)),
                plain("No ports"));
        // #endregion table
        return table;
    }

    static Node<String> progress() {
        // #region progress
        Node<String> progress = ProgressBar.of(0.25);
        Node<String> steps = StepBar.of(List.of(plain("Pick"), plain("Pay"), plain("Done")), 1);
        Node<String> bars = BarChart.of(List.of(
                BarChart.Bar.of(plain("Oak"), 2), BarChart.Bar.of(plain("Pine"), 4)));
        // #endregion progress
        return column(4, progress, steps, bars);
    }

    static List<Node<String>> charts() {
        // #region charts
        var data = List.of(
                Chart.Entry.of(plain("A"), 1, 0xff0000),
                Chart.Entry.of(plain("B"), 3, 0x0000ff));
        Node<String> line = Chart.line(data);
        Node<String> pie = Chart.pie(data);
        Node<String> ring = Chart.ring(data);
        // #endregion charts
        return List.of(line, pie, ring);
    }

    static Node<String> stacked() {
        return row(4, Node.fill(buttons()), tooltip());
    }
}
