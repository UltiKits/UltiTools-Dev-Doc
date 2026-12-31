# Images and animation

The experimental [component page](./layout-pages) APIs in 7.15.0 may change. For a badge, put a 24 × 24 PNG at `src/main/resources/dialog-images/badge.png`. Put the background at `src/main/resources/dialog-images/background/sky.png`.

Place a 100 × 100 `seal.png` next to the badge. A module and a standalone Paper plugin can use the same file names. Each displays its own images.

~~~java
var page = Layout.<String>builder(plain("Badge"))
    .theme(Theme.DARK)
    .appearance(Layout.Appearance.FULL).noTitle().backgroundImage("sky").contentFill(false)
    .root(row(12, Node.image("badge", 24, 24, plain("Badge")),
        Node.image("seal", 100, 100, plain("Seal")))).build();
~~~

The example hides the title with `noTitle()` to leave the striped background visible.

The stripes show through the gap between the badge and the seal.

![Module badge and seal with white diamonds over teal stripes](./layout/image-module.webp)

![Standalone plugin badge and seal with white circles over red stripes](./layout/image-plugin.webp)

Use original dimensions for inline images. Missing images leave placeholders. Supply meaningful text for plain dialogs and keep instructions and actions outside the background.

![White diamond on a teal square in the Image panel](./layout/image.webp)

If the left image refers to a missing name such as `unknown`, the seal on the right remains visible.

![The left badge is missing and the white diamond seal remains visible](./layout/missing.webp)

Invalid names fail when you create the node. For valid but unknown names, look for `Dialog images for` and `Unknown image` in the server log. The warning includes the owner and requested name and is logged once per name for that registration. Pass `badge` without a directory or `.png` and check the original dimensions.

The placeholder keeps its own fill even with the content fill off.

## Background images

In a full-screen layout, `Layout.backgroundImage` draws the image at three times its original size, centered at the top. It does not scale with the window. The theme background color shows through at the sides or bottom wherever the image ends.

Divide the maximum width and height of the game UI by three, round each up and leave a little extra space. For example, a 960 × 540 UI needs at least 320 × 180 pixels. A 340 × 200 image covers it with room to spare.

With the plate off, a visible title appears over the image, so keep the top of the image simple and choose a theme whose `text` color contrasts with that area.

By default, the content area has its own fill. Call `contentFill(false)` on the `Layout` builder as shown above to reveal the background through gaps in either `FULL` or `PANEL`. This also removes the panel border, rounded corners and fade. On forms, native controls and their masks remain opaque.

![Welcome to the harbor over teal stripes extending down to the Leave button](./layout/background.webp)

A one-pixel line in the theme’s `background` color always surrounds the content area to cover the vanilla focus outline. Choose a color close to the image to make the line less visible.

## Pack generation

Each owner gets one `DialogImages` service. Call it once on the server thread during startup.

- In a module’s `registerSelf()`, use `getBeanRegistry().getBean(DialogImages.class)`.

- In a standalone Paper plugin, call `UltiToolsAPI.connect(this)` first, then use `UltiToolsAPI.getBeanRegistry(this).getBean(DialogImages.class)`.

First call `generate()`. Upload the ZIP from the logged path unchanged. For subsequent startups replace that call with `offer(httpsUrl, sha1)`. Use a public HTTPS direct link and the ZIP’s 40-digit hexadecimal SHA-1. Players connect directly, so omit credentials. A missing or mismatched download leaves only local assets. Additional calls have no effect.

## Image limits

Use 1–32 static PNGs. Names before the extension must match `[a-z0-9_-]{1,48}`. One invalid image prevents generation of the entire pack. More pixels increase startup time.

- Inline images up to 288 × 162, backgrounds up to 1024 × 1024, at most 450,000 pixels in total.

- Each PNG and the ZIP up to 2,000,000 bytes each, all PNG files together up to 4,000,000 bytes.

- At most 128 tiles (256 × 256 inline, 85 × 85 background), 512 bitmap providers and 2,000,000 glyph pixels. Each tile counts at least seven rows. Inline tiles need nine alignments, so each uses nine providers and counts nine times toward the glyph limit. Background tiles use one each.

## Themes

Select a light or dark theme with `theme(Theme.LIGHT)` or `theme(Theme.DARK)`. When you set a custom background, also specify the text color or use `surface()` and `text()` from the same `Theme`, then check readability in both themes.

Set `theme` on a layout or on a `Choice`, `Confirm`, `Notice` or `Form`. For example, an unthemed confirmation opened from a light page in the same `UiPage` session inherits its light theme. An intervening notice with its own theme does not change that source. A new layout sets its own source. An independent `show` starts a separate session. Plain dialogs use vanilla colors.

![First applicable theme, from explicit selection through the previous component page and server colors to defaults](./layout/theme-order.webp)

![Light confirmation dialog asking Visit the harbor? with Yes and No buttons](./layout/solo-light.webp)

`FormPage.of` starts with the form’s theme unless the page overrides it. Use `explicitTheme()` to check for a declaration. Without one, `Layout.theme()` returns `Theme.LIGHT` before display. See [server colors](./layout-settings#colors).

## Loading indicators and fades

The spinner indicates that orders are loading. The bar reserves space for the totals. This example uses the light theme.

![Spinner and skeleton bar in the light theme](./layout/light.webp)

![Spinner on the left and a skeleton bar on the right in the dark theme](./layout/dark.webp)

~~~java
var page = Layout.<String>builder(plain("Orders")).theme(Theme.LIGHT)
    .fadeIn(Duration.ofMillis(300))
    .root(row(8, Spinner.of(plain("Loading orders")),
        Skeleton.<String>of(plain("Loading totals")).width(80))).build();
~~~

![Small teal loading spinner](./layout/spinner.webp)

![Gray placeholder bar with two darker bands](./layout/shimmer.webp)

To enlarge the indicators, set the content dimensions of each part. Use a square for the spinner and independent dimensions for the shimmer. Set the tint with `textColor`. See [custom components](./layout-custom) for limits and rendering without shaders.

~~~java
var spin = Spinner.<String>of(plain("Loading"))
    .style(SpinnerPart.INDICATOR, (s, state) -> s.width(24).height(24).textColor(0x2158b2));
var loading = Skeleton.<String>of(plain("Loading")).width(101)
    .style(SkeletonPart.SHIMMER, (s, state) -> s.height(17).textColor(0x08785d));
~~~

Replace placeholders when data arrives. The 8-pixel indicators snap to a text line by up to 4 pixels and resume at the client’s current frame. Plain dialogs show the supplied labels.

Ordinary pages with a plate can fade in on first display and title changes in both appearances. The default is 300 ms, adjustable from 0 to 400 ms. At 18 rows, request a positive duration explicitly. Same-title updates in the session skip the fade. [Form pages](./layout-forms) require zero.

The first time a player opens a component page after joining, the client needs to load the fonts. The fade may finish before the page becomes visible, making it appear instantly. Reopening the page or changing its title usually shows the fade as expected.

## Server palette {#server-theme}

Since 7.16.0, use the experimental `Theme.serverOr(Theme.DARK)` to follow a valid `dialog-panel.colors` override at the next display. Otherwise the supplied theme applies. Before display, color getters describe the fallback. Equality includes whether the theme follows the server. This API may change. Before the first layout, an unthemed dialog in a page uses the standalone palette (dark by default).
