# Player Toggles <Badge type="info" text="7.14+" />

Some features should be up to the player, such as a scoreboard or automatic selling. Register a toggle with `PlayerToggles`, and UltiTools stores the choice of each player and shows all toggles on one settings page, which players open with `/settings`. You write no table, command or screen.

Modules and external plugins can both use it.

## Basic Usage {#basic-usage}

Register the toggle once, and ask `isOn` each time you act:

<<< @/../examples/src/main/java/com/ultikits/docs/toggles/BoardToggle.java

| Argument of `define` | Meaning |
|---|---|
| `id` | The name of the toggle: 1 to 64 characters of `a-z`, `0-9`, `_` and `-`. If you change it later, earlier choices are lost. Registering the same `id` twice throws `IllegalStateException` |
| `name` | The text on the settings page. Say what happens when the toggle is on |
| `byDefault` | The value for players who never chose. It is asked each time, so a changed configuration applies at once |

`toggle.scoreboard` is a key in your [language files](../essentials/messages#language-files), and `MineConfig` is a [configuration class](../essentials/config-file) of your own.

::: warning UltiTools does not switch your feature on or off
Your code is not told when a player changes a choice. Ask `isOn` each time you act or refresh. For a lasting effect such as flying, check regularly and remove it yourself once the answer is off.
:::

### Modules {#modules}

Write `api-version: 71400` in `plugin.yml`. See [Version selection by API level](./module-versioning#version-selection-by-api-level).

### External Plugins {#external-plugins}

Components inject it as usual. In the main class, get it after `connect`:

<<< @/../examples/src/main/java/com/ultikits/docs/toggles/BoardPlugin.java#enable

## Before the Choice Is Known {#unknown-choices}

UltiTools reads the choices while the player logs in, and the login waits up to 2 seconds for them. In `PlayerJoinEvent` they are therefore usually there. If the database is slow or the read fails, the player can still join, and UltiTools goes on reading after the join. Until then, `isOn` returns the default.

If a wrong answer would cost the player something, give a safe answer with `whenUnavailable`:

<<< @/../examples/src/main/java/com/ultikits/docs/toggles/MineToggles.java#safe

The safe answer is not always `false`. Automatic selling should be off, and automatic locking should be on.

`isOn` is only for online players. For offline players, use [`storedChoice`](#own-commands).

## Order of Decisions {#order}

From top to bottom, the first line that applies decides:

| Situation | Result | `reason` |
|---|---|---|
| The player lacks the permission given to `permission(...)` | Off | `NO_PERMISSION` |
| The server owner has fixed it to on or off | The fixed value | `FIXED` |
| The choice is not known yet, or the value the server owner wrote is invalid | The value of `whenUnavailable`, or the default without one | `UNAVAILABLE` |
| The player has chosen | The choice | `CHOSEN` |
| The player has never chosen | The default | `DEFAULT` |

A choice stays stored while the player lacks the permission, and applies again once they have it.

Use `reason` to tell a player why something did not happen. More reasons may be added later, so write a `default`:

<<< @/../examples/src/main/java/com/ultikits/docs/toggles/MineToggles.java#reason

`isOn` and `reason` only read memory. You can call them often and on any thread. If the toggle has a permission, whether other threads are safe depends on the permission plugin of the server.

## Settings Page {#settings-page}

`/settings` lists all toggles that the player can change, and stores them when the player clicks `Save`. Toggles that the server owner has fixed are shown as text only. Toggles without permission are left out.

- The command exists only if at least one toggle is registered during start-up. For toggles registered later, it appears after a restart.
- If another plugin uses the command name, that plugin keeps it, and the log says so.
- The page does not know your rules. If a toggle must not change at certain times, such as in a fight, do not register it here.

Server owners can [rename the command, switch the page off or fix a toggle](../server/player-features#settings-page).

## Your Own Commands {#own-commands}

`choose` stores a choice and `storedChoice` reads one, also for offline players. Both return a `CompletableFuture`:

<<< @/../examples/src/main/java/com/ultikits/docs/toggles/HideBoard.java#choose

- `choose` checks neither the permission nor who calls it. Check both in your command.
- The result mostly arrives on an async thread. Switch to the [thread of the player](./scheduled-tasks#scheduler-api) before you use the Bukkit API.
- After a failure, do not say that the setting was not changed. If the connection broke while saving, the choice may have been stored. Ask the player to look again later.

## Storage {#storage}

Only choices that players made are stored. Everybody else follows your default. The choices stay when your module is removed.

- With the `json` store, a choice is written to the file within 10 seconds, and a server crash before that loses it. SQLite and MySQL do not have this problem.
- Servers that share one MySQL database share the choices. After a change on another server, the player has to join again or open `/settings` to see it on this one.
- If the table cannot be opened, your module still starts, and the choices are unknown until the problem is solved.
