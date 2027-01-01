# Asynchronous Commands

A command method runs on the main thread of the server by default. Database queries, network requests and heavy calculations there freeze the server for everyone. Make such a method asynchronous.

## Writing an Asynchronous Command {#run-async}

With `@RunAsync`, the method runs in the background:

<<< @/../examples/src/main/java/com/ultikits/docs/town/ReportCommand.java#async

`reports` is a service of your own, and `scheduler` is the injected [`Scheduler`](../../advanced/scheduled-tasks).

- Sending a message from the background is fine.
- To change a player, a world, a block or an inventory, use `scheduler.entity(player)` as the example does. That code runs on the server thread again.
- `@UsageLimit` keeps the player from starting another run before the last one has finished. A [cooldown](./guards#cooldown) cannot replace it.

::: danger Do not touch worlds or entities in the background
Teleporting a player, placing blocks or changing an inventory directly in an asynchronous method throws an exception or damages data.
:::

## Showing Progress and Timeouts {#async-command}

`@AsyncCommand` also runs in the background. It first replies "Processing...", and tells the sender when the command takes too long:

```java
@AsyncCommand(timeout = 60, processingMessageKey = "town:backup.running")
@CmdMapping(format = "backup")
public void backup(@CmdSender CommandSender sender) { /* … */ }
```

| Attribute | Default | Meaning |
|---|---|---|
| `showProcessing` | `true` | Whether to reply "Processing..." |
| `processingMessageKey` | `""` | A key in your [language files](../messages) to use instead. If it is invalid, the default text is used and `ULTI-4021` is logged once |
| `timeout` | `30` | Seconds until the sender is told about a timeout; `0` turns this off |

::: warning A timeout is only a message
The method is not cancelled. It goes on running and keeps its `@UsageLimit` lock. Set timeouts on your database and network requests yourself.
:::

## Unloading and Stopping {#unload}

When a module is unloaded or the server stops, new asynchronous commands are refused. For commands that are already running, the framework waits about 10 seconds in total. After that it goes on unloading, and the console shows:

```text
Async command unload wait expired for <class>: <n> invocation(s); work continues in the background
```

- When the server stops, the commands of all modules and their [ordered background tasks](../../advanced/scheduled-tasks#ordered-background-work) share these 10 seconds.
- During unloading, the main thread is waiting for your method. Do not wait for a main-thread task inside an asynchronous method: both would wait for each other until the time runs out.
- After unloading, `scheduler` accepts no more tasks. Write data that must not be lost first, and do everything else afterwards.

## Synchronous Commands {#sync}

- A method without these annotations runs on the main thread at once. A command sent from another thread returns to the main thread first.
- If a click in a screen runs a command that opens or closes a screen, run the command one tick later.
- When a command comes from the [panel](../../advanced/panel-integration#remote-command-results), only replies sent before the method returns are shown as its result. Replies of an asynchronous method appear in the console log.
