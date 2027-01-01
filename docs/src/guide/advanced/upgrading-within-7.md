# Upgrading Within 7.x

Moving from one 7.x version to a newer one usually needs no code change and no new build. This page lists only the changes to be careful with. Most of them give no error, but they affect data, permissions or players' items.

Find your current version and read every row after it. The [release notes](../release-notes/7.16.0) list everything that changed in each version. If you come from 6.x, see [Migrating from UltiTools 6.x](./upgrading-to-7).

::: tip When you use a new feature
Raise [`api-version`](./module-versioning#version-selection-by-api-level) in a module, and [check the version yourself](./external-plugin-api#version-check) in an external plugin. Neither is needed if you only install a newer UltiTools.
:::

## 7.1.0 to 7.7.4 {#v7-1}

| Version | What to check | What to do |
|---|---|---|
| 7.1.0 | In an external plugin, the injected `Plugin` is now your own plugin, so the data directory and keys changed too | [Move old data](./upgrading-to-7#external-paper-plugins) yourself |
| 7.2.0 | Configuration classes are only looked for in your own JAR. Others are no longer registered | Put the configuration classes into your JAR |
| 7.2.0 | In an external plugin, a class with `@ConditionalOnConfig` is not registered unless its key is `true` | Check the key in the configuration file |
| 7.7.3 | `UUID` data that was stored wrongly on MySQL is not repaired by the upgrade | See the [7.7.3 release notes](../release-notes/7.7.3) |

## 7.8.0 to 7.10.1 {#v7-8}

| Version | What to check | What to do |
|---|---|---|
| 7.8.0 | Searching a `String` column with a number may match other rows than before | Look at the rows with `getAll` before you delete or change them |
| 7.8.0 | MySQL reports an error after 30 seconds without an answer, but the write may have succeeded | Check first, then retry |
| 7.8.0 | SQLite may lose the last few writes in a power failure | If that is not acceptable, set `sqlite.synchronous` to `FULL` |
| 7.9.0 | Characters written to a MySQL `latin1` table earlier may be damaged | Back up, then [correct them by hand](../release-notes/7.9.0#characters-stored-in-latin1-tables-on-mysql) |
| 7.9.0 | If a sensitive command is registered too late, its parameters are written to a log on disk | Register [sensitive commands](./panel-integration#sensitive-commands) at start-up |
| 7.10.0 | API levels are made differently. `getPluginVersion() >= 800` is also true on 7.10.0 | Write `80000` to compare with 8.0.0 |
| 7.10.0 | `permissions:` in a module's `plugin.yml` now works. `default: true` gives the permission to every player | Check every entry |
| 7.10.0 | Enum values in the wrong case, such as `both`, now take effect | Look for enum warnings in the log before upgrading |
| 7.10.0 | UltiTools does not start any more if the storage you chose is unavailable | Make sure MySQL can be reached before upgrading |
| 7.10.1 | UltiTools does not start any more if `config.yml` cannot be read | Check the file before upgrading |

## 7.11.0 to 7.12.2 {#v7-11}

| Version | What to check | What to do |
|---|---|---|
| 7.11.0, 7.12.0 | On a server linked to UltiCloud, the switches `file-read`, `file-write`, `commands` and `monitoring` allow more, for example downloading and uploading files | The owner checks `ultipanel.capabilities`. See [Panel integration](./panel-integration#capabilities-7-11) |
| 7.11.0 | Giving something back with `DataOperator#modify` during unload may overwrite a change the player just made | Use [`PlayerData#change`](./player-cache#player-data-unload) |
| 7.12.1 | If your new version converts stored data and the module is replaced while running, the old copy writes the old value back at the end | Update with the server stopped |
| 7.12.2 | A click listener with `ignoreCancelled = true` no longer gets empty clicks outside a chest screen of the framework | Remove it if you need these clicks |

## 7.13.0 to 7.16.0 {#v7-13}

| Version | What to check | What to do |
|---|---|---|
| 7.13.0 | After you change a number setting to `Duration`, a number in an old file is ignored and the default is used | Name the old unit with [`bareNumber`](../essentials/config-file#bare-numbers) |
| 7.13.1 | Items you put directly into a chest screen of the framework are taken out again | Use [`GridSession.update`](./ui-service#redrawing) |
| 7.14.0 | The framework creates a table named `ultitools_player_toggles` | Do not use this name for a table of yours |
| 7.14.0 | Items for a player do not arrive while another module is [holding the player's inventory](./player-holds) | Check `Delivery.undelivered()` |
| 7.14.0 | Going back to an older version loses the items being held | End every game that uses `PlayerHolds`, then stop the server normally. See [downgrades](./player-holds#downgrades) |
| 7.14.1 | Columns with an alias from `@SerializedName` can be read again | Values already overwritten are lost |
| 7.16.0 | A confirmation screen may close without an answer | Check `isCompleted()` before `value()` |
| 7.16.0 | A dialog is not shown if one text in it is longer than 65,535 bytes | Split the text |
| 7.16.0 | A list of options from another caller may be empty, and then the index of the exit button is `-1` | Check `options().isEmpty()` first |

## When you recompile {#recompile}

The framework adds members to its enums and interfaces. If your code has a `switch` over `Text`, `Arg`, `Capability` or `UiIntent`, give it a `default` branch. Without one, an old JAR throws `MatchException` when it meets a new member, and the code no longer compiles.

## For server owners {#owners}

What a server owner does before installing a newer UltiTools is described in [Replacing UltiTools](../server/modules#upgrade).
