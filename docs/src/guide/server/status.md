# Server Status and Reloading <Badge type="info" text="7.18+" />

This page is for server owners. It covers the page that `/ul` opens in the game. It shows what did not start and how to fix it, reloads configuration and messages, and reconnects UltiCloud.

![The Server status page with 5 problems and 3 running entries. Each row has a name, a reason and a state such as Did not start. Below are the UltiCloud and Reload all buttons](./status/list.webp)

## Opening the Page {#open}

Run `/ul` in the game. `/ulti` and `/ultitools` do the same.

Only operators can open it, as with every `/ul` command. There is no new permission. It works with and without the [dialog resource pack](./ui-and-items#panel).

The console has no page. Use `/ul list` there. That command still answers in chat when a player runs it.

## What Did Not Start {#problems}

The list starts with the problems. Click a row for the full reason and how to fix it.

| State | Meaning |
|---|---|
| `Did not start` | A module was not loaded |
| `Not connected` | A separate plugin could not connect to UltiTools |
| `Not applied` | An install, update or uninstall did not work at the last start |
| `Running` | The module is loaded, or the plugin is connected |

As of v7.19.0, players without the dialog resource pack see `Not started` instead of `Did not start`, and `Failed` instead of `Not connected`.

Fix the cause, then restart the server. A reload does not start a module. Click an entry marked `Not applied`, then `Pending changes`, to see the changes that are still waiting and [undo them](./modules#pages). See [A module did not start](./modules#not-started) for common causes.

`Module market` opens the page for [installing and updating modules](./modules#pages).

## Reloading {#reload}

A reload reads configuration and messages again, for example after you [edited a file](./configuration). It does not load a new or replaced JAR. That takes a restart.

- To reload one module or connected plugin, click it, then `Reload`.
- To reload UltiTools, all modules and all connected plugins, click `Reload all` and confirm. The server pauses until all of them have reloaded.

The result appears on the page. After a reload of one module or plugin, it can say `Partly reloaded` or `Reload failed`. Correct the cause and click `Reload again`. After `Reload all`, read the text for anything that failed. That page has no `Reload again` button. The commands `/ul reload` and `/ul reload <name>` do the same.

## UltiCloud {#ulticloud}

The button at the bottom shows whether the server is connected to UltiCloud. Click it for the details and [what each state means](../advanced/cloud-login#status).

| Button | What it does |
|---|---|
| `Refresh` | Reads the state again |
| `Reconnect` | Tries to connect now. Shown only on a linked server |

The page cannot link or unlink the server. Run `/ulticloud login` or `/ulticloud logout` in the console, see [Cloud Login](../advanced/cloud-login).

## When the Page Does Nothing {#outdated}

If something changed after you opened the page, for example a module was unloaded, a click does nothing and the page says so. Click `Refresh` and try again.

On all in-game administration pages, a button that changes something does nothing in the first second after its page appears, so that a double click does not press it too. This applies to installing, updating, undoing, reloading, reconnecting and every confirmation. Wait a moment and click again. Buttons that only change the page, such as `Back`, do not have this one-second wait.

If an action takes longer than about 10 seconds, the page closes. The action goes on, and the result appears in chat.
