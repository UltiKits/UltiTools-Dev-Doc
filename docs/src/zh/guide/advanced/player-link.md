# 玩家链接

玩家链接让玩家从游戏里打开 UltiCloud 网页，并证明网页上的人就是游戏里的这个玩家。典型的用法是 `/panel` 命令：你申请一个链接发给玩家，玩家在网页上确认，你的代码收到结果，需要时为他创建游戏账号。

服务器要先[绑定到 UltiCloud](./cloud-login)。模块和外部插件都能用。

## 过程 {#overview}

![玩家链接的过程：玩家执行命令，你的代码调用 create，得到一个网址并发给玩家。玩家在网页上确认后，框架调用你的 onCompleted。你创建账号，并把 completionId 和结果一起保存，然后回答。框架没有收到回答时，同一个完成事件会再来一次，这时按 completionId 找到保存的结果，直接回答，不再创建账号。](./player-link-flow.svg)

同一次确认可能让你的代码运行两次，所以[处理结果](#completed)时要按 `completionId` 去重。

## 取得 API {#get}

把 `CloudPlayerLinks` 注入 Bean <Badge type="info" text="7.10+" />，或者用 `UltiTools.getInstance().getCloudPlayerLinks()`。没有连接到 UltiCloud 时也能取得它。

## 申请链接 {#create}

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

| 参数 | 含义 |
|---|---|
| 第一个参数 | 你的模块主类实例，或外部插件的 `JavaPlugin` 实例 |
| `playerUuid`、`playerName` | 玩家的 UUID 和名字 |
| `gameAuth` | 服务器没有登录插件时用 `GameAuth.none()`。有登录插件时用 `GameAuth.authPlugin(已登录, 账号已存在)` |
| `offeredProofs` | 你能接受的证明方式，一到三种 |

| `LinkProof` | 玩家怎样证明 |
|---|---|
| `IN_GAME_SESSION` | 玩家正在游戏里 |
| `LINKED_WEB_ACCOUNT` | 用已经关联过这个玩家的网页账号 |
| `WEB_REGISTRATION` | 注册一个新的网页账号。只有用 `authPlugin(false, false)` 说明这个玩家还没有游戏账号时才接受 |

方法立即返回，可以在服务器线程上调用。

### 申请失败 {#create-failures}

连接和权限的问题不抛异常，用 `failure()` 判断：

| `Failure` | 含义 |
|---|---|
| `NOT_CONNECTED` | 服务器现在没有连接到 UltiCloud |
| `RATE_LIMITED` | 申请太频繁，稍后再试 |
| `LINK_NOT_PERMITTED` | UltiCloud 拒绝：服主关闭了玩家链接、玩家被封禁，或没有一种证明方式适用 |
| `TIMED_OUT` | 30 秒内没有回答 |
| `INTERNAL_ERROR` | 其他错误 |

::: warning 参数不对时直接抛出异常
名字为空，或证明方式不是一到三种时，`create` 抛出 `IllegalArgumentException`；其他参数为 `null` 时抛出 `NullPointerException`。它们不会进入 `future`，`handle` 和 `exceptionally` 收不到。
:::

### 把链接发给玩家 {#send}

`future` 可能在框架的线程上完成，要切换到玩家所在的线程再发消息：

```java
future.thenAcceptAsync(text -> player.sendMessage(text),
        scheduler.entity(player));
```

玩家已经离开时，消息不会发送，后面的步骤以 `RejectedExecutionException` 结束。

链接 10 分钟内有效，只能用一次。为同一个玩家申请新的链接，会取消旧的。

## 处理结果 {#completed}

注册一个 `LinkEventHandler`。模块在 `registerSelf()` 里注册，外部插件在 `onEnable()` 里连接之后立刻注册。启动完成以后才注册，会错过停机期间完成的链接，而且没有提示。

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

例子里的 `AccountStore` 要用你自己的数据库实现：

- 查找结果、创建账号和保存结果，放在同一个事务里。
- 给结果表的 `completionId` 列加上唯一约束。两次调用同时运行时，后一次会因此失败并回滚。不要捕获这个异常，让它从 `onCompleted` 抛出。
- 结果至少保留 24 小时，重启之后也要能找到。
- 账号由其他插件管理、不能放进同一个事务时，那个插件的创建操作本身要能按 `completionId` 去重。

::: danger 不去重会重复创建账号
服务器在处理期间停止、崩溃，或你的代码超过 30 秒没有回答时，同一个完成事件会再来一次，即使账号已经创建好了。
:::

### 怎样回答 {#answers}

`provisionGameAccount()` 为 `true` 时，你要为玩家创建游戏账号。`webUsername()` 是他新注册的网页账号名。

| `GameAccountResult` | 什么时候用 |
|---|---|
| `CREATED` | 已经创建 |
| `NOT_REQUESTED` | 不需要创建 |
| `ACCOUNT_EXISTS` | 玩家已经有游戏账号 |
| `REGISTRATION_REJECTED` | 你的规则不允许，例如注册已经关闭 |
| `AUTH_PLUGIN_UNAVAILABLE` | 没有可用的登录插件 |

返回 `null`、抛出异常或 30 秒内没有回答，都不算回答，这个事件之后可能再来。

### 处理器的规则 {#handler-rules}

- 整台服务器只有一个处理器。已经有别人注册时，`setHandler` 抛出 `IllegalStateException`。外部插件还没有连接时也是这样。
- 两个方法都在框架的后台线程上运行，可以读写数据库。调用服务器的 API 前，先切换线程。
- 模块卸载或外部插件断开时，处理器自动移除。
- 没有处理器时，框架替你回答：需要创建账号的回答 `AUTH_PLUGIN_UNAVAILABLE`，其他的回答 `NOT_REQUESTED`。之后再注册的处理器收不到这个事件。

## 链接失效 {#expired}

链接不能再用时，`onExpired` 收到原因：

| `ExpiryReason` | 含义 |
|---|---|
| `EXPIRED` | 10 分钟内没有人完成 |
| `CANCELLED` | 有了新的链接，或被取消 |
| `DENIED` | 网页上的人选择了拒绝 |

这个通知可能丢失，并且不会重发。你的代码保存了链接时，过了 `expiresAt()` 就当作失效。

## 停机之后 {#restart}

服务器停机时还没有处理的完成事件，下次启动连接后会再来，最多保留 24 小时。超过 24 小时就丢弃，玩家要重新申请链接。

框架会记住已经回答过的事件，重发时通常直接用原来的回答。但这份记录可能没有写进磁盘，也会被清除，所以仍然要自己去重。

## 外部插件 {#external-plugin-player-links}

外部插件用同样的方法，第一个参数换成 `JavaPlugin` 实例：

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

要先调用 `UltiToolsAPI.connect(this)`，再注册处理器。

## 旧链接去哪了 {#moved}

| 现在的页面 | 原来的标题 |
|---|---|
| 本页 | [申请链接](#create){#申请链接 .moved-anchor}、[链接有效期与过期](#expired){#链接有效期与过期 .moved-anchor}、[处理已完成的链接](#completed){#处理已完成的链接 .moved-anchor}、[处理器约定](#handler-rules){#处理器约定 .moved-anchor}、[跨重启的结果](#restart){#跨重启的结果 .moved-anchor}、[已知限制](#handler-rules){#已知限制 .moved-anchor}、[参见](#overview){#参见 .moved-anchor} |
