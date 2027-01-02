---
description: "For server owners: change the settings page that players open with /settings, and give back an inventory that a minigame kept."
---

# Player Feature Settings <Badge type="info" text="7.14+" />

This page is for server owners. It shows how to change the settings page for players, and what to do if an inventory that a minigame keeps for a player causes trouble.

## Settings Page for Players {#settings-page}

Modules and plugins can let players switch some features on and off. Players open the page with `/settings`. You configure it in `plugins/UltiTools/config.yml`:

```yaml
player-settings:
  enabled: true
  command: settings
  fixed:
    module:MyMine/scoreboard: off
```

As of v7.18.0, an update adds this section to an existing `config.yml`, with nothing after `fixed:`. Write one line for each toggle directly below `fixed:`, two spaces deeper than `fixed`.

| Setting | What it does |
|---|---|
| `enabled` | `false` removes the page. Toggles then follow earlier choices, and otherwise their defaults |
| `command` | The command that opens the page. If another plugin uses the same name, that plugin keeps it, and the log says so |
| `fixed` | Sets a toggle to `on` or `off` for all players. They cannot change it |

- The start-up log lists the IDs: `module:<module>/<name>` for modules, and `plugin:<plugin name>/<name>` for plugins.
- If a toggle needs a permission, it stays off for players without it, even when you fix it to `on`.
- After a change to `fixed`, run `/ul reload`. `enabled` and `command` need a restart.
- If an ID is wrong or a value is neither `on` nor `off`, the log and the reply of `/ul reload` say so.

## Holds That Cannot Be Read {#unreadable-hold}

Minigames can [keep the inventory and the experience](../advanced/player-holds) of a player. The things are in the save file of that player. If the file is damaged, or was written by a newer version, UltiTools cannot read them. It changes nothing. The player gets a message on every join, and a `SEVERE` line in the log names the file.

- If the log asks for a newer version, go back to that newer server and UltiTools version and let the player join again.
- If the log says that the record is damaged, stop the server and restore the file from a backup.

No command removes such a record. Until it is solved, minigames cannot take the inventory of this player again.

## Going Back to a Version Before 7.14 {#downgrade}

End all minigames first, wait until all players have their own inventory again, and then stop the server normally.

An older version does not know these records, so the player keeps the inventory of the game. When you later return to 7.14 or newer, players get their own things back on joining, and everything they have in the inventory by then is replaced.
