# Panel Integration

This page describes the framework side of UltiPanel integration from v7.0.0 onward; see the [7.0.0 release notes](/guide/release-notes/7.0.0) for an overview of that release. For server linking and connection status, see [Cloud Login](/guide/advanced/cloud-login).

With the [current device-code login](./cloud-login.md), the English console message for `/ulticloud login` is `Requesting a device code from UltiCloud...`. When the code arrives, the console prints the verification address and code, followed by ` Or open this link directly: <uri>` and `The code expires in <minutes> minutes. Waiting for confirmation...`. As of v7.7.3, the Chinese catalogue translates these prompts and preserves the address, code and direct link.

## UltiCloud protocol 2.1.0 history {#ulticloud-protocol-2-1-0}

UltiTools 6.3.1 introduced the device-code login and protocol 2.1.0. See the [archived 6.5.0 panel guide](/v6.5.0/guide/advanced/panel-integration.html#ulticloud-protocol-2-1-0) for the original protocol changes, including [sensitive commands](/v6.5.0/guide/advanced/panel-integration.html#sensitive-commands) and [responder registration](/v6.5.0/guide/advanced/panel-integration.html#owning-a-request-response-type-panelresponderregistry). The sections below describe what the framework handles, not which controls a particular panel deployment exposes.

## Capabilities {#capabilities}

The framework reads these switches under `ultipanel.capabilities` in `plugins/UltiTools/config.yml`:

| Key | Default | Framework behavior when enabled |
|---|---|---|
| `monitoring` | `true` | Sends server metrics and player, plugin and world snapshots. As of v7.9.0, also records minute readings and hourly totals in the local history. |
| `logs` | `true` | Sends console log lines. As of v7.9.0, also records them and commands sent from the panel in the local history. |
| `player-events` | `true` | Sends player join, leave and command events. As of v7.9.0, also records joins and leaves in the local history. |
| `file-read` | `true` | Allows file reading and listing, and reading module configuration. |
| `file-write` | `false` | Allows file and module configuration writes, except to [UltiTools' own `config.yml`](#remote-file-api-boundary). |
| `file-delete` | `false` | Allows remote file deletion, except of [UltiTools' own `config.yml`](#remote-file-api-boundary). |
| `commands` | `false` | Allows remote commands subject to the command blocklist. |
| `server-properties` | `false` | Allows reads and edits of permitted `server.properties` keys. |
| `power-actions` | `false` | Allows structured stop and restart requests, separate from remote commands. |
| `player-actions` | `false` | Allows kick, game mode and teleport requests. |

As of v7.9.0, a linked server keeps a recent history in `.ultikits/history` on its own disk, whether or not the panel is connected. Turning off `monitoring`, `logs` or `player-events` also stops recording that data. The [7.9.0 release notes](../release-notes/7.9.0#uploads-to-ulticloud-only-while-someone-is-watching) list what is kept and for how long.

The framework checks applicable capabilities when admitting requests. If a capability was not accepted for the session or its switch is off, the framework returns a correlated `error` with code `capability_not_accepted` and the capability name in `details.capability`. Error reporting uses the separate `ultipanel.logging.error-reporting.enabled` switch (default `true`). `/ul reload` reloads the configuration; an established session reconnects if the set of capabilities it offered has changed. This includes changes to the advertised module capabilities. Reload does not re-read the command blocklist or apply pending module changes.

As of v7.8.0, periodic panel sampling stops while the connection is down or `monitoring` is off. When monitoring is enabled, each new connection takes a fresh sample on the server thread before sending the initial status and snapshots.

## Remote command blocklist {#remote-command-blocklist}

Keep `ultipanel.capabilities.commands: false` for untrusted operators. When commands are enabled, `ultipanel.commands.blocklist` is read at startup. Stop, edit `plugins/UltiTools/config.yml`, then start the server to change it; `/ul reload` is not enough.

The default list is `op`, `deop`, `stop`, `restart`, `reload`, `ban-ip`, `pardon-ip`, `whitelist`, `save-off`, `save-all`, `execute`, `return`, `function`. A missing key uses the default. A malformed list is rejected as a whole. An existing valid list is not extended, and `[]` disables the configurable list. The framework still refuses panel-issued `/ulticloud login`, `/ulticloud login <code>` and `/ulticloud logout` independently of that list.

### Aliases and nested commands {#aliases-and-failures-as-of-v6-5-0}

The framework checks the command name without its namespace and ignores case. Before dispatch it also checks the resolved command's registered spellings: listing one alias can block the other spellings of that command. A directly blocked request returns `command_blocked`, with the matched name in `details.matched`.

Synchronous nested calls entering the framework's command executor are checked again. A nested refusal is ordinary command feedback, not a new `command_blocked` result. If a wrapper changes the sender, that feedback need not appear in the outer command result. The blocklist is not a sandbox for arbitrary wrappers, datapack functions or commands dispatched in a later tick.

### Remote command results {#remote-command-results}

The framework hands panel command dispatch to its scheduler's `global()` context. Paper's capturing sender has console permissions but is not the actual console sender. Commands that require the actual console can refuse it; the framework does not retry as the console.

`command.result` contains the immediate feedback captured during dispatch in `data.output` on success. When dispatch is refused, captured feedback is returned in the `command_failed` error's `message` instead. Immediate feedback is not also echoed to the console. Later feedback from the capturing sender goes to the console for up to ten minutes after the result, not into that result. The framework logs a separate audit echo. The message body after the logger prefix is `[Remote command] > <command>` in English and `[远程命令] > <command>` in Chinese. With `language: auto`, framework command feedback uses `fallback-language` for panel senders.

As of v7.0.0, synchronous framework command bodies run on the global tick thread. `@RunAsync` and `@AsyncCommand` bodies use the framework's `async()` context; their later replies are not part of dispatch's immediate result. The panel command handler trims the input before dispatch. If you dispatch commands yourself, trim the input as well: a literal with a trailing space can fail in the new parser before recovery runs.

## Pending module changes {#pending-module-changes}

As of v7.0.0, `/upm install`, `/upm update` and `/upm uninstall` queue changes for the next start instead of modifying running modules. The framework handles requests to list pending changes and revoke eligible entries individually on a connected session. It advertises `upm:pending` without a separate configuration switch. Failed, unfinished or manual-attention entries cannot be revoked through this interface.

A revocation delayed behind another request on the same connection can still run after a timeout. Refresh the pending list before retrying. You can also inspect the list with `/upm pending` and revoke an eligible entry with `/upm revoke <module>` on the server. `/ul reload` does not apply the queue; see [Applying changes and recovery](/guide/advanced/upgrading-to-7#apply-and-recover).

As of v7.7.0, new failure reasons use the server's configured language and include only the filename when they refer to a JAR. The `failure` field is still a string or `null`. Existing reason text remains readable, and the startup log retains the details needed for manual recovery.

## Remote files and configuration {#remote-file-api-boundary}

`ultipanel.files.editable-roots` defaults to `plugins` and `logs`, relative to the server root. The file capabilities still apply, and widening the roots does not expose the framework's private state or remote action log. The saved cloud credential is in `<server root>/.ultikits/credentials.json`, outside every default editable root, and the remote file API also refuses that file by name. Directory listings are capped at 2,000 entries and marked as truncated when they exceed that limit. The remote file API does not delete directories. A request refused by path policy returns `path_not_allowed`; the `message` gives the reason. A successful directory listing omits children that the path policy refuses.

As of v7.10.1, the panel cannot write or delete UltiTools' own `config.yml`, whatever the editable roots and capabilities are. It can still read the file when `file-read` is on. The same applies to files beside it whose name starts with `config.yml.`, such as a backup. These requests return `path_not_allowed`. Edit the file on the server, then run `/ul reload` or restart; a changed `ultipanel.commands.blocklist` needs a restart. The configuration of other plugins and modules is not affected.

Module configuration edits are distinct from raw file writes. The module configuration handler hands its work to `global()` and uses the framework's configuration write rules. See [Config File](/guide/essentials/config-file) for validation, write refusals and when configuration changes take effect.

As of v7.7.2, when a setting and a key inside it both pass validation in one panel save, the framework rejects the whole save without writing. A child edit that fails validation does not block an otherwise valid parent edit. For repeated edits to the same key, the last accepted value wins.

## Remote action log and live logs {#live-log-stream}

The framework records remote command decisions in the remote action log, separate from the command's reply and the live log stream. The active file is `plugins/UltiTools/security/action.log.0`, relative to the server root. The bundled action log rotation settings are `ultipanel.logging.action-log.max-size-bytes: 1048576` and `ultipanel.logging.action-log.max-files: 5`; there is no disable switch for the action log. As of v7.7.1, `/ul reload` applies changes to both rotation settings without a server restart.

As of v7.7.0, a remote teleport that exceeds its 25-second reply deadline is recorded as `UNKNOWN` in the action log. The deadline does not cancel the teleport. Its eventual success or failure is logged separately and does not produce a second panel reply.

The `logs` capability controls forwarding of live console lines. Forwarded lines retain their rendered language; the framework does not translate them again. As of v7.7.0, the bundled `config.yml` omits the unused `ultipanel.logging.batch` keys. Existing values remain ignored. The cloud stream still sends `log.lines` roughly once a second or when a batch fills. The default levels are `info`, `warning` and `error`; there are no configured logger exclusions by default. As of v7.7.1, `/ul reload` applies `ultipanel.logging.levels` to the active live stream and `ultipanel.logging.excluded-loggers` to both live logs and log-based error reporting. Use the server log as the authoritative local record, not the live stream.

As of v7.7.2, the startup backlog replays oldest first using capacity left by live logging. Sustained live traffic may delay replay. Closing or replacing the connection discards any remaining backlog. Java log messages use indexed parameters such as `{0}` and resource bundles; percent signs are literal.

The stream is not redacted in general. It forwards console lines as the server printed them, including player command lines with their arguments, such as `<player> issued server command: /login <password>`. Only a command registered as sensitive has its arguments replaced with `***` (see [Sensitive commands](#sensitive-commands)). The bundled `config.yml` sets `ultipanel.capabilities.logs: true`; set it to `false` if the panel must not receive console lines.

Some framework diagnostics, including server console, panel and UltiCloud diagnostics, show only the message key (`namespace:path`) without its arguments if message service lookup or rendering throws a `RuntimeException`. This can happen after a dependency fails to start or when a background task logs late in shutdown. An `Error`, such as a class-loading failure, still propagates.

Enabled error reporting collects exceptions from `java.util.logging` records at `SEVERE` and mirrored Log4j records at `ERROR`, including Paper command errors. It works with `logs` off. If Log4j uses asynchronous loggers or Paper's JUL forwarder is missing, native Log4j records are neither streamed nor used for error reports. `java.util.logging` records remain eligible for both.

As of v7.7.1, a valid cloud credential saved in the current location lets collection start in `onLoad`, before the connection is ready. When upgrading directly from before v6.3.0, errors before the old credential layout is migrated are logged only locally. Without a valid cloud credential, the framework queues nothing for the cloud, including before first pairing and after administrator logout; logout discards the previous link's backlog. Before v7.7.1 the collector could queue reports even on an unpaired server. Local logging is unchanged.

Before connection or after a detected disconnect, reports for the same link remain in a bounded in-memory queue until the gateway accepts `errors`. The queue retains a report if the socket refuses it. The gateway does not acknowledge individual reports, so reports accepted by the socket after the network stops carrying traffic but before the heartbeat detects the disconnect (about 90 seconds) may be lost.

`ultipanel.logging.error-reporting.enabled` controls collection. `/ul reload` applies changes to the error-report settings, including rescheduling the periodic reset when `dedup-window-seconds` changes.

As of v7.4.0, when the collector fills a batch, the first report beyond its read limit stays queued for a later batch.

As of v7.6.0, when the 200-report queue first rejects an error report, the collector logs the drop without waiting for a drain or an active panel connection. The count includes reports that could not be put back after selecting a batch. The collector logs at most one line per second; drops within that interval are counted in the next eligible rejection or drain.

As of v7.7.0, the periodic deduplication reset also reports any pending drops when the same rate limit permits. The reset runs every five minutes by default, so a burst's pending count can be logged even when no further report arrives and no batch is drained.

As of v7.5.0, an unresolved command cooldown still logs its failure, but produces only one error report with module attribution when the executor belongs to a loaded module.

As of v7.7.2, repeats after delivery count toward the next deduplication window, subject to sampling and queue limits. Under `ultipanel.logging.error-reporting`, use unquoted YAML numbers: positive 32-bit integers for `max-errors-per-batch` and `dedup-window-seconds`, a non-negative 32-bit integer for `sample-after-count`, and a number in `[0, 1]` for `sample-rate`. Invalid values keep the last valid setting or the startup defaults (`10`, `300`, `10` and `0.1`, respectively). An invalid deduplication window leaves all collector settings unchanged.

## Sensitive commands {#sensitive-commands}

Register the name and every alias of any module command that takes sensitive arguments. Registration is idempotent and persists until restart; the framework's registry already includes `ulticloud`.

<!-- UltiCloudDocSnippetsTest: sensitive-commands -->
```java
// In registerSelf(): names and aliases, not full command lines.
UltiTools.getInstance().getSensitiveCommandRegistry().register("privateaction", "paction");
```

As of v7.10.0, you can also inject `SensitiveCommandRegistry` into a managed bean of a module or connected external plugin and call `register` from its `@PostConstruct` method.

`com.ultikits.ultitools.websocket.SensitiveCommandRegistry` matches names case-insensitively, without the namespace prefix. The framework replaces matched arguments with `***` in forwarded log text and in its own remote-command echo, refusal and audit records. It does not rewrite console lines that other plugins print locally. Do not print sensitive values in command replies or log messages; registration is not general-purpose secret filtering.

As of v7.9.0, the framework recognizes a registered command in spellings that earlier versions missed. A longer name, such as `/privateactions`, is still a different command. This applies to commands registered by modules and by external plugins.

As of v7.9.0, if a remote-console command throws and the framework redacts its arguments, the log and the panel's reply keep the exception types without the exception messages, because a message can repeat an argument. The log also keeps the stack frames. If you need more detail for diagnosis, log it in the command yourself without its arguments.

### The server's own log {#server-command-log}

The server writes a `<player> issued server command: ...` line to its console and `logs/latest.log` for each command a player sends. Before v7.10.0 that line always kept the command as typed.

As of v7.10.0, the framework redacts that line too, for the same registered commands: `Steve issued server command: /privateaction ***`. This works for commands registered by modules and by external plugins, with no extra call. Register while your module or plugin enables, before a player can use the command. A line logged earlier keeps its text. Commands you did not register, and all other lines, are logged as before.

This includes a command that only mentions a registered one. `/msg Alex try /privateaction first` stays whole in the server's log, while the panel's stream treats the line as free text and shows `/msg Alex try /privateaction ***`. A registered command run through `/execute ... run` is redacted in both.

It is on by default. To log these commands as typed, set this in `plugins/UltiTools/config.yml` and run `/ul reload`. The text sent to the panel stays redacted.

```yaml
logging:
  redact-sensitive-commands: false
```

Some places can still hold the original text:

- the server's error lines when a command throws or the server refuses it as unsigned;
- lines that other plugins log, for example from a command event;
- a command logged in the instant in which the server's Log4j configuration is being replaced;
- every line on a server whose whole Log4j logger context is asynchronous. That is not Paper's default, and the framework logs one warning.

To keep a secret out of commands altogether, ask for it in a [`Form`](./ui-service.md#form) with a `TextInput`. The answer is not a command, so the server logs no command line for it. Paper logs what a dialog submits only at level `DEBUG`, which is off by default. The input is not masked on the player's screen.

## Module extension points {#module-extension-point}

### Request observation: `PanelMessageEvent` {#observing-every-message-panelmessageevent}

The framework publishes `com.ultikits.ultitools.events.PanelMessageEvent` on the [module event bus](/guide/advanced/module-eventbus) for a `module.request` handed off to a responder. `getType()`, `getData()` and `getRawMessage()` expose its resolved type, its responder input and its request envelope; the JSON objects are copies. A request with no matching responder and framework protocol messages outside the module request path do not produce this event.

Subscribe with `@ModuleEventHandler`. As of v7.0.0, the framework publishes through its scheduler's `global()` context on the server's global tick thread. Keep handlers short. The event is observational and cannot be cancelled; the responder need not have finished when the event is delivered.

### Responder registration: `PanelResponderRegistry` {#owning-a-request-response-type-panelresponderregistry}

Use `UltiTools.getInstance().getPanelResponderRegistry()` in `registerSelf()`. Register the type as `<identifier>.<action>` using the module's UltiCloud identifier. The identifier comes from `identify-string`, trimmed and lowercased. As of v6.5.0, if that is missing or invalid, the framework uses the `plugin.yml` name after the same normalization, provided it forms a valid identifier. The framework uses `identify-string` when both values are valid and differ.

The framework routes only to a responder owned by the requested module. The module capability is offered as `modules:<identifier>@<X.Y.Z>`; version suffixes do not provide version components. If that capability was not accepted at handshake, the framework refuses the request before invoking module code.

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

This example assumes the module identifier is `example`; `CompletableFuture` is from `java.util.concurrent` and `JsonPrimitive` is from `com.google.gson`. The third argument is the owner module name; the fourth explicitly binds the registration to this instance. The three-argument form uses the current load scope on the calling thread or the loaded instance matching the owner name, if one exists. Avoid name-only registration in the constructor. The framework releases instance-owned responders on unload; framework-reserved types and duplicate registrations are refused.

The responder receives a copy of `params`, with `actor` replaced by the request's separate, validated actor object. Return a future of a JSON value; completion with `null` is success with `data: null`, while returning no future, throwing or failing the future is an error. A missing responder yields `module_not_found`; a missed deadline yields `deadline_exceeded`. A result is sent only on the admitting connection, not redirected after reconnect.

Responders run on registry workers, not the global tick thread or the connection reader. Calls may overlap, even for the same type. The registry allows four worker calls and 64 waiting requests; the three-second deadline includes queueing, the call and future completion. A timeout does not interrupt a blocked worker. For server API calls, switch through the module's injected `Scheduler` to the context that owns the state, for example `scheduler.global().supply(...)` for global state or `scheduler.entity(player)` for player state.

As of v7.8.0, the connection thread encodes and sends replies for both modules and external plugins. Build the complete JSON result before completing the future and leave it unchanged afterwards. Replies to concurrent requests can arrive out of order. Use `replyTo` to match each reply to its request.

### External plugins {#external-plugins}

After `UltiToolsAPI.connect(this)` succeeds in your `JavaPlugin`, get the registry via `UltiTools.getInstance().getPanelResponderRegistry()`. Use the three-argument `registerResponder` overload. Pass the name returned by `getName()` as the third argument, not the normalized identifier or the raw `plugin.yml` value. Bukkit replaces spaces in the `plugin.yml` name with underscores. Disconnect removes registrations by plugin name, so it cannot remove a responder registered under a different name. If the wrong name forms a valid identifier but matches no loaded module or connected plugin, the handshake declares version `0.0.0` for it.

<!-- UltiCloudDocSnippetsTest: external-plugin-responders -->
```java
private void registerPanelResponders() {
    UltiTools.getInstance().getPanelResponderRegistry().registerResponder(
            "example-plugin.status", data -> CompletableFuture.completedFuture(new JsonPrimitive("ready")),
            getName());
}
```

Import `com.ultikits.ultitools.UltiTools`, `java.util.concurrent.CompletableFuture` and `com.google.gson.JsonPrimitive` for this example.

This example assumes `name: Example-Plugin`. UltiTools trims the name and converts it to lowercase to form the identifier used in `<identifier>.<action>`. An identifier is at most 64 characters, starts with an ASCII letter, and consists of lowercase letters and digits in segments separated by single dots or hyphens. `My_Plugin`, `My Plugin` and `2Plugin` cannot form identifiers; UltiTools logs a warning and omits their responders from the handshake. Use a name and identifier distinct from those of UltiTools modules and other external plugins.

As of v7.2.0, the handshake offers `modules:<identifier>@<X.Y.Z>` using the connected plugin's own descriptor version, normalized to `X.Y.Z`. While connected, UltiTools checks the offered capability set every five seconds. Two consecutive checks of the same changed set trigger one reconnect, usually within about ten seconds of the change plus the normal reconnect delay. This covers late registration and disconnect without `/ul reload`. Adding another responder for an already declared capability does not trigger a reconnect.

An external plugin can observe [PanelMessageEvent](#observing-every-message-panelmessageevent) with a `@ModuleEventHandler` method on a managed bean. The panel's Plugins page lists Bukkit plugins, including external plugins. It does not list responders: the module web feature is not available yet.

#### Player links {#external-plugin-player-links}

As of v7.2.0, get `CloudPlayerLinks` from `UltiTools.getInstance().getCloudPlayerLinks()` and pass your `JavaPlugin` instance as the first argument. `create` returns a future for the one-time link request. See [Player Links](/guide/advanced/player-link) for the request inputs, result and handler contract.

<!-- UltiCloudDocSnippetsTest: external-plugin-player-links -->
```java
private CompletableFuture<CloudPlayerLinks.LinkCreation> requestPlayerLink(
        UUID playerUuid, String playerName, CloudPlayerLinks.GameAuth gameAuth,
        Set<CloudPlayerLinks.LinkProof> offeredProofs) {
    CloudPlayerLinks links = UltiTools.getInstance().getCloudPlayerLinks();
    return links.create(this, playerUuid, playerName, gameAuth, offeredProofs);
}

private void registerPlayerLinkHandler(CloudPlayerLinks.LinkEventHandler handler) {
    CloudPlayerLinks links = UltiTools.getInstance().getCloudPlayerLinks();
    links.setHandler(this, handler);
}
```

Import `com.ultikits.ultitools.UltiTools`, `com.ultikits.ultitools.websocket.CloudPlayerLinks`, `java.util.UUID`, `java.util.Set` and `java.util.concurrent.CompletableFuture` for this example.

Call `setHandler` after a successful `UltiToolsAPI.connect(this)`. It throws `IllegalStateException` if the plugin is not connected or a different owner already has the handler. There is one handler per server: a module and an external plugin cannot hold it at the same time. Its callbacks run on a dedicated worker, not the server's main thread. Schedule any server API work in the context that owns the state.

Call `links.removeHandler(this)` to give up ownership explicitly. UltiTools also releases the handler when the plugin disconnects from the framework, including automatic disconnect when Paper disables the plugin. Disconnect cannot perform this cleanup if the framework's plugin manager is already unavailable.
