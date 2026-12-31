# Page layout

[Component pages](./layout-pages) are experimental since 7.15.0 and may change. The measurements below use interface pixels. Changing the GUI scale changes the number of screen pixels per unit.

## Panel dimensions

The diagrams use a collection page to show the bounds and spacing of each region.

![Panel, title, card grid, pager and preview](./layout/boxes.webp)

The framework fixes panel width at 308 pixels, including margins. On ordinary pages, both `PANEL` and `FULL` provide 288 × 162 pixels for content. The title uses 10 pixels plus a gap of 4, leaving 148 for the body and footer. Allow 4 between them. Use `noTitle()` to recover all 162 pixels while retaining the plain dialog title. For a narrower design, put a fixed-width box inside the page.

A [form](./layout-forms) can scroll through up to 540 pixels of content, including its heading and fields.

![Eighteen text lines with a four-line card pitch](./layout/lines.webp)

The client draws 18 lines of 9 pixels. A 32-pixel card and a gap of 4 put the next card exactly four lines lower. For heads and 8-pixel icons, make the distance between row starts a multiple of 9 to keep them aligned. Eligible static item icons at size 16 do not need this adjustment.

### Item icons {#item-icons}

As of v7.15.2, if an item has no matching flat texture, the panel first looks for a texture from its model, such as the first frame of a clock or the front of a furnace. These choices produce no warning. Air stays blank.

Since 7.16.0, use `Node.icon16(UiIcon.item(material))` for a full 16-pixel icon or `Node.icon8(UiIcon.item(material))` for an 8-pixel slot. These experimental helpers may change. The integer overload still works. The larger icons use client textures such as a resting crossbow, or artwork for models such as chests, shields, beds and banners. A player head item shows a generic face. Use `UiIcon.head(uuid)` for a player portrait. The portrait stays 8 pixels wide and centered even in `Node.icon16`. The server does not fetch skins.

![Full-size items on light and dark panels](./layout/items-716.webp)

At 8 pixels a chest can use a chest minecart, a banner uses matching wool and a player head item uses a leather helmet. The last resort is a barrier. The server logs `Using substitute sprite` once per affected material per run. Keep the label meaningful in plain dialogs, which omit icons.

## Automatic layout

These examples reproduce the bounds of the collection cards. Use this helper in the same class. The diagram shows custom badges inside the cards. Here a plain label takes their place.

~~~java
static Node<String> card(String name) {
    return box(Style.builder().width(82).height(32)
        .fill(0xffffff).border(0xbdd3ea).build(), text(plain(name)));
}
~~~

### Row

Without an explicit width, components in a row fit their content. In a column they stretch to the available width. Use a two-column grid for equal widths.

![Voyage panel with a narrow Back button and a wider Book the next ferry button](./layout/row-natural.webp)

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
    Node.space(114, 130));
~~~

### Equal heights and line alignment

`STRETCH` stretches automatically sized boxes to the row height within their limits. Fixed sizes stay fixed. The two boxes share the remaining width in a 2 to 1 ratio. `textAlign` centers each line independently and `maxLines` limits the text to two lines.

~~~java
var style = Style.builder().padding(4).fill(0xeef4ff).textColor(0x132238)
    .textAlign(Alignment.CENTER).maxLines(2).build();
var left = Node.box(style, Node.<String>text(plain("North station and harbor")));
var right = Node.box(style, Node.<String>text(plain("East")));
var cards = Node.row(4, Node.fill(left).weight(2), Node.fill(right))
    .crossAxis(Alignment.STRETCH);
~~~

### Alignment

![A 16-pixel star with 49 pixels on each side](./layout/center.webp)

~~~java
Node<String> preview = Canvas.<String>builder(114, 130)
    .at(0, 23, box(Style.builder().width(114).height(16).build(),
        Node.align(Alignment.CENTER, Alignment.CENTER,
            Node.icon(UiIcon.item(org.bukkit.Material.NETHER_STAR), 16))))
    .build();
~~~

## Canvas coordinates

![Origin at the top left of the body, x to the right and y down](./layout/canvas-coordinates.webp)

The grid lines are 18 units apart. Each `at` places the top left of a child. An oversized child causes a layout error with its path and required and available space.

~~~java
Node<String> body = Canvas.<String>builder(288, 148)
    .at(0, 18, card("A")).at(86, 18, card("B"))
    .at(174, 18, Node.space(114, 130)).build();
~~~

![Oak label and blue circle](./layout/canvas.webp)

For overlapping graphics, add the foreground last and start it on the same text line as the background or lower. The client draws higher lines first, so a tall foreground starting higher can end up behind the background.

## Click areas and overlays

![Green points hit the card, the red point falls in the gap](./layout/target.webp)

Wrap the entire card in a target so the blank area beside the label also responds. The points near the top left and bottom right are inside the card. The point in the gap to the right does not trigger the action.

~~~java
Node<String> pick = Node.target(plain("A"), "select", card("A")).key("a");
~~~

![Overlay diagram with an option over a card and a dismissal area outside](./layout/overlay.webp)

Only the anchor takes up space. The popup opens below it if possible, otherwise above. Its options receive clicks first. An outside click dismisses it without selecting the underlying card. On pages 154–162 pixels high, a strip of 1–7 pixels left above the popup ignores clicks. Other exposed areas still dismiss it. Use only one overlay per page and omit native inputs.

~~~java
Node<String> popup = Node.overlay(card("A"),
    Node.target(plain("Option"), "pick", card("Option")).key("pick"),
    plain("Close"), "close");
~~~
