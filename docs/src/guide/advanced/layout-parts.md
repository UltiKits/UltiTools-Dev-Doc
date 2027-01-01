# Parts and Limits

This is the lookup page for [component pages](./layout-pages): the names of the parts, and the limits of size and number. See [components](./layout-components) and [custom components](./layout-custom) for how to use them.

## Parts {#parts}

The first argument of `style` and `render` is a name from this table. The `items` column says what `items` arranges. Calling `items` on a component without any throws an `IllegalArgumentException`.

| Component | Enum | Parts | `items` |
|---|---|---|---|
| `Card` | `CardPart` | BODY, TITLE, DESCRIPTION, CONTENT, FOOTER | None |
| `Badge` | `BadgePart` | BODY, LABEL | None |
| `Separator` | `SeparatorPart` | LINE, LABEL | None |
| `Alert` | `AlertPart` | BODY, ICON, TITLE, DESCRIPTION, ACTION | None |
| `EmptyState` | `EmptyStatePart` | BODY, ICON, TITLE, DESCRIPTION, ACTION | None |
| `Accordion` | `AccordionPart` | HEADER, MARKER, LABEL, CONTENT | Sections |
| `ButtonGroup` | `ButtonGroupPart` | BUTTON, LABEL | Buttons |
| `button` | `ButtonPart` | BODY, LABEL | None |
| `tabs` | `TabPart` | BODY, LABEL, EMPTY | Tabs |
| `pages` | `PagePart` | PREVIOUS, COUNTER, NEXT | None |
| `stepper` | `StepperPart` | LABEL, DECREASE, VALUE, INCREASE | None |
| `quantityBar` | `QuantityPart` | LABEL, CELL, NUMBER, TRACK | Cells |
| `toggle` | `TogglePart` | TRACK, THUMB, LABEL | None |
| `checkbox` | `CheckboxPart` | MARK, LABEL | None |
| `radio` | `RadioPart` | BODY, MARK, LABEL, EMPTY | Options |
| `SelectCard` | `SelectCardPart` | CARD, LEADING, LABEL, DETAIL, TRAILING | Cards, only for `list` |
| `PopupMenu` | `PopupMenuPart` | TRIGGER, LABEL, MARKER, PANEL, OPTION, EMPTY | Menu options |
| `Tooltip` | `TooltipPart` | CONTENT | None |
| `TreeList` | `TreeListPart` | ROW, SELECTION, EXPANDER, LABEL | Visible rows |
| `DatePicker` | `DatePickerPart` | PREVIOUS, TITLE, NEXT, WEEKDAY, DAY | Dates |
| `Table` | `TablePart` | HEADER, ROW, CELL, EMPTY | Data rows |
| `ProgressBar` | `ProgressBarPart` | TRACK, FILL, EMPTY | None |
| `StepBar` | `StepBarPart` | TRACK, LABEL, STEP, EMPTY | Steps |
| `BarChart` | `BarChartPart` | LABEL, VALUE, TRACK, BAR, EMPTY | Entries |
| `Chart` | `ChartPart` | PLOT, LEGEND, MARKER, LABEL, EMPTY | Legend entries |
| `Spinner` | `SpinnerPart` | INDICATOR | None |
| `Skeleton` | `SkeletonPart` | SHIMMER | None |
| [Form](./layout-forms) | `FormPart` | LABEL, INPUT, TRACK, THUMB, TOGGLE, CHOICE, SUBMIT | None |
| Page | `LayoutPart` | TITLE, LEAVE, PLATE | None |

- Every `state` has `selected()`, `enabled()`, `clickable()` and `index()`. `index()` starts at 0 and is -1 outside a list.
- A switch has `state.on()`, a table has `state.column()`, and `LayoutPart.State` has the page title in `title()`.
- A button has its purpose in `state.tone()`. Use it to style dangerous buttons, not `index()`, because Yes and No can change places.
- A single `SelectCard` without a detail text has no `DETAIL` part, and setting it is an error. When you set it on a list, cards without the part are skipped.
- `THUMB` of a form and `PLATE` support only `style`.
- Arrange the cells with `table.items(TablePart.CELL, ...)` and the weekdays with `picker.items(DatePickerPart.WEEKDAY, ...)`.
- `Chart.lineWidth` is the width of a line, and `Chart.innerDiameter` the inner size of a ring.

### Colours of marks {#marks}

The marks are `CheckboxPart.MARK`, `RadioPart.MARK`, `TreeListPart.SELECTION`, `TreeListPart.EXPANDER` and `AccordionPart.MARKER`.

| Setting | What it changes |
|---|---|
| `textColor` | The check mark, dot, bar or arrow |
| `border` | The frame |
| `fill` | The background |
| `textAlign` | Left or right when there is extra width, with `START` or `END` |

- Marks follow the text colour of `RadioPart.BODY`, `TreeListPart.ROW` and `AccordionPart.HEADER`, but not that of `LABEL`.
- `bold` and `fontSize` have no effect on marks.

## Page size {#page-size}

| Content | Limit | Beyond it |
|---|---|---|
| Height of a page | 148 pixels, or 162 with `noTitle()` | A plain dialog is shown |
| Height of a form page down to its last field | 540 pixels, with a header of up to 162 | A plain dialog is shown |
| Data of a component page | 256 KiB, with one warning above 160 KiB | A plain dialog is shown |
| Data of a form page | 512 KiB | A plain dialog is shown |
| One text | 65,535 bytes | The dialog is not shown |

Texts, tooltips, shapes and options make up most of the data. For example, 32 radio buttons with tooltips can exceed 256 KiB. The log then gives the size and the name of the module or plugin. A form shown with `ui.show(player, form)` is logged only at the `FINE` level.

To make a page smaller, split the options over several pages or use fewer tooltips and shapes.

## Conditions for rapid clicks {#clicks}

In the first 0.3 seconds of a new page, a click counts only when all of these are true:

- The action finished at once, without waiting.
- The button has a key that is unique on the page and the same on both pages.
- The position and size of the button did not change.
- Both pages have the same number of lines, or neither has an input and both have at most 13 lines. A line is 9 pixels high.

The extra buttons of a form page queue up to 64 clicks and handle one per tick. When an action has to wait, the queued clicks are dropped.

## Form sizes {#forms}

| Content | Height (pixels) |
|---|---|
| Title | 14 |
| Each line of text in the header | 8, with 2 between texts |
| Space for the error message | At least 16. Reserved when the form has checks or an input with several lines |
| Toggle, slider, single choice | 20 |
| Input with one line | 33, including its label |
| Input with 2 or 3 lines | 51 |
| Input with 4 or more lines | 69 |
| Between fields, and between the header and the first field | 10 |

The height of the header is rounded up to a multiple of 9 and is at least 18.

| Part | Width × height |
|---|---|
| Toggle, single choice | 278 × 20 |
| Submit button | 108 × 15 |
| Leave button | 108 × 20 |
| Extra button | 278 × 15 |

- An input can only be 106, 194 or 282 wide, and a slider 110, 178 or 266.
- Input text has 8 possible colours and slider handles have 4. The framework uses the closest one.
- A form page has no `footer` and cannot fade in. Put explanations in `header` and actions in `below`.
- In a wide slider, the value can overlap the handle at first.

## Sizes of shapes {#shapes}

| Shape | Range (pixels) |
|---|---|
| Rectangle, polyline | 1 to 288 wide, 1 to 162 high |
| Line width of a polyline | 1 to 162, with at least two points |
| Check mark, arrow | Side of 4 to 162. An arrow turns in steps of 90 degrees |
| Circle, ring, sector | Diameter of 1 to 162 |
| Inner diameter of a ring | 0 to the outer diameter minus 1 |
| Angles | Start from 0 to 359, sweep from 1 to 360 |
| Turning ring `spinner` | Side of 8 to 162 |
| Placeholder bar `shimmer` | 8 to 288 wide, 8 to 162 high |

Outside the range, an exception tells you what is allowed. Without the controls pack, a `spinner` is always drawn at 8 × 8 and still takes up its full space.

## Limits of images {#images}

| Content | Limit |
|---|---|
| Number of images | 32 |
| Image on a page | 288 × 162 |
| Background image | 1024 × 1024 |
| Pixels of all images | 450,000 |
| One PNG, and the generated ZIP | 2,000,000 bytes each |
| All PNG files | 4,000,000 bytes |

A file name without its extension has at most 48 characters, with only lowercase letters, digits, `_` and `-`. Images are also cut into small tiles. Too many tiles are an error as well, and the log has the exact numbers.

## Empty data and values out of range {#empty}

Without data, bar charts, step bars, menus, tabs and radio buttons show their `EMPTY` part, which is a short dash by default. Progress does the same for `NaN` and infinity.

![Tabs, radio buttons, a step bar and a bar chart without data, each with a short dash](./layout/empty.webp)

| Case | Result |
|---|---|
| Date, progress, step, stepper or quantity bar out of range | The nearest valid value is used |
| Invalid numbers in a chart, or negative bars and sectors | Treated as 0. Lines can be negative |
| A quantity bar with a very large range | Becomes a stepper that keeps only the `LABEL` style. The key suffixes become `DECREASE` and `INCREASE` |
| A step bar, bar chart or line chart that does not fit | Becomes a list without the graphic parts |
| An 8-pixel icon that is not aligned with a text line | Moves by up to 4 pixels. Change the gap or use a 16-pixel icon |

## Fixed texts on a page {#labels}

Texts such as "Previous", "Next" and "Leave" come from the message catalogue of the framework. To change them only on your own page, use `labels`:

```java
page.labels(UiPage.Labels.DEFAULT
        .withLeave(plain("Exit"))
        .withNext(plain("More")))
```

Server owners can change them for the whole server. See [messages and languages](../essentials/messages).
