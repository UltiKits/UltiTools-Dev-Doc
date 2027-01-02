---
description: "For server owners: where the configuration files of UltiTools modules and plugins are, how to edit and reload them, and what to do about errors."
---

# Editing Configuration Files

This page is for server owners. It explains where the configuration files of modules and plugins are, how to edit them, and what to do when something goes wrong. For the meaning of a setting, see the documentation of that module or plugin.

## Steps {#steps}

1. Find the file:

   | Content | Location |
   |---|---|
   | Settings of the framework itself | `plugins/UltiTools/config.yml` |
   | Settings of a module | `plugins/UltiTools/pluginConfig/<module>/` |
   | A separate plugin that uses UltiTools | `plugins/<plugin name>/` |

2. Make a copy as a backup, then edit the file and save it.
3. Run `/ul reload` in the game or in the console. To reload only one module or separate plugin, use `/ul reload <name>`.
4. Read the reply. If it says that the reload was partial, it also lists the settings that did not take effect and why.

After you change the JAR of a module or plugin, restart the server. A few settings of the framework itself, such as [data storage](./data-storage), also need a restart.

## Writing Format {#syntax}

```yaml
teleport:
  warmup: 5s
  message: '&a{player} is back at spawn'
worlds:
- world
- world_nether
```

- Indent with spaces, never with tabs. Keys on the same level have to line up.
- Write a space after the colon.
- Put text in single quotes. Without quotes, `12:00` becomes `720`, `0123` becomes `83`, and `1.10` becomes `1.1`. A single quote inside the text is written twice: `'It''s me'`.
- For switches, write only `true` or `false`, without quotes.
- Give every setting its own line. A single line such as `{a: 1, b: 2}` can be read, but commands and the panel cannot change one item in it.
- Save the file as UTF-8. In Notepad, choose UTF-8 without a BOM.
- Do not use YAML anchors (`&name`) and aliases (`*name`).

Write lengths of time as `30s`, `5m`, `1h30m`, or `7d`. The units are `w`, `d`, `h`, `m`, `s`, and `ms`, from large to small and without spaces. Some settings still need a plain number. Follow the comment of the setting.

The world of a location is `world_key`, for example `minecraft:the_nether`. Changing only `world` has no effect.

## Restoring Defaults and Leaving Settings Empty {#empty-values}

| What you want | What to write |
|---|---|
| The default value | Delete the key and restart the server. The framework adds the default and its comment again |
| An empty text | `message: ''` |
| An empty list | `worlds: []` |
| A map without entries | `warps: {}` |

- Numbers and switches cannot be empty. With `''`, the default is used and a warning is logged.
- To restore a whole section, delete all keys in it, or the name of the section too. Do not write `teleport: {}` or `teleport: ~`, because the framework then adds nothing to it.
- A file that you delete is created again at the next start. This includes files that come with a module, such as warps and kits. To turn one off, use the switch in the file.

As of v7.18.0, UltiTools also completes its own `plugins/UltiTools/config.yml`. The first start after an update adds every missing setting with its default value and comment. Your own lines stay as they are, and nothing works differently.

As of v7.19.0, this happens before UltiTools opens the database. If the database cannot be opened and UltiTools does not start, the settings named in the error, such as `datasource.allow-json-fallback`, are already in the file.

- To keep a section out of this file, leave only its name, for example `email:`. This does not work for `ultipanel`, whose missing settings are still added. A section that you delete or comment out is added again at the next start.
- A section written as `email: {}`, or with dots such as `mysql.host: db`, cannot be completed. While settings are missing from it, every start logs a warning. Your settings still apply. To stop the warning, write the settings indented below the name of the section.

## Changes That Do Not Take Effect {#not-applied}

| What you see | Result | What to do |
|---|---|---|
| A reload says that a file cannot be read or a value is not allowed | All settings of this file keep their previous values | Correct it as described, then reload |
| The file cannot be read at startup | The defaults are used, and your file is not overwritten | Correct the line named in the log, then reload |
| A value is not allowed at startup, and the module did not start | The module has no commands, and the file is not changed | See the reason with [`/ul`](./status) in the game <Badge type="info" text="7.18+" /> or `/ul list` in the console, correct it, and restart the server. A reload does not help |
| A value is wrong and the default is used | The other settings work as usual | Correct it as the log says, then reload |
| One item of a list is wrong | The item is skipped, and the others work as usual | The same |

When the log says `no @ConfigEntry declaration` for a key, the module does not know it. The name may be misspelled, or a new version may have removed the setting. The framework does not delete it.

## Commands or the Panel Could Not Save {#refused}

Commands in the game and the panel change one setting and leave everything else you wrote alone. When that is not possible, they save nothing and say why:

| Reason | What to do |
|---|---|
| The file changed after it was read. Only some modules and settings refuse for this reason | Run `/ul reload`, check the setting, and try again |
| The file cannot be read, or there is no permission to write it | Correct the file or its permissions, then reload |
| The setting is on one line with another one | Write one setting per line, then reload |
| The section is written as `~` or `null` | Delete that value and leave only `name:`, then reload |
| The file uses anchors or aliases | Write the values out normally, then reload |
| One item of the list cannot be read | Correct it, or load the world it is in, then reload |
| The write would lose or move a comment | Change this setting by hand |
| Another program is using the file (Windows) | Close the editor or sync program and try again |

As of v7.18.0, `ULTI-5012` in the log can mean that a module or plugin changed the named settings but could not save them, because the file could not be read or written the last time. Correct the file or its permissions, run `/ul reload`, and check these settings in the file. In the game, a change can look saved although the file does not have it. If a change is missing in the file, make it again.

A comment is safest on its own line above the setting. When a list gets longer or shorter, comments beside its items can be lost.

## Backup Files {#backups}

To write a file, the framework writes a temporary file first and then replaces the whole file. Some disks, and single files mounted into Docker, do not allow this. It then makes a backup and writes directly into the file.

Normally you never see these backups. When a write fails and the file could not be restored either, the console shows a `SEVERE` message, and a file named `<file name>.ultitools-backup-<16 characters>` stays. In that case:

1. Compare the file with the backup.
2. If the file is incomplete, replace it with the backup.
3. Run `/ul reload`. Until then, the framework does not write this file.

The framework does not read, change, or delete your own backups, such as `config.yml.bak`.

## Nothing Is Saved When the Server Stops {#shutdown}

When the server stops, the framework does not write any configuration, so edits you made shortly before are not overwritten. `ULTI-5025` in the log means that a module changed settings without writing them to the file. Those changes are lost. Please tell the author of the module.

Do not let another program write the same file while the server is running.
