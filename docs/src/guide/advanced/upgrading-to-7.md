# Migrating from UltiTools 6.x

Follow this page to move a 6.x module or external plugin to 7.x. An old JAR cannot be used on 7.x as it is. You have to change code and build again.

If you are already on 7.x and only move to a newer 7.x, see [Upgrading within 7.x](./upgrading-within-7).

## Before you start {#scope}

- The target is Paper 26.3 (build 258) with Java 25. As of v7.19.0, [other versions from Paper 1.21.8](./older-servers#servers) work too.
- If you start from 6.0 to 6.4, also make the changes in the release notes of [6.3.0](../release-notes/6.3.0), [6.4.0](../release-notes/6.4.0) and [6.5.0](../release-notes/6.5.0).
- You cannot go back to 6.x in place. The only way back is the backup from before the upgrade.

## Steps {#steps}

![On the left is your computer: change the build, compile and fix the errors, then go through the changes that give no error. On the right is the server: restart once on 6.x so that waiting updates are applied, stop and back up, try a copy of the backup on a test server, and then move the real server to 7.x. 6.x cannot read items written after that, so the backup is the only way back.](./diagrams/migration-route.svg)

1. Change the [build](#build-target) and compile. For classes and methods that give errors, look up the replacement in [Old and new APIs](./upgrading-to-7-api).
2. Once it compiles, go through this page from [Commands](#command-migration) on. These things compile but behave differently.
3. [Rebuild and check the artifact](#rebuild-and-check).
4. [Back up the server](#before-upgrade), try a test server first, then [move the real one](#apply-and-recover).

## Build settings {#build-target}

- Compile with Java 25. To support servers on 1.21 too, use [the build settings for several versions](./minecraft-versions#build).
- Depend on `com.ultikits:UltiTools-API` 7.x and `io.papermc.paper:paper-api:26.3.build.258-stable`, both with `provided` (`compileOnly` in Gradle).
- A module must have a whole number as `api-version` in `plugin.yml`:

```yaml
api-version: 700
```

This is the API level of UltiTools, not the Paper version. See [Module versioning](./module-versioning#version-selection-by-api-level) for how to choose it. Changing only this number does not make an old JAR work. It has to be compiled again.

If a module is not loaded, search the start-up log for these texts:

| Text in the log | Reason |
|---|---|
| `has no valid api-version` | It is missing or not a whole number |
| `below the minimum` | It is lower than `700`. This is still a 6.x JAR |
| `ULTI-6020` | It is higher than the UltiTools on the server. Upgrade UltiTools |

- To use classes of another server plugin, write `depend` or `softdepend` in `plugin.yml`. It worked without on 6.x. On 7.x you get a [missing class](./startup-phases#other-plugins-classes).
- UltiTools no longer comes with XSeries, obliviate-invs or UniversalScheduler. If you still need one, put it into your JAR and relocate its package.

## Commands {#command-migration}

Paper now registers the commands. Some formats that 6.x accepted stop the module from loading. Compare yours with the [rejected formats](../essentials/command/registration#rejected-formats).

These compile without an error, but players type them differently:

| Parameter | 6.x | 7.x |
|---|---|---|
| `boolean` | Input like `yes` became `false` | Only `true` and `false` |
| `Player` | `null` if the player was not found | The command is refused and the sender is told |
| `Location` | `world,x,y,z` | `x y z` in the sender's world. `~` works |
| `Material` | `DIAMOND` | `minecraft:diamond` |
| Arrays | Could be in the middle | Only at the end, written `<name...>` |
| Completion without candidates | Showed online players | Shows nothing |

Write `@AsyncCommand(processingMessageKey = …)` as `<namespace>:<path>`. If it is wrong there is only a warning, and the default text is shown.

## Text and languages {#messages-migration}

`i18n(...)` and `lang/` are gone. Use [`Messages`](../essentials/messages) now: {#removed-text-apis}

1. Move the texts from `lang/` to `src/main/resources/messages/<locale>.yml`. Keys become lowercase with dots, such as `home.set`.
2. Change `&a` and `§a` in the texts to MiniMessage, such as `<green>`. See [legacy color codes](../essentials/message/config-text#legacy-text).
3. If your source language is not English, write `source-language: zh`, for example, in `plugin.yml`. Without it English is assumed, and there is no error.
4. Use the injected `Messages` in code:

```java
// 6.x
player.sendMessage(String.format(i18n("Home %s set"), name));
// 7.x, with home.set: "Home <home> set" in messages/en.yml
messages.send(player, messages.key("home.set"), Arg.string("home", name));
```

::: warning Pass text typed by players only with Arg.string
If you join it into the message template, players can add clickable content to the message.
:::

### Translations changed by server owners {#legacy-language-files}

Old `lang/` files are not imported, and neither are the texts a server owner changed in them. The start-up log lists the old files it finds. Ask server owners to move their texts to [override files](../essentials/messages#operator-overrides) by hand.

If you changed the wording of a comment in a configuration file, list the old text in `@ConfigEntry(previousComments = …)`, or the old comment is not replaced. See [Configuration files](../essentials/config-file).

## Items and sounds {#items-and-sounds}

- Use Paper's own `Material` and `Sound`. The [table](./upgrading-to-7-api#xversionutils) shows how to replace each method of `XVersionUtils`. {#xversionutils-replacements}
- Use `Material.matchMaterial(name)` to turn text into a material. It does not know very old names and returns `null` for them, so check the result.
- Do not read sounds and enchantments in static fields.

`ItemStackBuilder` becomes [`ItemSpec`](../essentials/items), and the texts go into the message files: {#item-migration}

```java
// 6.x
ItemStack item = ItemStackBuilder.of(Material.DIAMOND).name("&aShop").amount(3).glow().build();
// 7.x
ItemSpec spec = ItemSpec.builder(Material.DIAMOND)
        .name(messages.key("shop.name")).amount(3).glint(true).build();
ItemStack item = itemRenderer.render(spec, player);
```

Item names are no longer italic by default. Put colours and styles into the text.

::: danger 6.x cannot read items saved by 7.x
`ItemStackUtils` reads items saved by 6.x, but 6.x cannot read what 7.x writes. Always back up before the upgrade. If reading fails, do not overwrite the old data with an empty inventory.
:::

## Scheduled tasks {#scheduler-and-screens}

- Tasks that use the Bukkit scheduler directly should use the injected [`Scheduler`](./scheduling/scheduler). Otherwise they keep running after the module is unloaded.
- `@Scheduled(async = true)` now counts real time. It no longer slows down when the server lags.
- `@Scheduled(delay = …)` must not be negative, or the module is not loaded. Write `0` for no delay.
- Do not submit tasks in `onUnregister()` or `@PreDestroy`. It throws an exception there.

## Screens {#gui-migration}

All the old chest pages were removed and have to be written again: {#chest-and-confirmation}

| 6.x | 7.x |
|---|---|
| `BaseInventoryPage` | Extend [`DeclarativeGui`](./declarative-gui) and return widgets from `build()` |
| `BasePaginationPage` | [`PagedGrid`](./ui/chest#paged) (from 7.10), or `GridView` in a `DeclarativeGui` |
| `BaseConfirmationPage`, `InventoryConfirm` | [`Confirm`](./ui-service#notice-and-confirm), shown with `UiService` |
| `ChatConfirm` | Send a [clickable chat prompt](./ui-service#chat-confirmation) yourself |

- If you already use `DeclarativeGui`, the parameters of its constructor and widgets changed. See the [table](./upgrading-to-7-api#gui). {#declarative-gui-constructors-and-widgets}
- A player can close a confirmation screen with Esc. Check `isCompleted()` before you read `value()`. {#confirm-migration}

## Notifications and holograms {#notifications-migration}

The text parameters of `NotificationService` are now `Text`, and times are `Duration`:

```java
// 6.x
notificationService.sendBossBarNotification(player, "Arena closes soon", 10);
// 7.x
notifications.sendBossBarNotification(
        player, Text.of(messages.key("arena.closing")), Duration.ofSeconds(10));
```

- These methods no longer return a `boolean`. The [table](./upgrading-to-7-api#notifications) has the other parameters.
- Sending another boss bar replaces the text of the last one and starts its time again.
- Toasts (`Toast`) have no replacement. Use a title or the action bar.

`Hologram` was removed too. Create a Paper `TextDisplay` yourself: {#display-and-toast}

```java
TextDisplay display = world.spawn(location, TextDisplay.class, d -> {
    d.text(messages.shared(Text.of(messages.key("hologram.welcome"))));
    d.setBillboard(Display.Billboard.CENTER);
    d.setPersistent(false);
});
// call display.remove() when you no longer need it
```

## Configuration {#config-migration}

- Configuration classes must be in your own JAR. Those in another JAR are no longer found, and there is no error. {#module-config-discovery}
- `@ConfigEntry(parser = …)` is gone. Use [`@ConfigConverterFor`](./config-converters). {#legacy-config-data}
- Old `Location` values can still be read. Once saved, they also have a `world_key`. To change the world by hand, change that. Changing `world` has no effect. See [saved locations](../essentials/config/types#saved-locations).
- If the path of `saveConfig(path, type)` is not registered, you now get an `IllegalStateException` instead of a null pointer exception. {#config-save-and-flush}
- If your main class uses the `UltiToolsPlugin` constructor with parameters and configuration is registered automatically, the configuration classes in your JAR are now registered too, and their files go into the resource directory. If one of them fails validation, the module does not load.

## External plugins {#external-paper-plugins}

The main class, `depend: [UltiTools]` and `UltiToolsAPI.connect(this)` stay as they are. The `api-version` of modules and `/upm` do not concern external plugins. Everything above applies, and there is more:

- **The injected `Plugin` is now your own plugin.** It used to be UltiTools. So the keys on items and entities (`NamespacedKey`), the data directory and `config.yml` are all somewhere else, and old data seems to be lost.
  - Keys: read the new key first. If it is missing, read `ultitools:<key>` and write the value to the new key.
  - Files: with the server stopped and backed up, move the files in `plugins/UltiTools/` that are yours to `plugins/<plugin name>/`. Do not move the whole directory.
- Classes with `@ConditionalOnConfig` are only registered if their key in the configuration is `true`, and there is no message. The configuration is read from your own data directory. {#injections-and-services-from-7-2}
- Call `UltiToolsAPI.disconnect(this)` only on the server thread. {#disconnect-threading-from-7-3}
- A service class with `@Transactional` or `@ExceptionCatch` must not be `final` or `sealed`, or have only private constructors. Otherwise `connect` fails.
- You can no longer inject the type `UltiTools`; `connect` fails if you do. If you need it, use `Bukkit.getPluginManager().getPlugin("UltiTools")`.

The framework's [7.1 compatibility notes](https://github.com/UltiKits/UltiTools-Reborn/blob/main/compatibility/7.1.md) have more examples.

## Rebuild and check the artifact {#rebuild-and-check}

1. Build again. If a module has a higher `api-version`, its own version goes up by one [MAJOR](./module-versioning#choosing-the-number).
2. Open the JAR and check that `main`, `version` and `api-version` in `plugin.yml` are right, that the language files are in `messages/`, and that UltiTools and Paper are not inside. A language file in the wrong place gives no error.
3. [Check the JAR](./binary-compatibility#check) to see that the oldest version you support has every method it uses.

## Back up the server {#before-upgrade}

1. If you updated modules with `/upm update` and have not restarted yet, restart once on 6.x so that the updates are applied. Otherwise 7.x goes back to the old JAR, which cannot be used.
2. Stop the server and back up the old UltiTools, the module JARs, the configuration, the worlds and the data together. If the data is in MySQL, back up the database too.
3. Have a 7.x JAR ready for every module you still use.
4. Check whether a module or plugin wrote files into `plugins/UltiTools/`. 7.x does not move them.

## Move to 7.x {#apply-and-recover}

1. Do it on a test server first, with a copy of the backup. Run commands, open screens, read old items and data, and look at the start-up log and `/ul list`.
2. Stop the real server and replace the module JARs in `plugins/UltiTools/plugins/` and the JAR of UltiTools itself. Keep only one copy of each module.
3. Start with a [supported Paper version](./older-servers#servers) and its Java, and wait until the start is complete. The first start [needs a network connection](../server/modules#first-start).

If something goes wrong, putting the old JARs back is not enough, because 7.x has already changed data. Restore the whole backup.

Modules that add custom enchantments, tags or data packs must use the [early hook](./startup-phases).

## Migration table {#migration-table}

The framework generates this table. It is meant for searching and has the replacement for every old class name. For methods, see [Old and new APIs](./upgrading-to-7-api).

<!-- @include: ../../.framework-bundle/migration.en.inc -->

## Where old links went {#moved}

| Old heading | Now at |
|---|---|
| Removed public APIs, other removed members | [Old and new APIs](./upgrading-to-7-api){#removed-public-apis .moved-anchor}, [members](./upgrading-to-7-api#members){#other-removed-members .moved-anchor} |
| Behavior changes in 7.1 through 7.18 | [Upgrading within 7.x](./upgrading-within-7){#later-changes .moved-anchor}, [7.1.0](./upgrading-within-7#v7-1){#_7-1-0 .moved-anchor}, [7.2.0](./upgrading-within-7#v7-1){#_7-2-0 .moved-anchor}, [7.3.0](./upgrading-within-7#v7-1){#_7-3-0 .moved-anchor}, [7.4.0](./upgrading-within-7#v7-1){#_7-4-0 .moved-anchor}, [7.5.0](./upgrading-within-7#v7-1){#_7-5-0 .moved-anchor}, [7.6.0](./upgrading-within-7#v7-1){#_7-6-0 .moved-anchor}, [7.7.0](./upgrading-within-7#v7-1){#_7-7-0 .moved-anchor}, [7.7.1](./upgrading-within-7#v7-1){#_7-7-1 .moved-anchor}, [7.7.2](./upgrading-within-7#v7-1){#_7-7-2 .moved-anchor}, [7.7.3](./upgrading-within-7#v7-1){#_7-7-3 .moved-anchor}, [7.7.4](./upgrading-within-7#v7-1){#_7-7-4 .moved-anchor}, [7.8.0](./upgrading-within-7#v7-8){#_7-8-0 .moved-anchor}, [7.9.0](./upgrading-within-7#v7-8){#_7-9-0 .moved-anchor}, [7.10.0](./upgrading-within-7#v7-8){#_7-10-0 .moved-anchor}, [7.10.1](./upgrading-within-7#v7-8){#_7-10-1 .moved-anchor}, [7.11.0](./upgrading-within-7#v7-11){#_7-11-0 .moved-anchor}, [7.12.0](./upgrading-within-7#v7-11){#_7-12-0 .moved-anchor}, [7.12.1](./upgrading-within-7#v7-11){#_7-12-1 .moved-anchor}, [7.12.2](./upgrading-within-7#v7-11){#_7-12-2 .moved-anchor}, [7.13.0](./upgrading-within-7#v7-13){#_7-13-0 .moved-anchor}, [7.13.1](./upgrading-within-7#v7-13){#_7-13-1 .moved-anchor}, [7.14.0](./upgrading-within-7#v7-13){#_7-14-0 .moved-anchor}, [7.14.1](./upgrading-within-7#v7-13){#_7-14-1 .moved-anchor}, [7.15.0](./upgrading-within-7#v7-13){#_7-15-0 .moved-anchor}, [7.15.1](./upgrading-within-7#v7-13){#_7-15-1 .moved-anchor}, [7.15.2](./upgrading-within-7#v7-13){#_7-15-2 .moved-anchor}, [7.16.0](./upgrading-within-7#v7-13){#upgrade-716 .moved-anchor} |
| Headings from before 7.0 | [Existing language files](#legacy-language-files){#existing-language-files .moved-anchor}, [declaring languages](#messages-migration){#declaring-languages-is-deprecated .moved-anchor} |
| Injection identity and data ownership from 7.1 | [External plugins](#external-paper-plugins){#injection-identity-and-data-ownership-from-7-1 .moved-anchor} |
