# Answering Panel Requests

The UltiCloud panel can send requests to modules and plugins on the server, for example to read the balance of a player. You register a responder. When a request arrives, the framework calls it and sends the result back to the panel.

This page is about code. How server owners decide what the panel may do is described in [Panel Permissions and Logs](../server/panel-access).

## Registering a Responder {#register}

<<< @/../examples/src/main/java/com/ultikits/docs/panel/MinePanel.java#register

The first argument is `<identifier>.<action>`. A wrong identifier causes no error, but requests never reach your code:

| | Identifier | Third argument |
|---|---|---|
| Module | `identify-string` from `plugin.yml` in lower case. If it is missing or not valid, the plugin name in lower case | `module.getPluginName()` |
| External plugin | The plugin name in lower case | The value of `getName()` |

- An identifier starts with a letter and consists of lower-case letters and digits. One dot or hyphen may separate its parts, and it has at most 64 characters. `My_Plugin`, `My Plugin` and `2Plugin` are not valid. The log then has a warning, and the panel does not see your responders.
- An action may contain lower-case letters, digits, dots, underscores and hyphens, at most 64 characters.
- Each type can be registered only once. Types of the framework cannot be registered and cause `ULTI-7003`. If your identifier is a word such as `files` or `players`, check the [reserved types](./panel/reference#reserved-types) first.
- If the panel connection did not accept your module, a request does not run your code.

A module can also register in `registerSelf()`:

<!-- UltiCloudDocSnippetsTest: module-responders -->
```java
@Override
public boolean registerSelf() {
    UltiTools.getInstance().getPanelResponderRegistry().registerResponder(
            "example.status", data -> CompletableFuture.completedFuture(new JsonPrimitive("ready")),
            getPluginName(), this);
    return true;
}
```

Do not register in a constructor. When a module unloads, the framework removes its responders.

## Returning a Result {#results}

Return a `CompletableFuture`. Its result can be any JSON value. Completing it with `null` means success without content.

A responder runs on a background thread, so it may use a database. To call the server API, switch with the [scheduler](./scheduling/scheduler):

<<< @/../examples/src/main/java/com/ultikits/docs/panel/MinePanel.java#online

- Finish building the JSON before you complete the future, and do not change it afterwards.
- The same responder can run several times at once, and the answers can come back in any order. It has to be safe for several threads.
- A result with `NaN` or an infinite number makes the request fail.
- A result must not be too large. UltiCloud sets the limit, which can be as low as 64 KiB. Return long lists in pages.

## Returning a Readable Error {#errors}

When a responder throws an exception, or its future ends with one, the panel shows the message of that exception. The framework does not write it to the server log. So catch exceptions yourself, log the reason, and return one sentence that people may read:

<<< @/../examples/src/main/java/com/ultikits/docs/panel/MinePanel.java#coins

::: warning Do not pass the original exception to the panel
Create a new exception with only the sentence for people, and do not set the original one as its `cause`. The panel shows the message of the innermost exception, which can contain a file path or a password.
:::

With asynchronous methods such as `supply`, the exception is in the returned future and `try` does not catch it. Do the same in `handle` or `exceptionally`.

The log can be sent to the panel too, so do not write passwords to the log either.

## Checking Who Asks {#actor}

`data` holds the parameters from the panel. It always has an `actor` object as well, which says which panel user sent the request:

| Field | Content |
|---|---|
| `actor.userId` | The number of the panel user, an integer |
| `actor.minecraftUuid` | The Minecraft UUID of this user. Without one it is the JSON value `null`, so test it with `isJsonNull()` before you read it |

The framework checks only the format of these two fields. It does not check whether this person has a permission on your server. For every action beyond reading public data, your code has to decide whether this user may do it, for example by comparing with your own list of administrators.

Check the parameters as well. Keys can be missing, types can be wrong, and players may not exist.

## Three-Second Limit {#deadline}

![A panel request: the clock starts when the request arrives at the server. It first waits for a worker thread, then your responder runs, then the framework waits until the future completes, and then it replies to the panel. There are only 3 seconds from the arrival until the future completes. If it is not done by then, the panel receives a timeout. Code that has started still finishes, but its result is dropped. A request that is still waiting never runs.](./panel/request-deadline.svg)

- All responders share 4 worker threads. At most 64 requests wait, and further ones fail at once. Do not wait for a long time inside a responder.
- For work that takes more than a few seconds, answer "started" and let the panel ask for the result later.
- After a timeout, code that has started still finishes, and a request that is still waiting never runs. An action that changes data has to cope with the panel sending it again.
- While the server is paused because nobody is online, work in `scheduler.global()` waits until a player joins, so the request times out.

## External Plugins {#external-plugins}

Connect first, then register in `onEnable()` with three arguments:

<!-- UltiCloudDocSnippetsTest: external-plugin-responders -->
```java
private void registerPanelResponders() {
    UltiTools.getInstance().getPanelResponderRegistry().registerResponder(
            "example-plugin.status", data -> CompletableFuture.completedFuture(new JsonPrimitive("ready")),
            getName());
}
```

The plugin in this example is called `Example-Plugin`. The third argument must be the value of `getName()`. If you change it to lower case, the responder is not removed when the plugin disconnects.

The plugin name and the identifier must not be the same as those of another module or plugin.

If the first responder is registered after the server has started, the framework reconnects to the panel within about ten seconds. Requests arrive after that.

## Number of Modules That Can Answer {#capability-name-limit}

On one server, at most 41 modules and plugins can answer the panel with the default settings, and 34 when the owner turns on every switch. Beyond that, the ones whose identifiers come last in alphabetical order have no panel features. The log does not list them.

## Observing Requests {#observe}

Every request that goes to a responder is also published as a `PanelMessageEvent` on the [module event bus](./module-eventbus), for logging or statistics. Subscribe with `@ModuleEventHandler`. The method runs on the server thread.

`getType()`, `getData()` and `getRawMessage()` return copies. Changing them has no effect, and the event cannot be cancelled. A request without a responder causes no event.

## Other Code Related to the Panel {#related}

| Your code | Note |
|---|---|
| A command with a password as argument | The panel can see the console log. Register the command to hide its arguments, see [Sensitive Commands](./panel/sensitive-commands) |
| Players open the panel from the game | [Player Links](./player-link) |
| The panel runs your command | The sender has console permissions, but is neither a `Player` nor the console, see [Permissions and Senders](../essentials/cmd-executor#permissions) |
| The panel changes your configuration | Only the configuration of modules is listed, see [Configuration Shown in the Panel](./panel/reference#configuration) |
| You log an exception as `SEVERE` | It is reported to the panel. Do not put passwords in exception messages |

## Where Old Links Went {#moved}

The former content of this page is now on several pages. Old links lead to the new place automatically. If that does not work, look here.

| Page | Former heading |
|---|---|
| Panel Permissions and Logs | [UltiCloud protocol 2.1.0 history](../server/panel-access#switches){#ulticloud-protocol-2-1-0 .moved-anchor}, [Capabilities](../server/panel-access#switches){#capabilities .moved-anchor}, [Capabilities added in v7.11.0](../server/panel-access#switches){#capabilities-7-11 .moved-anchor}, [Capabilities added in v7.12.0](../server/panel-access#switches){#capabilities-7-12 .moved-anchor}, [Remote command blocklist](../server/panel-access#blocklist){#remote-command-blocklist .moved-anchor}, [Aliases and nested commands](../server/panel-access#blocklist){#aliases-and-failures-as-of-v6-5-0 .moved-anchor}, [Remote files and configuration](../server/panel-access#files){#remote-file-api-boundary .moved-anchor}, [Remote action log and live logs](../server/panel-access#action-log){#live-log-stream .moved-anchor}, [The server's own log](../server/panel-access#redaction){#server-command-log .moved-anchor} |
| Managing the Server From the Panel | [Requests while an empty server is paused](../server/panel-operations#paused-server){#paused-server .moved-anchor}, [Players and bans](../server/panel-operations#players){#players-and-bans .moved-anchor}, [All players](../server/panel-operations#players){#player-directory .moved-anchor}, [Player bans](../server/panel-operations#bans){#player-bans .moved-anchor}, [A ban that could not be saved](../server/panel-operations#ban-not-saved){#ban-not-saved .moved-anchor}, [World settings](../server/panel-operations#worlds){#world-settings .moved-anchor}, [Saving a world](../server/panel-operations#world-save){#world-save .moved-anchor}, [Performance readings](../server/panel-operations#performance){#performance-readings .moved-anchor}, [Server and plugin information](../server/panel-operations#plugins){#server-and-plugin-information .moved-anchor}, [Entities by chunk](../server/panel-operations#performance){#chunk-scan .moved-anchor}, [Pending module changes](../server/panel-operations#pending-changes){#pending-module-changes .moved-anchor}, [Creating, moving and copying files](../server/panel-operations#file-changes){#file-changes .moved-anchor}, [Downloading and uploading files](../server/panel-operations#transfers){#file-transfer .moved-anchor}, [Module configuration](../server/panel-operations#module-settings){#module-configuration .moved-anchor} |
| Panel Reference | [Remote command results](./panel/reference#command-output){#remote-command-results .moved-anchor}, [Colours, hover text and click actions](./panel/reference#command-output){#command-output-formatted .moved-anchor}, [Command completion](./panel/reference#command-output){#command-completion .moved-anchor} |
| Sensitive Commands | [Sensitive commands](./panel/sensitive-commands){#sensitive-commands .moved-anchor}, [Output of sensitive commands](./panel/sensitive-commands#output){#sensitive-command-output .moved-anchor} |
| This page | [Module extension points](#register){#module-extension-point .moved-anchor}, [Request observation: PanelMessageEvent](#observe){#observing-every-message-panelmessageevent .moved-anchor}, [Responder registration: PanelResponderRegistry](#register){#owning-a-request-response-type-panelresponderregistry .moved-anchor} |
| Player Links | [Player links](./player-link#external-plugin-player-links){#external-plugin-player-links .moved-anchor} |
