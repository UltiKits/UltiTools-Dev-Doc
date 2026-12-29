# Page layout

[Component pages](./layout-pages) are experimental since 7.15.0 and may change. The measurements below use interface pixels. Changing the GUI scale changes the number of screen pixels per unit.

## Panel dimensions

![Panel, title, card grid, pager and preview](./layout/boxes.webp)

The default light panel has 288 × 162 pixels of content. A single title line uses 10 pixels plus a gap of 4. The body and optional footer share 148 pixels. Allow another 4 between the body and footer. With `Layout.Appearance.FULL`, the title sits outside the 162 pixels.

![Eighteen text lines with a four-line card pitch](./layout/lines.webp)

The client draws 18 lines of 9 pixels. A 32-pixel card and a gap of 4 put the next card exactly four lines lower. For heads and 8-pixel icons, make the distance between row starts a multiple of 9 to keep them aligned. Eligible static item icons at size 16 do not need this adjustment.

## Automatic layout

These examples reproduce the bounds of the collection cards. Use this helper in the same class. The screenshot shows custom badges inside the cards. Here a plain label takes their place.

~~~java
static Node<String> card(String name) {
    return box(Style.builder().width(82).height(32)
        .fill(0xffffff).border(0xbdd3ea).build(), text(plain(name)));
}
~~~

### Row

![Two cards separated by 4 pixels](./layout/row.webp)

~~~java
Node<String> pair = row(4, card("A"), card("B"));
~~~

### Column

![A column 68 pixels high](./layout/column.webp)

~~~java
Node<String> pair = column(4, card("A"), card("C"));
~~~

### Grid

![Two equal columns in 168 pixels](./layout/grid.webp)

Constrain the width to 168. The grid divides the space left after gaps equally between columns.

~~~java
Node<String> cards = box(Style.builder().width(168).build(),
    grid(2, 4, card("A"), card("B"), card("C"), card("D")));
~~~

### Remaining space

![Left column fills 168 pixels beside a fixed preview](./layout/fill.webp)

In a row, `fill` shares the remaining width. In a column it shares the remaining height. The preview reserves 114 pixels and the gap takes 6.

~~~java
Node<String> body = row(6,
    Node.fill(grid(2, 4, card("A"), card("B"), card("C"),
        card("D"), card("E"), card("F"))),
    new Space<>(114, 130));
~~~

### Alignment

![A 16-pixel star with 49 pixels on each side](./layout/center.webp)

~~~java
Node<String> preview = Canvas.<String>builder(114, 130)
    .at(0, 23, box(Style.builder().width(114).height(16).build(),
        new Align<>(Alignment.CENTER, Alignment.CENTER,
            new Icon<>(UiIcon.item(org.bukkit.Material.NETHER_STAR), 16))))
    .build();
~~~

## Canvas coordinates

![Origin at the top left of the body, x to the right and y down](./layout/canvas-coordinates.webp)

The grid lines are 18 units apart. Each `at` places the top left of a child. An oversized child causes a layout error with its path and required and available space.

~~~java
Node<String> body = Canvas.<String>builder(288, 148)
    .at(0, 18, card("A")).at(86, 18, card("B"))
    .at(174, 18, new Space<>(114, 130)).build();
~~~

![Oak label and blue circle](./layout/canvas.webp)

For overlapping graphics, add the foreground last and start it on the same text line as the background or lower. The client draws higher lines first, so a tall foreground starting higher can end up behind the background.

## Click areas and overlays

![Green points hit the card, the red point falls in the gap](./layout/target.webp)

Wrap the entire card in a target so the blank area beside the label also responds. The points near the top left and bottom right are inside the card. The point in the gap to the right does not trigger the action.

~~~java
Node<String> pick = new Target<>(plain("A"), "select", null, "a", card("A"));
~~~

![Overlay diagram with an option over a card and a dismissal area outside](./layout/overlay.webp)

Only the anchor takes up space. The popup opens below it if possible, otherwise above. Its options receive clicks first. An outside click dismisses it without selecting the underlying card. On pages 154–162 pixels high, a strip of 1–7 pixels left above the popup ignores clicks. Other exposed areas still dismiss it. Use only one overlay per page and omit native inputs.

~~~java
Node<String> popup = new Overlay<>(card("A"),
    new Target<>(plain("Option"), "pick", null, "pick", card("Option")),
    plain("Close"), "close");
~~~
