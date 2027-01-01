# 响应面板请求

UltiCloud 面板可以向服务器上的模块或插件发请求，例如查一个玩家的余额。你注册一个响应器，框架收到请求后调用它，再把结果发回面板。

本页只讲代码。服主怎样决定面板能做什么，见[面板的权限与日志](../server/panel-access)。

## 注册响应器 {#register}

<<< @/../examples/src/main/java/com/ultikits/docs/panel/MinePanel.java#register

第一个参数是 `<标识符>.<动作>`。标识符写错时不会报错，请求到不了你的代码：

| | 标识符 | 第三个参数 |
|---|---|---|
| 模块 | `plugin.yml` 里 `identify-string` 的小写。没有写或不合格时，用插件名的小写 | `module.getPluginName()` |
| 外部插件 | 插件名的小写 | `getName()` 的返回值 |

- 标识符以英文字母开头，由小写字母和数字组成，各段之间用一个点或连字符隔开，最多 64 个字符。`My_Plugin`、`My Plugin`、`2Plugin` 都不合格，日志里有一条警告，面板也看不到你的响应器。
- 动作可以用小写字母、数字、点、下划线和连字符，最多 64 个字符。
- 同一个类型只能注册一次。框架自己的类型不能注册，抛出 `ULTI-7003`；标识符是 `files`、`players` 这类词时，先查[保留的类型](./panel/reference#reserved-types)。
- 面板连接没有接受你的模块时，请求不会执行你的代码。

模块也可以在 `registerSelf()` 里注册：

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

不要在构造器里注册。模块卸载时，框架自动移除它的响应器。

## 返回结果 {#results}

返回一个 `CompletableFuture`，结果可以是任何 JSON 值。完成为 `null` 表示成功但没有内容。

响应器在后台线程上运行，可以读写数据库。要调用服务器的 API 时，用[调度器](./scheduling/scheduler)切换过去：

<<< @/../examples/src/main/java/com/ultikits/docs/panel/MinePanel.java#online

- 完成 `future` 之前把 JSON 准备好，完成之后不要再改它。
- 同一个响应器可能同时运行几次，返回的顺序也不固定，所以它要能在多个线程上安全运行。
- 结果里不能有 `NaN` 或无穷大，否则这次请求算失败。
- 结果不能太大，上限由 UltiCloud 决定，可能只有 64 KiB。长的列表要分页返回。

## 出错时返回一句说明 {#errors}

响应器抛出异常，或者让 `future` 以异常结束时，面板会显示这个异常的消息。框架不在服务器日志里记录它。所以自己捕获异常，把原因写进日志，再返回一句可以给人看的话：

<<< @/../examples/src/main/java/com/ultikits/docs/panel/MinePanel.java#coins

::: warning 不要把原来的异常传给面板
新建一个异常，只写准备给人看的那句话，不要把原来的异常设为它的 `cause`。面板显示的是最里层异常的消息，里面可能有文件路径或密码。
:::

用 `supply` 等异步方法时，异常在返回的 `future` 里，`try` 捕获不到。用 `handle` 或 `exceptionally` 做同样的处理。

日志也可能发往面板，所以日志里同样不要写密码。

## 判断是谁发的请求 {#actor}

`data` 是面板发来的参数，另外总有一个 `actor` 对象，说明是哪个面板用户发的：

| 字段 | 内容 |
|---|---|
| `actor.userId` | 面板用户的编号，整数 |
| `actor.minecraftUuid` | 这个用户的 Minecraft UUID。没有时是 JSON 的 `null`，读取前先用 `isJsonNull()` 判断 |

框架只检查这两个字段的格式，不检查这个人在你的服务器上有没有权限。查看公开数据以外的动作，都要由你的代码判断他能不能做，例如和你自己保存的管理员名单比较。

参数也要自己检查。缺少的键、错误的类型和不存在的玩家都可能出现。

## 三秒期限 {#deadline}

![一次面板请求：请求到达服务器时开始计时。它先排队等一个工作线程，再运行你的响应器，再等 future 完成，然后回复面板。从到达到 future 完成，一共只有 3 秒。到了 3 秒还没完成时，面板收到超时。已经开始的代码会做完，但结果被丢弃。还在排队的不再运行。](./panel/request-deadline.svg)

- 全部响应器共用 4 个工作线程，最多 64 个请求排队，再多就立刻失败。不要在响应器里长时间等待。
- 做完要几秒以上的工作时，先返回「已开始」，让面板之后再来查结果。
- 超时以后，已经开始的代码会做完，还在排队的不再运行。会改动数据的动作要能承受面板再发一次。
- 服务器因为没人而暂停时，`scheduler.global()` 里的工作要等有人进服才执行，这时请求会超时。

## 外部插件 {#external-plugins}

连接之后，在 `onEnable()` 里注册，用三个参数的写法：

<!-- UltiCloudDocSnippetsTest: external-plugin-responders -->
```java
private void registerPanelResponders() {
    UltiTools.getInstance().getPanelResponderRegistry().registerResponder(
            "example-plugin.status", data -> CompletableFuture.completedFuture(new JsonPrimitive("ready")),
            getName());
}
```

例子里的插件名是 `Example-Plugin`。第三个参数必须是 `getName()` 的返回值，不要自己改成小写，否则断开连接时响应器不会被移除。

插件名和标识符都不要与其他模块或插件重复。

服务器启动以后才注册第一个响应器时，框架会在大约十秒内重新连接面板，之后请求才能到达。

## 有多少模块可以响应 {#capability-name-limit}

一台服务器上，默认设置下最多有 41 个模块和插件能响应面板，服主打开全部开关时是 34 个。超出时，标识符按字母顺序排在最后的那些没有面板功能，日志不会列出它们。

## 观察请求 {#observe}

交给响应器的每个请求，同时作为 `PanelMessageEvent` 发布到[模块事件总线](./module-eventbus)，可以用来记录或统计。用 `@ModuleEventHandler` 订阅，处理方法在服务器线程上运行。

`getType()`、`getData()` 和 `getRawMessage()` 返回副本，修改它们没有效果，事件也不能取消。没有响应器的请求不产生事件。

## 其他与面板有关的代码 {#related}

| 你的代码 | 说明 |
|---|---|
| 有命令的参数是密码 | 面板能看到控制台日志。注册这个命令，参数才会被隐藏，见[敏感命令](./panel/sensitive-commands) |
| 让玩家从游戏里打开面板 | [玩家链接](./player-link) |
| 面板执行你的命令 | 发送者有控制台权限，但不是 `Player`，也不是控制台。见[权限与发送者](../essentials/cmd-executor#permissions) |
| 面板修改你的配置 | 只列出模块的配置，见[面板能显示的配置](./panel/reference#configuration) |
| 记录 `SEVERE` 级别的异常 | 会上报到面板。异常的消息里不要写密码 |

## 旧链接去哪了 {#moved}

本页原来的内容分到了几页。打开旧链接会自动转到新位置；没有转过去时，在这里查找。

| 现在的页面 | 原来的标题 |
|---|---|
| 面板的权限与日志 | [UltiCloud 协议 2.1.0 的历史](../server/panel-access#switches){#ulticloud-协议-2-1-0 .moved-anchor}、[能力开关](../server/panel-access#switches){#能力开关 .moved-anchor}、[v7.11.0 新增的能力](../server/panel-access#switches){#capabilities-7-11 .moved-anchor}、[v7.12.0 新增的能力](../server/panel-access#switches){#capabilities-7-12 .moved-anchor}、[远程命令黑名单](../server/panel-access#blocklist){#远程命令黑名单 .moved-anchor}、[别名与嵌套命令](../server/panel-access#blocklist){#v6-5-0-的别名与失败处理 .moved-anchor}、[远程文件与配置](../server/panel-access#files){#远程文件-api-边界 .moved-anchor}、[远程操作日志与实时日志](../server/panel-access#action-log){#实时日志流 .moved-anchor}、[服务器自己的日志](../server/panel-access#redaction){#server-command-log .moved-anchor} |
| 用面板管理服务器 | [空服暂停期间的请求](../server/panel-operations#paused-server){#paused-server .moved-anchor}、[玩家与封禁](../server/panel-operations#players){#players-and-bans .moved-anchor}、[所有玩家](../server/panel-operations#players){#player-directory .moved-anchor}、[玩家封禁](../server/panel-operations#bans){#player-bans .moved-anchor}、[未能保存的封禁](../server/panel-operations#ban-not-saved){#ban-not-saved .moved-anchor}、[世界设置](../server/panel-operations#worlds){#world-settings .moved-anchor}、[保存世界](../server/panel-operations#world-save){#world-save .moved-anchor}、[性能读数](../server/panel-operations#performance){#performance-readings .moved-anchor}、[服务器与插件信息](../server/panel-operations#plugins){#server-and-plugin-information .moved-anchor}、[各区块的实体](../server/panel-operations#performance){#chunk-scan .moved-anchor}、[待生效的模块变更](../server/panel-operations#pending-changes){#pending-module-changes .moved-anchor}、[新建、移动和复制文件](../server/panel-operations#file-changes){#file-changes .moved-anchor}、[下载和上传文件](../server/panel-operations#transfers){#file-transfer .moved-anchor}、[模块配置](../server/panel-operations#module-settings){#module-configuration .moved-anchor} |
| 面板参考 | [远程命令的结果](./panel/reference#command-output){#远程命令的结果 .moved-anchor}、[颜色、悬停文字与点击动作](./panel/reference#command-output){#command-output-formatted .moved-anchor}、[命令补全](./panel/reference#command-output){#command-completion .moved-anchor} |
| 敏感命令 | [敏感命令](./panel/sensitive-commands){#敏感命令 .moved-anchor}、[敏感命令的输出](./panel/sensitive-commands#output){#sensitive-command-output .moved-anchor} |
| 本页 | [模块扩展点](#register){#模块扩展点 .moved-anchor}、[请求观察：PanelMessageEvent](#observe){#观察每一条消息-panelmessageevent .moved-anchor}、[响应器注册：PanelResponderRegistry](#register){#拥有一个请求-响应类型-panelresponderregistry .moved-anchor} |
| 玩家链接 | [玩家链接](./player-link#external-plugin-player-links){#external-plugin-player-links .moved-anchor} |
