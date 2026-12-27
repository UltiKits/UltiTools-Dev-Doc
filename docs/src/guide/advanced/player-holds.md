# Player Holds

As of v7.14.0, `PlayerHolds` keeps a player's inventory and experience safe for the length of a game and gives them back unchanged. The things also come back after a quit, a crash, a server stop, or an unload of your module or plugin. You write no file, table or recovery code.

```java
holds.take(player, Part.INVENTORY, Part.EXPERIENCE); // refuses, or takes everything
player.getInventory().addItem(new ItemStack(Material.WOODEN_SWORD));
// ... the game ...
holds.giveBack(player); // every slot and the experience are as before
```

## Basic Usage

Inject `PlayerHolds`. Call `take` when the game starts and `giveBack` when it ends:

```java
package com.example.arena;

import com.ultikits.ultitools.abstracts.command.BaseCommandExecutor;
import com.ultikits.ultitools.annotations.command.CmdExecutor;
import com.ultikits.ultitools.annotations.command.CmdMapping;
import com.ultikits.ultitools.annotations.command.CmdSender;
import com.ultikits.ultitools.annotations.command.CmdTarget;
import com.ultikits.ultitools.services.PlayerHolds;
import com.ultikits.ultitools.services.PlayerHolds.Part;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

@CmdExecutor(alias = {"arena"}, permission = "arena.play", description = "Play in the arena")
@CmdTarget(CmdTarget.CmdTargetType.PLAYER)
public class ArenaCommand extends BaseCommandExecutor {
    private final PlayerHolds holds;

    public ArenaCommand(PlayerHolds holds) {
        this.holds = holds;
    }

    @CmdMapping(format = "join")
    public void join(@CmdSender Player player) {
        if (holds.isHeld(player)) {
            return; // already in the game: take would return normally, and the sword would be given again
        }
        // Check everything else first, such as a free place. This line refuses or succeeds completely.
        holds.take(player, Part.INVENTORY, Part.EXPERIENCE);
        player.getInventory().addItem(new ItemStack(Material.WOODEN_SWORD));
    }

    @CmdMapping(format = "leave")
    public void leave(@CmdSender Player player) {
        holds.giveBack(player);
    }

    @Override
    protected void handleHelp(CommandSender sender) { }
}
```

| Method | Effect |
| --- | --- |
| `take(player, parts...)` | Keeps the named parts and empties them, or throws a [`Refusal`](#refusals) and changes nothing |
| `giveBack(player)` | Puts everything back. Returns `true` if you hold nothing of the player any more |
| `isHeld(player)` | Whether you hold anything of the player |

| Part | What is taken |
| --- | --- |
| `INVENTORY` | All slots with armor and offhand. Afterwards the inventory is empty |
| `EXPERIENCE` | Level, progress and total. Afterwards all three are zero |

- Name all parts in one call. If you already hold all of them, `take` returns normally and keeps the first originals. If the code after it must run only once, check `isHeld` first. If you hold only some of them, it throws `IllegalStateException`.
- `take` for the inventory closes the player's open inventory first, which returns what lies on the cursor or in a crafting grid. `giveBack` closes it as well.
- Call all methods on the server thread. Other threads get an `IllegalStateException`.
- Health, potion effects, game mode, ender chests and the location are not kept.

### Modules

Declare `api-version: 71400` in the module's `plugin.yml`. See [Version selection by API level](./module-versioning#version-selection-by-api-level).

### External Plugins

A component of a connected plugin injects `PlayerHolds` in the same way. The main class can get it after `connect` has returned:

```java
package com.example.arenaplugin;

import com.ultikits.ultitools.api.UltiToolsAPI;
import com.ultikits.ultitools.services.PlayerHolds;
import com.ultikits.ultitools.services.PlayerHolds.Part;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class ArenaPlugin extends JavaPlugin {
    private PlayerHolds holds;

    @Override
    public void onEnable() {
        UltiToolsAPI.connect(this);
        holds = UltiToolsAPI.getBeanRegistry(this).getBean(PlayerHolds.class);
    }

    public void startGame(Player player) {
        holds.take(player, Part.INVENTORY, Part.EXPERIENCE);
    }

    public void endGame(Player player) {
        holds.giveBack(player);
    }

    @Override
    public void onDisable() {
        UltiToolsAPI.disconnect(this);
    }
}
```

Declare `depend: [UltiTools]`, so that your plugin is disabled before UltiTools. The plugin needs UltiTools 7.14.0 or later on the server.

## Items Gained During the Game {#void}

Giving back replaces the inventory and the experience and adds nothing. Everything the player gained meanwhile is void, including vote rewards, `/give` and items picked up. `PlayerHolds` is therefore not suited to a login screen or a staff mode in which players keep what they gain.

Give prizes with [`OwedItems`](../essentials/items#owed-items). They wait until the player has their own inventory again:

```java
owed.give(winner.getUniqueId(), List.of(new ItemStack(Material.DIAMOND, 3)), "arena prize");
holds.giveBack(winner);
```

Items can also leave the game. If they should not, block dropping them and putting them into ender chests and other containers.

While you hold an inventory, deliveries of other modules and plugins wait or count as undelivered:

| Delivery | Result |
| --- | --- |
| `OwedItems` of any owner | Stays `WAITING` and is delivered after the hand-back |
| `UiService.deliver` and `canDeliver` of another owner | Every item is undelivered, and `canDeliver` returns `false` |
| A container of another owner that returns items | They go to its undelivered handler |
| Your own `deliver` and containers | The items go into the inventory of the game and are void with it |

## Calls in Events {#events}

In a `PlayerInteractEvent`, `PlayerInteractEntityEvent` or `PlayerInteractAtEntityEvent`, call `setCancelled(true)` before `take` or `giveBack`. Otherwise the server finishes the interaction with the wrong item.

In every other event about an item or an open inventory, such as dropping, placing, consuming, shooting, picking up, clicking, dragging or closing, call `take` or `giveBack` on the next tick. Cancel the event as well if it should have no effect. Otherwise the server can finish the event with the wrong inventory, also after it was cancelled.

```java
package com.example.arena;

import com.ultikits.ultitools.annotations.EventListener;
import com.ultikits.ultitools.exceptions.Refusal;
import com.ultikits.ultitools.scheduling.Scheduler;
import com.ultikits.ultitools.services.PlayerHolds;
import com.ultikits.ultitools.services.PlayerHolds.Part;
import com.ultikits.ultitools.text.Messages;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;

@EventListener
public class ArenaListener implements Listener {
    private final PlayerHolds holds;
    private final Messages messages;
    private final Scheduler scheduler;
    private final ArenaMap map;

    public ArenaListener(PlayerHolds holds, Messages messages, Scheduler scheduler, ArenaMap map) {
        this.holds = holds;
        this.messages = messages;
        this.scheduler = scheduler;
        this.map = map;
    }

    @EventHandler
    public void onSign(PlayerInteractEvent event) {
        if (!map.isJoinSign(event.getClickedBlock())) {
            return;
        }
        event.setCancelled(true); // before take or giveBack
        try {
            holds.take(event.getPlayer(), Part.INVENTORY, Part.EXPERIENCE);
        } catch (Refusal refusal) {
            messages.send(event.getPlayer(), refusal.getText());
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (!holds.isHeld(player)) {
            return;
        }
        event.setCancelled(true); // nothing leaves the arena
        if (event.getItemDrop().getItemStack().getType() == Material.BARRIER) {
            // Dropping the exit item ends the game, on the next tick.
            scheduler.entity(player).run(() -> holds.giveBack(player));
        }
    }
}
```

`ArenaMap` stands for a component of your own that knows the places of the arena.

## When Things Are Given Back {#give-back}

| Situation | When the player gets everything back |
| --- | --- |
| You call `giveBack` | At once |
| You call `giveBack` for a dead player | On the respawn. `giveBack` returns `false` |
| The player quits | At the end of `PlayerQuitEvent`, before the server saves the player |
| Your module unloads or fails to start, or your plugin is disabled or disconnects | On the next tick |
| The server stops | After all modules and plugins have ended, before the server saves the players |
| The server crashes | On the next join, also if your module or plugin is no longer installed |

Your own clean-up runs first. Quit listeners below `MONITOR`, `onUnregister()`, `@PreDestroy` and `onDisable()` may clear the inventory as usual, because it is still the one of the game. They can call `giveBack` or leave it to the framework. Do not clear inventories in a quit listener at `MONITOR`.

### Deaths {#deaths}

A death does not end the hold. The player respawns in the game. If a death should end it, call `giveBack` in the death event:

```java
@EventHandler
public void onDeath(PlayerDeathEvent event) {
    if (holds.isHeld(event.getPlayer())) {
        event.getDrops().clear(); // the items of the game stay in the game
        event.setDroppedExp(0);
        holds.giveBack(event.getPlayer()); // false: the hand-back follows on the respawn
    }
}
```

The example is for a hold of both parts. If you hold only one part, clear only the drops or only the experience, because the other belongs to the player.

### New Versions of a Module {#new-versions}

The owner of a hold is your module or plugin, by its name. A new version that replaces the running one therefore still holds what the old one took, and no player is given anything back. When your code starts, look at the online players with `isHeld`, and call `giveBack` for each game that you do not continue.

### Crashes {#crashes}

The originals are stored in the player's own save file, together with the inventory. After a crash, the file has the state from before or after `take`, never half of it. The player gets their things back on joining, before listeners of `PlayerJoinEvent` above `LOWEST` run.

Only the things come back. The framework does not move the player, so send away whoever joins inside your arena. This component covers both cases:

```java
package com.example.arena;

import com.ultikits.ultitools.annotations.EventListener;
import com.ultikits.ultitools.annotations.PostConstruct;
import com.ultikits.ultitools.services.PlayerHolds;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

@EventListener
public class ArenaRecovery implements Listener {
    private final PlayerHolds holds;
    private final ArenaMap map;

    public ArenaRecovery(PlayerHolds holds, ArenaMap map) {
        this.holds = holds;
        this.map = map;
    }

    /** A replaced version may have left players in a game that this version does not continue. */
    @PostConstruct
    public void endOldGames() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (holds.isHeld(player)) {
                holds.giveBack(player);
                player.teleportAsync(map.lobby());
            }
        }
    }

    /** After a crash the player has their own things again, but still stands in the arena. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (map.contains(event.getPlayer().getLocation())) {
            event.getPlayer().teleportAsync(map.lobby());
        }
    }
}
```

## Refusals {#refusals}

If the things cannot be kept safely, `take` changes nothing and throws a `Refusal` with a text for the player. In commands and menu buttons the framework [shows the text](./exception-handling#refusals). In event listeners and scheduled tasks, catch it and send `getText()` yourself.

| Reason | Text for the player |
| --- | --- |
| Another module or plugin holds the player | Not possible now: `<owner>` is still keeping your things. Leave there first. |
| The player is dead | Not possible while you are dead. |
| The items on the cursor or in an open screen do not fit into the inventory | Your inventory has no room for what you are holding or have in an open screen. Make room first. |
| An item cannot be stored | The item in slot `<slot>` of your inventory cannot be kept safely. Put it into a chest first. |
| The server does not save the player, for example with `players.disable-saving: true` in `spigot.yml` | Not possible now: this server is not saving your inventory. Tell an administrator. |
| A stored hold [cannot be read](#unreadable) | Your things are being kept, but could not be given back. They are not lost. Tell an administrator. |

A player can be held by one owner at a time. Two games of one module share one hold: if one gives back, the other holds nothing either.

## Your Own Containers {#containers}

What a [`SlotContainer`](./ui-service) of yours returns to a held player goes into the inventory of the game and is void with it. If a container has things that the player owned before the game, end it before you call `take`.

A container can also outlast the game, for example the chest of a team. What the player put in while you held their inventory no longer belongs to them after the game. When the container ends, its undelivered handler gets these items with the UUID `00000000-0000-0000-0000-000000000000`. Discard them there:

```java
package com.example.arena;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.services.OwedItems;
import com.ultikits.ultitools.ui.ContainerSpec;
import com.ultikits.ultitools.ui.Disposition;
import com.ultikits.ultitools.ui.UndeliveredHandler;
import java.util.UUID;

@Service
public class TeamChests {
    private static final UUID NOBODY = new UUID(0, 0);

    private final OwedItems owed;

    public TeamChests(OwedItems owed) {
        this.owed = owed;
    }

    public ContainerSpec teamChest() {
        UndeliveredHandler keep = owed.handler("team chest");
        return ContainerSpec.storage(27)
                .disposition(Disposition.RETURN_TO_CONTRIBUTORS)
                .endWhenUnviewed(false)
                .undelivered((player, items) -> {
                    if (!player.equals(NOBODY)) { // Items of a finished game belong to nobody: discard them.
                        keep.undelivered(player, items);
                    }
                })
                .build();
    }
}
```

Without this check, `owed.handler` stores a record that belongs to no player, and logs a warning.

## Storage {#storage}

A hold is stored in the player's persistent data as `ultitools:player_hold`. There is no table, no setting and no command. A server where nothing calls `take` stores nothing.

### Unreadable Holds {#unreadable}

A stored hold can be damaged, or written by a newer version of UltiTools or Minecraft. The framework then changes neither the hold nor the inventory. On every join it tells the player and logs a `SEVERE` line with the player's save file, and `take` is refused for that player. No command removes such a hold. The log line tells the server owner what to do: start the newer versions again, or stop the server and restore the file from a backup.

### Downgrades {#downgrades}

End all games before a server goes back to a version below 7.14.0, and stop it normally. An older version does not know the hold, so the player keeps the inventory of the game there. When 7.14.0 or later runs again and the player joins, their own things replace everything they have by then.

## Known Limitations {#limitations}

- Other plugins that replace the whole inventory, clear the player's persistent data or synchronize inventories between servers do not know about a hold. Give back before you send a player to another server. With one inventory per world, teleport first and then take, and give back first and then teleport.
- If another plugin calls `Player#saveData()` off the server thread at the moment of the hand-back, the file can miss items until the next save. A crash before that save loses them.
- Items that a screen of another plugin returns later go into the inventory that the player has then.
- A plugin that does not declare `depend: [UltiTools]` can be disabled after UltiTools. Everything is given back by then, so it must not clear inventories in `onDisable()`.
- The more data an inventory contains, the longer `take` needs on the server thread. An inventory full of shulker boxes with written books can take a second or more.
