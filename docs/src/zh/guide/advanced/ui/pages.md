# 连续页面

<Badge type="info" text="7.15+" /> `UiPage` 在同一个窗口里依次显示几个对话框，适合分几步的流程，也适合提交后要等数据库的表单。模块和[外部插件](../external-plugin-api)的用法相同。

## 前进、后退和结束 {#steps}

<<< @/../examples/src/main/java/com/ultikits/docs/ui/OrderPages.java#steps

- `of(1)` 是初始状态。状态可以是任何不会变化的对象，例如数字或 `record`。
- `view(...)` 按状态生成这一页，可以返回 `Choice`、`Confirm`、`Notice`、`Form` 或 [`Layout`](../layout-pages)。每页的回答类型要相同。
- `on(...)` 处理回答。`UiPage.next(状态)` 显示下一页，`UiPage.end()` 结束。

`view` 和 `on` 在服务器线程上运行，不要在里面等待。

## 等待数据库 {#async}

动作要等待时用 `onAsync`，返回 `CompletionStage`。下面的表单在保存失败后重新显示，并保留已填的内容：

<<< @/../examples/src/main/java/com/ultikits/docs/ui/OrderPages.java#async

输入对象放在状态里，这样读取时用的就是当前这一页的输入。

`save` 只在确定没有保存时返回 `false`，表单才重新显示。不知道有没有保存时，让阶段失败：窗口会关闭，玩家看到出错提示。如果这时也重新显示表单，玩家再提交一次就可能保存两份。

等待时玩家看到的是：

| 时间 | 玩家看到 |
|---|---|
| 约 1 秒后 | 「处理中」页面，可以离开 |
| 约 10 秒后 | 窗口关闭，聊天栏提示稍后查看。会话的结果是 `Closed(TIMED_OUT)` |

::: danger 关闭窗口不会取消你的操作
超时或玩家离开以后，数据库里的操作仍然会做完，它的返回值被丢弃。玩家可能再打开一次、再提交一次，所以扣款要按订单编号去重。
:::

### 发放物品前再检查一次 {#is-current}

等待结束后要发放物品时，用 `onAsyncWithContext` <Badge type="info" text="7.16+" />，它多给一个 `context`：

```java
.onAsyncWithContext((state, answer, context) ->
        orders.find(answer).thenApplyAsync(order -> {
            if (context.isCurrent()) {
                chargeAndDeliverOnce(player, order);
            }
            return UiPage.<Integer>end();
        }, scheduler.entity(player)))
```

`isCurrent()` 为 `false`，说明玩家已经离开这一页。它只代表查询的那一刻，不能代替按订单编号去重。

## 返回一个结果 {#result}

<Badge type="info" text="7.16+" /> 整个流程要得到一个值时，用 `onResult` 或 `onResultAsync`：

```java
UiPage.ResultSession<String> session = UiPage.of(1)
        .view(this::colorPage)
        .onResult((page, color) -> color.equals("more")
                ? UiPage.<Integer, String>continueWith(page + 1)
                : UiPage.<Integer, String>end(color))
        .show(ui, player);
session.result().thenAccept(result -> {
    if (result.isCompleted()) {
        setColor(result.value());
    }
});
```

`session.session()` 是普通的会话，可以用来关闭窗口。

### 让几种页面的回答类型相同 {#map-answer}

`Confirm` 的回答是 `Boolean`。要和其他页面合用一种动作类型时，用 `mapAnswer` <Badge type="info" text="7.16+" />：

```java
Confirm.builder(Text.plain("Buy it?")).build()
        .mapAnswer(yes -> yes ? Action.BUY : Action.BACK)
```

返回 `null` 或抛出异常时，会话以 `INTERRUPTED` 结束。

## 离开、超时和出错 {#leaving}

- 玩家随时可以按 Esc 或点「离开」，等待时也可以，结果是 `Closed(PLAYER)`。`Confirm` 在这里按 Esc 不算「否」。
- 每一页 10 分钟超时，不能修改。
- 新页面出现后的 0.3 秒内，点击不生效，避免连点时误选。玩家可以再点一次。[整页组件界面](../layout-pages#page-clicks)里的连点按钮例外。
- 动作抛出 [`Refusal`](../exception-handling#refusals) 时，窗口关闭，聊天栏显示那句话。要留在页面上提示错误，返回 `UiPage.next(...)`，把错误放进 `status(...)`。
- `view` 或动作抛出其他异常时，窗口关闭，玩家看到一句出错提示，日志里有详细信息。

以上两种出错，以及玩家死亡、换世界、打开物品栏，结果都是 `Closed(INTERRUPTED)`。

取消、离开和「处理中」这些文字可以改：`page.labels(UiPage.Labels.DEFAULT.withCancel(...))`。
