# Player Link

::: info As of v6.3.1
The player-link API on this page is new in UltiTools-API v6.3.1 and needs a server linked with `/ulticloud login`.
:::

A player link proves that the person using the UltiCloud web panel owns a game identity on this server.
A module asks for a link when a player runs a command such as `/panel`, shows the player the one-time URL,
and is told later how the web user proved the identity. The module never sees the server's UltiCloud
credential and never talks to UltiCloud over HTTP: the framework carries every message on its own
connection.

The API is `com.ultikits.ultitools.websocket.CloudPlayerLinks`. Get the single instance with
`UltiTools.getInstance().getCloudPlayerLinks()`. It exists from the moment the framework is enabled until it
is disabled, before, during and between connections, and it returns `null` only before the framework has
enabled.

As of v7.10.0, a module or connected external plugin can also inject `CloudPlayerLinks` into a managed bean,
through a constructor parameter or an `@Autowired` field.

## Requesting a link

`create(requester, playerUuid, playerName, gameAuth, offeredProofs)` sends one request and returns a
`CompletableFuture<LinkCreation>` at once, without blocking, even on the main thread.

| Argument | Meaning |
|---|---|
| `requester` | The calling module, for ownership and diagnostics. With the [external plugin overload](/guide/advanced/panel-integration#external-plugin-player-links) added in v7.2.0, pass the plugin's `JavaPlugin` instance instead. |
| `playerUuid`, `playerName` | The player's Minecraft UUID and name |
| `gameAuth` | `GameAuth.none()` when no login plugin is involved, or `GameAuth.authPlugin(authenticated, accountExists)` when one authenticates players on this server |
| `offeredProofs` | One to three `LinkProof` values this server can support: `IN_GAME_SESSION`, `LINKED_WEB_ACCOUNT`, `WEB_REGISTRATION` |

The framework fills in whether the server runs in online mode. The gateway decides which of the offered
proofs it accepts and returns them in `acceptedProofs()`.

<!-- UltiCloudDocSnippetsTest: player-link-create -->
```java
public class PanelLinkRequest {

    /** Asks for a link for one player; send the returned text to the player on the main thread. */
    public CompletableFuture<String> request(UltiToolsPlugin module, CloudPlayerLinks links,
                                             UUID playerUuid, String playerName, boolean loggedIn) {
        CloudPlayerLinks.GameAuth auth = CloudPlayerLinks.GameAuth.authPlugin(loggedIn, true);
        return links.create(module, playerUuid, playerName, auth,
                        EnumSet.of(CloudPlayerLinks.LinkProof.IN_GAME_SESSION,
                                CloudPlayerLinks.LinkProof.LINKED_WEB_ACCOUNT))
                .thenApply(creation -> {
                    if (creation.failure() == null) {
                        return "Open " + creation.url() + " within 10 minutes. The link works once.";
                    }
                    switch (creation.failure()) {
                        case NOT_CONNECTED:
                            return "This server is not connected to UltiCloud.";
                        case RATE_LIMITED:
                            return "Too many links were requested. Try again later.";
                        case LINK_NOT_PERMITTED:
                            return "UltiCloud does not allow a link for this server or player.";
                        default:
                            return "No link could be created. Try again later.";
                    }
                });
    }
}
```

The future always completes normally. A failed answer carries a `Failure` and a safe message:

| `Failure` | Meaning |
|---|---|
| `NOT_CONNECTED` | The server has no open UltiCloud connection; nothing was sent |
| `RATE_LIMITED` | The gateway's rate limit was reached; a later attempt may succeed |
| `LINK_NOT_PERMITTED` | The gateway refuses to issue a link: the server is suspended, the owner disabled player links, the game identity is banned, or none of the offered proofs is acceptable for the reported game authentication |
| `TIMED_OUT` | The gateway did not answer within 30 seconds |
| `INTERNAL_ERROR` | The gateway answered with an unexpected error |

For example, the gateway rejects `create(..., GameAuth.none(), EnumSet.of(LinkProof.WEB_REGISTRATION))` with
`LINK_NOT_PERMITTED`. It allows `web_registration` only when a login plugin reports that it has no account for the player name,
for example with `GameAuth.authPlugin(false, false)`.

The future may complete on a framework thread. As of v7.0.0, continue in the player's entity context before you
call Bukkit API, using the module's injected [`Scheduler`](/guide/advanced/scheduled-tasks#scheduler-api), for example
`future.thenAcceptAsync(text -> player.sendMessage(text), scheduler.entity(player))`. If the player has left
by then, that executor rejects the task and the dependent stage completes exceptionally with
`RejectedExecutionException`.

## Link lifetime and expiry

A link is valid for 600 seconds from the moment the gateway issued it and works once. `expiresAt()` is
already converted to this server's clock. Requesting a new link for the same player cancels the previous
one. Using a link does not extend it.

When a link stops being usable, the handler's `onExpired` receives a `LinkExpiry` with one of three
reasons:

| `ExpiryReason` | Meaning |
|---|---|
| `EXPIRED` | Nobody completed the link within its 600 seconds |
| `CANCELLED` | A newer link replaced it, or the plugin or the player cancelled it |
| `DENIED` | The web user refused on the confirmation page |

An expiry is a notice, delivered at most once, and it gets no reply. The framework never invents an expiry:
a link whose `expiresAt()` has passed without any event is the module's to treat as expired.

## Handling completed links

A module registers one `LinkEventHandler` while it enables and removes it when it unloads. The handler's
`onCompleted` receives a `LinkCompletion` and answers what the module did about the game account.

Supply an `AccountStore` backed by your plugin's database; the interfaces below belong to the example,
not UltiTools. `findResult` returns `null` if the completion ID has no stored result. Run the lookup,
account creation and result write in one transaction that commits or rolls back as a unit. Put a unique
constraint on the `completionId` column of the results table.

A redelivery can overlap with an earlier call that is still running after the 30-second handler timeout.
If both calls find no stored result, the second transaction cannot commit a result for the same ID.
Let it fail and roll back the account change. Do not catch the unique-constraint exception inside
`inTransaction`; let it propagate out of `onCompleted`. The framework sends no result for that failed call; the
next redelivery that reaches the handler reads the stored result. Keep stored results across restarts for
at least 24 hours. You can delete them after that.

If another plugin or authentication system owns the accounts and cannot participate in the same
transaction, make account creation itself idempotent by `completionId` so retries do not repeat it.

<!-- UltiCloudDocSnippetsTest: player-link-handler -->
```java
public class PanelLinkHandler implements CloudPlayerLinks.LinkEventHandler {

    private final AccountStore accounts;

    public interface AccountStore {
        CloudPlayerLinks.GameAccountResult inTransaction(
                Function<AccountTransaction, CloudPlayerLinks.GameAccountResult> work);
    }

    public interface AccountTransaction {
        CloudPlayerLinks.GameAccountResult findResult(String completionId);

        boolean insertAccountIfAbsent(UUID playerUuid, String playerName);

        void saveResult(String completionId, CloudPlayerLinks.GameAccountResult result);
    }

    public PanelLinkHandler(AccountStore accounts) {
        this.accounts = accounts;
    }

    /** Call from registerSelf() with UltiTools.getInstance().getCloudPlayerLinks(). */
    public void install(UltiToolsPlugin module, CloudPlayerLinks links) {
        links.setHandler(module, this);
    }

    /** Call from onUnregister(); the framework also releases the handler when the module unloads. */
    public void uninstall(UltiToolsPlugin module, CloudPlayerLinks links) {
        links.removeHandler(module);
    }

    @Override
    public CompletableFuture<CloudPlayerLinks.GameAccountResult> onCompleted(
            CloudPlayerLinks.LinkCompletion completion) {
        if (!completion.provisionGameAccount()) {
            return CompletableFuture.completedFuture(CloudPlayerLinks.GameAccountResult.NOT_REQUESTED);
        }
        // Runs on a framework worker thread: blocking work, such as a database write, is allowed here.
        var result = accounts.inTransaction(transaction -> {
            String completionId = completion.completionId();
            var saved = transaction.findResult(completionId);
            if (saved != null) {
                return saved;
            }
            var outcome = transaction.insertAccountIfAbsent(completion.playerUuid(), completion.playerName())
                    ? CloudPlayerLinks.GameAccountResult.CREATED
                    : CloudPlayerLinks.GameAccountResult.ACCOUNT_EXISTS;
            transaction.saveResult(completionId, outcome);
            return outcome;
        });
        return CompletableFuture.completedFuture(result);
    }

    @Override
    public void onExpired(CloudPlayerLinks.LinkExpiry expiry) {
        // Optional: tell the player, if online, that the link can no longer be used.
    }
}
```

`provisionGameAccount()` is `true` when the module has to create a game account for the player, which is
always the case for `WEB_REGISTRATION`; `webUsername()` then names the new UltiKits web account. Answer with
one `GameAccountResult`:

| `GameAccountResult` | When to answer it |
|---|---|
| `CREATED` | The module created the game account |
| `NOT_REQUESTED` | No account was needed |
| `ACCOUNT_EXISTS` | The player already has a game account on this server |
| `REGISTRATION_REJECTED` | This server's own rules refused the account, for example an IP registration cap, a banned name or closed registration |
| `AUTH_PLUGIN_UNAVAILABLE` | No usable in-game login plugin is available, so no account can be created |

`REGISTRATION_REJECTED` and `AUTH_PLUGIN_UNAVAILABLE` are different answers: the first means the login
plugin works and refused this player, the second means there is no login plugin to ask.

## Handler contract

- One module owns the handler at a time. The same module may replace its own handler; `setHandler` from
  another module throws `IllegalStateException` while one is set. `removeHandler` from a module that does
  not own the handler does nothing.
- The framework releases the handler when its module unloads, also when a newer copy of the module fails to
  load.
- `onCompleted` and `onExpired` run on a framework worker thread, never on the main thread or the thread that
  reads the connection. Blocking work is allowed there; Bukkit API calls belong on the main thread.
- A handler that does not answer within 30 seconds, returns `null`, throws, or completes its future
  exceptionally produces no result. The gateway can redeliver the same completion when the server
  reconnects within the delivery window.
- After server startup, without a handler, a completion that asks for an account is answered
  `AUTH_PLUGIN_UNAVAILABLE`, and any other completion `NOT_REQUESTED`.
- The handler stays registered across reconnects until the module removes it or unloads.

As of v7.4.0, delivery begins when the worker thread selects the registered handler, for both completions
and expiries. This applies to modules and external plugins. A handler registered after arrival can receive
the event if it is registered before delivery. Removing a handler before delivery prevents the call.
Removing it once delivery has begun does not prevent the call or cancel its work.

As of v7.7.0, if the worker finds no handler for a completion during server startup, the framework defers
the completion until startup finishes. It then checks for a handler again. If none is registered, it replies
with the result above. An expiry without a handler is still dropped with a warning and no reply, even during startup.

## Results across restarts

As of v7.6.0, the documented at-least-once delivery contract applies from the gateway to the
framework, not to handler calls. Delivery behavior is unchanged. The gateway can resend an unanswered
completion on reconnect for up to 24 hours after completion (`deliver_until`). An undelivered
completion is discarded at the end of that window, for example if the server stayed offline the
whole time.

The framework tries to write the result to `<server root>/.ultikits/cloud-outbox.json` before replying.
Redelivery replays a retained receipt without calling the handler. Replay after a restart requires the receipt
to have reached disk. Without a retained receipt, only a handler registered at delivery can be called.
As of v7.7.0, the framework defers the no-handler result during startup. Once startup is finished, if no
handler is registered at delivery, the framework records and sends that result. Once the gateway receives it,
it stops redelivering, and a handler registered later does not receive the completion.

As of v7.5.0, the framework uses the current open connection for a new completion result, including
when no handler is registered. If the connection was replaced while the completion was queued, the
replacement receives the result. If no connection is open at send time, a retained receipt can answer a redelivery.

During shutdown, a completion that has not reached the handler can be left unanswered and redelivered after
the next start.

As of v7.5.0, if the player-link worker rejects an event because cloud features are stopping, the
framework leaves a completion unanswered for redelivery and drops an expiry with a warning and no reply.

As of v6.5.0, the framework processes held events after the synchronous callbacks of `create(...)` return.
If the create fails because the connection closes, the framework releases held completions for redelivery
after reconnecting. Held expiries do not wait for a retry.

## Known limitations

::: warning Duplicate calls after shutdown or a crash
Even after the handler has completed its work, shutdown can prevent the framework from scheduling the 30-second handler deadline, accepting the result, or writing the receipt to disk.
If the receipt did not reach disk, redelivery after restart can call the handler again. A crash before the write completes has the same risk.
:::

Use `LinkCompletion#completionId()` as the stable key for deduplicating side effects. Keep the deduplication
state across restarts for at least 24 hours, for example by recording the ID together with the account change.
The same rule applies to module handlers and to external plugin handlers connected through `UltiToolsAPI.connect`.

- If the handler does not answer within 30 seconds, the gateway can redeliver even if the handler has already changed the account.
- A receipt is discarded when its ID is evicted or expires. The shared cache defaults to 1,000 IDs and retains them for up to 24 hours; the gateway can change both limits. Redelivery after eviction or expiry can call the handler again.
- If there is no adopted server credential when the framework records the result, there is no active receipt ledger. A later redelivery cannot replay a receipt for that result.
- A result larger than 4 KiB is not stored, so a redelivery can call the handler again. The framework's own
  result texts are far below that.
- When the framework cannot resolve its state directory, results are not kept and redeliveries are not
  recognised.

On restart, the handler registration order differs for modules and external plugins:

- Modules: the framework loads modules before starting the cloud connection. Handlers registered
  during module enable are already available when the gateway redelivers.
- External plugins: a plugin can register its handler only after `UltiToolsAPI.connect(this)` succeeds
  in its `onEnable`. The framework connects asynchronously, so redelivery after `welcome` can arrive
  before that registration. As of v7.7.0, the framework defers a completion with no handler until the
  server finishes enabling plugins. Register during `onEnable` to receive such a deferred completion;
  registering after startup can still be too late.

## See also

- [Cloud Login](/guide/advanced/cloud-login): linking the server to UltiCloud
- [Panel Integration](/guide/advanced/panel-integration): module requests from the panel and sensitive commands
