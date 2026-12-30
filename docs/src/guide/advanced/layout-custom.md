# Custom components

Use the [first page imports](./layout-pages). These APIs are available since 7.15.0 and may change. Modules and standalone Paper plugins use the same experimental API once they have a `UiService`. The following examples customize a music switch one part at a time.

## Parts and styles

A switch has a track, a thumb and a label. The default track measures 20 × 10. The 8 × 8 thumb has a one-pixel margin and moves to the right when on.

![TRACK, THUMB and LABEL on an enabled switch with a four-pixel gap before the label](./layout/parts.webp)

Pass a theme to the layout to give every switch on the page a square thumb. Set the track color of just the music switch according to its state.

~~~java
var theme = Theme.LIGHT.toBuilder()
    .style(TogglePart.THUMB, (s, state) -> s.radius(0)).build();
var music = Controls.toggle(plain("Music"), true, on -> on)
    .style(TogglePart.TRACK, (s, state) ->
        s.radius(0).fill(state.on() ? 0xbb3247 : 0x64748b));
var page = Layout.<Boolean>builder(plain("Audio")).theme(theme).root(music).build();
~~~

![Music enabled with a red track](./layout/part-color.webp)

The framework applies the component defaults, then the theme, then the instance's `style`. Each change returns a new component. At a given level the last callback of each kind for a part wins. Measurement and drawing can invoke callbacks repeatedly. Update state in `UiPage.on`. Plain dialogs use the component's text version.

`Style.Builder` accepts `textColor`, `fontSize`, `bold`, dimensions and their limits, padding and margins per side, border color and width, individual corner radii and shadow offsets. Use `0xRRGGBB` for `fill`. The bands in `horizontalGradient` and `verticalGradient` can increase [page size](./layout-settings) on large surfaces.

Use `Theme.Builder.render` to replace a part on every matching component that uses this theme. This example shows On or Off after the original switch label. An instance renderer takes precedence over the theme renderer.

~~~java
var theme = Theme.LIGHT.toBuilder()
    .render(TogglePart.LABEL, c -> Node.row(3, c.content(),
        Node.text(plain(c.state().on() ? "On" : "Off"))))
    .build();
var page = Layout.<Boolean>builder(plain("Audio")).theme(theme)
    .root(Controls.toggle(plain("Music"), true, next -> next)).build();
~~~

Add actions on the component instance. Supply the complete text version with `plain` so players without the pack can reach them. The framework warns once per affected part if this alternative is missing.

~~~java
var port = SelectCard.of(plain("Port"), "open")
    .render(SelectCardPart.TRAILING, c -> Controls.button(plain("Map"), "map"))
    .plain(scope -> Node.column(2, Controls.button(plain("Port"), "open"),
        Controls.button(plain("Map"), "map")));
~~~

![Harbor on a gradient card with a blue outline and shadow](./layout/style.webp)

## Selection marks {#selection-marks}

To make both the dot and ring of a radio button red, set `textColor` and `border` together.

~~~java
var colors = Controls.radio(List.of(plain("Oak"), plain("Pine")), 0, i -> i)
    .style(RadioPart.MARK, (s, state) -> s.textColor(0xff0000).border(0xff0000));
~~~

On `CheckboxPart.MARK`, `RadioPart.MARK`, `TreeListPart.SELECTION`, `TreeListPart.EXPANDER` and `AccordionPart.MARKER`, `textColor` changes only the check, dot, bar or arrow. Use `border` for the outline and `fill` for the background. Clear `textColor` to restore the state default. A checked box uses the theme’s `surface` color for its check.

Radio, tree and accordion marks inherit custom text colors from `RadioPart.BODY`, `TreeListPart.ROW` and `AccordionPart.HEADER`, respectively. With the default parent text color, marks use the theme’s accent color when enabled and muted color when disabled. Changing the text color of `LABEL` alone leaves the mark unchanged. The panel pack alone draws marks in pixels.

Marks are centered inside the area left by `padding`. Where space permits, set `textAlign` to `START` or `END` to move the symbol horizontally. Use `render` to replace the graphic and `layout` to move the part. Default graphics reject `bold` and `fontSize`. Apply them to the label instead.

## Dialog themes {#window-theme}

`Choice`, `Confirm` and `Notice` share the same theme parts. This choice dialog sets the title, plate, buttons and exit button separately. The exit button applies the regular button style before `LEAVE`.

~~~java
var theme = Theme.DARK.toBuilder()
    .style(LayoutPart.TITLE, (s, st) -> s.textColor(0xffdf85))
    .style(LayoutPart.PLATE, (s, st) -> s.fill(0x192537))
    .style(ButtonPart.BODY, (s, st) -> s.fill(0x245691).textColor(0xffffff))
    .style(LayoutPart.LEAVE, (s, st) -> s.fill(0x374151).textColor(0xffffff))
    .build();
ui.show(player, Choice.<String>builder(plain("Delivery")).theme(theme)
    .option("collect", plain("Collect")).option("store", plain("Store")).build());
~~~

The plate supports only `style`. Fill and border colors cover the entire plate. Corner radii, shadows and custom border widths apply only to the title band. Vanilla handles scrolling, columns and clicks. Without the pack, the framework skips theme callbacks. If replacement content cannot be measured or fitted, or a callback fails, the framework uses a native dialog.

Notice, confirmation and choice dialogs have square title bands by default. With the controls pack, custom rounded title bands have smooth edges at GUI scales 1 through 4.

The same theme applies to `Choice`, `Confirm` and `Notice`, shown in that order.

![Harbor order review with Charge above Later and Return in the footer](./layout/window-choice.webp)

![Harbor order review with Charge and No side by side](./layout/window-confirm.webp)

![Harbor order review with a single Charge button](./layout/window-notice.webp)

## Content and arrangement

The same `render` rule applies to components, page titles and buttons, and to `Choice`, `Confirm` and `Notice`. The node from `ctx.content()` already has the part’s style. Return it directly or wrap it in a container to preserve that style. Returning a new node replaces the entire part. The framework does not reapply the part’s style. Even a fully replaced exit button retains a default background and border.

Here the thumb becomes a dark blue square only when the switch is on. The switch already reserves the thumb margin, so the replacement must fit inside 8 × 8 pixels.

~~~java
var music = Controls.toggle(plain("Music"), true, on -> on)
    .render(TogglePart.THUMB, c -> c.state().on()
        ? Node.box(Style.builder().width(8).height(8).fill(0x12294b).build(),
            Node.space(0, 0))
        : c.content());
~~~

![Enabled switch with a caption indicating the sound is on](./layout/part-content.webp)

Use `layout` within one item. Ask `get` only for parts present in that item and keep its outer styling with `wrapBody`. Use `items` for the group. Here the radio mark follows the label and each option has its own row.

~~~java
var ports = Controls.radio(List.of(plain("Lake"), plain("Bay")), 0, i -> i)
    .layout(c -> c.wrapBody(Node.row(2, c.get(RadioPart.LABEL), c.get(RadioPart.MARK))))
    .items((scope, options) -> Node.column(4, options));
~~~

![Music label above the enabled switch](./layout/part-layout.webp)

In a [row or column](./layout-guide), both `fill` and `flexible` share remaining space by weight. `fill` reserves its entire share. `flexible` takes the measured size of its child. The 100-pixel row below leaves 86 after the right square and gap. With 24 pixels of content, the square starts at x = 90 or x = 28.

![fill reserves 86 pixels and flexible takes 24](./layout/flex.webp)

~~~java
Node<String> bar = Shape.rectangle().width(24).height(10).fill(0x2165bf).build();
Node<String> mark = Shape.rectangle().size(10).fill(0xe08336).build();
var rows = Node.box(Style.builder().width(100).build(),
    Node.column(6, Node.row(4, Node.fill(bar), mark),
                   Node.row(4, Node.flexible(bar), mark)));
~~~

## A star rating from scratch

![Three gold stars and two gray stars with the panel visible around each point](./layout/rating.webp)

Built-in components use the same public node APIs. Implement `UiComponent<Integer>` and draw five stars in `build`. Each star has its own `Target`. Clicking the third sends 3 to the page. Plain dialogs use `buildPlain` for five numbered buttons. Put this code in a method that receives `ui` and `player`.

Use `PixelArt.TRANSPARENT` outside the star so the same mask works on any background. Each target still covers the entire square, including its transparent corners.

~~~java
record Stars(int score) implements UiComponent<Integer> {
    public Node<Integer> build(BuildScope scope) {
        var stars = new ArrayList<Node<Integer>>();
        String[] mask = {"000010000", "000111000", "000111000", "111111111",
            "011111110", "001111100", "001101100", "011000110", "010000010"};
        for (int i = 1; i <= 5; i++) {
            int ink = i <= score ? 0xeab443 : 0x9faec3;
            int[][] pixels = new int[9][9];
            for (int y = 0; y < 9; y++) {
                for (int x = 0; x < 9; x++) {
                    pixels[y][x] = mask[y].charAt(x) == '1' ? ink : PixelArt.TRANSPARENT;
                }
            }
            var name = plain(i + "/5");
            stars.add(Node.target(name, i, new PixelArt<>(pixels, 3, name)).hint(name).key("star" + i));
        }
        return Node.column(6, Node.row(4, stars), Node.text(plain(score + " / 5")));
    }
    public Node<Integer> buildPlain(BuildScope scope) {
        var choices = new ArrayList<Node<Integer>>();
        for (int i = 1; i <= 5; i++) choices.add(Controls.button(plain(i + " / 5"), i));
        return Node.column(2, choices);
    }
}
UiPage.of(3).<Integer>view(score -> Layout.<Integer>builder(plain("Rating"))
    .root(new Stars(score)).build())
    .on((score, choice) -> UiPage.next(choice)).show(ui, player);
~~~

`BuildScope` supplies the theme and available width. Five 27 × 27 stars with four gaps of 4 need 151 pixels. Reduce the cell size from 3 to 2 in narrow columns.

Use `Style.builder().width(scope.defaultWidth())` in a custom component to follow the parent layout. In a row, the default width of zero sizes the component to its content. `scope.width()` gives the available upper bound.

## A blue square switch

![Blue Beacon checked](./layout/square.webp)

For one action, wrap a square in a `Target`. Keep a Boolean page state and pass the new value back to the view.

~~~java
record Square(boolean on) implements UiComponent<Boolean> {
    public Node<Boolean> build(BuildScope scope) {
        Node<Boolean> tile = Node.box(Style.builder().width(18).height(18)
            .border(0x2158b2).borderWidth(2).fill(on ? 0x2158b2 : 0xe5efff).build(),
            Node.align(Alignment.CENTER, Alignment.CENTER,
                on ? Shape.check().size(12).color(0xffffff).build() : Node.space(1, 1)));
        return Node.target(plain(on ? "Beacon +" : "Beacon -"), !on,
            Node.row(6, tile, Node.text(plain("Beacon")))).key(on ? "beacon-off" : "beacon-on");
    }
    public Node<Boolean> buildPlain(BuildScope scope) {
        return Controls.button(plain(on ? "Turn off" : "Turn on"), !on);
    }
}
UiPage.of(true).<Boolean>view(on -> Layout.<Boolean>builder(plain("Square"))
    .root(new Square(on)).build()).on((on, next) -> UiPage.next(next)).show(ui, player);
~~~

To let callers rearrange parts with `layout`, declare `arrangeable()` on the `PartComponent` builder and call `arrange` in `packed`. Calling `layout` without that declaration fails. Use `target(title, action, child)` to make a child clickable. For several targets, use `target(title, action, child, suffix, repeatLabel)`. A `null` repeat label disables automatic keys. Otherwise the default prefix is `component.label`. An explicit key replaces the prefix. With a prefix and a nonempty suffix, the framework appends `.suffix`. You can also create pixel art with `PixelArt.of(rows, side, alternative)`.

## Shape and animation sizes

![Red disk, blue and green rings and a rounded rectangle](./layout/shape.webp)

Sizes are in pixels. Place these nodes in a container with enough room.

~~~java
Node<String> shapes = Node.row(4,
    Shape.circle().size(20).fill(0x2165bf).build(),
    Shape.ring().size(24).innerDiameter(16).start(270).sweep(180).build(),
    Shape.sector().size(24).start(0).sweep(90).build(),
    Shape.polyline().width(32).height(20).point(1, 18).point(30, 2).lineWidth(2).build(),
    Shape.spinner().size(16).build(),
    Shape.shimmer().width(60).height(12).build());
~~~

- Rectangles and polylines are 1 to 288 wide and 1 to 162 high. Use at least two integer points inside the canvas. Strokes are 1 to 162 wide and clip at the edges. Checks and arrows measure 4 to 162 per side. Arrows rotate in 90-degree steps.
- Circles, rings and sectors have diameters of 1 to 162. Only rings accept an inner diameter, from 0 to the outer diameter minus 1. Angles run clockwise from the top. Rings and sectors start at 0 to 359 degrees and sweep through 1 to 360 degrees.
- Spinners measure 8 to 162 per side. Shimmers are 8 to 288 wide and 8 to 162 high. Smooth edges and scaled animations need the [shader pack](./layout-settings). With only the panel pack, curves use pixel rendering and thin arcs can disappear. The requested space remains reserved around a centered 8 × 8 spinner or a centered strip of whole 8 × 8 shimmer tiles. Describe graphics in `buildPlain` for plain dialogs.

![Enlarged orange spinner and blue shimmer bar](./layout/scaled.webp)

[Part reference](./layout-components) · [Forms](./layout-forms)
