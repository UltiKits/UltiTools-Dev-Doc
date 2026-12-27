# Player Toggles

As of v7.14.0, `PlayerToggles` registers switches that each player can turn on or off for themselves, such as a scoreboard or automatic selling. The framework stores the choices and shows all switches on one settings page, which players open with `/settings`. You write no table, command or screen.

## Basic Usage

Inject `PlayerToggles`, register the toggle once, and ask it whenever you act:

```java
package com.example.mine;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.services.PlayerToggle;
import com.ultikits.ultitools.services.PlayerToggles;
import com.ultikits.ultitools.text.Messages;
import org.bukkit.entity.Player;

@Service
public class BoardToggle {
    private final PlayerToggle board;

    public BoardToggle(PlayerToggles toggles, Messages messages, MineConfig config) {
        board = toggles.define("scoreboard", messages.text("toggle.scoreboard"), config::isScoreboardShown)
                .register();
    }

    public void refresh(Player player) {
        if (board.isOn(player)) {
            // Show or update the scoreboard.
        } else {
            // Hide it, if it is shown.
        }
    }
}
```

| Argument of `define` | Meaning |
| --- | --- |
| `id` | Identifies the toggle in your module or plugin: 1 to 64 characters of `a-z`, `0-9`, `_` and `-`. If you change it later, the stored choices no longer apply |
| `name` | What players see on the settings page. Describe what the toggle does when it is on |
| `byDefault` | The value for players who never chose. It is asked each time, so a value from your configuration applies as soon as it changes |

`toggle.scoreboard` is a key in your [language files](../essentials/messages#language-files), and `MineConfig` is a [configuration class](../essentials/config-file) of your own.

::: warning The framework applies no effects
Nothing is called when an answer changes. Ask `isOn` each time you act or refresh, also for effects that last, such as flying. Remove such an effect yourself once the answer is off.
:::

### Modules

Declare `api-version: 71400` in the module's `plugin.yml`. See [Version selection by API level](./module-versioning#version-selection-by-api-level).

### External Plugins

A component of a connected plugin injects `PlayerToggles` in the same way. The main class can also get the service after `connect` has returned:

```java
package com.example.myplugin;

import com.ultikits.ultitools.api.UltiToolsAPI;
import com.ultikits.ultitools.services.PlayerToggle;
import com.ultikits.ultitools.services.PlayerToggles;
import com.ultikits.ultitools.text.Messages;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class MyPlugin extends JavaPlugin {
    private PlayerToggle board;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        UltiToolsAPI.connect(this);
        PlayerToggles toggles = UltiToolsAPI.getBeanRegistry(this).getBean(PlayerToggles.class);
        Messages messages = UltiToolsAPI.getBeanRegistry(this).getBean(Messages.class);
        board = toggles.define("scoreboard", messages.text("toggle.scoreboard"),
                () -> getConfig().getBoolean("scoreboard", true)).register();
    }

    public boolean showsBoard(Player player) {
        return board.isOn(player);
    }

    @Override
    public void onDisable() {
        UltiToolsAPI.disconnect(this);
    }
}
```

The plugin needs UltiTools 7.14.0 or later on the server.

## Unknown Choices {#unknown-choices}

A player's choice is unknown while the database cannot be read. `isOn` then answers with your default value. That is fine for a toggle that only changes what a player sees. If a wrong answer can cost the player items or money, you must name the safe answer with `whenUnavailable`:

```java
package com.example.mine;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.services.PlayerToggle;
import com.ultikits.ultitools.services.PlayerToggles;
import com.ultikits.ultitools.text.Messages;

@Service
public class MineToggles {
    private final PlayerToggle autoSell;
    private final PlayerToggle autoLock;

    public MineToggles(PlayerToggles toggles, Messages messages, MineConfig config) {
        // A sold item is gone, so do not sell while the choice is unknown.
        autoSell = toggles.define("auto-sell", messages.text("toggle.auto-sell"), config::isAutoSell)
                .permission("mine.autosell")
                .whenUnavailable(false)
                .register();
        // An unlocked chest can be emptied, so lock it while the choice is unknown.
        autoLock = toggles.define("auto-lock", messages.text("toggle.auto-lock"), config::isAutoLock)
                .whenUnavailable(true)
                .register();
    }

    public PlayerToggle autoSell() {
        return autoSell;
    }

    public PlayerToggle autoLock() {
        return autoLock;
    }
}
```

The safe answer is not always `false`. For automatic selling it is off, and for automatic locking it is on.

The framework reads the choices while a player logs in, so listeners of `PlayerJoinEvent` normally get the player's own choice. Reading delays the login by at most two seconds and never refuses the player. The choice is unknown for a moment longer, until it has been read after the join, in these cases:

- Reading took longer than two seconds.
- Very many players log in at once.
- More than ten minutes passed between login and join, for example while a resource pack was downloaded.
- The player was already online when the first toggle was registered.

`isOn` is meant for online players. After the player has left, the choice is unknown too. Use `storedChoice` for offline players.

## Order of Decisions {#order}

The first line that applies decides:

| Situation | Answer | `reason` |
| --- | --- | --- |
| The player lacks the permission given to `permission(node)` | Off | `NO_PERMISSION` |
| The server owner fixed the toggle to `on` or `off` in `config.yml` | The fixed value | `FIXED` |
| The choice is unknown, or the value that the server owner fixed is neither `on` nor `off` | `whenUnavailable`, or else the default | `UNAVAILABLE` |
| The player chose | The choice | `CHOSEN` |
| The player never chose | The default | `DEFAULT` |

A choice stays stored while the player lacks the permission, and applies again once they have it. A toggle that the server owner fixed to on is still off for players without its permission.

Use `reason(player)` to explain why something did not happen. More reasons may be added, so give the `switch` a `default`:

```java
switch (autoSell.reason(player)) {
    case NO_PERMISSION -> messages.sendPath(player, "auto-sell.no-permission");
    case FIXED -> messages.sendPath(player, "auto-sell.fixed");
    case UNAVAILABLE -> messages.sendPath(player, "auto-sell.try-later");
    default -> messages.sendPath(player, "auto-sell.off");
}
```

`isOn` and `reason` only read memory and can be called for every block that is broken, on any thread. If the toggle has a permission, asking on another thread is only as safe as the server's permission plugin.

## Settings Page {#settings-page}

`/settings` shows every toggle that the player can change, with the name of the module or plugin in front. Toggles that the server owner fixed are shown as text, and toggles without permission are left out. The choices are stored when the player presses `Save`.

- The command exists only if a toggle was registered when commands were set up during startup. If the first toggle is registered later, the command appears after the next restart.
- If another plugin already uses the command name, that plugin keeps it and the log names it. Server owners can choose another name.
- The page does not know your own rules. Do not register a toggle that must not change at certain times, for example during a fight.

Server owners rename or switch off the page, and fix toggles for all players who may use them, under `player-settings` in the framework's `config.yml`. The startup log lists the full IDs, such as `module:MyMine/scoreboard` and `plugin:MyPlugin/scoreboard`.

## Your Own Commands {#own-commands}

`choose` stores a choice, for example from a command of your own. `storedChoice` reads one. Both also work for offline players and return a `CompletableFuture`:

```java
board.choose(player.getUniqueId(), false).whenComplete((done, failure) -> {
    if (failure == null) {
        messages.sendPath(player, "board.hidden");
    } else {
        messages.sendPath(player, "board.not-changed");
    }
});
```

- `choose` checks neither the permission nor who asks. Check both in your command.
- If the player is online, `isOn` knows the new choice before the future completes.
- The future usually completes on an async thread. If the table is not open, it has already failed, and your callback runs on the calling thread. Use a [scheduler context](./scheduled-tasks#scheduler-api) before you use the Bukkit API.
- After a failure, tell the player that the setting was not changed. If the connection broke during the write, the choice may still have been stored.

## Storage {#storage}

Choices are stored in the table `ultitools_player_toggles` of the configured [storage](../essentials/data-storage), which the framework creates when the first toggle is registered. Only choices are stored. A player who never chose follows your default, also when you change it.

- Choices belong to your module or plugin by its name and stay stored while it is not installed.
- With SQLite and MySQL, a choice survives a server crash once the future has completed. With JSON, it reaches the disk with the next periodic write (`datasource.flushRate`, 10 seconds by default).
- Servers that share one MySQL database share the choices. A player who is online on two servers at once sees a choice from the other server after opening `/settings` or joining there again, or after a call of `storedChoice`.
- If the table cannot be opened, your module or plugin still starts. The choices are unknown until a later attempt succeeds. The framework tries again after 5 to 60 seconds.
- Registering the same ID twice throws `IllegalStateException`. An ID with other characters throws `IllegalArgumentException`.
