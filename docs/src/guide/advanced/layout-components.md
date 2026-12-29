# Component reference

These experimental components are available since 7.15.0 and may change. Use the [page example and imports](./layout-pages). Each snippet builds nodes for a view. Keep the current values in page state and rebuild after an action.

## Buttons and controls

Both `Controls.button(Text name, A action)` and `Controls.primaryButton(Text name, A action)` return `UiComponent<A>`. Pass `null` for the action or action factory to disable a control.

~~~java
Node<String> actions = grid(2, 4,
    Controls.button(plain("Disabled"), null),
    Controls.primaryButton(plain("Go"), "Go"));
~~~

~~~java
var names = List.of(plain("Home"), plain("Shop"));
var count = plain("Tickets");
Node<String> controls = column(2,
    Controls.tabs(names, 0, i -> "tab" + i),
    Controls.pages(1, 5, i -> "page" + i),
    Controls.stepper(count, 2, 1, 5, i -> "count" + i),
    Controls.quantityBar(count, 2, 1, 5, i -> "count" + i),
    Controls.toggle(plain("Music"), true, v -> "music" + v),
    Controls.checkbox(plain("Gift"), false, v -> "gift" + v),
    Controls.radio(names, 1, i -> "destination" + i));
~~~

Use `FULL` for the seven rows. Tabs and radio choices start at zero. Radio accepts −1 for no selection. Pages start at one and clamp to the available range, with at least one page. A selected option or a step beyond a bound has no action. Invalid indices and quantities outside the bounds throw `IllegalArgumentException`.

Pagination uses `ui.page`, `ui.previous_page` and `ui.next_page`. When space is tight, the buttons show `<` and `>`. To change page session labels independently, pass e.g. `UiPage.Labels.DEFAULT.withLeave(plain("Exit")).withNext(plain("More"))` to the page’s `labels` method.

## Cards, menus and hints

~~~java
var day = SelectCard.of(plain("Day"), "Day").selected(true);
var night = SelectCard.of(plain("Night"), "Night");
var vip = SelectCard.<String>of(plain("VIP"), null).hint(plain("Needs rank"));
var menu = PopupMenu.builder(plain("Day"), List.of(day, night, vip))
    .open(true).openAction("Drop").dismiss(plain("Close"), "Close").build();
Node<String> help = new Tooltip<>(plain("Help"), plain("Pick one"), text(plain("Help")));
Node<String> port = SelectCard.of(plain("Lake"), "Lake")
    .leading(text(plain("1"))).trailing(text(plain("Open")));
~~~

Set `open` from state. Open on Drop, close on Close or selection, and update the displayed name on selection. Use `trigger(PopupMenu.Trigger.MORE)` for an ellipsis. Wrap a dropdown in `Node.fill` in a row. Reserve 4 pixels plus 16 per option, 2 per gap and 9 per detail line. Taller side nodes need extra height. A plain dialog lists open options and a close action inline. See [overlay placement](./layout-guide).

`leading` and `trailing` take their natural widths first. A nested target takes priority inside its bounds, even when it only shows a hint.

## Text and pixel graphics

A label can combine several colors and bold text on one line. Other formatting is ignored. Hover to read a shortened label. For Adventure components import `net.kyori.adventure.text.Component` and `net.kyori.adventure.text.format.TextColor`, `net.kyori.adventure.text.format.TextDecoration`.

~~~java
var words = Component.text("Blue ", TextColor.color(0x2165bf))
    .append(Component.text("Orange", TextColor.color(0xf48923), TextDecoration.BOLD));
Node<String> label = text(com.ultikits.ultitools.text.Text.literal(words));
var art = new PixelArt<String>(new int[][]{{0xff0000}}, 8, plain("Red square"));
var tile = new Sprite<String>("solid/8x16", 8, 16, 0x2165bf);
~~~

`PixelArt` takes RGB rows from top to bottom, cell size and plain text. Use at most 32 × 32 cells and 513 merged rectangles. For `solid/WxH`, choose each dimension independently from 1, 2, 4, 8, 16, 32, 64 and 128.

## Trees and dates

~~~java
var file = new TreeList.Entry<>("n", plain("Notes"), "child", List.of());
var folder = new TreeList.Entry<>("f", plain("Files"), "collapse", List.of(file));
var tree = new TreeList<>(List.of(folder), Set.of("f"), "n", 2, 1);
~~~

Give every entry a unique ID. The remaining arguments specify expanded IDs, selected ID, page and rows per page. This shows Notes on page 2. Allow 14 pixels per visible row. Use `page()` and `pageCount()` for navigation.

~~~java
var start = LocalDate.of(2024, 9, 1);
var dates = DatePicker.builder(start, d -> "pick=" + d, d -> "browse=" + d)
    .weekStart(DayOfWeek.MONDAY).today(start).selected(start.plusDays(1))
    .min(start).max(start.plusMonths(1)).disabled(Set.of(start.plusDays(2))).build();
~~~

Keep the browse date separate from the selection. Save the complete date on browse because a plain dialog displays one week at a time. Both bounds are inclusive. Supply today in the intended time zone. To rename Today or Next month, override `ui.date_picker.today` or `ui.date_picker.next_month` in `plugins/UltiTools/messages/<locale>.yml` and run `/ul reload`.

## Tables and progress

~~~java
var table = new Table<String>(
    List.of(Table.Column.fixed(plain("Port"), 50), Table.Column.weighted(plain("Trips"), 1)),
    List.of(new Table.Row<>(plain("Oak"), List.of(plain("Oak"), plain("2")), "oak", true),
            new Table.Row<>(plain("Pine"), List.of(plain("Pine"), plain("4")), null, false)),
    plain("Empty"));
Node<String> trips = column(3, table, new ProgressBar<>(0.25),
    new StepBar<>(List.of(plain("Pick"), plain("Pay")), 1),
    new BarChart<>(List.of(new BarChart.Bar(plain("Oak"), 2), new BarChart.Bar(plain("Pine"), 4))));
~~~

The first column takes 50 pixels. The second takes the remaining space. Oak is selected and clickable. Pine has no action. The progress bar shows 25% and step index 1 marks Pay.

## Charts

~~~java
var data = List.of(new Chart.Entry(plain("A"), 1, 0xff0000),
                   new Chart.Entry(plain("B"), 3, 0x0000ff));
Node<String> line = Chart.line(data);
Node<String> pie = Chart.pie(data);
Node<String> ring = Chart.ring(data);
~~~

Use one chart per example view. A line accepts up to 30 points. Pies and rings accept up to 16 entries each. Group small slices before drawing. Hover over the legend for exact values near rounded boundaries. Narrow views and clients without the pack show text values.
