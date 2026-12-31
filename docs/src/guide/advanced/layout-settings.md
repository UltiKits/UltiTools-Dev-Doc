# Component pages for server owners

Since 7.15.0, [component pages](./layout-pages) use the same optional pack as [dialog panels](./ui-service#dialog-panel). The API is experimental and may change. Eligible Java Edition 26.3 players can decline and use plain dialogs. UltiTools does not kick them.

## First use

The first non-form dialog or component page (including a form page) records use in `dialog-used`. The console reports it once, only when the first write succeeds and the server can offer the panel pack. An existing marker after restart, a failed write, `merged` or `"off"` suppresses the message.

The download prompt never interrupts the current page. Eligible players can accept the offer on their next connection. Players already online should rejoin, accept the pack and reopen the page after it loads.

## Pack sources {#pack-sources}

As of v7.15.1, the game server offers the panel pack and optional [controls pack](#optional-shader-pack) at the host and port reported by the client. An omitted `dialog-panel.self-host` setting defaults to `true`, including in existing configurations. Modules and standalone Paper plugins using `UltiToolsAPI.connect(this)` need no code changes.

![Default panel pack on release builds. If the game server download fails, the client tries GitHub, then uses a plain dialog if that fails.](./layout/pack-delivery.svg)

On release builds, if the client reports a failed download or an invalid URL, the framework retries once from GitHub with the same pack ID and digest. Players need only accept once. Declining never triggers a retry. Players see plain dialogs if the panel pack fails to load or if the client later fails to reload it. If only the controls pack fails, the panel still works. Snapshot builds can serve both packs locally but have no GitHub fallback.

Only requests that never reach the server count against a join address. Cache hits, busy responses and time spent waiting for other packs do not count. After three distinct players encounter this problem at the same address without an intervening success, later connections skip local downloads there. A restart, a late local success or eviction of the old record restores local delivery. Other addresses are unaffected.

If the client keeps waiting for a response, sending another URL cannot interrupt that wait. Other packs may be delayed.

### Server settings

To restore 7.15.0 delivery, edit `plugins/UltiTools/config.yml`. If `dialog-panel` is missing, append this block at the end of the file. Otherwise, add or update only `self-host` in that section. Save the file, run `/ul reload` and have players reconnect.

~~~yaml
dialog-panel:
  # Release builds use GitHub directly for packs without mirrors
  self-host: false
~~~

Set `self-host` to `false` or `off` to disable downloads on the game port, or to `true` or `on` to enable them. All four values are case-insensitive and accept optional quotes. For other values, UltiTools warns once and keeps downloads enabled by default. If `dialog-panel` itself is not a configuration section (for example, `dialog-panel: off`), UltiTools skips both game server and GitHub downloads. Players see only plain dialogs.

- Release builds go straight to GitHub with Velocity or BungeeCord forwarding, the PROXY protocol, an invalid join address or an unavailable game port listener.
- If a TCP tunnel such as frp presents a single address to the server, all players share four download slots. If a request exceeds the limit, release builds retry from GitHub on download failure. Players can reconnect to try again.
- When the tunnel and server use the PROXY protocol, release builds go straight to GitHub. Some tunnels, hosting providers and DDoS filters block HTTP. Release builds automatically try GitHub when the client reports a failed download. Disable `self-host` on game-only routes. If players cannot reach GitHub either, set your own `url` for the panel pack and `controls-url` for the controls pack. A pack with a custom URL uses only that source.

UltiTools handles only `GET` requests that match one of the two ZIP paths exactly. It passes other connections to the next handler unchanged, so plugins can serve web pages or handle WebSocket connections on the same game port.

If your plugin serves files on the game port, send the `Connection: close` response header and close the connection after sending the file. Otherwise, the client may reuse that connection and ask your plugin for a dialog pack. If the download fails, release builds retry once from GitHub.

To check the 7.16.0 defaults from a player’s network, open `http://<host>:<port>/b5e680c809b622750a01c8aa710ed96a7cd4919f.zip` with the public game host and port. For SRV records, check the resolved target and port. HTTP 200 and a 2,097,868-byte panel pack confirm that the route can carry the download.

### Download limits

The server handles up to 32 simultaneous downloads, with four per IPv4 address or IPv6 /64. Players sharing a public address share those four slots. When all slots are in use, requests can queue briefly. If no slot opens, the server returns HTTP 503 (busy). Release builds retry from GitHub when the client reports the failure.

The server caps total upload bandwidth for packs at 10 Mbit/s. Both packs together use about 2.1 MB of upload per new player. At 10 Mbit/s of available upload bandwidth, 20 simultaneous first downloads take about 34 seconds. Clients can reuse cached packs.

### Transport and verification

The game port serves only two fixed ZIP files. Authors’ image packs use separate sources. The vanilla client already sends the player name and UUID in clear text before login encryption starts. Downloads on the same port use plain HTTP, so observers can read the player name and UUID in the request headers. The client checks the file against its content digest. This check provides no encryption. For encrypted downloads, configure HTTPS mirrors for both packs.

## Performance

These measurements on a test machine with the vanilla Java Edition 26.3 client are for reference. On first open, it took about 0.25–0.46 seconds from the server opening the page until the player could see it. Subsequent opens were faster. The first open after server startup paused the server’s main thread for about 0.11–0.16 seconds.

Loading both the panel and controls packs added about 200 MB of used Java heap and native memory tracked by the JVM after forced garbage collection. This excludes memory tracked separately by graphics drivers and other components. At the same point, the process’s resident set size (RSS) increased by about 0.9–1 GB, including memory Java keeps in reserve and does not immediately return to the operating system.

## Pack upgrades

As of 7.16.0, the panel pack is [v3](https://github.com/UltiKits/UltiTools-Reborn/releases/download/v7.16.0/ultitools-dialog-panel-3.zip). Its ID stays the same but its SHA-1 changes, so players may see one more download prompt. Clear a pinned v2 `dialog-panel.url` or point it to v3. A digest mismatch leaves players with plain dialogs. The optional controls pack stays at v1.

The `auto` mode with the default source and `"off"` need no changes. For a custom mirror, serve the exact `ultitools-dialog-panel-3.zip` for the installed build.

If you use `mode: merged`, upgrading to 7.16.0 requires replacing the entire `assets/ultitools` directory in your pack with the one from the v3 ZIP, including the license notices. Rebuild the ZIP, replace the file at your download URL and update the pack digest. Older packs lack the new fonts, which can make confirmations and notices unreadable. A missing or damaged texture can remove all graphics in every font referencing it.

With `mode: merged`, UltiTools logs a reminder once at server startup and once per configuration reload. UltiTools cannot inspect your pack, so the reminder still appears after you install v3. You can ignore it once you have updated the pack.

## Optional controls pack {#optional-shader-pack}

The optional Java 26.3 controls pack smooths edges, scales loading animations and adjusts native input text and slider thumb colors. With the panel pack alone, controls use a dark appearance and graphics and animations still display.

With this pack, the framework temporarily offsets the game time sent to the viewer. Short animations may jump. Extreme network delay can cause the wrong colors to appear.

Smoothing supports GUI scales 1 through 4. Check `assets/minecraft/shaders/core/` in other packs and their overlays for conflicting `text`, `position_tex_color` or `gui` shaders. The server cannot detect local packs. Replacing only one shader stage can break linking. Servers with a required resource pack skip the additional download.

Set `controls` under `dialog-panel`. The default, `auto`, skips the extra pack when compatibility with another shader pack is unknown. Use `"on"` only after confirming compatibility. Choose `merged` if your own pack includes the shaders. If shaders conflict, set `"off"` and have players reconnect. When merging, copy the `controls/` directory and its overlay entry in `pack.mcmeta`.

~~~yaml
dialog-panel:
  mode: auto
  self-host: true
  url: ""
  controls: auto
  controls-url: ""
~~~

For a controls mirror, serve the identical `ultitools-dialog-controls-1.zip` at a public HTTP(S) URL. Failed downloads from the final source by three distinct players pause controls offers until a restart or a URL change.

Both `mode` and `controls` default to `auto`. Both settings accept `merged` (include the assets yourself, with no separate request) and `"off"` (disable the pack). Only `controls` accepts `"on"`. On each configuration read, the framework warns once per key with an unknown mode and disables that pack.

## Image downloads

After the panel pack loads, the client may receive one more optional request and reload resources again. Clients connect directly to sites chosen by module and plugin authors. The combined limit is 8 packs and 16,000,000 bytes. Owners are sorted by case-sensitive name without the prefix. Only ties use the full key. Merged sources use neither slots nor download bytes.

In UltiTools’ `config.yml`, use the exact keys from the log. This example blocks one module, uses a merged plugin pack and disables animation. Leave the Boolean unquoted.

~~~yaml
dialog-panel:
  mode: "auto"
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

For ordinary component pages, the server warns once per owner when component JSON exceeds 160 KiB. The limit is 256 KiB. With the controls pack loaded, the framework redraws the page with pixel graphics if smooth rendering exceeds the limit. It falls back to text if the redraw still exceeds the limit or if the page exceeds it with only the panel pack loaded. [Form pages](./layout-forms) have a separate 512 KiB limit.

For example, a grid of 32 radio options in four columns can exceed 256 KiB and fall back to text when each option has a tooltip and a long label. Split the options across pages to reduce the size.

Pages that cannot be rendered safely also fall back to text. The server logs a warning if a component exceeds the available space.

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
