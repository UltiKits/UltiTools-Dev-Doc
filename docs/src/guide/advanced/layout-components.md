# Component reference

These experimental components are available since 7.15.0 and may change. Use the [page example and imports](./layout-pages). The screenshots show sample states. The snippets use separate examples to build nodes for a view. Keep the current values in page state and rebuild after an action.

## Buttons and controls

### Buttons

![White Confirm button](./layout/button.webp)

![Teal primary Confirm button](./layout/primary.webp)

~~~java
Node<String> actions = grid(2, 4,
    Controls.button(plain("Disabled"), null),
    Controls.primaryButton(plain("Go"), "Go"));
~~~

Both `Controls.button(Text name, A action)` and `Controls.primaryButton(Text name, A action)` return `PartComponent<A, ButtonPart, ControlState>`. Pass `null` for the action or action factory to disable a control.

Disabling a control also disables buttons added inside it by callbacks. Buttons supplied to `leading` and `trailing` on a selection card remain independent even if the card itself is disabled.

### Tabs

![Oak is the active tab next to Pine](./layout/tabs.webp)

~~~java
var names = List.of(plain("Home"), plain("Shop"));
Node<String> control = Controls.tabs(names, 0, i -> "tab" + i);
~~~

### Pagination

![Page 3 of 7](./layout/pages.webp)

~~~java
Node<String> control = Controls.pages(1, 5, i -> "page" + i);
~~~

Pagination uses `ui.page`, `ui.previous_page` and `ui.next_page`. When space is tight, the buttons show `<` and `>`. To change page session labels independently, pass e.g. `UiPage.Labels.DEFAULT.withLeave(plain("Exit")).withNext(plain("More"))` to the page’s `labels` method.

### Stepper

![Amount set to 3 between minus and plus buttons](./layout/stepper.webp)

~~~java
var count = plain("Tickets");
Node<String> control = Controls.stepper(count, 2, 1, 5, i -> "count" + i);
~~~

### Quantity bar

![Amount 3 of 7](./layout/quantity.webp)

~~~java
var count = plain("Tickets");
Node<String> control = Controls.quantityBar(count, 2, 1, 5, i -> "count" + i);
~~~

### Switch

![Gift on](./layout/toggle.webp)

~~~java
Node<String> control = Controls.toggle(plain("Music"), true, v -> "music" + v);
~~~

### Checkbox

![Gift checked](./layout/checkbox.webp)

~~~java
Node<String> control = Controls.checkbox(plain("Gift"), false, v -> "gift" + v);
~~~

### Radio buttons

![Oak selected](./layout/radio.webp)

~~~java
var names = List.of(plain("Home"), plain("Shop"));
Node<String> control = Controls.radio(names, 1, i -> "destination" + i);
~~~

To show all seven controls together, use a column with a gap of 2 and set the appearance to `FULL`. Tabs and radio choices start at zero. Radio accepts −1 for no selection. Pages start at one and clamp to the available range, with at least one page. A selected option or a step beyond a bound has no action. Invalid indices and quantities outside the bounds throw `IllegalArgumentException`.

### Disabled controls

![Disabled tabs, pager, stepper, quantity bar and switches](./layout/disabled.webp)

The active tab keeps its solid fill even when disabled so players can still identify it.

~~~java
var names = List.of(plain("Home"), plain("Shop"));
var count = plain("Tickets");
var page = Layout.<String>builder(plain("Disabled"))
    .appearance(Layout.Appearance.FULL)
    .root(column(2,
        Controls.tabs(names, 0, null),
        Controls.pages(2, 5, null),
        Controls.stepper(count, 2, 1, 5, null),
        Controls.quantityBar(count, 2, 1, 5, null),
        Controls.toggle(plain("Music"), true, null),
        Controls.checkbox(plain("Gift"), false, null),
        Controls.radio(names, 1, null)))
    .build();
~~~

## Cards, menus and hints

### Selection cards

![Oak and Two trips](./layout/card.webp)

~~~java
Node<String> ports = SelectCard.list(List.of(
    SelectCard.of(plain("Lake"), "Lake"),
    SelectCard.of(plain("Bay"), "Bay"),
    SelectCard.of(plain("Sea"), "Sea")));
~~~

![Oak and Pine](./layout/cards.webp)

`leading` and `trailing` take their natural widths first. A nested target takes priority inside its bounds, even when it only shows a hint.

~~~java
Node<String> port = SelectCard.of(plain("Lake"), "Lake")
    .leading(text(plain("1"))).trailing(text(plain("Open")));
~~~

### Dropdown menu

![Open Oak and Pine options](./layout/dropdown.webp)

~~~java
var day = SelectCard.of(plain("Day"), "Day").selected(true);
var night = SelectCard.of(plain("Night"), "Night");
var vip = SelectCard.<String>of(plain("VIP"), null).hint(plain("Needs rank"));
var menu = PopupMenu.builder(plain("Day"), List.of(day, night, vip))
    .open(true).openAction("Drop").dismiss(plain("Close"), "Close").build();
Node<String> dropdown = box(Style.builder().width(105).build(), menu);
~~~

Set `open` from state. Open on Drop, close on Close or selection, and update the displayed name on selection. Use `trigger(PopupMenu.Trigger.MORE)` for an ellipsis. Wrap a dropdown in `Node.fill` in a row. Reserve 4 pixels plus 16 per option, 2 per gap and 9 per detail line. Taller side nodes need extra height. A plain dialog lists open options and a close action inline. See [overlay placement](./layout-guide).

### Ellipsis menu

![Ellipsis menu open with Oak and Pine](./layout/menu.webp)

~~~java
var day = SelectCard.of(plain("Day"), "Day");
var night = SelectCard.of(plain("Night"), "Night").selected(true);
var vip = SelectCard.<String>of(plain("VIP"), null).hint(plain("Needs rank"));
var more = PopupMenu.builder(plain("More"), List.of(day, night, vip))
    .trigger(PopupMenu.Trigger.MORE).open(true).openAction("More")
    .dismiss(plain("Close"), "Close").build();
~~~

![Night selected in the open menu, with Day available and VIP disabled](./layout/more.webp)

### Tooltip

![Hover Gift for View gifts](./layout/tooltip.webp)

~~~java
Node<String> help = new Tooltip<>(plain("Help"), plain("Pick one"), text(plain("Help")));
~~~

## Text and pixel graphics

### Labels

![Trips in blue and 12 in orange](./layout/text.webp)

![Two colors and a shortened label](./layout/label.webp)

~~~java
var words = Component.text("Blue ", TextColor.color(0x2165bf))
    .append(Component.text("Orange", TextColor.color(0xf48923), TextDecoration.BOLD));
Node<String> label = text(com.ultikits.ultitools.text.Text.literal(words));
Node<String> labels = column(4, label,
    text(plain("星港 • 龘 • かな • Привет • café")),
    box(Style.builder().width(64).build(),
        new Label<>(plain("Monday Tuesday Wednesday Thursday"),
            FontSize.BODY, null, false, Overflow.ELLIPSIS)));
~~~

A label can combine several colors and bold text on one line. Other formatting is ignored. Hover to read a shortened label. For Adventure components import `net.kyori.adventure.text.Component`, `net.kyori.adventure.text.format.TextColor`, and `net.kyori.adventure.text.format.TextDecoration`.

### Pixel art

![Pixel portrait with orange hair and green eyes](./layout/pixels.webp)

![Red square inset in the canvas](./layout/pixel.webp)

~~~java
var art = new PixelArt<String>(new int[][]{{0xff0000}}, 8, plain("Red square"));
Node<String> canvas = Canvas.<String>builder(32, 32)
    .at(0, 0, box(Style.builder().width(32).height(32).fill(0xffffff).build(),
        new Space<>(0, 0)))
    .at(4, 4, art).build();
Node<String> tile = Shape.rectangle().width(8).height(16).fill(0x2165bf).build();
~~~

Pass `PixelArt` the rows from top to bottom, the cell size and the plain text alternative. Use 24-bit RGB for visible cells and `PixelArt.TRANSPARENT` for cells that show the background. The grid can contain up to 32 × 32 cells. With transparent cells, the renderer draws only visible runs of color, so complex patterns can reach the limit of 513 merged rectangles sooner. Reduce the grid size or group adjacent cells of the same color.

For an image with transparent and opaque pixels, convert each ARGB value from `BufferedImage.getRGB(x, y)` before passing it to `PixelArt`. Raw opaque white (`-1`) throws `IllegalArgumentException`. The conversion keeps white as `0xffffff` and treats every nonzero alpha as opaque.

~~~java
var image = new java.awt.image.BufferedImage(2, 1, java.awt.image.BufferedImage.TYPE_INT_ARGB);
image.setRGB(1, 0, 0xffffffff);
int[][] cells = new int[1][2];
for (int x = 0; x < 2; x++) {
    int argb = image.getRGB(x, 0);
    cells[0][x] = (argb >>> 24) == 0 ? PixelArt.TRANSPARENT : argb & 0xffffff;
}
var art = new PixelArt<String>(cells, 8, plain("White square on the right"));
~~~

### Item icons

![Nether star at 16 px](./layout/icon.webp)

## Trees and dates

### Tree list

![Oak expanded, Pine selected](./layout/tree.webp)

~~~java
var file = new TreeList.Entry<>("n", plain("Notes"), "child", List.of());
var folder = new TreeList.Entry<>("f", plain("Files"), "collapse", List.of(file));
var tree = new TreeList<>(List.of(folder), Set.of("f"), "n", 2, 1);
~~~

Give every entry a unique ID. The remaining arguments specify expanded IDs, selected ID, page and rows per page. This shows Notes on page 2. Allow 14 pixels per visible row. Use `page()` and `pageCount()` for navigation.

### Date picker

![September 2 selected](./layout/date.webp)

~~~java
var start = LocalDate.of(2024, 9, 1);
var dates = DatePicker.builder(start, d -> "pick=" + d, d -> "browse=" + d)
    .weekStart(DayOfWeek.MONDAY).today(start).selected(start.plusDays(1))
    .min(start).max(start.plusMonths(1)).disabled(Set.of(start.plusDays(2))).build();
~~~

Keep the browse date separate from the selection. Save the complete date on browse because a plain dialog displays one week at a time. Both bounds are inclusive. Supply today in the intended time zone. To rename Today or Next month, override `ui.date_picker.today` or `ui.date_picker.next_month` in `plugins/UltiTools/messages/<locale>.yml` and run `/ul reload`.

## Tables and progress

### Table

![Oak selected, 2 and 4 trips](./layout/table.webp)

~~~java
var table = new Table<String>(
    List.of(Table.Column.fixed(plain("Port"), 50), Table.Column.weighted(plain("Trips"), 1)),
    List.of(new Table.Row<>(plain("Oak"), List.of(plain("Oak"), plain("2")), "oak", true),
            new Table.Row<>(plain("Pine"), List.of(plain("Pine"), plain("4")), null, false)),
    plain("Empty"));
~~~

The first column takes 50 pixels. The second takes the remaining space. Oak is selected and clickable. Pine has no action.

### Progress bar

![Progress bar filled to 65%](./layout/progress.webp)

~~~java
Node<String> progress = new ProgressBar<>(0.25);
~~~

The value 0.25 fills one quarter of the bar.

### Step bar

![Confirm is the current step between selection and completion](./layout/steps.webp)

~~~java
Node<String> steps = new StepBar<>(List.of(plain("Pick"), plain("Pay")), 1);
~~~

Step indices start at zero. Index 1 highlights Pay.

### Bar chart

![2 and 6 trips](./layout/bars.webp)

~~~java
Node<String> bars = new BarChart<>(List.of(
    new BarChart.Bar(plain("Oak"), 2), new BarChart.Bar(plain("Pine"), 4)));
~~~

## Charts

### Line chart

![Three points rising to a peak and falling partway](./layout/line.webp)

The values from left to right are 2, 6 and 4.

~~~java
var data = List.of(new Chart.Entry(plain("A"), 1, 0xff0000),
                   new Chart.Entry(plain("B"), 3, 0x0000ff));
Node<String> line = Chart.line(data);
~~~

Even with the shader pack loaded, a dense line can exceed the processing or size limit for smoothing. The framework then redraws the page with pixel graphics.

### Pie chart

![Blue quarter and green remainder](./layout/pie.webp)

~~~java
var data = List.of(new Chart.Entry(plain("A"), 1, 0xff0000),
                   new Chart.Entry(plain("B"), 3, 0x0000ff));
Node<String> pie = Chart.pie(data);
~~~

### Ring chart

![Blue quarter and green remainder](./layout/ring.webp)

~~~java
var data = List.of(new Chart.Entry(plain("A"), 1, 0xff0000),
                   new Chart.Entry(plain("B"), 3, 0x0000ff));
Node<String> ring = Chart.ring(data);
~~~

Use one chart per example view. A line accepts up to 30 points. Pies and rings accept up to 16 entries each. Group small slices before drawing. Hover over the legend for exact values near rounded boundaries. Narrow views and clients without the pack show text values.


## Part reference

All entries support `style`, `render` and `layout`. The last column lists what `items` receives. Configure the component before calling [part methods](./layout-custom). `TogglePart` uses `ToggleState`, the other control enums use `ControlState` and data components use `ItemState` for their `Piece` enums.

| Component | Enum | Parts | `items` |
|---|---|---|---|
| `button / primaryButton` | `ButtonPart` | BODY, LABEL | Unsupported |
| `tabs` | `TabPart` | BODY, LABEL | Tabs |
| `pages` | `PagePart` | PREVIOUS, COUNTER, NEXT | Unsupported |
| `stepper` | `StepperPart` | LABEL, DECREASE, VALUE, INCREASE | Unsupported |
| `quantityBar` | `QuantityPart` | LABEL, CELL, NUMBER, TRACK | Cells |
| `toggle` | `TogglePart` | TRACK, THUMB, LABEL | Unsupported |
| `checkbox` | `CheckboxPart` | MARK, LABEL | Unsupported |
| `radio` | `RadioPart` | BODY, MARK, LABEL | Options |
| `SelectCard` | `SelectCard.Piece` | CARD, LEADING, LABEL, DETAIL, TRAILING | Cards in list only |
| `PopupMenu` | `PopupMenu.Piece` | TRIGGER, LABEL, MARKER, PANEL, OPTION | Options |
| `Tooltip` | `Tooltip.Piece` | CONTENT | Unsupported |
| `TreeList` | `TreeList.Piece` | ROW, SELECTION, EXPANDER, LABEL | Visible rows |
| `DatePicker` | `DatePicker.Piece` | PREVIOUS, TITLE, NEXT, WEEKDAY, DAY | Days |
| `Table` | `Table.Piece` | HEADER, ROW, CELL, EMPTY | Data rows |
| `ProgressBar` | `ProgressBar.Piece` | TRACK, FILL | Unsupported |
| `StepBar` | `StepBar.Piece` | TRACK, LABEL, STEP | Steps |
| `BarChart` | `BarChart.Piece` | LABEL, VALUE, TRACK, BAR | Bars |
| `Chart` | `Chart.Piece` | PLOT, LEGEND, MARKER, LABEL, EMPTY | Legend entries |
| `Spinner` | `Spinner.Piece` | INDICATOR | Unsupported |
| `Skeleton` | `Skeleton.Piece` | SHIMMER | Unsupported |

Calling `items` without repeated items throws `IllegalArgumentException`. The table includes parts across states. For example, `get` cannot retrieve `SelectCard.Piece.DETAIL` on a card without details. Configure `Canvas`, `PixelArt`, `Shape` and images through constructors or builders. Wrap them in `Node.box` or `Node.Target` for a border or a click area.

Use `PopupMenu.Builder.optionParts` to change the `SelectCard` parts inside each option, such as its text, detail and selection mark. `Table.columnLayout` arranges cells separately in the header and each data row. `DatePicker.weekdayLayout` arranges weekday labels. Use `Chart.lineWidth` for line thickness and `Chart.innerDiameter` for the hole in a ring chart.
