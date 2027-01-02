---
description: "For server owners: set up the resource packs of dialog panels, fix failed downloads, and settle the items that a plugin owes to players."
---

# UI and Items for Server Owners

This page is for server owners. It covers the resource packs of dialog panels, what to do when a download fails, and how to settle items that a plugin owes to players. Developers should read [Dialogs and Menus](../advanced/ui-service) and [Items](../essentials/items).

## Dialog panels {#panel}

UltiTools can draw a plugin's dialogs as panels with a background and styled buttons. This needs a resource pack and works only for players on Java Edition 26.3 and, as of v7.19.0, 26.4 and 26.4.1. With ViaVersion, the version of the player's own client counts. These players see plain dialogs with the same functions:

- Players on Bedrock or on other versions. Servers on an older Minecraft version therefore show plain dialogs to players with the matching client.
- Players who decline the download or whose download fails. UltiTools does not kick them.

After the server has shown its first dialog or component page, players are asked about the download the next time they join. A form shown on its own does not count, so a server that only uses forms, for example in a login plugin, does not ask. Players who are online have to join again.

### Settings {#settings}

The settings are in `plugins/UltiTools/config.yml`. After a change, run `/ul reload` and ask players to join again.

As of v7.17.0, UltiTools adds missing `dialog-panel` settings with their default values to an existing file at startup. Your lines stay as they are. Edit the file in place and do not paste in a second section. For example, to set [colors](#colors), replace the line `colors: {}`. In earlier versions, add a missing section to the end of the file yourself.

```yaml
dialog-panel:
  mode: "auto"
  self-host: true
  url: ""
  controls: "auto"
  controls-url: ""
  animations: true
```

| Setting | Effect |
|---|---|
| `mode` | The panel pack. `"auto"` offers the download, `"merged"` means you have merged it into your own pack, and `"off"` turns panels off |
| `self-host` | Whether the packs are downloaded from the game port. With `false`, GitHub is used directly |
| `url` | Mirror of the panel pack. If set, it is the only source |
| `controls`, `controls-url` | Mode and mirror of the [controls pack](#controls-pack) |
| `animations` | `false` turns off fades and loading animations. Do not quote it |

Quote `"off"`. An invalid mode logs a warning and turns that pack off. Players can see the mirror address, so never put a password in it. The mirror must serve the original ZIP file.

If you wrote the section on one line, such as `dialog-panel: {mode: "off"}`, or with dotted keys, such as `dialog-panel.mode: "off"`, UltiTools adds nothing and logs a warning at each start. Your settings still apply. To stop the warning, use indented lines as above.

### Download sources {#sources}

![Download order of the panel pack in a release. If the download from the game server fails, GitHub is tried. If that fails too, plain dialogs are shown.](../advanced/layout/pack-delivery.svg)

By default the packs come from the address and port the player joined through. If that fails, GitHub is tried without asking the player again. Snapshots have no GitHub fallback.

| Case | What to do |
|---|---|
| Velocity, BungeeCord or the PROXY protocol | Nothing. Releases use GitHub directly |
| The line or its DDoS protection only lets game traffic through | Set `self-host: false` |
| A tunnel such as frp makes all players appear under one address | They share 4 download places. Anything above that uses GitHub |
| Players cannot reach GitHub | Host a mirror and set `url` and `controls-url` |

If 3 players in a row cannot download from an address, it is skipped for a while. A server restart or a later successful download restores it.

### Download limits {#download-limits}

The game port serves at most 32 downloads at once, at most 4 per IPv4 address or IPv6 /64 network, and at most 10 Mbit/s in total. Both packs together are about 2.1 MB. Once installed, they take roughly 200 MB more memory on the client.

### Privacy {#privacy}

Downloads from the game port use plain HTTP. The requests contain the player's name and UUID, which every network device on the way can read. If you need encryption, set an HTTPS mirror for both packs.

### When to turn panels off {#turn-off}

Set `mode: "off"` in these cases:

- The server's resource pack replaces the default font.
- A proxy presents older clients as 26.3 or newer.
- Another plugin kicks players who decline any resource pack. Alternatively, merge both packs into your own and set `mode` and `controls` to `"merged"`.

If the server requires its own resource pack, UltiTools does not offer another download. Use `"merged"` or `"off"`.

## Merging into your own pack {#merged}

1. Unpack the panel pack that matches your UltiTools version. For 7.18.0 and 7.19.0 that is [`ultitools-dialog-panel-3.zip`](https://github.com/UltiKits/UltiTools-Reborn/releases/download/v7.18.0/ultitools-dialog-panel-3.zip).
2. Copy the whole `assets/ultitools` directory into your pack, replace the old one and keep the license file.
3. Update the download address and the hash, and set `mode: "merged"`.

An UltiTools upgrade may come with a new panel pack, which you have to merge again. An old pack lacks the new fonts, and the text in confirmation dialogs becomes hard to read. The framework cannot check your pack, so it prints a reminder on every start and reload. Ignore it once you have merged the pack.

## Controls pack {#controls-pack}

The controls pack smooths the edges of shapes and lets input fields follow the page colors. Without it, input fields are dark and everything else works.

It replaces vanilla shaders and can conflict with other packs:

| `controls` | Effect |
|---|---|
| `"auto"` | Default. Skipped if the server has a shader pack it does not know |
| `"on"` | You have checked that nothing conflicts. Always sent |
| `"merged"` | Already in your own pack. See [Merging the controls pack](#merged-controls) |
| `"off"` | Not used. Choose this if the picture looks wrong, and ask players to join again |

### Merging the controls pack {#merged-controls}

Up to v7.18.0, copy the `controls/` directory and the matching overlay entry in `pack.mcmeta` into your pack. As of v7.19.0, the pack is called `ultitools-dialog-controls-2.zip` and has a second directory for Minecraft 26.4 clients. It is on the GitHub release page of your UltiTools version. To merge it:

1. Copy both directories, `controls/` and `controls_26_4/`, to the top of your pack. Do not move the shaders in them to `assets/minecraft/shaders/`, because each client can only use its own set.
2. Copy both entries of `overlays.entries` from its `pack.mcmeta` into yours.
3. Make sure that `min_format` and `max_format` under `pack` in your `pack.mcmeta` cover 97.1 to 104.0.

If your pack also has an overlay for resource pack format 64 or lower, every entry in `overlays.entries`, including these two, may need a `formats` field as well. This case has not been tested.

If you set `controls-url`, put the new file there when you update to 7.19.0. Players cannot use the old one, and their input fields stay dark. With the default settings there is nothing to do.

Until you have merged the new pack, nothing changes for players on 26.3. Players on 26.4 see dark input fields, stepped curves and small loading animations. To give nobody the smooth controls until then, set `controls: "off"`.

### Conflicts with other packs {#controls-conflicts}

To look for conflicts, check `assets/minecraft/shaders/core/` of the other packs for `text`, `position_tex_color` or `gui`. Smoothing works at GUI scales 1 to 4. With the controls pack, short animations can jump, and at very high latency a selected color can look wrong.

## Images of plugins {#images}

Plugins can add images to their pages. Players download them directly from the plugin author's site, at most 8 packs and 16,000,000 bytes at a time.

```yaml
dialog-panel:
  images:
    disabled: ["module:Star Bay"]
    merged: ["plugin:Harbor"]
```

Copy the names from the log, including spaces and case. `disabled` stops the downloads of that source. `merged` means you have copied its generated `assets/uti_…` directory into your own pack, and it no longer counts toward the limit. If a list has the wrong format, all images are turned off.

With `mode: "merged"`, no images are downloaded at all. Merge the ones you need and list each of them in `merged`.

## Failed downloads {#failed-downloads}

- A missing image shows a placeholder. Ask the player to join again.
- After downloads fail for 3 players, the framework pauses that source until a restart or a new address.
- If text on a page turns into boxes, another plugin has probably replaced the resource packs. Ask the player to open the page again, and ask that plugin's author to use `addResourcePack`.
- After three failures in a row to draw a panel, panels are turned off until the next restart. The log shows the reason.

If a page is too large, the framework shows a text version, and the log names the plugin. Its author has to change the page.

## Colors {#colors}

Change colors under `dialog-panel.colors`. Quote the values. After `/ul reload`, they apply the next time a screen opens.

```yaml
dialog-panel:
  colors:
    panel: "#203040"
    primary: "#4A86FF"
```

| Key | In dialogs | Color in component pages |
|---|---|---|
| `panel` | Background | `background` |
| `button` | Regular button | `surface` |
| `danger-button` | Dangerous button | None |
| `border` | Border | `border` |
| `default` | Stripe of a regular button | `border` |
| `text` | Body text | `text` |
| `secondary` | Summary | `muted` |
| `detail` | Small text on the right of a button | `muted` |
| `primary` | Main action, switches, submit button | `accent` |
| `success` | Success | `success` |
| `warning` | Warning | `warning` |
| `status` | Status text | `warning` |
| `danger` | Danger | `danger` |
| `danger-status` | Status of a dangerous action, form errors | `danger` |
| `info` | Information | `info` |

With at least one valid entry, component pages without colors of their own turn dark and use your colors. With none, they are light. If two keys map to the same page color, the one higher in the table wins. Colors chosen by a plugin are not affected.

## Language of item names {#item-names}

As of v7.17.0, plugins can show Minecraft's item names in each player's language. The first time a language is needed, the server downloads it once from `piston-meta.mojang.com` and `resources.download.minecraft.net` and keeps it in `plugins/UltiTools/item-names`. The language file is about 0.6 MB, plus about 1 MB of file lists. If no plugin uses this, nothing is downloaded.

You have nothing to do. Names are English until the download is complete. This setting is added to `config.yml` at startup:

```yaml
item-names:
  enabled: true
```

- To prevent the download, change it to `false` and run `/ul reload`. Item names then stay English.
- If a download fails, the log has one warning, and the server tries again after 10 minutes at the earliest.
- If the server cannot reach Mojang, put Minecraft's language file into `plugins/UltiTools/item-names/custom` under a lower-case name such as `zh_cn.json` and run `/ul reload`.
- A new Minecraft version downloads languages again. Older files are not deleted.

## Items owed to players {#owed-items}

If a player is offline or has no room, a plugin can store items and hand them over at the next join or respawn. This needs no action from you. If the server crashes during a delivery, nobody knows whether the player has the items, and you have to decide.

As of v7.18.0, run `/ul owed` in the game to open the list of these deliveries:

![The Owed items page with five of seven deliveries. Each row shows the player, the items and when the delivery started](./ui-and-items/owed-items.webp)

1. Click a delivery to see the player, the items, the plugin, the reason and the server.
2. Ask the player whether the items arrived, and make sure that the listed server is not still delivering them.
3. Click one of the two buttons and confirm.

| Button | Effect | Risk |
|---|---|---|
| `Deliver again` | The player receives the items now or at the next join | A player who already has the items gets them a second time |
| `Write off` | The player does not receive the items | A player who does not have them yet never gets them. This cannot be undone |

The buttons are missing while this server is still delivering the items. If the record changed after you opened it, nothing is done and the list is shown again. The page works with and without the dialog resource pack.

These commands do the same, also in the console:

| Command | Effect |
|---|---|
| `/ul owed list` | Lists unclear deliveries: player, items, plugin, reason, time and server |
| `/ul owed redeliver <id>` | Delivers the items again |
| `/ul owed void <id>` | Writes the items off |

Only operators can open the page, and only operators and the console can run the commands. There is no new permission. The last two commands first show the record and a command with a confirmation code. If you run a command from the panel or RCON, its output appears in the server console.

- The records are in UltiTools' own table `ultitools_owed_items`. Finished records are deleted at the first server start after 30 days.
- After a downgrade to 7.9.0 or earlier, undelivered items stay in this table and are not lost. They are delivered once 7.10.0 or later runs again.
- If servers share a database, whichever server the player joins hands over the items. Do not share the database between servers with separate inventories.
- A plugin that synchronizes inventories between servers, or hides them until login, may replace the inventory after a delivery. Those items are lost.

## Log messages {#log-messages}

| Log | Meaning |
|---|---|
| `A manual (plugin-induced) save has been detected …` | A plugin saved player data before adding a crafting recipe. You can ignore it |
| `The server has not responded for 10 seconds!` while a module is unloaded or a plugin disconnects | The server is waiting for the plugin to save items from a screen. It has not crashed. Check the database of that plugin |
| `Unsupported panel layout for …` | A plugin's text does not fit into the panel or has too much hover text, so the plain look is used. The plugin's author has to change it |
| `Something other than UltiTools changed … of a chest screen` | Another plugin sorted or moved items in a menu. The screen was restored. Check the items of the player named in the log, and make that plugin skip these screens |

If a crafter stops working after a plugin changed its recipes, run `/minecraft:reload`.
