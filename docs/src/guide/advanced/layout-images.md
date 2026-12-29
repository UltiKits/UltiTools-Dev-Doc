# Images and animation

The experimental [component page](./layout-pages) APIs in 7.15.0 may change. For a badge, put a 24 × 24 PNG at `src/main/resources/dialog-images/badge.png`. Put the background at `src/main/resources/dialog-images/background/sky.png`.

Place a 100 × 100 `seal.png` next to the badge. A module and a standalone Paper plugin can use the same file names. Each displays its own images.

~~~java
var page = Layout.<String>builder(plain("Badge"))
    .theme(Theme.DARK)
    .appearance(Layout.Appearance.FULL).backgroundImage("sky").contentFill(false)
    .root(row(12, Images.image("badge", 24, 24, plain("Badge")),
        Images.image("seal", 100, 100, plain("Seal")))).build();
~~~

The title appears directly over the dark stripes, so this example uses `Theme.DARK` for its light text.

![The module badge and seal show white diamonds on teal inside a thin outline over diagonal stripes](./layout/image-module.webp)

![The standalone plugin badge and seal show white circles on burgundy inside a thin outline over diagonal stripes](./layout/image-plugin.webp)

The stripes show through the gaps between the images. Backgrounds render at a fixed 3× scale, so supply images large enough for the window. The client does not stretch them to fit.

Use original dimensions for inline images. Missing images leave placeholders. Supply meaningful text for plain dialogs and keep instructions and actions outside the background.

![Seal with a white diamond on teal](./layout/image.webp)

If the left image refers to a missing name such as `unknown`, the seal on the right remains visible.

![A thin line surrounds the striped area with a dark outlined placeholder on the left and a white diamond seal on the right](./layout/missing.webp)

The placeholder keeps its own fill even with the content fill off. The striped background stays at 3× scale without stretching, so size it for the target window.

## Background images

In a full-screen layout, the background image stays centered at the top at three times its original size regardless of window size, so the theme background color shows through at the sides or near the bottom buttons wherever the image ends. The title appears directly over the image, so keep the top of the image simple and choose a theme whose `text` color contrasts with that area.

![A thin line surrounds the striped area containing “Welcome to the harbor”](./layout/background.webp)

By default, the content area has its own fill. Call `contentFill(false)` on the `Layout` builder as shown above to reveal the background through gaps in either `FULL` or `PANEL`. This also removes the panel border, rounded corners and fade. Building a layout with a `FormPage` root and the fill disabled throws `IllegalArgumentException` because native fields need the backing surface.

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

## Loading indicators and fades

The spinner indicates that orders are loading. The bar reserves space for the totals. This example uses the light theme.

![Spinner and skeleton bar in the light theme](./layout/light.webp)

![Spinner on the left and a skeleton bar on the right in the dark theme](./layout/dark.webp)

~~~java
var page = Layout.<String>builder(plain("Orders")).theme(Theme.LIGHT)
    .fadeIn(Duration.ofMillis(300))
    .root(row(8, new Spinner<>(plain("Loading orders")),
        new Skeleton<>(plain("Loading totals"), 80))).build();
~~~

![Small teal loading spinner](./layout/spinner.webp)

![Gray placeholder bar with lighter bands](./layout/shimmer.webp)

To enlarge the indicators, set the content dimensions of each part. Use a square for the spinner and independent dimensions for the shimmer. Set the tint with `textColor`. See [custom components](./layout-custom) for limits and rendering without shaders.

~~~java
var spin = new Spinner<String>(plain("Loading"))
    .style(Spinner.Piece.INDICATOR, (s, state) -> s.width(24).height(24).textColor(0x2158b2));
var loading = new Skeleton<String>(plain("Loading"), 101)
    .style(Skeleton.Piece.SHIMMER, (s, state) -> s.height(17).textColor(0x08785d));
~~~

Replace placeholders when data arrives. The 8-pixel indicators snap to a text line by up to 4 pixels and resume at the client’s current frame. Plain dialogs show the supplied labels.

The panel fades in on first open and on title changes. The default is 300 ms, adjustable from 0 to 400 ms. Same-title updates in one session, full pages and pages exceeding 17 body lines skip the fade. See [server settings](./layout-settings). The client may pause briefly on first open and miss the fade without affecting the page content.
