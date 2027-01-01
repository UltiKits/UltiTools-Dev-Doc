# External Plugin Reference

This page has the details of connecting, disconnecting and reloading. Use it when something goes wrong or when you control the connection yourself. For normal use, see [External plugins](./external-plugin-api).

## Failed connections {#connect-failures}

| What you see | Reason | What to do |
|---|---|---|
| `NoClassDefFoundError` naming `UltiToolsAPI` | UltiTools did not start, for example because its storage is unavailable or `config.yml` has an error | Look for the error of UltiTools itself in the log |
| `UltiTools is not loaded!` | The same, or the descriptor does not declare the dependency | Check [`depend` or `dependencies.server`](./external-plugin-api#_2-dependencies-in-plugin-descriptors) |
| `Your plugin JAR bundles UltiTools-API` | UltiTools was packed into your JAR | Change the dependency to `provided` or `compileOnly` and build again |
| `Failed to connect plugin … to UltiTools: …` | A class, command or configuration is wrong. The reason follows the colon | Read the original exception with `getCause()` |
| `NoSuchMethodError` or another `Error` | The UltiTools on the server is too old, or your JAR does not fit it | See [Binary compatibility](./binary-compatibility) |

- After a failed connection UltiTools takes back the registrations it made. It does not undo what your own code did, such as a thread you started.
- Do not catch the exception and carry on. There is nowhere to store data.

While the connection is being made, `isConnected(this)` already returns `true`. Do not use it in the initialisation method of a service to see whether everything is ready.

## Optional dependency {#optional}

If your plugin must also run without UltiTools, write `softdepend: [UltiTools]` in `plugin.yml` or `required: false` in `paper-plugin.yml`. Then put the code that uses UltiTools into a class of its own, and check before you use it:

```java
if (getServer().getPluginManager().isPluginEnabled("UltiTools")) {
    UltiToolsIntegration.start(this); // the only class that uses UltiTools
}
```

Types of UltiTools must not appear in the main class itself. Without UltiTools installed, the main class might not load.

## Disconnecting {#disconnect}

When Paper disables your plugin, or you call `UltiToolsAPI.disconnect(this)`, UltiTools finishes in this order:

1. Waits for running asynchronous commands, up to a limit.
2. Gives back the inventories it was holding for players, and closes screens.
3. Finishes the work already accepted by the [ordered queues](./scheduled-tasks#ordered-background-work).
4. Cancels scheduled tasks.
5. Waits until player data is stored, 10 seconds at most.
6. Removes recipes, commands and listeners.
7. Runs the `@PreDestroy` methods of your services.

Keep these points in mind:

- Call `disconnect` only on the server thread. It throws an exception on any other. From asynchronous code use `Bukkit.getScheduler().runTask(this, () -> UltiToolsAPI.disconnect(this))`, and do not wait for it in an asynchronous command.
- While the connection is still being made, `disconnect` does nothing.
- After disconnecting, do not use the `Scheduler`, `UiService` or `Messages` you got before. Submitting a task to the old `Scheduler` throws `RejectedExecutionException`.

### Reconnecting {#reconnect}

After `disconnect` has returned you can call `connect` again and get new services. A second `connect` while connected or still disconnecting is ignored, with only a warning. Do not reconnect from a `@PreDestroy` method.

UltiTools does not support hot reloading with a plugin manager. Restart the server after replacing the JAR.

## Reloading {#reload}

`/ul reload` reloads all modules and connected plugins. To do it from code there are three methods. Call them after `connect` has returned:

| Method | What it does |
|---|---|
| `UltiToolsAPI.reloadAndReply(this, sender)` <Badge type="info" text="7.10+" /> | Reloads configuration and messages and tells the sender the result. A failure throws no exception |
| `UltiToolsAPI.reload(this)` | Reloads configuration and messages and returns a `ReloadReport`. Throws `ConfigurationException` if a file is wrong |
| `UltiToolsAPI.reloadMessages(this)` | Reloads only the messages. It reads the files before it returns |

Call `reload` on the server thread. On any other thread it **reloads nothing** and throws no exception. Only the returned report says so.

## Rare injection types {#injection}

| Type | What you get |
|---|---|
| `PluginBase`, or a base class between your main class and `JavaPlugin` | Your plugin |
| `CommandExecutor`, `TabExecutor`, `TabCompleter` | Only a component you wrote, never the plugin |
| `LifecycleEventOwner`, `Namespaced` | A component you wrote, or your plugin if there is none |
| `UltiTools` | Nothing. Use `Bukkit.getPluginManager().getPlugin("UltiTools")` |

## Other differences from modules {#differences}

- Subscribing to events in code: pass your plugin's name to `subscribe`. Only then is the subscription cancelled when you disconnect. See [Module event bus](./module-eventbus).
- Command descriptions: the `description` of `@CmdExecutor` is shown as written and never looked up in the message files. The `description` of `@CmdMapping` is a key in them.
- Your own parameter types: write the `TypeParser` as a `@Component` inside the scanned package, and only your commands use it <Badge type="info" text="7.10+" />.
- Reference copies of messages: `messages/reference/` is written again on every connection. Changed messages belong in `messages/`. Files put into `reference` are deleted.
