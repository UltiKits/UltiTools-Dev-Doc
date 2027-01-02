---
description: "Change the style, theme, content or arrangement of a ready-made page component, or write a component of your own from scratch."
---

# Custom Components

When the [ready-made components](./layout-components) do not fit, try these in order. The first ones are simpler:

| What you want to change | What to use |
|---|---|
| Colours, sizes, round corners | [`style`](#parts-and-styles) |
| The look of a whole page or of all components of a kind | A [theme](#theme) |
| What a part shows | [`render`](#content-and-arrangement) |
| Where the parts are | [`layout` and `items`](#arrange) |
| None of these is enough | [Your own component](#a-star-rating-from-scratch) |

## Colours and styles {#parts-and-styles}

Each component has several parts, and each part has a name. A switch, for example, has a track, a thumb and a label:

![A switch that is on, with its TRACK, THUMB and LABEL. The label is 4 pixels from the track](./layout/parts.webp)

Change one part with `style`. The `state` tells you what it is like right now:

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Custom.java#style

![Music is on, and the track is red](./layout/part-color.webp)

- Write colours as `0xRRGGBB`.
- The default style of the component comes first, then the theme, and last the `style` of the component itself.
- If you call `style` twice for the same part, only the last one counts.
- These functions are called many times, so do not change data in them.

See [parts](./layout-parts#parts) for all names.

### Marks in front of options {#selection-marks}

The dot and the ring of a radio button have separate colours. `textColor` is the dot, and `border` is the ring:

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Custom.java#marks

The marks of checkboxes, tree lists and `Accordion` work the same way. See [colours of marks](./layout-parts#marks) for the rules.

## Themes {#theme}

`theme(Theme.LIGHT)` and `theme(Theme.DARK)` choose the light or the dark look. Component pages, `Choice`, `Confirm`, `Notice` and `Form` all accept a theme. Without one, this order decides:

![The first theme that applies is used: the author's theme, the previous component page of the session, the server's setting, and the default](./layout/theme-order.webp)

When you change a fill, change the text colour as well, and look at the page in both themes. Plain dialogs always have the vanilla colours.

### Using the server's colours {#server-theme}

<Badge type="info" text="7.16+" /> `Theme.serverOr(Theme.DARK)` uses the colours that the server owner wrote in the [settings](../server/ui-and-items#colors). If there are none, the theme in the brackets is used.

### Style of dialogs {#window-theme}

You can also style a `Choice`, `Confirm` or `Notice`:

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Custom.java#window

![An order dialog with Pay and Later one above the other, and Back at the bottom](./layout/window-choice.webp)

The plate, `LayoutPart.PLATE`, supports only `style`. Players without the resource pack do not see these styles.

## Replacing the content {#content-and-arrangement}

`render` decides what a part shows. `part.content()` is the original content, and you can add something next to it:

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Custom.java#render

You can also replace it completely. The original style then no longer applies, and you have to set the size and the colours:

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Custom.java#replace

![The switch is on, with a text next to it that says that sound is on](./layout/part-content.webp)

::: warning New buttons need a text version
Players without the resource pack do not see buttons that you add with `render`. Give a text version with `plain` that contains every action.
:::

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Custom.java#plain

### Changing positions {#arrange}

`layout` arranges the parts of one option, and `items` arranges all options. This example puts the ring of a radio button after the text and each option on its own line:

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Custom.java#arrange

`wrapBody` keeps the original style of the outer part.

## Writing your own component {#a-star-rating-from-scratch}

Implement `UiComponent`. `build` returns what to show, and `buildPlain` returns what to show without the resource pack. This example has five stars that can be clicked:

![Three gold stars and two grey ones, with the panel visible between the points](./layout/rating.webp)

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Stars.java#stars

- `Node.target(name, action, content)` makes the content clickable. The name is also read to players who use the narrator.
- `scope.width()` is the largest width you can use. Five stars need 151 pixels, and you get an error if they do not fit.
- To be as wide as the parent, use `Style.builder().width(scope.defaultWidth())`. In a row it is 0, which means that the content decides the width.
- `scope.theme()` is the current theme. With its colours, your component fits both the light and the dark look.

To give your component to others, or to let them change its colours and content, see [Publishing a Component Library](./layout-library).

## Shapes {#shape-and-animation-sizes}

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Custom.java#shapes

![A red circle, a blue and a green ring and a rectangle with round corners](./layout/shape.webp)

- The angles of rings and sectors start at the top and go clockwise.
- Edges are smooth only with the controls pack. Without it, they are drawn in pixels, and a very thin arc can disappear.
- Plain dialogs show no shapes. Explain them in words in `buildPlain`.

See [sizes of shapes](./layout-parts#shapes) for the allowed ranges.

## Where old links lead {#moved}

When you follow an old link, the page moves you to the new place by itself. If it does not, use this table:

| Old section | Where it is now |
|---|---|
| A blue square switch | [Writing your own component](#a-star-rating-from-scratch){#a-blue-square-switch .moved-anchor} |
