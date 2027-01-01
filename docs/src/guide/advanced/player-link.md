# Player Links

With a player link, a player opens the UltiCloud website from the game and proves that the person on the website is this player. You request a link and send it to the player. After the player confirms on the website, your code receives the result and creates a game account if one is needed.

The server has to be [linked to UltiCloud](./cloud-login) first. Modules and external plugins can both use this.

## How It Works {#overview}

![Steps of a player link: the player runs a command. Your code calls create, receives a URL and sends it to the player. After the player confirms on the web page, the framework calls your onCompleted. You create the account, save the completionId together with the result, and answer. If the framework does not receive the answer, the same completion arrives again. You then find the saved result by its completionId and answer with it, without creating a second account.](./player-link-flow.svg)

Your code can run twice for the same confirmation, so recognise repeats by `completionId` when you [handle the result](#completed).

## Getting the API {#get}

Inject `CloudPlayerLinks` into a bean <Badge type="info" text="7.10+" />, or call `UltiTools.getInstance().getCloudPlayerLinks()`. You can get it even while the server is not connected to UltiCloud.

## Requesting a Link {#create}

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

| Parameter | Meaning |
|---|---|
| First argument | The instance of your module main class, or the `JavaPlugin` instance of an external plugin |
| `playerUuid`, `playerName` | UUID and name of the player |
| `gameAuth` | `GameAuth.none()` if the server has no login plugin. With a login plugin, `GameAuth.authPlugin(loggedIn, accountExists)` |
| `offeredProofs` | The proofs you accept, one to three |

| `LinkProof` | How the player proves it |
|---|---|
| `IN_GAME_SESSION` | The player is in the game right now |
| `LINKED_WEB_ACCOUNT` | With a web account that is already linked to this player |
| `WEB_REGISTRATION` | By registering a new web account. Accepted only if you state with `authPlugin(false, false)` that this player has no game account yet |

The method returns at once and may be called on the server thread.

### Failed Requests {#create-failures}

Problems with the connection or with permissions do not throw. Check `failure()`:

| `Failure` | Meaning |
|---|---|
| `NOT_CONNECTED` | The server is not connected to UltiCloud at the moment |
| `RATE_LIMITED` | Too many requests, try again later |
| `LINK_NOT_PERMITTED` | UltiCloud refused: the owner turned player links off, the player is banned, or none of the proofs fits |
| `TIMED_OUT` | No answer within 30 seconds |
| `INTERNAL_ERROR` | Any other error |

::: warning Wrong arguments throw directly
With an empty name, or without one to three proofs, `create` throws an `IllegalArgumentException`. If another argument is `null`, it throws a `NullPointerException`. `handle` and `exceptionally` do not see these exceptions.
:::

### Sending the Link to the Player {#send}

The future can complete on a thread of the framework. Switch to the thread of the player before you send the message:

```java
future.thenAcceptAsync(text -> player.sendMessage(text),
        scheduler.entity(player));
```

If the player has left, nothing is sent and the following stages end with a `RejectedExecutionException`.

A link is valid for 10 minutes and works once. A new link for the same player cancels the old one.

## Handling the Result {#completed}

Register a `LinkEventHandler`. A module registers it in `registerSelf()`, an external plugin in `onEnable()` right after connecting. If you register later, you miss links that were completed while the server was down, without any notice.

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

Implement the `AccountStore` of this example with your own database:

- Find the result, create the account and save the result in one transaction.
- Give the `completionId` column of the result table a unique constraint. If two calls run at the same time, the later one then fails and rolls back. Do not catch this exception, let it leave `onCompleted`.
- Keep a result for at least 24 hours, also across restarts.
- If another plugin manages the accounts and cannot take part in the transaction, its own operation for creating accounts has to recognise repeats by `completionId`.

::: danger Without this check, accounts are created twice
If the server stops or crashes during the work, or your code does not answer within 30 seconds, the same completion arrives again, even if the account already exists.
:::

### Answers {#answers}

If `provisionGameAccount()` is `true`, you have to create a game account for the player. `webUsername()` is the name of the new web account.

| `GameAccountResult` | When to use it |
|---|---|
| `CREATED` | You created the account |
| `NOT_REQUESTED` | No account was needed |
| `ACCOUNT_EXISTS` | The player already has a game account |
| `REGISTRATION_REJECTED` | Your rules do not allow it, for example because registration is closed |
| `AUTH_PLUGIN_UNAVAILABLE` | There is no usable login plugin |

Returning `null`, throwing an exception, or not answering within 30 seconds is no answer. The completion can then arrive again.

### Rules for Handlers {#handler-rules}

- A server has only one handler. If somebody else has registered one, `setHandler` throws an `IllegalStateException`. It also does so for an external plugin that is not connected.
- Both methods run on background threads of the framework and may use a database. Switch threads before you call the server API.
- When the module unloads or the external plugin disconnects, its handler is removed.
- Without a handler, the framework answers for you: `AUTH_PLUGIN_UNAVAILABLE` if an account is needed, and `NOT_REQUESTED` otherwise. A handler registered later does not receive this completion.

## Links That No Longer Work {#expired}

When a link can no longer be used, `onExpired` receives the reason:

| `ExpiryReason` | Meaning |
|---|---|
| `EXPIRED` | Nobody completed it within 10 minutes |
| `CANCELLED` | There is a newer link, or it was cancelled |
| `DENIED` | The person on the website refused |

This notice can get lost and is not sent again. If your code stores links, treat a link as expired once `expiresAt()` has passed.

## After a Shutdown {#restart}

Completions that were not handled when the server stopped arrive again after the next start, for up to 24 hours. After that they are dropped, and the player has to request a new link.

The framework remembers completions that were answered and usually repeats the earlier answer by itself. This record may not have reached the disk, and it is cleared after a while, so you still have to recognise repeats yourself.

## External Plugins {#external-plugin-player-links}

External plugins use the same methods with their `JavaPlugin` instance as the first argument:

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

Call `UltiToolsAPI.connect(this)` before you register the handler.

## Where Old Links Went {#moved}

| Page | Former heading |
|---|---|
| This page | [Requesting a link](#create){#requesting-a-link .moved-anchor}, [Link lifetime and expiry](#expired){#link-lifetime-and-expiry .moved-anchor}, [Handling completed links](#completed){#handling-completed-links .moved-anchor}, [Handler contract](#handler-rules){#handler-contract .moved-anchor}, [Results across restarts](#restart){#results-across-restarts .moved-anchor}, [Known limitations](#handler-rules){#known-limitations .moved-anchor}, [See also](#overview){#see-also .moved-anchor} |
