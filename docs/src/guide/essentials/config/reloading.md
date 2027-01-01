# Reloading Configurations

After the server owner edits a file and runs `/ul reload`, the new settings apply without a restart. Your part is to read settings from the configuration object each time you need them, and to update data that you prepared in advance after a reload.

## Offering a Reload Command {#reload-command}

Server owners have these commands without any code from you:

| Command | What it reloads |
|---|---|
| `/ul reload` | The framework's own settings, all modules, and connected external plugins |
| `/ul reload <name>` | One module or one connected external plugin |

To offer the same in your own command, call `reloadAndReply` <Badge type="info" text="7.10+" />:

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/SpawnCommand.java#reload

It replies with the result in the language of the sender. When the reload fails, it also replies and does not throw.

| | Module | External plugin |
|---|---|---|
| Reload and reply | `module.reloadAndReply(sender)` | `UltiToolsAPI.reloadAndReply(this, sender)` |
| Write your own reply | `module.reloadWithReport()` | `UltiToolsAPI.reload(this)` |

The two methods in the last row return a `ReloadReport`. `isPartial()` means that something did not take effect, and `getPartialReasons()` lists why. When they fail, they log the error and throw it, so you have to catch it.

::: warning Do not add @RunAsync to a reload command
A reload works only on the server thread. On another thread nothing is reloaded, one warning is logged, and the report is marked as partial.
:::

A changed JAR needs a server restart. A reload does not load new code.

## Updating Your Own Data After a Reload <Badge type="info" text="7.10+" /> {#hooks}

First consider keeping no copy at all. If you read directly from the configuration object, you do not need the annotations below. To rebuild an index or open a menu again, annotate a method of a bean:

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/ReplyIndex.java#hooks

With `@PostConstruct` on the same method, it also runs once at startup.

| | `@OnConfigChange(YourConfig.class)` | `@OnReload` |
|---|---|---|
| `/ul reload`, or any other reload above | Runs once, even if no value changed | Runs once |
| The panel changes this configuration (modules only) | Runs | Does not run |
| Code calls `reload()` on this configuration | Runs | Does not run |
| Startup, or a write by a command | Does not run | Does not run |
| Parameters of the method | None | None, or one `ReloadReport` |

- The method must not be static and has to return `void`. It can be private. With any other form, the module does not load.
- They work only on singleton beans. The main class of a module uses `onReload()` and cannot use these two annotations.
- When a method throws an exception, a warning is logged, the other methods still run, and the reload counts as partial.
- Do not reload the same configuration inside its `@OnConfigChange` method.

You can also use `config.addChangeListener(...)`. A listener stays until you remove it, so add it only once, in a `@PostConstruct` method.

## Order of a Reload {#order}

![Order of a reload: read the configuration files again, update bound times and switches, read the language files again, run the OnConfigChange methods, run the OnReload methods, and finally run onReload of the main class. When one configuration file fails, the reload stops at this file. After that, only the OnConfigChange methods of files that were already read run, and every other step is skipped.](./reload-order.svg)

So inside an `@OnConfigChange` method, all configurations and language files are already new. Only modules have the last step. Beans run in the order in which they were created, so an injected bean runs first.

The times and switches in the second step are [command cooldowns](../command/guards#cooldown-from-config), [intervals of scheduled tasks](../../advanced/scheduled-tasks), and [`@EnabledBy`](../../advanced/conditional-registration#enabled-by).

When one module fails during `/ul reload`, the other modules are still reloaded.

## Failed Reloads {#failures}

- When a file cannot be read, or [validation](../../advanced/config-validation) refuses one value, every setting of this file keeps its previous value. You never get half new and half old values.
- Files that were read before it use the new values and do not go back. Files after it are not read.
- The server owner corrects the file and reloads again. No restart is needed.
- When a value cannot be read but is not refused, its default is used or the entry is skipped, and the reload counts as partial. The reply lists at most 10 reasons per file.

When you call `reload()` on a configuration yourself, catch both `IOException` and `ConfigurationException`.

## Unsaved Changes in Memory {#unsaved-changes}

If code changed a field and did not write it to the file, a reload follows these rules:

| Who changed the setting | Value after the reload |
|---|---|
| Only the code | The value from the code, still not saved |
| Only the server owner, in the file | The value in the file |
| Both | The value in the file, with a warning |
| The server owner deleted the key from the file | The default, with one warning. If the code also changed it, the value from the code |

A map is handled entry by entry. A list or any other value is handled as a whole.

If you change settings with the [methods that write the file](./saving), none of these cases occurs.

## Reloading Only the Files {#files-only}

`UltiToolsPlugin.getConfigManager().reloadConfigs(module)` only reads the configuration files again and runs `@OnConfigChange`. It does not update bound times and switches or read the language files again. You normally do not need it.
