# 玩家之间的请求

传送、交易、加好友，都是一名玩家发出请求，另一名玩家接受或拒绝。请求要能过期，任何一方退出也要取消。[`@PlayerCache`](./player-cache) 只认一名玩家，也没有时限，不适合做这件事。

用下面这个类保存还没处理的请求。模块和[外部插件](./external-plugin-api)都可以用，模块要打开[自动注册](./auto-register)：

<<< @/../examples/src/main/java/com/ultikits/docs/requests/TeleportRequests.java

命令里每个操作只调用一次：

<<< @/../examples/src/main/java/com/ultikits/docs/requests/TeleportRequestCommand.java

拒绝或撤回，就是调用 `take` 以后什么也不做。

- 先调用 `take` 再传送。这样点两次「接受」也只传送一次。
- 执行命令的玩家是接受方，所以放在 `to`。写反了，玩家就能接受发给别人的请求。
- 所有方法都要在服务器线程上调用。在 `@RunAsync` 命令里，先换到 [`scheduler.global()`](./scheduled-tasks#调度器-api)。
- 每个方法都先删掉过期的请求，所以不需要定时清理。
- 卸载模块或停服时，没处理的请求会丢掉。

## 按需要修改 {#variations}

| 想要的效果 | 怎么改 |
|---|---|
| 每名玩家同时只能收到一个请求 | 发出之前检查 `incoming(to)`，不为空就拒绝 |
| 双方互相发出请求，就算接受 | 先调用 `take(to, from)`。返回 `true` 就直接执行，否则再 `offer(from, to)` |
| 过期时通知玩家 | 加一个 `@Scheduled(period = 20)` 方法调用 `dropExpired`，在里面给双方发消息 |
| 重启后还在 | 存进[数据表](../essentials/data-storage)，时间用 `System.currentTimeMillis()`。`System.nanoTime()` 重启后没有意义 |
