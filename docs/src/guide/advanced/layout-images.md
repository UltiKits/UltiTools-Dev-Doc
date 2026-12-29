# Images and animation

The experimental [component page](./layout-pages) APIs in 7.15.0 may change. For a badge, put a 24 × 24 PNG at `src/main/resources/dialog-images/badge.png`. Put the background at `src/main/resources/dialog-images/background/sky.png`.

~~~java
var page = Layout.<String>builder(plain("Badge"))
    .appearance(Layout.Appearance.FULL).backgroundImage("sky")
    .root(Images.image("badge", 24, 24, plain("Badge"))).build();
~~~

Use original dimensions for inline images. Backgrounds appear at triple scale, centered at the top. Missing images leave placeholders. Supply meaningful text for plain dialogs and keep instructions and actions outside the background.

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

## Loading indicators and fades

~~~java
var page = Layout.<String>builder(plain("Orders")).theme(Theme.DARK)
    .fadeIn(Duration.ofMillis(300))
    .root(column(10, new Spinner<>(plain("Loading orders")),
        new Skeleton<>(plain("Loading totals"), 80))).build();
~~~

Replace placeholders when data arrives. The 8-pixel indicators snap to a text line by up to 4 pixels and resume at the client’s current frame. Plain dialogs show the supplied labels.

The panel fades in on first open and on title changes. The default is 300 ms, adjustable from 0 to 400 ms. Same-title updates in one session, full pages and pages exceeding 17 body lines skip the fade. See [server settings](./layout-settings).
