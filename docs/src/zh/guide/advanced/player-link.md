# 玩家链接

::: info 自 v6.3.1 起
本页的玩家链接 API 是 UltiTools-API v6.3.1 新增的，需要服务器已通过 `/ulticloud login` 完成绑定。
:::

玩家链接用来证明正在使用 UltiCloud 网页面板的人拥有本服务器上的某个游戏身份。玩家执行 `/panel` 这类命令时，模块申请一个链接，把一次性 URL 展示给玩家，之后再得知网页用户用什么方式证明了身份。模块看不到服务器的 UltiCloud 凭据，也不通过 HTTP 访问 UltiCloud：所有消息都由框架在它自己的连接上收发。

API 是 `com.ultikits.ultitools.websocket.CloudPlayerLinks`，用 `UltiTools.getInstance().getCloudPlayerLinks()` 取得唯一的实例。它从框架启用到停用一直存在，连接建立之前、连接期间、两次连接之间都可以使用；只有在框架启用之前它才返回 `null`。

自 v7.10.0 起，模块和已连接的外部插件也可以通过构造器参数或 `@Autowired` 字段，把 `CloudPlayerLinks` 注入托管 Bean。

## 申请链接

`create(requester, playerUuid, playerName, gameAuth, offeredProofs)` 发出一次申请，立即返回 `CompletableFuture<LinkCreation>`，不阻塞，在主线程上调用也一样。

| 参数 | 含义 |
|---|---|
| `requester` | 发起调用的模块，用于归属与诊断。使用 v7.2.0 新增的[外部插件重载](/zh/guide/advanced/panel-integration#external-plugin-player-links)时，改为传入插件的 `JavaPlugin` 实例。 |
| `playerUuid`、`playerName` | 玩家的 Minecraft UUID 与名字 |
| `gameAuth` | 不涉及登录插件时用 `GameAuth.none()`；本服务器由登录插件认证玩家时用 `GameAuth.authPlugin(authenticated, accountExists)` |
| `offeredProofs` | 本服务器能支持的一到三种 `LinkProof`：`IN_GAME_SESSION`、`LINKED_WEB_ACCOUNT`、`WEB_REGISTRATION` |

服务器是否运行在正版验证模式由框架自己填写。网关决定接受哪些提供的证明方式，并在 `acceptedProofs()` 中返回。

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

这个 future 总是正常完成。失败的结果带一个 `Failure` 和一条可以安全展示的消息：

| `Failure` | 含义 |
|---|---|
| `NOT_CONNECTED` | 服务器当前没有打开的 UltiCloud 连接，什么也没有发出 |
| `RATE_LIMITED` | 达到网关的速率限制，稍后再试可能成功 |
| `LINK_NOT_PERMITTED` | 网关拒绝签发链接：服务器被停用、服主关闭了玩家链接、该游戏身份被封禁，或提供的证明方式都不适用于上报的游戏认证状态 |
| `TIMED_OUT` | 网关 30 秒内没有回复 |
| `INTERNAL_ERROR` | 网关回复了意外的错误 |

例如，网关会拒绝 `create(..., GameAuth.none(), EnumSet.of(LinkProof.WEB_REGISTRATION))`，返回 `LINK_NOT_PERMITTED`。
网关只在登录插件报告该玩家名没有游戏账号时允许 `web_registration`，例如使用 `GameAuth.authPlugin(false, false)` 上报。

future 可能在框架线程上完成。自 v7.0.0 起，调用 Bukkit API 之前先切到该玩家的实体上下文，使用模块注入的 [`Scheduler`](/zh/guide/advanced/scheduled-tasks#调度器-api)，例如 `future.thenAcceptAsync(text -> player.sendMessage(text), scheduler.entity(player))`。如果那时玩家已经离开，该执行器会拒绝任务，后续阶段以 `RejectedExecutionException` 异常完成。

## 链接有效期与过期

链接从网关签发时起有效 600 秒，只能使用一次。`expiresAt()` 已经换算为本服务器的时钟。为同一位玩家申请新链接会取消上一个链接。使用链接不会延长它的有效期。

链接不再可用时，处理器的 `onExpired` 会收到一个 `LinkExpiry`，原因是下面三种之一：

| `ExpiryReason` | 含义 |
|---|---|
| `EXPIRED` | 600 秒内没有人完成这个链接 |
| `CANCELLED` | 被更新的链接取代，或被插件、玩家取消 |
| `DENIED` | 网页用户在确认页上拒绝 |

过期只是通知，至多投递一次，不需要回复。框架从不自行生成过期事件：`expiresAt()` 已过但没有收到任何事件的链接，由模块自己当作已过期处理。

## 处理已完成的链接

模块在启用时注册一个 `LinkEventHandler`，卸载时移除。处理器的 `onCompleted` 收到一个 `LinkCompletion`，回答模块对游戏账号做了什么。

用插件自己的数据库实现 `AccountStore`。下方的接口属于示例，不是 UltiTools API。完成事件 ID 没有已保存的结果时，`findResult` 返回 `null`。查询结果、创建账号和写入结果必须在同一事务中执行，整体提交或回滚。为结果表中的 `completionId` 列设置唯一约束。

处理器超时（30 秒）后，重投可能与仍在执行的上一次调用重叠。如果两次调用都没有查到已保存的结果，让后一个事务因同一 ID 的唯一约束而失败并回滚账号变更。不要在 `inTransaction` 内捕获唯一约束异常，让异常从 `onCompleted` 抛出。框架不会为失败的调用发送结果；下次重投如果调用处理器，处理器会读取已保存的结果。跨重启保留结果至少 24 小时，之后可以删除。

如果账号由其他插件或认证系统管理，无法参与同一事务，则创建账号的操作本身必须按 `completionId` 实现幂等，避免重试时再次创建账号。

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

`provisionGameAccount()` 为 `true` 时模块必须为该玩家建立游戏账号，`WEB_REGISTRATION` 总是如此，这时 `webUsername()` 给出新的 UltiKits 网页账号名。回答一个 `GameAccountResult`：

| `GameAccountResult` | 何时回答 |
|---|---|
| `CREATED` | 模块建立了游戏账号 |
| `NOT_REQUESTED` | 不需要账号 |
| `ACCOUNT_EXISTS` | 该玩家在本服务器上已有游戏账号 |
| `REGISTRATION_REJECTED` | 本服务器自己的规则拒绝建号，例如同 IP 注册上限、名字被封禁或注册已关闭 |
| `AUTH_PLUGIN_UNAVAILABLE` | 没有可用的游戏内登录插件，无法建号 |

`REGISTRATION_REJECTED` 与 `AUTH_PLUGIN_UNAVAILABLE` 是两种不同的回答：前者表示登录插件可用、但拒绝了这位玩家，后者表示根本没有登录插件可问。

## 处理器约定

- 同一时间只有一个模块拥有处理器。同一个模块可以替换自己的处理器；已有处理器时，另一个模块调用 `setHandler` 会抛出 `IllegalStateException`。不拥有处理器的模块调用 `removeHandler` 不起作用。
- 模块卸载时框架会释放它的处理器，模块的新副本加载失败时也会释放。
- `onCompleted` 与 `onExpired` 在框架的工作线程上运行，不在主线程上，也不在读取连接的线程上。这里可以做阻塞操作；Bukkit API 调用应放到主线程。
- 处理器 30 秒内没有回答、返回 `null`、抛出异常或其 future 异常完成时，不产生结果。服务器在投递期限内重连时，网关可以再次投递同一条完成事件。
- 服务器启动完成后，如果没有处理器，要求建号的完成事件回复 `AUTH_PLUGIN_UNAVAILABLE`，其他完成事件回复 `NOT_REQUESTED`。
- 处理器在重连之间保持注册，直到模块移除它或模块卸载。

自 v7.4.0 起，工作线程选定当前注册的处理器时，投递开始。完成事件和过期事件都遵循这条规则，模块与外部插件的行为相同。在事件到达后、投递前注册的处理器可以收到该事件。投递开始前移除处理器，不会调用它；投递开始后移除处理器，不会阻止本次调用，也不会取消其工作。

自 v7.7.0 起，如果工作线程在服务器启动期间找不到完成事件的处理器，框架会暂存该事件，在启动完成后重新查找处理器。如果仍没有处理器，框架按上面的规则回复。过期事件没有处理器时，框架仍会记一条警告并丢弃事件，不发送回复，即使在启动期间也是如此。

## 跨重启的结果

自 v7.6.0 起，文档明确说明至少一次投递只适用于网关向框架的投递，不保证处理器被调用。投递行为不变。完成后的 24 小时内（`deliver_until`），网关可以在服务器重连时再次发送尚未收到结果的完成事件。到期仍未送达的事件会被丢弃，例如服务器在整个投递期限内都处于离线状态。

框架会在回复前尝试将结果写入 `<服务器根目录>/.ultikits/cloud-outbox.json`。回执仍保留时，框架在重投后直接按回执回复，不再调用处理器。跨重启重放要求回执已经写盘。没有保留的回执时，只有投递时已注册的处理器才可能被调用。自 v7.7.0 起，框架启动期间暂不发送无处理器结果。启动完成后，投递时如果没有处理器，框架会记录回执并发送该结果。网关收到结果后不再重投，之后注册的处理器不会收到该事件。

自 v7.5.0 起，即使没有注册处理器，新的完成结果也通过当前存活的连接发送。如果连接在完成事件排队期间被替换，新连接会收到结果。如果发送时没有存活的连接，网关再次投递时可以使用已保留的回执回复。

服务器停机时，尚未交给处理器的完成事件可能得不到回复，网关可以在下次启动后重新投递。

自 v7.5.0 起，如果玩家链接的工作线程因云功能正在停止而拒绝接收事件，框架不回复完成事件，等待网关再次投递；过期事件则记警告后丢弃，不发送回复。

自 v6.5.0 起，框架在 `create(...)` 的同步回调结束后处理暂存的事件。如果连接断开导致创建请求失败，框架会解除对完成事件的暂存，让网关在重连后重新投递。暂存的过期事件不等待重投。

## 已知限制

::: warning 停机或崩溃后的重复调用
即使处理器已完成工作，停机仍可能导致框架无法设置处理器的 30 秒回复期限、接收结果或将回执写盘。
如果回执没有写盘，重启后的重投可能再次调用处理器。写盘完成前崩溃也会有同样的风险。
:::

使用 `LinkCompletion#completionId()` 作为副作用去重的键。去重状态需要跨重启保留至少 24 小时，例如将该 ID 与账号变更一同保存。这条规则同时适用于模块和通过 `UltiToolsAPI.connect` 连接的外部插件的处理器。

- 如果处理器在 30 秒内没有回复，即使它已经变更账号，网关也可能重新投递。
- ID 被淘汰或过期时，回执也会被丢弃。共享缓存默认最多保留 1,000 个 ID，有效期为 24 小时，网关可以调整这两个上限。回执丢弃后，重新投递可能再次调用处理器。
- 框架记录结果时如果没有采用服务器凭据，就没有可用的回执记录。之后重新投递时，框架无法重放该结果的回执。
- 超过 4 KiB 的结果不会被保存，再次投递时可能再次调用处理器。框架自己的结果文字远小于这个上限。
- 框架无法确定自己的状态目录时，结果不会被保存，再次投递也不会被识别。

重启时，模块和外部插件注册处理器的时机不同：

- 模块：框架先加载模块，再建立云连接。模块在启用时注册的处理器，在网关开始重投时已可用。
- 外部插件：插件只能在自己的 `onEnable` 中成功调用 `UltiToolsAPI.connect(this)` 后注册处理器。框架异步建立连接，因此网关在 `welcome` 后重投的事件可能在注册前到达。自 v7.7.0 起，框架将没有处理器的完成事件暂存到服务器启用完所有插件。在 `onEnable` 中注册的处理器可以收到这类暂存事件；等到启动完成后再注册，仍可能错过事件。

## 参见

- [云端登录](/zh/guide/advanced/cloud-login)：将服务器与 UltiCloud 绑定
- [面板集成](/zh/guide/advanced/panel-integration)：来自面板的模块请求与敏感命令
