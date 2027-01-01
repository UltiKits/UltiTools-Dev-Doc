# Images and Animation

This page explains how to show your own images and loading animations on a [component page](./layout-pages). Images are part of a resource pack, and players see them only after they have downloaded it.

## Showing your own images {#pack-generation}

1. Put the PNG in `src/main/resources/dialog-images/`, for example `badge.png`.

2. Generate the resource pack on the server thread at startup. In a module, do it in `registerSelf()`:

   ```java
   getBeanRegistry().getBean(DialogImages.class).generate();
   ```

   In an external plugin, do it after `UltiToolsAPI.connect(this)`:

   ```java
   UltiToolsAPI.getBeanRegistry(this).getBean(DialogImages.class).generate();
   ```

3. Start the server once. The log shows the path of a ZIP file and its SHA-1. Upload the ZIP as it is to a public HTTPS address.

4. Replace `generate()` with `offer(address, sha1)`, and keep using that.

::: warning Upload again after changing an image
A change to any image changes the SHA-1. Generate and upload the ZIP again, and update the arguments of `offer`. If they do not match, the log tells you, and players do not see the new images.
:::

The address is sent to the players' clients, so it must not contain a password or a token. After a start, only the first call counts.

See [images of plugins](../server/ui-and-items#images) for what the server owner has to do.

## Using an image on a page

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Pictures.java#image

![A white diamond on a teal square in an image panel](./layout/image.webp)

- The width and height must be those of the original image. It is not scaled.
- Leave out the folder and `.png` in the name. A name can have only lowercase letters, digits, `_` and `-`. A wrong name throws an exception.
- The last argument is the alternative text. Plain dialogs show this text instead of the image.
- When an image is not found, a placeholder is shown and the log has `Unknown image`.
- Each module and plugin uses only its own images, so equal names do not clash.

![The badge on the left is missing, and the white diamond seal on the right is still visible](./layout/missing.webp)

## Background images {#background-images}

Put a background image in `dialog-images/background/`, for example `background/sky.png`:

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Pictures.java#background

![White diamond badge and seal of a module in front of teal stripes](./layout/image-module.webp)

- Only the full-screen look `Layout.Appearance.FULL` can fill the window.
- The image is shown at 3 times its size, centred at the top, and does not scale with the window. To cover an interface of 960 × 540, it must be at least 320 × 180.
- `contentFill(false)` removes the plate behind the content. The border, the round corners and the fade-in then go away as well.
- Where the image does not reach, the background colour of the theme is shown.

## Image limits {#image-limits}

- At most 32 static PNG files. If one of them is not valid, the whole pack is not generated.
- An image on a page is at most 288 × 162, and a background image at most 1024 × 1024.
- All images together have at most 450,000 pixels.

See [limits of images](./layout-parts#images) for the file sizes.

## Loading indicators and fades {#loading-indicators-and-fades}

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Pictures.java#loading

![A turning ring and a placeholder bar in the light theme](./layout/light.webp)

- `Spinner` is a turning ring, and `Skeleton` is a placeholder bar. Players with a plain dialog see the text in the brackets.
- The ring must be as wide as it is high.
- When the data is ready, use a `UiPage` to replace them with the real content.
- `fadeIn` is the time of the fade-in, from 0 to 400 milliseconds. The default is 300. It plays only when a page opens or its title changes. A page that fills all 18 lines does not fade in by default; set `fadeIn` explicitly if you want it. On a form page it can only be 0.

See [custom components](./layout-custom#theme) for colours and themes.

## Where old links lead {#moved}

When you follow an old link, the page moves you to the new place by itself. If it does not, use this table:

| Old section | Where it is now |
|---|---|
| Themes | [Themes](./layout-custom#theme){#themes .moved-anchor} |
| Server colors | [Using the server's colours](./layout-custom#server-theme){#server-theme .moved-anchor} |
