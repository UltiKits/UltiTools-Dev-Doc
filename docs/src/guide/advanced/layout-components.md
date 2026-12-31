# Component reference

These experimental components are available since 7.15.0 and may change. Use the [page example and imports](./layout-pages). The screenshots show sample states. The snippets use separate examples to build nodes for a view. Keep the current values in page state and rebuild after an action.

## Component lookup {#lookup}

The table maps common shadcn/ui patterns to component pages. For entries without a direct equivalent, the last column suggests a way to build the interaction.

| shadcn/ui | Component page | Usage |
|---|---|---|
| Card / Badge / Separator | `Card` / `Badge` / `Separator` | Group content, mark status or divide sections. |
| Alert / Empty | `Alert` / `EmptyState` | Explain a change or offer a next step. |
| Accordion / Collapsible | `Accordion` | Use one section for a single disclosure. |
| Button Group / Toggle Group | `ButtonGroup` | Choose actions, single or multiple selection. |
| Button / Tabs / Pagination | `Controls.button` / `tabs` / `pages` | Redraw from page state. |
| Checkbox / Switch / Radio Group | `Controls.checkbox` / `toggle` / `radio` | Use actions to update values. |
| Input / Textarea / Slider | `TextInput` / `SliderInput` | Set `maxLines` on a form text field. |
| Dropdown Menu / Tooltip | `PopupMenu` / `Tooltip` | Open a list or show a text hint. |
| Table | `Table` | Arrange data in rows and columns. |
| Chart | `Chart` / `BarChart` | Draw a line, pie, ring or bar chart. |
| Progress | `ProgressBar` | Show how much of a task is complete. |
| Skeleton / Spinner | `Skeleton` / `Spinner` | Show a [loading animation](./layout-images). |
| Calendar / Date Picker | `DatePicker` | Select a date. |
| Select | `ChoiceInput` / `PopupMenu` | Use a choice field on a form or update the selection from a menu action. |
| Scroll Area | No direct equivalent | Page through a list. A long form scrolls as a whole. |
| Combobox | No direct equivalent | Submit a search field, then show filtered options. No filtering while typing. |
| Input OTP | No direct equivalent | Validate the entire code in one field. |
| Input Group | No direct equivalent | Put an action below the fields with `FormPage.below`. |
| Resizable | No direct equivalent | Offer buttons to switch between preset sizes. |
| Context Menu | No direct equivalent | Use a visible menu button instead of right-click. |
| Hover Card | No direct equivalent | Show a text hint or expand an accordion for images and text. |
| Sheet | No direct equivalent | Open a detail page with a Back button. |
| Sonner / Toast | No direct equivalent | Keep an alert in the view until the next state change. |

## Content and actions {#content-actions}

Use the imports from the first page plus `java.util.List` and `java.util.Set`. See the [part table](#part-reference) for styling hooks.

### Card

Since 7.16.0, `Card.<String>builder().compact()` reduces panel padding from 6 to 3 pixels and spacing from 4 to 2. Plain text stays unchanged. This experimental option may change.

![Standard and compact cards](./layout/cards-716.webp)

Group a title, description and related nodes in a card. Add a button with `footer` if needed. For a selectable card use `SelectCard`.

~~~java
var trip = Card.<String>builder().title(plain("Ferry"))
    .description(plain("Pier 2")).content(Node.text(plain("09:00"))).build();
~~~

![Trip card showing Ferry, Pier 2 and 09:00 on separate lines](./layout/trip-card.webp)

### Badge

Place a short status beside a name. Include the status in the label so it is clear without color.

~~~java
var ready = Badge.<String>of(plain("Ready"), Tone.SUCCESS);
~~~

![Green Ready badge next to Ferry on the Status page](./layout/badge.webp)

### Separator

Separate groups of entries. In a row use `Node.fill(today)` to give the rule space. For a vertical line specify its height with `Separator.vertical(40)`. Plain dialogs keep only the label.

~~~java
var today = Separator.<String>horizontal(plain("Today"));
~~~

![Today centered between two horizontal lines on the Schedule page](./layout/separator.webp)

### Alert

Keep a warning in the page and offer an optional action to inspect it.

~~~java
var delay = Alert.<String>builder(plain("Departure delayed"))
    .tone(Tone.WARNING).action(plain("Details"), "details").build();
~~~

![Departure delayed in an amber frame with a Details button below the message](./layout/alert.webp)

### EmptyState

When a query returns no rows, show the reason and an action that lets the player continue.

~~~java
var empty = EmptyState.<String>builder(plain("No bookings"))
    .action(plain("Book a trip"), "book").build();
~~~

![No bookings centered above the Book a trip button](./layout/empty-state.webp)

### GroupItem

For both controls below, `GroupItem.of(id, label, action)` uses the ID as the click key. Use unique, nonblank IDs and keep keys unique across the page. Change `key` when the record or operation changes. See [repeated clicks](./layout-pages#page-clicks). A null action disables the item. Both examples send the ID as the action.

### Accordion

Hide details until the player clicks a heading. Store open IDs in the page. On each click, apply the current set before calling `toggle(id)` and return its new set to redraw. Clicking an open section closes it. Only one section can open at a time unless you call `multiple()` before `expanded`.

~~~java
var pier = GroupItem.of("pier", plain("Pier"), "pier");
var section = Accordion.Section.of(pier, Node.text(plain("Gate 2")));
var faq = Accordion.of(List.of(section));
UiPage.of(Set.<String>of()).<String>view(open ->
    Layout.<String>builder(plain("Boarding")).root(faq.expanded(open)).build())
    .on((open, id) -> UiPage.next(faq.expanded(open).toggle(id)))
    .show(ui, player);
~~~

With the panel pack, the chevron points right when closed and down when open. In a plain dialog, `+` marks a closed section and `-` marks an open one. Expanded content counts toward the 162-pixel page limit. If you allow several sections to open at once, check that they fit together or the whole page may fall back to text.

![A right-pointing chevron beside the collapsed Pier section](./layout/accordion-closed.webp)

![A downward chevron beside Pier with Gate 2 below](./layout/accordion-open.webp)

### ButtonGroup

Group related actions in one row. The default mode only sends actions. For single selection the page stores the clicked ID and passes it to `single` on redraw. Clicking it again keeps it selected. For multiple selection store a set and return `UiPage.next(views.multiple(ids).toggle(clicked))`.

~~~java
var list = GroupItem.of("list", plain("List"), "list");
var grid = GroupItem.of("grid", plain("Grid"), "grid");
var views = ButtonGroup.of(List.of(list, grid));
UiPage.of("list").<String>view(id ->
    Layout.<String>builder(plain("View")).root(views.single(id)).build())
    .on((current, clicked) -> UiPage.next(clicked))
    .show(ui, player);
~~~

In a plain dialog, single selection uses `(*)` for selected items and `( )` for unselected items. Multiple selection uses `[x]` and `[ ]` respectively. Action buttons have no selection prefix.

![List is selected on the left and Grid is unselected on the right](./layout/button-group.webp)

## Buttons and controls

### Buttons

Components fit their content in a row and take the available width in a column by default. `row(4, yes, no)` leaves 4 pixels between buttons. To split the remaining width equally, use `row(4, Node.fill(yes), Node.fill(no))` or a two-column grid with `grid(2, 4, yes, no)`.

![White Confirm button](./layout/button.webp)

![Teal primary Confirm button](./layout/primary.webp)

~~~java
Node<String> actions = grid(2, 4,
    Controls.button(plain("Disabled"), null),
    Controls.button(plain("Go"), "Go", Tone.PRIMARY));
~~~

`Controls.button` uses `Tone.DEFAULT` when you omit the tone. Choose `PRIMARY` for the main action, `SUCCESS` for success, `WARNING` for caution, `DANGER` for destructive actions and `INFO` for information. Include the meaning in the label. Pass `null` for the action or action factory to disable a control.

Disabling a control also disables buttons added inside it by callbacks. Buttons supplied to `leading` and `trailing` on a selection card remain independent even if the card itself is disabled.

![Disabled controls with Home selected, two tickets, music on and Shop selected](./layout/disabled.webp)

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

![Check inside the rounded Gift box](./layout/checkbox.webp)

~~~java
Node<String> control = Controls.checkbox(plain("Gift"), false, v -> "gift" + v);
~~~

### Radio buttons

![A dot inside the ring marks Oak as selected](./layout/radio.webp)

With the panel pack, a checked box shows a check inside a rounded square. A selected radio button shows a dot inside a ring. Plain dialogs keep localized text for choice states. See [Selection marks](./layout-custom#selection-marks).

~~~java
var names = List.of(plain("Home"), plain("Shop"));
Node<String> control = Controls.radio(names, 1, i -> "destination" + i);
~~~

To show all seven controls together, use a column with a gap of 2 and set the appearance to `FULL` with `noTitle()`. Tabs and radio choices start at zero. An out-of-range index, including −1, leaves nothing selected. Pages start at one and clamp to the available range, with at least one page. A selected option or a step beyond a bound has no action.

### Disabled controls

The active tab keeps its solid fill even when disabled so players can still identify it.

~~~java
var names = List.of(plain("Home"), plain("Shop"));
var count = plain("Tickets");
var page = Layout.<String>builder(plain("Disabled"))
    .appearance(Layout.Appearance.FULL).noTitle()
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

When you style a list of cards, each card skips parts it lacks. Styling an undeclared part on an individual card raises an error. For example, add detail text before styling `SelectCardPart.DETAIL` on that card.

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

Set `open` from state. Open on Drop, close on Close or selection, and update the displayed name on selection. Use `trigger(PopupMenu.Trigger.MORE)` for an ellipsis. A dropdown in a row fits its content by default. Reserve 4 pixels plus 16 per option, 2 per gap and 9 per detail line. Taller side nodes need extra height. A plain dialog lists open options and a close action inline. See [overlay placement](./layout-guide).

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
Node<String> help = Tooltip.of(plain("Help"), plain("Pick one"), text(plain("Help")));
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
        Node.<String>text(plain("Monday Tuesday Wednesday Thursday"))
            .overflow(Overflow.ELLIPSIS)));
~~~

A label can combine several colors and bold text on one line. Other formatting is ignored. Hover to read a shortened label. For Adventure components import `net.kyori.adventure.text.Component`, `net.kyori.adventure.text.format.TextColor`, and `net.kyori.adventure.text.format.TextDecoration`.

### Pixel art

![Pixel portrait with orange hair and green eyes](./layout/pixels.webp)

![Red square inset in the canvas](./layout/pixel.webp)

~~~java
var art = new PixelArt<String>(new int[][]{{0xff0000}}, 8, plain("Red square"));
Node<String> canvas = Canvas.<String>builder(32, 32)
    .at(0, 0, box(Style.builder().width(32).height(32).fill(0xffffff).build(),
        Node.space(0, 0)))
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

![A downward chevron marks Oak as expanded and a vertical bar marks Pine as selected](./layout/tree.webp)

A tree chevron points right when collapsed and down when expanded. A vertical bar marks the selected row. Plain dialogs use `+` for collapsed nodes and `-` for expanded ones. By default, each row reserves 14 pixels after indentation and before the label, even for leaves. In narrow columns the label may shorten sooner. Hover to see the full name.

~~~java
var file = TreeList.Entry.of("n", plain("Notes"), "child", List.of());
var folder = TreeList.Entry.of("f", plain("Files"), "collapse", List.of(file));
var tree = TreeList.of(List.of(folder), 1).expanded(Set.of("f")).selected("n").page(2);
~~~

Give every entry a unique ID. The second argument of `TreeList.of` sets the rows per page. Use `expanded`, `selected` and `page` to set the expanded IDs, selection and page number. This shows Notes on page 2. Allow 14 pixels per visible row. Use `page()` and `pageCount()` for navigation.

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
var table = Table.<String>of(
    List.of(Table.Column.fixed(plain("Port"), 50), Table.Column.weighted(plain("Trips"), 1)),
    List.of(Table.Row.of(plain("Oak"), List.of(plain("Oak"), plain("2")), "oak", true),
            Table.Row.of(plain("Pine"), List.of(plain("Pine"), plain("4")), null, false)),
    plain("Empty"));
~~~

The first column takes 50 pixels. The second takes the remaining space. Oak is selected and clickable. Pine has no action.

### Progress bar

![Progress bar filled to 65%](./layout/progress.webp)

~~~java
Node<String> progress = ProgressBar.of(0.25);
~~~

The value 0.25 fills one quarter of the bar.

### Step bar

![Confirm is the current step between selection and completion](./layout/steps.webp)

~~~java
Node<String> steps = StepBar.of(List.of(plain("Pick"), plain("Pay")), 1);
~~~

Step indices start at zero. Index 1 highlights Pay.

### Bar chart

![2 and 6 trips](./layout/bars.webp)

~~~java
Node<String> bars = BarChart.of(List.of(
    BarChart.Bar.of(plain("Oak"), 2), BarChart.Bar.of(plain("Pine"), 4)));
~~~

## Charts

### Line chart

![Three points rising to a peak and falling partway](./layout/line.webp)

The values from left to right are 2, 6 and 4.

~~~java
var data = List.of(Chart.Entry.of(plain("A"), 1, 0xff0000),
                   Chart.Entry.of(plain("B"), 3, 0x0000ff));
Node<String> line = Chart.line(data);
~~~

Even with the shader pack loaded, a dense line can exceed the processing or size limit for smoothing. The framework then redraws the page with pixel graphics.

### Pie chart

![Blue quarter and green remainder](./layout/pie.webp)

~~~java
var data = List.of(Chart.Entry.of(plain("A"), 1, 0xff0000),
                   Chart.Entry.of(plain("B"), 3, 0x0000ff));
Node<String> pie = Chart.pie(data);
~~~

### Ring chart

![Blue quarter and green remainder](./layout/ring.webp)

~~~java
var data = List.of(Chart.Entry.of(plain("A"), 1, 0xff0000),
                   Chart.Entry.of(plain("B"), 3, 0x0000ff));
Node<String> ring = Chart.ring(data);
~~~

Use one chart per example view. The chart lists values for lines with more than 30 points and pies or rings with more than 16 slices. Group small slices before drawing. Hover over the legend for exact values near rounded boundaries. Narrow views and clients without the pack show text values.

## Empty data and out-of-range values

Empty bar charts, step bars, menus, tabs and radio groups show the `EMPTY` part, a dash (—) by default. An empty step bar has `current` set to −1. NaN and infinite progress also show `EMPTY`. Zero progress still shows the track.

![Dashes in place of empty tabs, radio options, steps and bars](./layout/empty.webp)

Date cursors, finite progress, steps, steppers and quantity bars clamp to the nearest valid value. Charts treat nonfinite values, negative bars and negative slices as zero. Lines retain negative values. Tabs wrap in narrow spaces.

When the range is too large for `quantityBar`, the framework uses a stepper. It keeps `key`, `hint` and the `LABEL` style. The button key suffixes change to `DECREASE` and `INCREASE`. The stepper has no equivalents for `CELL`, `NUMBER` or `TRACK`.

When space is limited, these components switch to lists.

- Step bars keep `STEP` and `LABEL` and omit `TRACK`.
- Bar charts keep `LABEL` and `VALUE` and omit `TRACK` and `BAR`.
- Line charts keep `LEGEND` and `LABEL` and omit `PLOT` and `MARKER`.

The following still cause errors.

- A required argument is `null`, an explicit key is blank, or a tree ID is blank or duplicated.
- Page capacity is zero or negative, bounds are reversed, a color, size or pixel matrix is invalid, or a table has no columns or a row of the wrong length.
- Fixed columns or a custom layout do not fit, a nonempty menu lacks an open action, a menu lacks `dismiss` at build time, or a property does not apply to the shape.
- A component uses an undeclared capability or an invalid part, or a callback returns `null` or throws.


## Part reference

Each component below supports `style`, `render` and `layout`. The last column describes `items`. [Part methods](./layout-custom) preserve the component type. `ToggleState` for toggles, `ControlState` for other controls and `ItemState` for data components implement `PartState`. Read `selected()`, `enabled()`, `clickable()` and `index()` on any of them. Indices start at zero and are −1 outside a collection. `ItemState.index()` gives the position in the collection. For table cells, read `column()` for the column number.

| Component | Enum | Parts | `items` |
|---|---|---|---|
| `Card` | `CardPart` | BODY, TITLE, DESCRIPTION, CONTENT, FOOTER | Unsupported |
| `Badge` | `BadgePart` | BODY, LABEL | Unsupported |
| `Separator` | `SeparatorPart` | LINE, LABEL | Unsupported |
| `Alert` | `AlertPart` | BODY, ICON, TITLE, DESCRIPTION, ACTION | Unsupported |
| `EmptyState` | `EmptyStatePart` | BODY, ICON, TITLE, DESCRIPTION, ACTION | Unsupported |
| `Accordion` | `AccordionPart` | HEADER, MARKER, LABEL, CONTENT | Sections |
| `ButtonGroup` | `ButtonGroupPart` | BUTTON, LABEL | Buttons |
| `button` | `ButtonPart` | BODY, LABEL | Unsupported |
| `tabs` | `TabPart` | BODY, LABEL, EMPTY | Tabs |
| `pages` | `PagePart` | PREVIOUS, COUNTER, NEXT | Unsupported |
| `stepper` | `StepperPart` | LABEL, DECREASE, VALUE, INCREASE | Unsupported |
| `quantityBar` | `QuantityPart` | LABEL, CELL, NUMBER, TRACK | Cells |
| `toggle` | `TogglePart` | TRACK, THUMB, LABEL | Unsupported |
| `checkbox` | `CheckboxPart` | MARK, LABEL | Unsupported |
| `radio` | `RadioPart` | BODY, MARK, LABEL, EMPTY | Options |
| `SelectCard` | `SelectCardPart` | CARD, LEADING, LABEL, DETAIL, TRAILING | Cards in list only |
| `PopupMenu` | `PopupMenuPart` | TRIGGER, LABEL, MARKER, PANEL, OPTION, EMPTY | Options |
| `Tooltip` | `TooltipPart` | CONTENT | Unsupported |
| `TreeList` | `TreeListPart` | ROW, SELECTION, EXPANDER, LABEL | Visible rows |
| `DatePicker` | `DatePickerPart` | PREVIOUS, TITLE, NEXT, WEEKDAY, DAY | Days |
| `Table` | `TablePart` | HEADER, ROW, CELL, EMPTY | Data rows |
| `ProgressBar` | `ProgressBarPart` | TRACK, FILL, EMPTY | Unsupported |
| `StepBar` | `StepBarPart` | TRACK, LABEL, STEP, EMPTY | Steps |
| `BarChart` | `BarChartPart` | LABEL, VALUE, TRACK, BAR, EMPTY | Bars |
| `Chart` | `ChartPart` | PLOT, LEGEND, MARKER, LABEL, EMPTY | Legend entries |
| `Spinner` | `SpinnerPart` | INDICATOR | Unsupported |
| `Skeleton` | `SkeletonPart` | SHIMMER | Unsupported |

Calling `items` without repeated items throws `IllegalArgumentException`. The table includes parts across states. For example, `get` cannot retrieve `SelectCardPart.DETAIL` on a card without details. Configure `Canvas`, `PixelArt`, `Shape` and images through constructors or builders. Wrap them in `Node.box` or `Node.target` for a border or a click area.

Style each `SelectCard` before passing it to `PopupMenu.builder`. Use `table.items(TablePart.CELL, …)` for cells and `picker.items(DatePickerPart.WEEKDAY, …)` for weekdays. Set line thickness with `Chart.lineWidth` and ring hole size with `Chart.innerDiameter`.

For [forms](./layout-forms), `FormPart` includes LABEL, INPUT, TRACK, THUMB, TOGGLE, CHOICE and SUBMIT with `FormPart.State`. `LayoutPart` includes TITLE, LEAVE and PLATE with `LayoutPart.State`. Read the page title with `title()`. Both support `style` and `render` except that THUMB and PLATE only support `style`.
