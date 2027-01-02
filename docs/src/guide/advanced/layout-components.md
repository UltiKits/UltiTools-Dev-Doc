# Components {#component-reference}

This page lists the components that come with [component pages](./layout-pages), with an example of each. Put them in `root(...)` and combine them with [rows, columns and grids](./layout-guide).

A component only shows the values you pass to it and does not change by itself. After a click, store the new value in the state, and the page is built again. See [a first page](./layout-pages#first-page).

## Overview {#lookup}

| What you want to do | Components |
|---|---|
| Arrange content | [`Card`](#card), [`Badge`](#badge), [`Separator`](#separator), [text](#labels), [pixel art](#pixel-art), [images](./layout-images) |
| Explain a situation | [`Alert`](#alert), [`EmptyState`](#emptystate), [`Tooltip`](#tooltip), [loading indicators](./layout-images#loading-indicators-and-fades) |
| Click and adjust | [Buttons](#buttons), [switches, steppers and more](#controls), [`ButtonGroup`](#buttongroup) |
| Choose | [`SelectCard`](#selection-cards), [`PopupMenu`](#dropdown-menu), [`DatePicker`](#date-picker) |
| Open and close sections | [`Accordion`](#accordion), [`TreeList`](#tree-list) |
| Show data | [`Table`](#table), [progress, steps and bar charts](#progress-bar), [`Chart`](#charts) |
| Enter text and numbers | [Forms](./layout-forms) |

There is no scroll area, no filtering while typing and no right-click menu. Use pages for long lists. For a search, let the player submit the words first and then show the results.

## Content and actions {#content-actions}

### Card

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#card

![A trip card with the lines Ferry, Pier 2 and 09:00](./layout/trip-card.webp)

Buttons go in the `footer`. When space is short, `compact()` <Badge type="info" text="7.16+" /> makes the margins smaller. To make the whole card clickable, use a [selection card](#selection-cards).

### Badge

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#badge

![A Ready badge with a green border to the right of Ferry](./layout/badge.webp)

### Separator

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#separator

![Today, centred between two lines in a timetable](./layout/separator.webp)

In a row, wrap it in `Node.fill(...)`, or it has no width. For a vertical line, use `Separator.vertical(height)`.

### Alert

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#alert

![Departure delayed in an orange border, with a Details button below](./layout/alert.webp)

### EmptyState

When a list is empty, tell the player what to do next:

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#empty

![No bookings, with a Book a trip button centred below](./layout/empty-state.webp)

### Accordion

A click on a title opens its section, and another click closes it. The state is the set of open IDs:

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#accordion

![The pier section is open, its arrow points down and the gate is shown below](./layout/accordion-open.webp)

- The ID in `GroupItem.of(id, label, action)` must be unique on the page. With `null` as the action, the title cannot be clicked.
- Only one section can be open by default. To allow several, call `multiple()` first.
- Open content counts towards the page height. If it does not fit, the whole page becomes a plain dialog. Check the page with everything open.

### ButtonGroup

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#group

![List is selected on the left, Grid on the right is not](./layout/button-group.webp)

To allow several choices, the state is a set of IDs. `views.multiple(selected).toggle(clickedId)` gives you the new set.

## Buttons and controls {#buttons-and-controls}

### Buttons {#buttons}

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#buttons

![A main button filled with teal](./layout/primary.webp)

The third argument is the purpose: `PRIMARY` (main action), `SUCCESS`, `WARNING`, `DANGER` (dangerous action) or `INFO`. With `null` as the action, a button cannot be clicked. This also works for the controls below.

### Switches, steppers and options {#controls}

The last argument turns the new value into an action:

| Control | Code and look |
|---|---|
| Tabs | `Controls.tabs(names, 0, i -> ...)`<br>![The Oak tab is selected, Pine is to its right](./layout/tabs.webp) |
| Pagination | `Controls.pages(1, 5, page -> ...)`<br>![Page 3 of 7](./layout/pages.webp) |
| Stepper | `Controls.stepper(label, 2, 1, 5, n -> ...)`<br>![An amount of 3 between minus and plus](./layout/stepper.webp) |
| Quantity bar | `Controls.quantityBar(label, 2, 1, 5, n -> ...)`<br>![A quantity of 3 out of 7](./layout/quantity.webp) |
| Switch | `Controls.toggle(label, true, on -> ...)`<br>![The Gift switch is on](./layout/toggle.webp) |
| Checkbox | `Controls.checkbox(label, false, on -> ...)`<br>![A check mark in the box next to Gift](./layout/checkbox.webp) |
| Radio buttons | `Controls.radio(names, 1, i -> ...)`<br>![The dot in the ring next to Oak shows that it is selected](./layout/radio.webp) |

- The three numbers of a stepper and a quantity bar are the current value, the minimum and the maximum.
- Tabs and radio buttons count from 0, and -1 means that nothing is selected. Pagination counts from 1.
- The selected option, and steps beyond the limits, cannot be clicked.
- As of v7.19.0, players without the resource pack do not see a page step that leads nowhere, such as "Previous" on the first page. It stays if the page bar has a hint of its own.

## Choosing and menus {#cards-menus-and-hints}

### Selection cards {#selection-cards}

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#select

![Cards for Oak and Pine](./layout/cards.webp)

`leading` and `trailing` put content at the sides of a card. If that content is clickable or has a tooltip, a click there does not select the card.

### Dropdown menu {#dropdown-menu}

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#menu

![An open menu with Oak and Pine](./layout/dropdown.webp)

- Your state decides whether the menu is open. Open it on `"open"`, and close it on `"close"` or after a choice.
- `dismiss` is required, or `build()` throws an exception. Set `openAction` too. Without it, a closed menu cannot be clicked, and an open menu throws an exception.
- A page can have only one open menu, and a form page can have none.
- For a button with three dots, add `.trigger(PopupMenu.Trigger.MORE)`.

### Tooltip {#tooltip}

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#tooltip

![Hovering over Gift shows View gift](./layout/tooltip.webp)

A tooltip can contain only text.

### Date picker {#date-picker}

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#date

![September 2 is selected](./layout/date.webp)

- The first action picks a date, and the second turns the page. Store the date on view and the picked date separately.
- When the page turns, store the whole date you receive, not only the month. A plain dialog shows only one week at a time.
- You pass in `today`. Calculate it in the time zone that your feature uses.

## Text and pixel graphics {#text-and-pixel-graphics}

### Labels {#labels}

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#text

![Two colours in one line, and a shortened label](./layout/label.webp)

One line can have several colours and bold text. Other formatting has no effect. `Overflow.ELLIPSIS` shows dots when the text does not fit, and the full text on hover.

### Pixel art {#pixel-art}

Each cell is one colour, and the second argument is the side length of a cell:

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#pixels

![A pixel portrait with orange hair and green eyes](./layout/pixels.webp)

The limit is 32 × 32 cells. A very complex picture can exceed 513 colour blocks and throw an exception. Make the picture smaller then.

Convert the colours when you read an image. Passing the result of `getRGB` directly throws an `IllegalArgumentException`:

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#image-pixels

## Data {#tables-and-progress}

### Tree list {#tree-list}

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#tree

![The arrow next to Oak points down because it is open, and the bar next to Pine shows that it is selected](./layout/tree.webp)

Each entry needs its own ID. The second argument of `TreeList.of` is the number of lines on a page, and `pageCount()` gives the number of pages. Each line is 14 pixels high.

### Table {#table}

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#table

![Oak is selected, with 2 and 4 trips](./layout/table.webp)

`fixed` is a fixed width, and `weighted` shares the remaining width. The last two arguments of a row are its action and whether it is selected.

### Progress, steps and bar charts {#progress-bar}

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#progress

![Confirm is the current one of the steps Choose, Confirm and Done](./layout/steps.webp)

`0.25` is shown as 25%. Steps count from 0, so the current step in the example is Pay.

### Charts {#charts}

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#charts

| Chart | Look |
|---|---|
| Line chart | ![A line through three points that rises and then falls](./layout/line.webp){style="min-width:150px"} |
| Pie chart | ![A pie chart that is one quarter blue and the rest green](./layout/pie.webp){style="min-width:150px"} |
| Ring chart | ![A ring chart that is one quarter blue and the rest green](./layout/ring.webp){style="min-width:150px"} |

With more than 30 points in a line chart, or more than 16 entries in a pie or ring chart, the values are listed instead. Combine the data first.

Without data, these components show a short dash. See [empty data and values out of range](./layout-parts#empty).

## Where old links lead {#moved}

When you follow an old link, the page moves you to the new place by itself. If it does not, use this table:

| Old section | Where it is now |
|---|---|
| GroupItem | [Accordion](#accordion){#groupitem .moved-anchor} |
| Tabs | [Switches, steppers and options](#controls){#tabs .moved-anchor} |
| Pagination | [Switches, steppers and options](#controls){#pagination .moved-anchor} |
| Stepper | [Switches, steppers and options](#controls){#stepper .moved-anchor} |
| Quantity bar | [Switches, steppers and options](#controls){#quantity-bar .moved-anchor} |
| Switch | [Switches, steppers and options](#controls){#switch .moved-anchor} |
| Checkbox | [Switches, steppers and options](#controls){#checkbox .moved-anchor} |
| Radio buttons | [Switches, steppers and options](#controls){#radio-buttons .moved-anchor} |
| Disabled controls | [Buttons](#buttons){#disabled-controls .moved-anchor} |
| Ellipsis menu | [Dropdown menu](#dropdown-menu){#ellipsis-menu .moved-anchor} |
| Item icons | [Item icons](./layout-guide#item-icons){#item-icons .moved-anchor} |
| Trees and dates | [Tree list](#tree-list){#trees-and-dates .moved-anchor} |
| Step bar | [Progress, steps and bar charts](#progress-bar){#step-bar .moved-anchor} |
| Bar chart | [Progress, steps and bar charts](#progress-bar){#bar-chart .moved-anchor} |
| Line chart | [Charts](#charts){#line-chart .moved-anchor} |
| Pie chart | [Charts](#charts){#pie-chart .moved-anchor} |
| Ring chart | [Charts](#charts){#ring-chart .moved-anchor} |
| Empty data and out-of-range values | [Empty data and values out of range](./layout-parts#empty){#empty-data-and-out-of-range-values .moved-anchor} |
| Part reference | [Parts](./layout-parts#parts){#part-reference .moved-anchor} |
