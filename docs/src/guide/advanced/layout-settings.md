# Component pages for server owners

Since 7.15.0, [component pages](./layout-pages) use the same optional pack as [dialog panels](./ui-service#dialog-panel). The API is experimental and may change. Eligible Java Edition 26.3 players can decline and use plain dialogs. UltiTools does not kick them.

## Performance

These measurements on a test machine with the vanilla Java Edition 26.3 client are for reference. On first open, it took about 0.25–0.46 seconds from the server opening the page until the player could see it. Subsequent opens were faster. The first open after server startup paused the server’s main thread for about 0.11–0.16 seconds.

Loading both the panel and shader packs added about 200 MB of used Java heap and native memory tracked by the JVM after forced garbage collection. This excludes memory tracked separately by graphics drivers and other components. At the same point, the process’s resident set size (RSS) increased by about 0.9–1 GB, including memory Java keeps in reserve and does not immediately return to the operating system.

## Pack upgrades

The default `github` mode and `"off"` need no changes. For a custom mirror, serve the exact `ultitools-dialog-panel-2.zip` for the installed build. For a merged pack, replace the complete `assets/ultitools` tree including license notices. A missing or damaged texture can remove all graphics in every font referencing it.

## Optional shader pack

The optional Java 26.3 controls pack smooths edges, scales loading animations and adjusts native input text and slider thumb colors. With the panel pack alone, controls use a dark appearance and graphics and animations still display.

With this pack, the framework temporarily offsets the game time sent to the viewer. Short animations may jump. Extreme network delay can cause the wrong colors to appear.

Smoothing supports GUI scales 1 through 4. Check `assets/minecraft/shaders/core/` in other packs and their overlays for conflicting `text`, `position_tex_color` or `gui` shaders. The server cannot detect local packs. Replacing only one shader stage can break linking. Servers with a required resource pack skip the additional download.

Set these keys under the existing `dialog-panel` section. The default `"auto"` skips the extra pack when compatibility with another pack is unknown. If another shader conflicts, set `"off"` or clear `controls-url` and have players reconnect. Use `"on"` only after verifying compatibility.

~~~yaml
dialog-panel:
  controls: "auto"
  controls-url: "https://github.com/UltiKits/UltiTools-Reborn/releases/download/v7.15.0/ultitools-dialog-controls-1.zip"
~~~

Snapshot builds skip the default release URL. To use a mirror, host the identical ZIP at a public HTTPS URL and set `controls-url` to that address. Failed downloads by three distinct players pause offers until a restart or a URL change.

## Image downloads

After the panel pack loads, the client may receive one more optional request and reload resources again. Clients connect directly to sites chosen by module and plugin authors. The combined limit is 8 packs and 16,000,000 bytes. Owners are sorted by case-sensitive name without the prefix. Only ties use the full key. Merged sources use neither slots nor download bytes.

In UltiTools’ `config.yml`, use the exact keys from the log. This example blocks one module, uses a merged plugin pack and disables animation. Leave the Boolean unquoted.

~~~yaml
dialog-panel:
  mode: "github"
  animations: false
  images:
    disabled: ["module:Star Bay"]
    merged: ["plugin:Harbor"]
~~~

Copy each generated `assets/uti_…` directory into your pack before listing its owner under `merged`. Global `mode: "merged"` skips the panel and image packs. Set `controls: "off"` to skip the shader pack too. Include the panel tree too and list every merged owner. Disabled takes precedence. Unknown keys produce warnings and leave the intended source unchanged. Invalid lists disable all images. Run `/ul reload` and reconnect for new downloads.

## Failed downloads

A missing image leaves a placeholder. Reconnect to retry. Failures from three distinct players without an intervening success pause that source until restart or a source change. Repeated failures by one player count once.

One failed download can discard all pending packs, including another plugin’s. Loaded packs remain active. If its own batch reports a failure, UltiTools retries the discarded companions once. If only another plugin fails, discarded images wait for reconnect. Stagger requests or merge the packs.

If another plugin replaces the active packs and removes the panel pack, the vanilla client does not notify the server of the removal. Text on an open page may turn into boxes. Players can still submit the values they entered. On Paper 26.3, append packs with `Player.addResourcePack(...)` instead of replacing them with `Player.setResourcePack(...)`. For Adventure requests, set `ResourcePackRequest.Builder.replace(false)`.

## Page size

Above 160 KiB of component JSON the server warns once per owner. Above 256 KiB or when the page cannot be rendered safely, the session switches to plain dialogs. Reduce the number of components or split the page. A component that exceeds the available dimensions still causes a layout error.

## Server colors {#colors}

Set `dialog-panel.colors` in `config.yml` using quoted values such as `"#203040"`. Run `/ul reload` to apply the new colors on the next display. With at least one valid override, component pages without an explicit theme use `Theme.DARK` plus your overrides. Otherwise they use `Theme.LIGHT`. Standalone dialog panels default to dark colors. See [theme priority](./layout-images).

The 15 dialog colors are independent. When two keys map to one component color, the first valid one in the table wins.

| Key | Dialog element | Component color |
|---|---|---|
| `panel` | Panel | `background` |
| `button` | Button | `surface` |
| `danger-button` | Destructive button | No direct mapping |
| `border` | Outline | `border` |
| `default` | Default stripe | `border` |
| `text` | Main text | `text` |
| `secondary` | Secondary text | `muted` |
| `detail` | Button detail | `muted` |
| `primary` | Primary stripe, form toggles, choices and Submit | `accent` |
| `success` | Success stripe | `success` |
| `warning` | Warning stripe | `warning` |
| `status` | Status | `warning` |
| `danger` | Danger stripe | `danger` |
| `danger-status` | Destructive status and form validation errors | `danger` |
| `info` | Information stripe | `info` |
