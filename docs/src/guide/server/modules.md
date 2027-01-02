---
description: "For server owners: install, update and uninstall UltiTools modules in the game or with commands, and find out why a module did not start."
---

# Install, Update and Troubleshoot Modules

This page is for server owners. It covers installing, updating and uninstalling modules in the game or with commands, and what to do when a module does not start.

## First start {#first-start}

On its first start UltiTools downloads the libraries it needs, so the server must be able to reach `maven-central.storage-download.googleapis.com`. Later starts do not download them again.

If the download fails, the log may only say `Error resolving libraries`. Check the network. To use a mirror, set the environment variable `PAPER_DEFAULT_CENTRAL_REPOSITORY` to its address before starting the server.

## Where the JAR goes {#folders}

To install a module by hand, stop the server, put the JAR into one of these directories and start the server:

| Directory | Which modules | `/upm` |
|---|---|---|
| `plugins/UltiTools/plugins/`, the module directory | All | Installs, updates and uninstalls them |
| `plugins/` <Badge type="info" text="7.19+" /> | Only modules whose author says so | Does not change the file, and tells you its name |

Settings, data and commands are the same in both, so you can move the JAR while the server is stopped. `/ul list` shows a module from `plugins/` with its file, for example `Shop 1.0.0 (plugins folder: Shop-1.0.0.jar)`.

- To update or uninstall a module in `plugins/`, stop the server and replace or delete the file yourself.
- If a module is in both directories, the one in the module directory runs, whatever the versions. The log and `/ul list` name both files. Keep only one of them. If the one in the module directory does not start, the other one runs.
- Modules that need each other have to be in the same directory. Otherwise one of them does not start, and the message says what to do.

::: warning Restart the server after disabling a plugin
Paper closes the JAR of a disabled plugin. If you enable it again without a restart, functions that were not used before can fail. This applies to every plugin in `plugins/`, also when a plugin manager reloads it.
:::

## Managing modules in the game {#pages}

As of v7.18.0, run `/upm` in the game to open the module market. Only operators can open it, as with every `/upm` command, and there is no new permission. It works with and without the [dialog resource pack](./ui-and-items#panel).

![The Module market page with five of 13 modules. Each row shows what the module does, its downloads and the installed version. Search and the sort menu are at the top, Updates and Pending changes at the bottom](./modules/market.webp)

| To do this | Click |
|---|---|
| Install a module | The module, then `Install <version>`. `Other versions` lets you choose an older one |
| Find a module | `Search`, or the menu next to it to change the order |
| Update modules | `Updates`, then `Update` next to a module. `Update all` asks first |
| Uninstall a module | The installed module, then `Uninstall`, and confirm |
| Take back a change | `Pending changes`, then `Undo` |

Installs, updates and uninstalls take effect at the **next restart**. You can undo them until then. An uninstall deletes the JAR at the restart. The module's settings and stored data stay on the server.

Take care with two of these changes. The [notes below the commands](#upm) have the details:

- Installing an older version: if the newer one has converted data, stop the server after queueing the change and [restore the data](./data-storage#step-backups) before you start it again.
- Uninstalling a module with custom enchantments: these enchantments are lost from items for good. Back up your worlds first.

- `Updates` is called `Module updates` when there are none. It shows what the check at the last start found. A newer version of UltiTools is listed there too, but you [replace it by hand](#upgrade).
- `Pending changes` also shows what the last start did with earlier changes. A change that failed, or that a stopped start left half done, has no `Undo` button. See [What happens at the restart](#restart).
- As of v7.19.0, the button for a newer version of a running module says `Update to <version>`, and the market shows installed modules under the same name as `/ul list`.
- As of v7.19.0, a module that runs from [`plugins/`](#folders) has no buttons in the market to install, update or uninstall it, or to choose another version. Its page names the file to replace while the server is stopped. `Updates` still lists the module, but `Update` only shows the same advice.
- The market has an `Uninstall` button only for modules that are running. Uninstall a module that did not start, or that is not on UltiCloud, with `/upm uninstall <module>`.
- The notices about updates and changes that operators get when they join open these pages with a click.
- If a download takes longer than about 10 seconds, the page closes. The download goes on, and the result appears in chat.

## Managing modules with commands {#upm}

Operators and the console can run these commands. As of v7.18.0, `/upm list` without a page opens the market for a player. To get the list in chat, use `/upm list 1`. `/upm help` shows all commands.

| Command | What it does |
|---|---|
| `/upm list [page]` | Lists the modules you can install |
| `/upm versions <identifier>` | Lists the versions of a module |
| `/upm install <identifier> [version]` | Installs a module. Without a version, the newest one that works here |
| `/upm check` | Shows which modules have an update |
| `/upm update <module>` | Updates one module. `/upm update all` updates all of them |
| `/upm uninstall <module>` | Uninstalls a module |
| `/upm pending` | Shows changes that are still waiting, and the results of the last start |
| `/upm revoke <module>` | Takes back a waiting change, or cancels a download |

Installs, updates and uninstalls take effect at the **next restart**. Until then the old modules keep running, and `/ul reload` does not apply the changes.

::: danger Back up your worlds before uninstalling a module with custom enchantments
When the server saves a chunk, these enchantments are lost from the items for good. Installing the module again does not bring them back. Recipes, advancements and item groups from the module also disappear.
:::

- Only the last change you asked for is kept for each module. If you update and then uninstall, the restart uninstalls.
- To keep a module you meant to uninstall, use `/upm revoke <module>`, or `/upm install` with the version that is running.
- `/upm update` never installs an older version. To go back, name the version: `/upm install <identifier> <version>`. If the newer version has converted data, stop the server after that command and [restore the data](./data-storage#step-backups) before you start it again.
- You can also uninstall a JAR you copied into the module directory yourself. It does not have to be loaded.
- Over RCON, the results appear in the server console.

### Names of modules {#upm-names}

- `install` and `versions` take only the identifier. It is at the top of the module's page in the market <Badge type="info" text="7.18+" />. In the console, run `/upm list`: the install command under each module contains it.
- `update`, `uninstall` and `revoke` take the identifier or the name shown by `/ul list`.

The identifier is `identify-string` in the module's `plugin.yml`. It can differ from the name. Upper and lower case do not matter in either.

If several modules match in an update, uninstall or revoke, the command changes nothing and lists them. Try again with a name or identifier that only one of them has. If two modules cannot be told apart at all, stop the server and delete the JAR from the module directory by hand.

### What happens at the restart {#restart}

At the restart UltiTools uninstalls first, then installs and updates, and only then loads modules. If a new version does not start, the old one is put back. If a newly installed module does not start, its JAR is removed. The `Pending changes` page <Badge type="info" text="7.18+" /> and `/upm pending` show the results, and the start-up log has the details.

As of v7.17.0, going back to the old version takes one more step if the update had already started to convert old data:

- Data in SQLite or JSON: the module stays off at first. Restart once more. UltiTools then restores the data from before the update and puts the old version back.
- Data in MySQL: only the old JAR comes back. If it refuses to load at the next start, the data has been converted. Stop the server, restore the database from your own backup, and start again.

**Let the server finish starting before you stop it.** If it is stopped halfway, the next start takes back installs and updates that were not confirmed yet.

| What you see | What to do |
|---|---|
| Install says a file with this name exists | UltiTools does not overwrite it. Move or delete the file and install again |
| Update says there are several copies | The module directory has several JARs of one module. Keep one, restart, then update |
| The module is still there after an uninstall | The JAR was replaced or renamed after you asked, so UltiTools did not delete it. Run `/upm uninstall` again |
| A change needs to be handled by hand | Look at the files named in the start-up log. The backups are in `.ultikits/upm-transactions/` in the server directory. `/upm revoke` cannot take such a change back |
| The module directory and the transaction directory are on different file systems | `plugins` and the server directory must be on one disk. Do not mount `plugins` separately |
| The power failed or the system crashed | The last change may not have been recorded. Check with `/upm pending` |

::: danger If the log says an uninstall record could not be cleared
Make `.ultikits/upm-transactions/` writable again and check with `/upm pending` that the uninstall is gone before you put the JAR back. Otherwise the next start deletes it again.
:::

If the log says a change record cannot be read, also fix the permissions first, check with `/upm pending`, and then try again.

## Replacing UltiTools {#upgrade}

1. Stop the server and back up `plugins/UltiTools/` and the database.
2. Put in the new UltiTools JAR and delete the old one.
3. Start the server and check with `/ul` in the game <Badge type="info" text="7.18+" />, or `/ul list` in the console, that every module started.

Before upgrading, look at the versions you pass:

| New version | What to do |
|---|---|
| 7.10.0 | If MySQL is set but cannot be reached, UltiTools does not start. Make sure it can |
| 7.10.1 | If UltiTools sends mail over SSL, `email.smtp.host` must be the host name in the mail server's certificate |
| 7.13.1 | If the mail server has a self-signed certificate, import it into Java first. See the [7.13.1 release notes](../release-notes/7.13.1#what-you-may-need-to-change) |
| 7.14.0 | Copies of the data are now kept automatically. They need about 5 times the size of the data on disk |
| 7.15.0 | Players may be asked once more to download a resource pack when they join. Another plugin may kick them because of it. If you do not need it, [turn the panel off](./ui-and-items#turn-off) |
| 7.16.0 | If you host the panel resource pack yourself, update that copy too |
| 7.17.0 | The first start adds missing `dialog-panel` and `item-names` settings to `config.yml`. To change one, edit the existing line and do not paste in a second section. See [Settings](./ui-and-items#settings) |
| 7.17.0 | A module update may convert old data. SQLite and JSON data is [copied first](./data-storage#step-backups), so leave disk space for it. Back up MySQL yourself |
| 7.18.0 | The first start adds every missing setting to `config.yml`. To change one, edit the existing line and do not paste in a second section. See [Restoring Defaults](./configuration#empty-values) |
| 7.19.0 | If you set `controls-url` or merged the controls pack into your own pack, [replace that copy](./ui-and-items#merged-controls) |

Coming from 6.x, every module has to be replaced. See [Migrating from UltiTools 6.x](../advanced/upgrading-to-7#before-upgrade).

## A module did not start {#not-started}

As of v7.18.0, run `/ul` in the game. At the top of the [server status page](./status) are the modules and plugins that did not start. Click one to see why, and how to fix it.

`/ul list` shows the same as text, also in the console <Badge type="info" text="7.13+" />:

```text
HelloModule 1.0.0
StatsPlugin 2.1.0 (connected external plugin)
Did not start (1):
  Shop 1.0.0 (Shop-1.0.0.jar)
    Reason: [ULTI-6003] Module 'Shop' requires Vault, which is not installed or not enabled; the module is not loaded.
    How to fix: first install the module or plugin the reason names and make sure it starts, then restart the server.
```

| What you see | Usual reason |
|---|---|
| You replaced the JAR and nothing changed | The old JAR is still in the module directory. The log has `ULTI-6021`. Keep only one. As of v7.19.0, it also appears when the module is in [both directories](#folders) |
| `ULTI-6020` | The module needs a newer UltiTools. Upgrade UltiTools or use an older version of the module |
| `ULTI-6011` | The module does not fit this version of UltiTools. Use the version made for it |
| `ULTI-6003` | A plugin or module it needs is missing |
| The message names two Java versions <Badge type="info" text="7.19+" /> | The module was built for a newer Java. Run the server on that Java, or ask the author for a version built for yours |
| The advice names your server version <Badge type="info" text="7.19+" /> | The module uses something that this server does not have. Use a version of the module for your server, or a server version that the module supports |
| The module runs, but the log warns about missing classes, methods or fields | See [the next section](#missing-on-server) |

The full error is in `logs/latest.log`.

::: warning Before you send a log to someone
Delete passwords and addresses from it. UltiTools hides some of them, but it does not recognise every way of writing one.
:::

If a script reads `/ul list`, read only the lines of the form `<name> <version>`. Other lines may change.

After replacing a JAR, restart the server completely. Do not reload UltiTools with the server's `/reload` or a plugin manager. `/ul reload` and the [`Reload` buttons](./status#reload) <Badge type="info" text="7.18+" /> only read the configuration and messages again.

## A running module lacks something {#missing-on-server}

As of v7.19.0, UltiTools checks after the start whether each running module uses something that this server or this UltiTools does not have. If so, the log has one warning for the module. `/ul list` and the module's page in `/ul` show it too:

```text
Module 'Shop' 1.0.0 uses 2 classes, methods or fields that this server (Paper 1.21.8, UltiTools 7.19.0) does not have, so parts of it may not work (Component.object, net.kyori.adventure.text.object.ObjectContents). Use a version of it that supports Paper 1.21.8, or a server version that it supports, then restart the server.
```

The module still runs, but some of its functions may fail. Do what the last sentence of the warning says:

- Use a version of the module that supports your server, or a server version that the module supports.
- If only UltiTools lacks something, update UltiTools or the module, whichever is older.

The warning names three examples at most. Some modules check the server version themselves and get the warning although everything works. Ask the author if you are not sure. No warning does not mean that everything works.

## Records of custom content {#custom-content}

Some modules add enchantments, tags and data packs to the game. The start-up log has a line with how many each module added:

```text
Module 'MyModule' added custom content at this start: 1 enchantment(s), 2 tag change(s), 1 data pack(s).
```

UltiTools records them in `plugins/UltiTools/bootstrap/contributions.json`. After you remove a module, the next start tells you what is missing.

- Do not edit this file or the ZIPs in `plugins/UltiTools/bootstrap/datapacks/`. They are generated.
- If the file is damaged, UltiTools renames it, keeps it and starts a new record. You get no message about modules you had removed before that.
- It is normal that a module did not start and its enchantments are still there, because they are added before the module starts. To get rid of them, remove the JAR and restart.
- A module's data pack you turned off with `/datapack disable` may be on again after the module failed to start and then recovered.
