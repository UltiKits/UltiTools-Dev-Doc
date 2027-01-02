---
description: "用 UiService 在 Minecraft 对话框里向玩家显示确认、选择和提示，并处理玩家的回答。模块和外部插件都能用。"
---

# 对话框与菜单 {#界面-意图与会话}

`UiService` 向玩家显示界面，并告诉你玩家怎样回答。你描述要显示什么，框架负责打开、点击和关闭。写模块和写[外部插件](./external-plugin-api)的用法相同。

## 先问一句再删除 {#notice-and-confirm}

弹出确认框，玩家选「是」才删除：

<<< @/../examples/src/main/java/com/ultikits/docs/ui/HomeDialogs.java#confirm

- 先检查 `isCompleted()`。玩家没有回答就关掉界面时，`value()` 抛出 `IllegalStateException`。
- 结果的回调抛出异常时，玩家看不到提示，日志里也没有。会失败的操作要在回调里捕获异常。
- `scheduler.entity(player)` 让回调在玩家所属的线程上运行，这样才能安全地操作玩家。见[线程](#threads)。
- `yesTone(Tone.DANGER)` <Badge type="info" text="7.15+" /> 标出危险操作，并把「否」排在前面。

只想让玩家看一段话，用 `Notice`：

<<< @/../examples/src/main/java/com/ultikits/docs/ui/HomeDialogs.java#notice

示例直接写了英文。正式的文字请放进[消息目录](../essentials/messages)，玩家会看到自己的语言。

## 获取服务 {#obtaining-the-service}

在模块里注入：

```java
@Service
public class HomeScreens {
    @Autowired
    private UiService ui;
    @Autowired
    private Scheduler scheduler;
}
```

外部插件的托管 Bean 也这样写。在主类里可以直接取：

```java
UiService ui = UltiToolsAPI.getBeanRegistry(this).getBean(UiService.class);
```

模块卸载或插件断开后，旧的服务不再打开任何界面。

## 选哪种界面 {#intents}

| 想做什么 | 用什么 | 玩家回答后得到 |
|---|---|---|
| 显示一段话 | `Notice` | 玩家点了按钮 |
| 问是或否 | `Confirm` | `true` 或 `false` |
| 从列表里选一个 | [`Choice`](#choice) | 选中的值 |
| 填写文字、数字或开关 | [`Form`](./ui/forms) | 各项的值 |
| 连续几步，或者要等数据库 | [`UiPage`](./ui/pages) <Badge type="info" text="7.15+" /> | 每一步的回答 |
| 点击图标的菜单 | [`Grid`](./ui/chest) | 没有，动作写在图标上 |
| 放入或取出物品 | [`Grid` 加容器](./ui/containers) | 没有，物品在容器里 |
| 自己排版的整页界面 | [`Layout`](./layout-pages) <Badge type="info" text="7.15+" /> | 选中的动作 |

`Grid` 显示为箱子，其余显示为对话框。每个玩家同时只有一个界面，再次调用 `ui.show` 会结束前一个。要在箱子菜单上弹出提问，用 [`ask`](./ui/chest#ask)。

以后的 7.x 版本可能增加界面类型和关闭原因。用 `switch` 处理它们时保留 `default` 分支。

## 从列表里选择 {#choice}

<<< @/../examples/src/main/java/com/ultikits/docs/ui/HomeDialogs.java#choice

- 每个选项的值不能重复，也不要使用会变化的对象。
- `columns(1)` 到 `columns(3)` <Badge type="info" text="7.15+" /> 设置列数，默认一列。
- `emptyMessage(...)` <Badge type="info" text="7.16+" /> 是列表为空时显示的文字。不写时，空列表在 `build()` 抛出 `IllegalArgumentException`。
- 选项需要提示、颜色或补充文字时，用 `ChoiceOption.builder(值, 文字)` <Badge type="info" text="7.15+" />。`detailLines()` <Badge type="info" text="7.16+" /> 把补充文字移到正文下面，按钮更短。

## 外观 {#dialog-appearance}

所有对话框都可以用 `addBody(...)` 添加正文，用 `icon(...)`、`summary(...)` 和 `status(...)` <Badge type="info" text="7.15+" /> 添加图标、摘要和状态。

::: tip 必要的信息写成文字
多数玩家看到的是原版对话框，里面没有图标和颜色。危险的操作要在文字里说清楚。
:::

### 带面板的玩家 {#dialog-panel}

<Badge type="info" text="7.15+" /> 玩家使用 Java 版 26.3（自 v7.19.0 起也包括 26.4 和 26.4.1），并且加载了 UltiTools 的资源包时，同样的对话框会画成带颜色和图标的面板。代码不用改，也不需要检查玩家有没有加载。

- 服主可以关掉面板，也可以更换颜色，见[界面与物品运维](../server/ui-and-items)。
- 标题要短。放不下时改用原版标题，并在日志里写一条警告。
- `Confirm` 和 `Notice` 的正文可以带很长的悬停文字，单段不超过 65,535 字节。自 v7.17.0 起，一行里相邻的文字共用同一段悬停、点击或插入内容时，这段内容只发送一次。更早的版本每换一种颜色就重复一次，颜色多、悬停文字又长时，玩家可能掉线。
- 自 v7.17.0 起，这类带悬停或点击的文字在任何一页超过 1 MiB 时，整个窗口改用原版对话框，玩家照常回答。日志会写出你的插件和原因，缩短悬停文字就能恢复面板。
- 你的插件要发送自己的资源包时，用 `player.addResourcePack(...)`。`setResourcePack` 会移除玩家已有的包。
- 你的插件在游戏端口上提供网页或文件时，响应里要写 `Connection: close`，否则资源包可能下载失败。

## 会话怎样结束 {#how-a-session-ends}

`ui.show` 立即返回 `UiSession`。它的 `result()` 只完成一次：玩家回答时是 `Completed`，其他情况是带原因的 `Closed`。

`session.close()` 可以在任意线程调用，也可以重复调用。

### 关闭原因 {#close-reasons}

| 原因 | 什么时候出现 |
|---|---|
| `PLAYER` | 玩家取消、按 Esc 或关掉箱子。客户端提交了无效的回答时也是它 |
| `INTERRUPTED` | 玩家死亡、换世界、打开了别的物品栏，或者界面没能打开 |
| `DISCONNECTED` | 玩家离开了，包括调用 `show` 时已经离线 |
| `REPLACED` | 框架给这个玩家显示了另一个界面 |
| `TIMED_OUT` | 超过时限 |
| `CLOSED_BY_CODE` | 你调用了 `session.close()` |
| `OWNER_UNLOADED` | 模块卸载或外部插件断开 |
| `UNSUPPORTED` | 无法向这个玩家显示，例如滑块的数值太大，或文字过长。[之前的界面一般会留下](#unsupported) |

箱子界面在玩家换世界时不一定关闭，传送也不会关闭它。有容器的界面不论因为什么关闭，保存和归还的做法都一样，见[结束时物品归谁](./ui/containers#end)。

### 显示失败时之前的界面 {#unsupported}

滑块的数值太大时，之前的界面保持打开。自 v7.18.0 起，新对话框的文字过长或无法渲染时，它也保持打开。`UiPage` 的第一页也一样，只是遇到这样的文字时，结果是 `INTERRUPTED`，不是 `UNSUPPORTED`。

下面几种情况下，之前的界面已经结束，只有它在显示的容器也随之结束：

- 表单的检查抛出异常，因为这时表单已经显示出来了。
- 对话框已经准备好，发送时失败。
- 玩家还没有答复资源包询问。这时之前的界面先结束，对话框等玩家答复，答复之后才发现无法显示。

要保留箱子界面，用 [`ask`](./ui/chest#ask) 提问，这几种情况下它都会留下。

### 被什么打断 {#close-cause}

<Badge type="info" text="7.10+" /> 结果是 `INTERRUPTED` 时，`session.closeCause()` 说明原因，其他时候为空：

| `CloseCause` | 含义 |
|---|---|
| `DEATH` | 玩家死亡 |
| `WORLD_CHANGE` | 玩家换了世界 |
| `OTHER_SCREEN` | 打开了别的物品栏 |
| `PLUGIN` | 有插件调用了 `closeInventory()`，也可能是你自己的代码 |
| `OPEN_REFUSED` | 没能打开，例如玩家已经死亡，或别的插件取消了打开事件 |
| `OTHER` | 其他情况 |

`session.wasShown()` 说明界面有没有打开过。它为 `true` 也不能证明玩家看到了。

### 别的插件的对话框 {#interrupted-dialogs}

别的插件直接显示自己的对话框时，服务器不会通知框架。你的会话仍然是打开的，到超时才结束，而且超时会关掉当时显示的那个对话框。会停留较久的对话框请设置合适的时限。

## 按钮和 Esc {#dialog-buttons}

| 对话框 | 按钮 | 单独显示时按 Esc |
|---|---|---|
| `Notice` | 确定 | 没有反应 |
| `Choice` | 每个选项，加取消 | 没有反应。空列表时为 `PLAYER` |
| `Form`，没有检查规则 | 提交、取消 | 没有反应 |
| `Form`，有检查规则 | 提交、取消 | `PLAYER` |
| `Confirm`，「是」在前 | 是、否 | `Completed(false)`，与点「否」相同 |
| `Confirm`，「否」在前 | 否、是、离开 | `PLAYER`，与点「离开」相同 |

- 在 `UiPage` 里，按 Esc 一律为 `PLAYER`，`Confirm` 和 `Notice` 都多一个「离开」。
- `cancelFirst()` 把「否」排在前面，`cancelFirst(false)` 把「是」排在前面 <Badge type="info" text="7.16+" />。
- 按钮的文字可以改：`button`、`yes`、`no`、`submit`、`cancel`。

## 超时 {#timeouts}

除 `Grid` 以外，所有界面默认 10 分钟后超时，玩家已经输入的文字会丢失。修改时限：

```java
ui.show(player, form, ShowOptions.builder().timeout(Duration.ofMinutes(30)).build());
```

时限要大于 0，不超过 12 小时。`noTimeout()` 只对 `Grid` 有效。`UiPage` 的时限不能改，每一页都是 10 分钟。

## 线程 {#threads}

`show` 和 `close` 可以在任意线程调用。下面这些只能在服务器线程调用：`container`、`findContainer`、`canDeliver`、`owns`，以及容器自己的方法。

结果的回调可能在别的线程上运行，取决于你什么时候添加它。回调里要操作玩家时，用 `thenAcceptAsync(..., scheduler.entity(player))`。

::: warning 玩家退出后回调不运行
玩家已经离开时，`scheduler.entity(player)` 拒绝任务，回调不执行。退款这类必须做完的事用 `scheduler.global()`。
:::

## 进服时打开表单 {#pack-reply}

登录和注册表单要在客户端载入世界以后再打开，否则可能被载入画面或资源包询问盖住。监听 Paper 的 `PlayerClientLoadedWorldEvent`：

```java
@EventHandler(priority = EventPriority.HIGH)
public void onLoaded(PlayerClientLoadedWorldEvent event) {
    if (!event.isTimeout() && needsLogin(event.getPlayer())) {
        showLogin(event.getPlayer());
    }
}
```

- `HIGH` 让它在 UltiTools 发出资源包询问之后运行。框架会等玩家答复询问，再显示你的表单，最多等 200 tick。
- `isTimeout()` 为 `true` 时，客户端一直没有报告载入完成，以后也不会再次触发。请给这些玩家留一条别的路，例如登录命令。
- 等待期间玩家死亡、换世界或打开物品栏，表单以 `INTERRUPTED` 结束。

## 在聊天栏里确认 {#chat-confirmation}

不想弹出对话框时，可以发一条能点击的消息。这是 Adventure 的功能，不经过 `UiService`：

```java
ClickCallback.Options once = ClickCallback.Options.builder().uses(1).build();
Component yes = Component.text("[Confirm]", NamedTextColor.GREEN)
        .clickEvent(ClickEvent.callback(audience -> {
            if (audience instanceof Player clicker && clicker.getUniqueId().equals(target)) {
                onConfirm.run();
            }
        }, once));
player.sendMessage(Component.text("Delete this home? ").append(yes));
```

- 再加一个「取消」按钮时，两个按钮互相独立。玩家可以先后点两个，两个动作都会执行，需要你自己防止。
- 模块卸载或插件断开后，旧的按钮仍然可以点击，直到 Paper 让它过期，默认约 12 小时。

命令需要确认时，用 [`@CmdConfirm`](../essentials/command/guards#confirmation) 更简单。

## 排错 {#troubleshooting}

| 现象 | 原因 |
|---|---|
| 结果是 `UNSUPPORTED` | 一段文字超过 65,535 字节，滑块的数值太大，或表单的检查抛出了异常。看日志 |
| 箱子菜单在弹出确认后消失了 | 用了 `ui.show`，应该用 [`ask`](./ui/chest#ask) |
| `RejectedExecutionException` | 玩家已经离开。见[线程](#threads) |
| 停留很久的对话框，按钮点了没反应 | 对话框的按钮在 12 小时后失效 |
| 标题旁边有一个感叹号图标 | 原版客户端自己画的，不是按钮 |

用测试包可以在测试里点击和填写对话框，见[测试](./testing)。

## 各页内容 {#pages}

| 页面 | 回答的问题 |
|---|---|
| [表单](./ui/forms) | 怎样让玩家填写内容，并检查填得对不对 |
| [连续页面](./ui/pages) | 怎样做几步的流程，怎样等待数据库 |
| [箱子界面](./ui/chest) | 怎样做图标菜单、分页列表，怎样在菜单里提问 |
| [存放真实物品](./ui/containers) | 怎样做背包和交易，关闭后物品归谁 |
| [声明式界面](./declarative-gui) | 怎样用可以复用的组件拼出箱子界面 |
| [整页组件界面](./layout-pages) | 怎样自己排版整个页面 |

## 版本标记 {#version-marks}

`7.10+` 这样的标记表示这项功能从哪个版本开始有。没有标记的，7.0 起都可以用。用到带标记的功能时，模块的 `api-version` 要写成对应的版本，例如 7.16.0 写 `71600`。外部插件请在自己的说明里写明需要的 UltiTools 版本。

标记为 7.15 和 7.16 的界面功能还是实验性的，以后的 7.x 版本可能修改。

## 旧链接去哪了 {#moved}

从旧链接点进来，页面会自动跳到新的位置。没有自动跳转时，从这里点过去：

| 原来的小节 | 现在的位置 |
|---|---|
| Form | [表单](./ui/forms){#form .moved-anchor} |
| 长文本 | [长文本](./ui/forms#long-text){#long-text .moved-anchor} |
| 滑块的值与精度 | [滑块](./ui/forms#slider){#slider-values-and-precision .moved-anchor} |
| 对话框内容与连续页面 | [连续页面](./ui/pages){#dialog-pages .moved-anchor} |
| 页面切换 | [连续页面](./ui/pages#steps){#page-transitions .moved-anchor} |
| 表单校验与异步操作 | [等待数据库](./ui/pages#async){#form-validation .moved-anchor} |
| 页面动作与结果 | [返回一个结果](./ui/pages#result){#page-results .moved-anchor} |
| 关闭原因不改变存储 | [结束时物品归谁](./ui/containers#end){#close-reason-and-storage .moved-anchor} |
| 客户端的显示 | [滑块](./ui/forms#slider){#client-display .moved-anchor} |
| 箱子界面 | [箱子界面](./ui/chest){#chest-screens .moved-anchor} |
| 图标与点击 | [打开一个菜单](./ui/chest#menu){#icons-and-clicks .moved-anchor} |
| 重绘 | [更新界面](./ui/chest#update){#redrawing .moved-anchor} |
| 分页列表 | [分页列表](./ui/chest#paged){#paged-lists .moved-anchor} |
| 打开前与关闭时的光标 | [光标上的物品](./ui/chest#cursor){#cursor-on-close .moved-anchor} |
| 识别自己的界面 | [识别自己的界面](./ui/chest#own-screens){#own-screens .moved-anchor} |
| 从打开的网格提问 | [先问一句再执行](./ui/chest#ask){#ask-from-grid .moved-anchor} |
| 绑定容器与存储 | [存放真实物品](./ui/containers){#bound-containers-and-storage .moved-anchor} |
| 死亡或重新进服的玩家 | [发放物品](./ui/containers#deliver){#dead-or-rejoined-players .moved-anchor} |
| 按键打开容器 | [按键打开容器](./ui/containers#by-key){#open-a-container-by-key .moved-anchor} |
| 玩家退出时归还物品 | [关闭时归还](./ui/containers#return){#return-items-while-the-player-is-quitting .moved-anchor} |
| 可选的存储手势 | [更多手势](./ui/containers#gestures){#optional-storage-gestures .moved-anchor} |
| 卸载与停服 | [卸载和停服](./ui/containers#unload){#unload-and-server-stop .moved-anchor} |
| 已知限制 | [容器排错](./ui/containers#troubleshooting){#known-limitations .moved-anchor} |
