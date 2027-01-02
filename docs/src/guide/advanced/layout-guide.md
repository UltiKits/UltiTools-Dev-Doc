# Page Layout

This page explains how to put things where you want them. All sizes are in interface pixels and do not change with the player's GUI scale. If this is your first component page, start with [a first page](./layout-pages).

## Panel dimensions {#panel-dimensions}

![Sizes of the panel, title band, card grid, page controls and preview card](./layout/boxes.webp)

- The content area is 288 wide and 162 high. The title takes 14, which leaves 148. With `noTitle()` you can use all 162.
- The width of the panel cannot change. For a narrower page, put a box with a fixed width inside.
- A [form page](./layout-forms) can scroll and may be up to 540 high.

![18 text lines. Two neighbouring card rows start 4 lines apart](./layout/lines.webp)

The client draws in lines that are 9 high. Player heads and 8-pixel icons line up only when two rows start a multiple of 9 apart. In the picture, a card of 32 plus a gap of 4 is exactly 4 lines.

### Item icons {#item-icons}

<Badge type="info" text="7.16+" /> `Node.icon16(UiIcon.item(material))` shows an item icon of 16 pixels, and `Node.icon8(...)` one of 8 pixels. For a player's head, use `UiIcon.head(uuid)`, which is always 8 pixels.

![16-pixel item icons on a light and a dark panel](./layout/items-716.webp)

Some items have no small icon and get another picture instead. The log then shows `Using substitute sprite`. Use `icon16` for them. The 28 items that are new in Minecraft 26.4 have no 16-pixel icon either. On servers before 1.21.9, item icons and heads are left out. Plain dialogs show no icons, so say what matters in words.

## Automatic layout {#automatic-layout}

The examples below use this small method to make a card:

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Arrange.java#card

### Rows and columns {#row}

The first argument is the gap:

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Arrange.java#row

![A voyage panel with a narrow Back button and a wider button to book the next ferry](./layout/row-natural.webp)

Without a width, content in a row is as wide as it needs to be, and content in a column takes the full width. For two buttons of the same width, use a grid with two columns.

### Grid {#grid}

![A grid of width 168 split into two equal columns](./layout/grid.webp)

The arguments are the number of columns, the gap and the content. All columns are equally wide:

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Arrange.java#grid

### Remaining space {#remaining-space}

`Node.fill` takes the remaining width, or the remaining height in a column:

![The right column has a fixed width and the left one takes the remaining 168 pixels](./layout/fill.webp)

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Arrange.java#fill

`Node.flexible` also gets a share of the remaining space, but it is only as large as its content:

![fill takes up 86 pixels, flexible only 24](./layout/flex.webp)

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Arrange.java#flexible

### Equal heights and line alignment {#equal-heights-and-line-alignment}

`crossAxis(Alignment.STRETCH)` makes the boxes of a row equally high, except those with a fixed height. `weight(2)` gives the left box two shares. `textAlign` centres each line of text, and `maxLines` limits the number of lines:

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Arrange.java#stretch

### Centring {#alignment}

The two arguments are the horizontal and the vertical direction:

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Arrange.java#center

## Canvas coordinates {#canvas-coordinates}

To set positions yourself, use a `Canvas`. The top left corner is the origin, x goes right and y goes down:

![The origin is the top left corner of the body, x goes right and y goes down](./layout/canvas-coordinates.webp)

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Arrange.java#canvas

When something does not fit, you get an error that names the content, the space it needs and the space that is left.

When shapes overlap, add the front shape last and do not let it start higher than the one behind it. Otherwise the overlapping part is covered, without an error.

## Click areas and overlays {#click-areas-and-overlays}

`Node.target` makes a whole area clickable, including the empty space next to the text:

![The green dots are inside the card, the red dot is in the gap](./layout/target.webp)

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Arrange.java#target

`Node.overlay` opens a layer next to some content:

![An overlay whose option covers the card below, with a closing area around it](./layout/overlay.webp)

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Arrange.java#overlay

- It opens downwards if there is room, and upwards otherwise.
- A click outside the overlay gives the last argument, here `"close"`, and does not hit the content below.
- A page can have only one overlay, and a form page can have none.

For a dropdown menu, there is a ready-made [component](./layout-components#dropdown-menu).

## Where old links lead {#moved}

When you follow an old link, the page moves you to the new place by itself. If it does not, use this table:

| Old section | Where it is now |
|---|---|
| Column | [Rows and columns](#row){#column .moved-anchor} |
