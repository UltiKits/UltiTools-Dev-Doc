# 界面：意图与会话

自 v7.0.0 起，模块通过框架的 `UiService`（包 `com.ultikits.ultitools.ui`）向玩家显示界面。自 v7.2.0 起，已连接的外部插件也可使用此服务。你把要显示或要询问的内容描述为一个意图（intent），服务选择能够显示它的后端，即 Paper 对话框或箱子物品栏，并返回一个 `UiSession`，其结果说明界面如何结束。[声明式 GUI](/zh/guide/advanced/declarative-gui) 的页面也建立在同一个服务之上。

## 获取服务 {#obtaining-the-service}

按接口类型注入服务：

```java
@Service
public class ArenaScreens {
    @Autowired
    private Messages messages;
    @Autowired
    private UiService ui;
    @Autowired
    private Scheduler scheduler;
}
```

框架在组件扫描之前就把服务注册进模块的容器，因此它在任何 `@PostConstruct` 方法运行之前已经注入。模块主类与其扫描到的 bean 拿到的是同一个实例。

每个已加载的模块实例都有自己的服务。自 v7.2.0 起，每次外部插件连接也拥有自己的 `UiService`，托管 Bean 在 `@PostConstruct` 之前就可以注入它。框架不按名称区分所有者：替换模块或重连插件会得到新的服务，卸载或断开只结束该所有者的界面。`owner()` 返回模块名或插件名，仅用于诊断。`UiService` 的方法都可以在任意线程调用，只有 `container(...)`，以及自 v7.10.0 起提供的 `findContainer(...)`、`canDeliver(...)` 和 `owns(...)`，必须在服务器线程调用。

## 意图 {#intents}

意图是对一个界面的不可变描述。`UiIntent<R>` 是密封接口，允许的类型见下表。

| 意图 | 界面 | 结果类型 `R` | `Completed` 的值 |
| --- | --- | --- | --- |
| `Notice` | 对话框 | `Ack` | 玩家按下按钮时为 `Ack.ACK` |
| `Confirm` | 对话框 | `Boolean` | 是为 `true`，否为 `false` |
| `Confirm.Mapped<A>`（7.16.0，实验） | 对话框 | `A` | 将「是」或「否」映射得到的动作 |
| `Choice<T>` | 对话框 | `T` | 玩家所选选项的值 |
| `Form` | 对话框 | `FormResponse` | 提交的各项值 |
| [`Layout<A>`](./layout-pages)（7.15.0，实验） | 对话框 | `A` | 玩家选中的动作 |
| `Grid` | 箱子物品栏 | `Ack` | 无：网格界面总是以 `Closed` 结束 |

7.x 的次版本可能增加意图类型。不要在没有 `default` 分支的情况下对 `UiIntent` 做穷尽式 switch。

`show(player, intent)` 返回 `UiSession<R>`；对 `Grid` 返回 `GridSession`。每个构建器都接收来自[文本引擎](/zh/guide/essentials/messages)的 `Text` 标题，标题、正文行、标签与按钮都按观看者的语言渲染。

### Notice 与 Confirm {#notice-and-confirm}

```java
Notice rules = Notice.builder(Text.of(messages.key("arena.rules.title")))
        .addBody(Text.of(messages.key("arena.rules.line1")))
        .build();
ui.show(player, rules);

Confirm leave = Confirm.builder(Text.of(messages.key("arena.leave.title")))
        .addBody(Text.of(messages.key("arena.leave.body")))
        .build();
ui.show(player, leave).result().thenAcceptAsync(result -> {
    if (result.isCompleted() && result.value()) {
        leaveArena(player);
    }
}, scheduler.entity(player));
```

除 `Completed(true)` 以外的任何结果都应视为「未确认」。`UiResult.value()` 对 `Closed` 结果会抛出 `IllegalStateException`，所以先检查 `isCompleted()`。

自 7.16.0 起，`yesTone(Tone.DANGER)` 将「否」排在前面，其他操作色默认将「是」排在前面。无论使用哪种颜色，都可以用 `cancelFirst()` 将「否」排在前面，或用 `cancelFirst(false)` 将「是」排在前面。本页新增的接口均为实验性接口，后续可能调整。模块和已连接的外部插件都能使用。

| Paper 确认窗 | 按 Esc | 点击「离开」 |
| --- | --- | --- |
| 单独显示，「是」在前 | `Completed(false)`，与点击「否」相同 | 无此按钮 |
| 单独显示，「否」在前 | `Closed(PLAYER)` | `Closed(PLAYER)` |
| 在 `UiPage` 中，任意顺序 | `Closed(PLAYER)` | `Closed(PLAYER)` |

在独立的 `@CmdConfirm` 确认窗按 Esc 也会取消操作，并提示命令未执行。自定义绘制按钮时，请根据 `ControlState.tone()` 判断危险操作。索引 0 现在也可能表示「否」。无包时，「否」在前的独立确认窗将两个答案放入滚动区，页脚只保留「离开」。有包且「是」在前时，独立短面板将两个答案都放在页脚，分页后页脚只保留「否」。

~~~java
ui.show(player, confirm).result().thenAccept(result -> {
    if (!result.isCompleted()) {
        if (result instanceof UiResult.Closed<?> closed) handleClose(closed.reason());
        return;
    }
    if (result.value()) performAction();
    else handleNo();
});
~~~

加载面板包后，确认窗和通知窗使用组件页的背景、字体和按钮。长正文自动换行分页，翻页时作答按钮位置不变。无法绘制的部分单独改用原版外观。未加载资源包时使用原版控件。

自 7.16.0 起，确认窗和通知窗的面板标题默认靠左，标题区为 288 × 10 像素。标题放不下时，框架改用原版标题并在后台记录警告。请尽量缩短标题，将关键信息放在正文中。选择窗的标题区仍为 256 × 20 像素。

下图中，「保留」对应「否」，「删除」对应「是」。翻到第二页后，两个按钮仍在原位。

![检查草稿第一页显示第 01 至 08 条，保留在删除左侧](./layout/confirm-page1-716.webp)

![检查草稿第二页显示第 09 至 12 条，下方是作答和翻页按钮](./layout/confirm-716.webp)

![鼠标悬停在底部的退出按钮上时，按钮出现白色边框](./layout/confirm-hover-716.webp)

![回执通知窗显示一条草稿记录和「知道了」按钮](./layout/notice-716.webp)

### 聊天确认 {#chat-confirmation}

自 v7.0.0 起，上面的 `Confirm` 是框架提供的唯一确认方式。需要“在聊天里点一下”的模块，用 Adventure 的 `ClickEvent.callback` 自己编写。需要导入 `java.util.UUID`、`org.bukkit.entity.Player`、`net.kyori.adventure.text.Component`、`net.kyori.adventure.text.format.NamedTextColor`，以及 `net.kyori.adventure.text.event.ClickCallback` / `ClickEvent`。给定目标 `Player player` 和 `Runnable onConfirm` / `onCancel`：

```java
UUID target = player.getUniqueId();
ClickCallback.Options once = ClickCallback.Options.builder().uses(1).build();
Component yes = Component.text("[Confirm]", NamedTextColor.GREEN).clickEvent(ClickEvent.callback(audience -> {
    if (audience instanceof Player clicker && clicker.getUniqueId().equals(target)) {
        onConfirm.run();
    }
}, once));
Component no = Component.text("[Cancel]", NamedTextColor.RED).clickEvent(ClickEvent.callback(audience -> {
    if (audience instanceof Player clicker && clicker.getUniqueId().equals(target)) {
        onCancel.run();
    }
}, once));
player.sendMessage(Component.text("Delete this home?").appendNewline().append(yes).append(Component.space()).append(no));
```

需要事先考虑的特性：

- 提示在服务器上按 Paper 默认的回调寿命（约 12 小时）过期；点击已过期的按钮没有任何效果。
- 点击不经过命令管线，其他插件的命令拦截器看不到它。
- 按钮动作抛出的异常由 Paper 记录，不会让玩家掉线。
- 两个按钮相互独立：先点确认再点取消，两个动作各执行一次。需要互斥的模块须自己保证。
- 模块卸载或外部插件断开时，待处理的按钮回调不会撤销。在回调过期之前，点击旧按钮仍可能执行相应动作。

### Choice {#choice}

`Choice<T>` 为每个选项显示一个按钮。选项有文字标签和可选的提示（tooltip）。未设置 `emptyMessage(Text)` 时至少需要一个选项，选项的值不能重复，并且应当是不可变对象。

```java
Choice<String> kit = Choice.<String>builder(Text.of(messages.key("kit.title")))
        .option("warrior", Text.of(messages.key("kit.warrior")))
        .option(new ChoiceOption<>("archer", Text.of(messages.key("kit.archer")),
                Text.of(messages.key("kit.archer.tooltip"))))
        .build();
```

### Form {#form}

`Form` 收集多个输入并一次提交，至少需要一个输入。每个输入有一个键，最长 32 个字符，须匹配 `[a-z0-9_]+`，在表单内唯一。

| 输入 | 值 | 创建方式 |
| --- | --- | --- |
| `TextInput` | `String`，可以为空 | `TextInput.builder(key, label)`；`maxLength` 自 v7.10.0 起为 1 到 8192，此前为 1 到 256（默认 32），`maxLines`（默认 1），`initial` |
| `ToggleInput` | `Boolean` | `ToggleInput.of(key, label, initial)` |
| `ChoiceInput<T>` | 所选选项的值 | `ChoiceInput.of(key, label, options)` 或 `ChoiceInput.of(key, label, options, initial)` |
| `SliderInput` | `Double` | `SliderInput.builder(key, label, min, max)`；`step`（默认 1），`initial`（默认 `min`） |

没有密码（遮蔽）输入，因为 Paper 对话框的文本输入没有这个选项。

调用方提供 `CreateHome` 回调来处理表单提交；关闭而未提交时不会调用它。示例用 `Text.plain`，不需要消息目录。

```java
package com.example.mymodule.ui;

import com.ultikits.ultitools.scheduling.Scheduler;
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.Form;
import com.ultikits.ultitools.ui.FormResponse;
import com.ultikits.ultitools.ui.SliderInput;
import com.ultikits.ultitools.ui.TextInput;
import com.ultikits.ultitools.ui.ToggleInput;
import com.ultikits.ultitools.ui.UiService;
import java.util.concurrent.CompletionStage;
import org.bukkit.entity.Player;

public final class HomeFormExample {
    @FunctionalInterface
    public interface CreateHome {
        void create(Player player, String name, boolean shared, double radius);
    }

    public static CompletionStage<Void> show(UiService ui, Scheduler scheduler, Player player,
                                             CreateHome createHome) {
        TextInput name = TextInput.builder("name", Text.plain("Name")).maxLength(24).build();
        ToggleInput shared = ToggleInput.of("shared", Text.plain("Shared"), false);
        SliderInput radius = SliderInput.builder("radius", Text.plain("Radius"), 1, 10)
                .initial(3)
                .build();
        Form form = Form.builder(Text.plain("Create a home"))
                .input(name)
                .input(shared)
                .input(radius)
                .build();

        return ui.show(player, form).result().thenAcceptAsync(result -> {
            if (!result.isCompleted()) {
                return;
            }
            FormResponse response = result.value();
            createHome.create(player, response.get(name), response.get(shared), response.get(radius));
        }, scheduler.entity(player));
    }
}
```

读取值时使用所显示表单的输入句柄。`FormResponse.get` 按对象身份匹配句柄，另一个表单中相等的句柄会抛出 `IllegalArgumentException`。

自 v7.15.2 起，`FormResponse.toString()` 只列出字段名，输入框的 `toString()` 只显示类型和字段名。模块或插件如果将 `response.get(input)` 取得的答复或输入框的 `initial()` 返回的初始值写入日志，仍会泄露其中的敏感信息。

自 7.16.0 起，请用[敏感字段](./layout-forms)在重试和重绘时清空输入。

#### 长文本 {#long-text}

自 v7.10.0 起，`TextInput` 最多可容纳 8192 个字符，足够写一封邮件或一份举报：

```java
TextInput report = TextInput.builder("report", Text.plain("Report")).maxLength(2000).maxLines(100).build();
```

- 客户端计算 `maxLines` 时会计入自动折行。自 v7.15.0 起，普通 `Form` 和面板都会在必要时把客户端的多行输入上限提高到已有文字的长度加 1，避免文字因字体或输入框宽度变化而显示为空。
- 提交时，服务器只按显式换行符计算行数。比如 `maxLines(3)` 允许两个换行符。超过上限时，表单保留输入并提示玩家修改。构建字段时，`initial` 本身也必须符合行数和长度限制。
- 表单中只要有一个输入超过 256 个字符，全部文本输入的上限加起来就不能超过 8192，否则 `Form.Builder.build()` 抛出 `IllegalArgumentException`。玩家提交过大的表单会被服务器断开连接，这个上限就是为了避开它。
- 超过 256 个字符的输入框最多显示 16 行高，内容在框内滚动。
- `TextInput.MAX_LENGTH` 是编译期常量。用旧版本编译的代码在重新构建之前仍然使用 256。如果你的存储列只能放 256 个字符，请直接写 `maxLength(256)`。表单还有其他文本输入时，也请写具体数字：`MAX_LENGTH` 加上另一个输入就超过合计上限，重新构建后 `build()` 会抛出异常。
- 表单默认在 10 分钟后关闭，已输入的文字会丢失。需要输入长文本时，请用 `ShowOptions` 放长时间，见[超时](#timeouts)。

### 滑块的值与精度 {#slider-values-and-precision}

滑块的值是 `min + k * step`（`k` 为整数，按 `double` 运算），最大的 `k` 对应的值恰好是 `max`。`max - min` 必须是步长的整数倍。因此，从 0 到 10、步长 0.1 的滑块在第 73 步返回 `7.300000000000001` 而不是 `7.3`；显示时请自行取整。

Paper 对话框以 `float` 传递滑块数值。对话框后端只接受每个滑块都符合这一精度的表单：较大绝对值端点处的 `float` 间距不超过半个步长，并且 `min`、`max` 与 `initial` 各自与其 `float` 值相差不超过四分之一步长。从 0 到 100,000,000、步长 1 的滑块不满足这个条件。这样的表单完全不会显示，会话以 `Closed(UNSUPPORTED)` 结束。它不会回退为箱子界面，因为箱子后端只显示网格。

## 对话框内容与连续页面 {#dialog-pages}

自 v7.15.0 起，模块作者和已连接的外部插件开发者都可以使用以下实验性接口，后续次版本可能调整。依赖这些行为的模块应声明至少 `api-version: 71500`。外部插件请另行说明所需的 UltiTools 最低版本，Paper 的 `api-version` 不检查这项要求。

### 外观 {#dialog-appearance}

各类对话框的构建器都可以用 `icon(UiIcon.item(Material.APPLE))`、`summary(Text)` 和 `status(Text)` 设置图标、摘要和状态。确认删除等操作时，可以用 `yesTone(Tone.DANGER)` 标记确认按钮。`Choice` 可以用 `columns(1)` 到 `columns(3)` 设置列数（默认一列），用 `cancel(Text)` 设置取消按钮的文字。普通对话框按三列排列时，每个按钮宽 100 GUI 像素。启用强制 Unicode 字体且窗口较窄（约 240 GUI 像素）时，两侧按钮可能超出窗口。

用 `ChoiceOption.builder(value, label).tooltip(hint).tone(Tone.PRIMARY).icon(icon).detail(price).build()` 设置选项。普通对话框省略图标和操作色，依次显示状态、摘要和正文，选项的补充文字以两侧带空格的 `·` 分隔并附在标签后。请用文字写明必要信息。

自 7.16.0 起，`Choice.Builder.detailLines()` 将普通对话框中本页选项的明细移到正文下方，按钮只显示标签。面板布局不变。自动退回普通对话框时生成的悬停提示不会转为明细。

![灯塔航线的票价为 5 枚金币，显示在下一页按钮上方](./layout/details-716.webp)

用 `Choice.<Integer>builder(title).emptyMessage(message).build()` 允许空列表。只有列表为空时，正文末尾才显示这条提示。唯一的按钮优先使用 `cancel(Text)` 指定的文字，未指定时在页面内使用页面的取消文字，单独弹出时默认显示「确定」。点击按钮或按 Esc 返回 `Closed(PLAYER)`，不调用页面动作。列表为空且未设置提示时，调用 `build()` 会抛出 `IllegalArgumentException`。

![港口商店提示今天没有特价商品，下方是返回按钮](./layout/empty-716.webp)

原构造器、`of` 和访问方法保持二进制兼容。重新编译时，请改用访问方法，或按 `value`、`label`、`tooltip`、`tone`、`icon`、`detail` 的顺序解构全部六个字段。相等比较、哈希值和字符串表示也包含新增字段。

### 页面切换 {#page-transitions}

用不可变对象记录状态。返回 `UiPage.next(state)` 在同一个窗口内换页，返回 `UiPage.end()` 结束会话。

```java
UiSession<Ack> session = UiPage.of(1)
    .view(step -> step == 1
        ? Choice.<Integer>builder(Text.plain("Start")).option(2, Text.plain("Next")).build()
        : Choice.<Integer>builder(Text.plain("Review")).option(0, Text.plain("Finish")).build())
    .on((step, answer) -> answer == 0 ? UiPage.end() : UiPage.next(answer))
    .show(ui, player);
```

返回的会话提供 `result()`、`closeCause()` 和 `close()`，其中 `intent()` 始终指向等待提示。每页单独计算 10 分钟的空闲超时。第一页可以立即作答。除支持[连续点击](./layout-pages#page-clicks)的组件动作外，此后每次发出新页面（包括等待后的页面），服务器都会忽略前 300 毫秒内的回答，页面保持打开，玩家可以再点一次。Esc 和退出按钮立即生效，等待时也能退出。`Choice` 保留取消按钮的文字，`Confirm` 和 `Notice` 增加“离开”按钮（`ultitools:ui.leave`），退出不会被当作选择“否”或已读。

### 表单校验与异步操作 {#form-validation}

按顺序注册规则，使用表单中的同一组输入句柄。`required` 拒绝空白文字，`range` 检查滑块值是否在指定范围内（含两端），`check` 可以检查单个值，也可以同时检查多项。下例中，你提供的 `saveOrder(String, double)` 立即返回 `CompletionStage<Boolean>`。结果为 `false` 时，框架会按新状态重新生成表单。下例将提交值和失败提示存入 `Order`，用作下一页的初始值和状态行。读取回答时，请使用当前页的输入句柄。

```java
record Order(TextInput name, SliderInput count, String status) {
    static Order of(String name, double count, String status) {
        return new Order(TextInput.builder("name", Text.plain("Name")).initial(name).build(),
            SliderInput.builder("count", Text.plain("Count"), 1, 10).initial(count).build(), status);
    }

    Form form() {
        return Form.builder(Text.plain("Order")).status(Text.plain(status))
            .input(name).input(count)
            .required(name, Text.plain("Enter a name"))
            .range(count, 1, 5, Text.plain("Choose at most five"))
            .check(name, s -> s.length() <= 20, Text.plain("Name too long"))
            .check(r -> !r.get(name).equals("Guest") || r.get(count) == 1,
                   Text.plain("Guests can order one item"))
            .build();
    }
}

UiPage.of(Order.of("", 1, "Enter your order")).view(Order::form)
    .onAsync((order, response) -> {
        String name = response.get(order.name());
        double count = response.get(order.count());
        return saveOrder(name, count).thenApply(saved -> saved ? UiPage.<Order>end()
            : UiPage.next(Order.of(name, count, "Could not save the order. Try again.")));
    })
    .show(ui, player);
```

单独用 `ui.show` 显示的表单在设置了校验规则，或多行框的 `initial.length() >= maxLines` 时支持重试。没有校验规则的独立表单即使支持重试，也保留原版提交和取消按钮，Esc 不关闭。校验失败时，支持重试的表单和 `UiPage` 中的表单会保留非敏感字段的输入，第一条错误替换摘要上方的状态。只有通过校验的提交才会传给结果或页面动作。重试会重置空闲超时，前 300 毫秒内的提交无效。

检查应快速完成且没有副作用。如果检查抛出异常，框架会通知玩家并记录所有者。独立表单以 `UNSUPPORTED` 结束，没有打断原因，发起提问的网格可以恢复。页面会话以 `INTERRUPTED` 结束。

视图和动作在观看者的实体线程上执行，不要阻塞该线程。异步操作可以在任意线程完成。动作直接抛出 `Refusal` 或以该异常结束时，框架结束会话并发送其中的文字。其他视图或动作异常会关闭对话框、通知玩家并记录所有者。

从动作开始执行时计时，约 1 秒后仍未完成就显示等待页面，约 10 秒后关闭窗口并提醒玩家稍后查看。关窗不会取消后台操作。扣款等操作请按业务编号去重，避免玩家重试或重新打开窗口时重复执行。

玩家退出、死亡、断开连接、框架显示其他界面、会话超时或所有者卸载后，迟到的结果会被丢弃。第一页显示后，切换世界、重生或打开物品栏都会打断会话。自 v7.15.2 起，页面在[等待资源包答复](#pack-reply)时也会因这些操作而中断。这一版框架不会检查其他插件是否直接调用了 `Player.showDialog`。迟到的结果可能覆盖该对话框，超时也可能将其关闭。

## 服主的对话框面板设置 {#dialog-panel}

资源包升级、动画和可选图片下载见[整页组件界面的服主设置](./layout-settings)。

自 v7.15.0 起，原有对话框可以显示深色底板和边框，开发者无需改动代码。面板只适用于能识别的 Java 版 26.3 客户端。基岩版、其他版本、资源包尚未加载或玩家拒绝下载时使用普通对话框。标题过宽或无法测量时也使用普通对话框。资源包加载后，正文或按钮文字无法测量的对话框可以只装饰标题，保留原生控件。`Choice`、`Confirm` 和 `Notice` 可以用[同一个主题](./layout-custom#window-theme)设置标题、底板、按钮和离开按钮。

自 v7.15.2 起，面板可以测量标题、按钮、详情和正文中的 ⚠、✔ 和 ★ 等符号。缺少字形的单个字符显示为 □。组合字符和阿拉伯文等需要按上下文调整字形的文字仍可能使面板改用原版控件。贴图缺失时的处理见[物品图标](./layout-guide#item-icons)。

非表单对话框的 `Unsupported panel layout for` 警告会指出模块或插件以及触发的布局限制。每次启动服务器后，每种所有者和限制的组合只记录一次，最多记录 64 种组合。警告末尾说明显示结果。

- `Showing the original plain dialog.` 整个对话框使用原版外观。
- `Using native controls with a decorated title.` 只保留标题装饰，使用原版控件。
- `Using the default for this part. Use plain text within the slot or remove its custom style or renderer.` 确认窗或通知窗中只有受影响的部件改用默认外观。

直接显示 `Form` 时，符合[表单页限制](./layout-forms)的表单自动使用面板外观。图标、状态、摘要和正文显示在字段上方。表单有校验规则或多行框满足 `maxLength >= maxLines` 时，面板从首次显示起就预留提示区，与初始文本无关。提示区高 16 像素，状态折行后更高时按实际高度计算。错误提示原位替换状态，超出的文字以省略号结尾，字段、提交按钮和附加按钮的位置不变。

其他文字放不下、无法测量、包含动态内容、删除线、下划线或斜体时，框架会在发送前改用原版表单。主题回调出错时也会这样处理。提交结果和 Esc 退出规则保持不变。

首次使用非表单对话框或组件页（含表单页）时，服务器用 `dialog-used` 记录使用情况。升级后，符合条件的玩家每次重新连接时可能多看到一次资源包下载询问，有时世界还在加载。只使用独立表单不会触发询问。玩家拒绝下载时，UltiTools 不会将其踢出服务器。

升级时，UltiTools 不会在已有的 `plugins/UltiTools/config.yml` 中补写 `dialog-panel`，缺少这一节时仍使用默认值。要关闭面板或更换下载地址，请手动添加这个顶层配置节。使用镜像时，将 `mode` 设为 `auto`，并在同一节中用 `url` 指定面板包的下载地址。服务器运行时修改配置后，请执行 `/ul reload`。要在升级前关闭面板，请先停服，添加以下配置，再替换框架 JAR。

```yaml
dialog-panel:
  mode: "off"
```

以下是 `dialog-panel.mode` 的可选值。

- `auto`（默认）在 `url` 留空时按[资源包来源](./layout-settings#pack-sources)选择下载地址。自 v7.16.0 起，优先由游戏服务器提供 `ultitools-dialog-panel-3.zip`。使用镜像时，将 `url` 设为同一文件的公开 HTTP(S) 直链。玩家能看到地址，请勿包含凭据。[控件包](./layout-settings#optional-shader-pack)的镜像地址由 `controls-url` 单独指定。
- `merged` 模式无需单独下载面板包即可绘制面板。新对话框仍可能需要[等待控件包询问的答复](#pack-reply)。请将完整的 `assets/ultitools` 目录复制到自己的资源包中。资源缺失或过旧时可能留下空白。全服强制使用资源包时，框架不追加下载询问，请用此模式。
- `"off"` 关闭面板。服务器资源包替换了默认字体，或代理将旧客户端协议转换为 777 时，建议关闭。如果其他插件不检查资源包 ID，遇到任何拒绝或下载失败都会踢出玩家，请用 `"off"`，或使用 `merged` 并将[控件包](./layout-settings#optional-shader-pack)设为 `controls: "off"`。

```yaml
dialog-panel:
  mode: "auto"
  url: "https://example.org/ultitools-dialog-panel-3.zip"
  colors:
    panel: "#203040"
    primary: "#4A86FF"
```

`#RRGGBB` 颜色值要加引号。颜色无效时日志会给出警告，该项使用默认值。`panel`、`border`、`text`、`secondary`、`status`、`button` 和 `detail` 分别控制底板、边框、文字、摘要、状态、按钮底色和选项补充文字。六种操作色（`default`、`primary`、`success`、`warning`、`danger`、`info`）控制按钮左侧色条。`primary` 还用于表单开关、选项和提交按钮，`danger-status` 也用于校验错误。危险操作的按钮底色和确认状态分别使用 `danger-button` 和 `danger-status`。这些配置还会影响未指定主题的组件页，详见[服主配色](./layout-settings#colors)。

执行 `/ul reload` 后，模式和颜色在下次显示时生效。切换到另一下载来源或修改自定义地址后，即使在线玩家已加载原资源包，接下来也会看到普通对话框，直到重新连接并成功加载新包。重载不会移除已安装的包。打开对话框时换包可能留下空白，重新打开后恢复。三个不同玩家下载失败且期间没有成功加载时，框架暂停询问。重启服务器、更换模式或更改自定义地址后，下载失败的玩家可以在重新连接时重试。连续三次渲染出错后，面板停用到下次重启。

### 资源包答复 {#pack-reply}

自 v7.15.2 起，框架发出面板包询问（`merged` 模式下为控件包询问）后，新对话框或页面会等待客户端首次答复。从发出询问起经过 200 个服务器 tick 仍未收到答复时，等待结束。其他插件的询问不会触发等待。

只有框架发出询问后，新对话框才会等待。与 v7.15.1 一样，在询问发出前请求的登录表单会立即显示。即使进服后已过 20 个 tick，客户端也可能还在载入世界。随后出现的询问可能会盖住表单。玩家答复后，表单会重新显示，已输入的文字也会保留。

玩家进服后，客户端确认已载入世界或等待确认超时时，Paper 都会触发 [`PlayerClientLoadedWorldEvent`](https://jd.papermc.io/paper/26.3/io/papermc/paper/event/player/PlayerClientLoadedWorldEvent.html)。UltiTools 在处理该事件时发出询问。要在客户端确认载入后再打开登录表单，模块或外部插件可以用 `EventPriority.HIGH` 监听该事件，在 UltiTools 的 `NORMAL` 处理方法之后，确认玩家仍待登录且 `event.isTimeout()` 为 `false` 时再打开表单。超时后收到迟到的确认不会再次触发该事件，因此请为超时的玩家提供其他打开表单的方式。

等待期间，新请求也会替换上一个请求。等待一结束，框架就显示最新请求的界面，无需等到下载完成。对话框的答复超时从显示时开始计算。

切换世界、死亡、重生、打开容器或重载面板配置都会打断等待中的对话框。打开容器后，后续对话框也无需再等这次答复。玩家处于死亡状态时，框架会立即拒绝新请求（`OPEN_REFUSED`）。

## 会话如何结束 {#how-a-session-ends}

`UiSession.result()` 恰好完成一次，值为 `UiResult<R>`：带答案的 `UiResult.Completed`，或带 `CloseReason` 的 `UiResult.Closed`。结果由下列事件中最先发生的一个决定；此后 `isOpen()` 返回 `false`，后来的事件被忽略。

自 7.16.0 起，普通对话框、面板和重绘使用相同的文字上限。单个字符串按修订版 UTF-8（modified UTF-8）编码后超过 65,535 字节时，框架会记录警告，不发送对话框。请将长文本拆成多个字符串。独立对话框以 `UNSUPPORTED` 关闭，`UiPage` 重绘失败时以 `INTERRUPTED` 关闭。标签和初始值过长时也请缩短。

| 结果 | 何时出现 |
| --- | --- |
| `Completed(value)` | 玩家作答 |
| `Closed(PLAYER)` | 玩家取消表单或选择、关闭箱子物品栏，或在「否」在前的独立确认窗或页面内的确认窗中点击「离开」或按 Esc。框架拒绝无效答案时也返回此结果，并记录一条带所有者的警告。 |
| `Closed(INTERRUPTED)` | 结束界面的是游戏或其他插件，而不是玩家，或者框架无法打开它。见[各关闭原因何时出现](#close-reasons)（自 v7.0.0 起） |
| `Closed(DISCONNECTED)` | 玩家离开服务器，或调用 `show` 时玩家已离线 |
| `Closed(REPLACED)` | 同一玩家被显示了另一个意图；每个玩家最多有一个打开的会话，正在等待[自己的提问](#ask-from-grid)结束的网格除外 |
| `Closed(TIMED_OUT)` | 超时 |
| `Closed(CLOSED_BY_CODE)` | 代码调用了 `session.close()` |
| `Closed(OWNER_UNLOADED)` | 模块被卸载，或自 v7.2.0 起外部插件断开 |
| `Closed(UNSUPPORTED)` | 没有后端能向该玩家显示这个意图，或打开失败 |

没有后端支持某个意图时，什么也不会打开，玩家之前的会话保持打开。7.x 的次版本可能增加 `CloseReason` 常量。

`session.close()` 可以在任意线程调用，可以重复调用。界面稍后关闭、结果稍后完成，都不在调用内部发生，因此可以在网格动作或事件处理器中安全调用。

### 各关闭原因何时出现 {#close-reasons}

自 v7.0.0 起，`INTERRUPTED` 表示界面不是玩家主动关闭的。下表列出每个原因在两种后端上由什么触发：

| 原因 | 对话框 | 箱子界面 |
| --- | --- | --- |
| `PLAYER` | 玩家取消操作、点击「离开」或按 Esc 直接关闭而未作答，或提交的答案无效 | 玩家关闭了物品栏 |
| `DISCONNECTED` | 玩家离开服务器 | 玩家离开服务器。游戏报告「无法使用」且同一 tick 内玩家退出，也算这个原因 |
| `INTERRUPTED` | 玩家死亡、换世界，或为玩家打开了另一个物品栏（打开事件没有被取消）。[等待资源包答复期间的中断](#pack-reply)也属于此类 | 游戏或其他插件关闭了物品栏：死亡、打开另一个物品栏、插件调用。框架无法打开界面，或在改标题后、[提问](#ask-from-grid)结束后无法重新打开时，以及玩家在提问期间换了世界时，也是这个原因 |
| `REPLACED` | 框架向玩家显示了下一个界面 | 相同 |
| `CLOSED_BY_CODE` | 代码调用了 `session.close()` | 相同 |
| `OWNER_UNLOADED` | 模块被卸载，或自 v7.2.0 起外部插件断开 | 相同 |
| `TIMED_OUT` | 超时 | 相同（需要自己设置超时） |

在 Paper 26.3 build 258 上，传送本身不会关闭箱子界面。Paper 不会发出 `TELEPORT` 关闭原因，该原因自 Paper 1.21.10 起已弃用。

箱子界面首次打开、改标题后的重新打开，或[提问](#ask-from-grid)结束后的返回被拒绝（例如其他插件取消了打开事件）时，会话也立即以 `INTERRUPTED` 结束。存储照常提交（见下文）。

自 v7.3.0 起，两种后端都一样：如果玩家在调用 `show(...)` 时已经离线，或在首次打开任务运行时离线，会话以 `DISCONNECTED` 结束。退出监听器以 `MONITOR` 优先级运行，会结束该玩家的所有会话，包括尚未打开的会话。只有在退出监听器运行后才调用 `show`，或在另一个线程上与退出处理并发调用 `show`，首次打开任务才可能检查到玩家离线。自 v7.10.0 起，显示了 `returnDuringQuit(true)` 容器的会话在 `LOWEST` 优先级就会结束，见[玩家退出时归还物品](#return-items-while-the-player-is-quitting)。

自 v7.7.0 起，对话框后端也会在为显示界面而准备物品栏之前检查玩家状态。玩家离线时，会话以 `DISCONNECTED` 结束；玩家死亡时，以 `INTERRUPTED` 结束。两种情况下都不会准备物品栏或显示对话框。

别的物品栏打开并打断了对话框时，新打开的物品栏保持打开。

### 打断原因 {#close-cause}

自 v7.10.0 起，会话可以区分 `INTERRUPTED` 背后的各种情况，对话框和箱子界面都适用：

- 服务器为玩家打开界面之后，`session.wasShown()` 为 `true`。打开被拒绝，或会话在打开前就已结束时，它一直是 `false`。它不能证明客户端画出了界面。
- `session.closeCause()` 返回 `Optional<CloseCause>`。会话仍打开、玩家已作答，或关闭原因不是 `INTERRUPTED` 时为空。

| `CloseCause` | 发生了什么 |
| --- | --- |
| `DEATH` | 玩家死亡 |
| `WORLD_CHANGE` | 玩家换了世界。对话框会这样结束，正在[提问](#ask-from-grid)的网格也会 |
| `OTHER_SCREEN` | 游戏或其他插件打开了另一个物品栏 |
| `PLUGIN` | 有插件调用了 `Player#closeInventory()`，包括你自己的代码 |
| `OPEN_REFUSED` | 界面被拒绝打开，或箱子界面改标题后、[提问](#ask-from-grid)结束后无法重新打开：玩家已死亡、其他插件取消了箱子的打开事件，或打开箱子物品栏时抛出异常。其他打开失败以 `UNSUPPORTED` 结束，没有 cause |
| `OTHER` | 等待资源包答复时重载了面板配置，或发生了上表未列出的其他情况 |

```java
GridSession session = ui.show(player, menu);
session.result().thenAccept(result -> {
    if (!session.wasShown()) {
        cancelTrade();
    } else if (session.closeCause().filter(CloseCause.DEATH::equals).isPresent()) {
        returnItemsAfterDeath();
    }
});
```

在 Paper 26.3 build 258 上，所有 `PlayerDeathEvent` 监听器运行完之后，箱子界面才关闭。如果其中某个监听器自己关闭了物品栏，原因就是 `PLUGIN`。`CloseReason` 没有新增常量，已有的 `case INTERRUPTED` 仍然涵盖以上所有情况。7.x 的次版本可能增加 `CloseCause` 常量，请保留默认分支。

### 被打断的对话框 {#interrupted-dialogs}

已显示的对话框在其玩家死亡、换世界，或为玩家打开了另一个物品栏时，以 `Closed(INTERRUPTED)` 结束。被取消的死亡事件或物品栏打开事件不会打断它。自 v7.15.2 起，对话框在[等待资源包答复](#pack-reply)时被打断，也以 `Closed(INTERRUPTED)` 结束。等待期间重载面板配置时，中断原因是 `CloseCause.OTHER`。结果与其他结果一样，在观看者实体上下文的任务中送达。

对话框被其他方式顶掉时（例如另一个插件显示了自己的对话框），Paper 不发出信号，框架无从得知，这样的会话要等到超时才结束。超时时会关闭当时可见的对话框，包括其他插件的对话框。对可能长时间停在屏幕上的对话框，请用 `ShowOptions` 设置合适的超时，不要依赖默认的 10 分钟。

### 关闭原因不改变存储 {#close-reason-and-storage}

对绑定了存储容器的界面，关闭原因只描述界面是怎么结束的。有未保存改动的容器，无论会话以 `PLAYER`、`INTERRUPTED`、`DISCONNECTED` 还是其他原因结束，都按同样的方式提交；没有改动的容器不写入。关闭原因不会在提交之前多出一个 tick。

## 对话框按钮 {#dialog-buttons}

单独用 `ui.show` 打开的 `Notice`、非空 `Choice` 和未设置校验规则的 `Form` 需要用按钮关闭，按 Esc 无效。自 v7.15.0 起，设置了校验规则的独立表单和 `UiPage` 支持按 Esc 退出。在组件页按 Esc 会关闭会话，只返回一次关闭结果（`CloseReason.PLAYER`）。

| 意图 | 按钮 | 默认标签键 |
| --- | --- | --- |
| `Notice` | 一个确认按钮 | `ultitools:ui.ok` |
| `Confirm` 和 `Confirm.Mapped` | 是、否。「否」在前或在 `UiPage` 中时另有「离开」 | `ultitools:ui.yes`、`ultitools:ui.no`、`ultitools:ui.leave` |
| `Form` | 提交、取消 | `ultitools:ui.submit`、`ultitools:ui.cancel` |
| `Choice` | 每个选项一个按钮，外加取消。独立空列表默认只有「确定」 | `ultitools:ui.cancel`、`ultitools:ui.ok` |

框架消息目录把这些键在中文下渲染为 确定、是、否、提交、取消，在英文下渲染为 OK、Yes、No、Submit、Cancel。模块可以按意图替换标签：`Notice.Builder.button(Text)`、`Confirm.Builder.yes(Text)` 与 `no(Text)`、`Form.Builder.submit(Text)`。自 v7.15.0 起，`Choice.Builder.cancel(Text)` 可替换取消按钮的文字。

`Choice` 会在每个选项按钮上显示其提示。表单中 `ChoiceInput` 的选项不显示提示，因为 Paper 的选项条目没有提示字段。

### 客户端的显示 {#client-display}

- 原生客户端会在对话框标题旁画一个安全警告图标。它不是框架添加的按钮。统计动作按钮时不要把它算进上表。
- 滑块只显示标签和当前值，不显示取值范围的两端。想让玩家知道范围，请把范围写进标签或正文。

## 超时 {#timeouts}

Notice、Confirm、Form 与 Choice 默认 10 分钟后超时；网格没有超时。超时也是对话框被游戏以服务器看不到的方式顶掉时的收尾手段（见[被打断的对话框](#interrupted-dialogs)）。通过 `ShowOptions` 修改：

```java
ui.show(player, form, ShowOptions.builder().timeout(Duration.ofMinutes(2)).build());
```

`timeout(Duration)` 接受不超过 12 小时的正时长。`noTimeout()` 只对网格生效，其他意图仍使用默认值。

对话框按钮的回调在实际时间 12 小时后过期。会话超时按服务器 tick 计算，持续卡顿时，会话可能仍然打开而按钮已过期。

## 线程 {#threads}

| 内容 | 线程 |
| --- | --- |
| `result()` 完成 | 在观看者实体上下文的任务中；观看者已退出时在全局上下文的任务中 |
| 所有者卸载或断开时的 `result()` | 在服务器线程上，卸载或断开返回之前 |
| `GridAction` | 在观看者实体上下文随后的任务中，从不在物品栏事件内部 |
| `SlotContainer` 的方法 | 只能在服务器线程调用，`owner()`、`size()` 与 `kind()` 除外 |

结果完成之前挂上的非异步后续操作在完成它的线程上运行。结果完成之后才挂上的非异步后续操作立即在挂上它的线程上运行，这可能是异步线程。无论在哪个线程挂上，都要操作玩家时，使用异步变体并传入你自己的[调度器](/zh/guide/advanced/scheduled-tasks#调度器-api)：

```java
session.result().thenAcceptAsync(result -> handle(player, result), scheduler.entity(player));
```

如果那时玩家已经退出，该执行器会拒绝任务，后续阶段以 `RejectedExecutionException` 异常完成。即使玩家已退出也必须执行的工作，使用 `scheduler.global()`。

## 箱子界面 {#chest-screens}

`Grid` 是一个箱子界面的快照：1 到 6 行、每行 9 列（`Grid.COLUMNS`），用从零开始的 `GridSlot(row, column)` 定位。每个槽位为空、是一个图标，或绑定到容器的一个索引。

### 图标与点击 {#icons-and-clicks}

图标是 `GridItem`：一个 `ItemSpec` 加一个可选的 `GridAction`。玩家永远拿不走图标。

调用方提供 `joinArena` 回调，接收点击图标的玩家。回调返回后，点击动作关闭会话。

```java
package com.example.mymodule.ui;

import com.ultikits.ultitools.item.ItemSpec;
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.Grid;
import com.ultikits.ultitools.ui.GridSession;
import com.ultikits.ultitools.ui.UiService;
import java.util.function.Consumer;
import net.kyori.adventure.key.Key;
import org.bukkit.entity.Player;

public final class ArenaMenuExample {
    public static GridSession show(UiService ui, Player player, Consumer<Player> joinArena) {
        ItemSpec icon = ItemSpec.builder(Key.key("minecraft:diamond_sword"))
                .name(Text.plain("Join arena"))
                .build();
        Grid menu = Grid.builder(Text.plain("Arena"), 1)
                .set(0, 4, icon, click -> {
                    joinArena.accept(click.viewer());
                    click.session().close();
                })
                .build();
        return ui.show(player, menu);
    }
}
```

`GridClick` 提供 `viewer()`、`slot()`、`kind()`（一个 `ClickKind`）与 `session()`。动作只在其任务运行时会话仍然打开才会执行。动作中可以调用 `update`、`close()`，或显示另一个意图。动作抛出的异常会带所有者记录并被吞掉。

自 v7.13.0 起，[`Refusal`](./exception-handling#refusals) 的处理不同：观看者在聊天栏看到自己语言的这句话，界面不关闭，框架不记录错误。这只适用于图标动作。`result()` 的回调（收到 `Confirm`、`Form` 的回答或界面关闭的结果）以及 `SlotContainer` 存取物品的回调，需要自行捕获拒绝并发送 `getText()`。

箱子后端不分派图标上的双击事件。默认情况下，同一槽位上一次接受左键点击后，不到 250 毫秒的下一次左键点击也会被忽略。重绘不会重置计时。

自 v7.4.0 起，数字键盘和数量按钮等需要连点的图标可用 `GridItem.of(icon, action).repeatable()` 跳过 250 毫秒检查，不影响其他图标。把返回的图标传给 `Grid.Builder.set(GridSlot, GridItem)`。在声明式 GUI 中，可在 `ItemDisplay` 或 `TextButton` 的构建器上调用 `repeatable()`。开启后，如果原版客户端在一次双击中发出两次普通左键点击，动作就会执行两次。`DOUBLE_CLICK` 事件本身仍会被取消，不执行动作。

自 v7.5.0 起，两个组件的构建器都支持 `repeatable(boolean)`。复用构建器时，传入 `false` 可恢复默认的连点间隔限制。`GridItem.toString()` 包含是否允许连点的标志。

自 v7.10.0 起，`click.arrivedAtNanos()` 给出服务器处理这次点击的时间，使用 `System.nanoTime()` 时钟。动作在之后的任务中才运行，所以请用这个值计算两次点击的间隔。服务器卡顿期间积压的点击会一起处理，它们的时间间隔可能比玩家实际点击的间隔更短。

250 毫秒检查在每个界面上重新计时。自 v7.10.0 起，可以让多个界面共用一个 `ClickThrottle`，避免连点中的第二下作用到下一个界面上：

```java
private final ClickThrottle clicks = ClickThrottle.of(Duration.ofMillis(300));

private void buy(GridClick click) {
    if (!clicks.tryAcquire(click)) {
        return;
    }
    // Charge the player and hand out the item.
}
```

`tryAcquire` 在每个时间窗口内只接受每个玩家的一次点击，窗口从上一次被接受的点击算起。共用这个限制的每个动作都要在开头调用一次，包括打开下一个界面的动作。它只能看到通过 250 毫秒检查的点击。请把它放在模块或插件的字段里，不要放在静态字段里。

自 v7.3.0 起，当前显示的网格绑定了存储容器时，箱子后端取消从绑定槽位丢弃物品以及把光标上的物品丢到窗外。从玩家物品栏格丢弃仍然有效。只有模板绑定或没有绑定的网格仍允许把光标上的物品丢到窗外。关闭网格时则按[正常的光标清理规则](#cursor-on-close)处理。

自 v7.12.2 起，光标上没有物品时点击窗外，箱子后端也会取消这次点击，所有网格都是如此。玩家不会察觉到区别。以 `ignoreCancelled = true` 注册的 `InventoryClickEvent` 监听器不再收到它；如果监听器需要这次点击，请不要设置该项。这适用于模块和已连接的外部插件的界面，不影响用 `Bukkit.createInventory` 打开的物品栏。

图标通过[物品渲染器](/zh/guide/essentials/items#渲染)为每个观看者分别渲染，名字与说明行（lore）按观看者的语言显示；标题同样按观看者渲染。

### 重绘 {#redrawing}

`session.update(next)` 替换快照。调用返回时 `current()` 已经返回 `next`；后端在观看者实体上下文随后的任务中得到通知，在那之前的多次更新可能合并为一次。行数不能改变（`IllegalArgumentException`）。标题可以改变：后端会重新打开物品栏，这不会结束会话；玩家光标上拿着物品时不会重新打开。

自 v7.8.0 起，槽位的 `ItemSpec`、观看者实际使用的语言、后备语言和消息目录均未改变时，箱子后端会复用已渲染的图标。只更换点击动作无需重新渲染图标。每次更新仍会核对物品栏的实际内容，恢复被其他插件改动的展示副本。消息参数和组件值请用不可变值。例如，给 `Arg.number` 传入 `counter.get()`，这样计数变化时图标也会更新。

自 v7.13.1 起，箱子界面打开后会立即再绘制一次，因更换标题而重新打开时也一样。如果打开的界面中有槽位被框架以外的代码改动，框架会在下一次重绘之前和界面关闭时还原该槽位，并记录一条警告，写明界面所属的模块或插件、玩家和槽位数量。每个模块或插件十分钟内最多记录一条。在更早的版本中，该槽位在之后的某次重绘中被覆盖，不记录日志。

- 模块作者和外部插件开发者：不要直接写入框架界面的物品栏。这样的改动保留不到下一次重绘，还会记录这条警告。请使用 `GridSession.update` 或绑定的 `SlotContainer`。
- 服主：看到这条警告时，请查找会在打开的物品栏中整理或移动物品的插件，让它跳过警告所指模块或插件的界面。
- 插件用 `Bukkit.createInventory` 打开的界面不受影响。

点击按后端在点击上报时持有的快照处理。玩家在旧画面上做的点击如果在重绘之后才到达服务器，执行的是重绘后该槽位的动作，因此每个动作都要对槽位当前显示的内容保持安全。绑定到容器的槽位会在容器变化时自动重绘。

### 分页列表 {#paged-lists}

自 v7.10.0 起，`PagedGrid` 把一个列表分到同一个箱子界面的多页上，模块和已连接的外部插件都可以使用。模块必须声明 `api-version` 至少为 `71000`，不是 `710`。连接的外部插件需要服务器安装 UltiTools 7.10.0 或更高版本。

需要提供一个框架网格和要显示的列表。框架网格是一个 `Grid`，包含标题、行数以及每一页都相同的内容：

```java
package com.example.mymodule.ui;

import com.ultikits.ultitools.item.ItemSpec;
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.Grid;
import com.ultikits.ultitools.ui.GridItem;
import com.ultikits.ultitools.ui.GridSlot;
import com.ultikits.ultitools.ui.PagedGrid;
import com.ultikits.ultitools.ui.UiService;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.Player;

public final class WarpListExample {
    public static void show(UiService ui, Player player, List<String> warps) {
        ui.show(player, menu(warps).page(1));
    }

    static PagedGrid<String> menu(List<String> warps) {
        Grid frame = Grid.builder(Text.plain("Warps"), 6)
                .set(0, 4, icon(Material.COMPASS, "Pick a warp"), null)
                .build();
        return PagedGrid.builder(frame, warps)
                .area(1, 1, 4, 7)
                .item(warp -> GridItem.of(icon(Material.ENDER_PEARL, warp),
                        click -> click.viewer().performCommand("warp " + warp)))
                .previous(GridSlot.of(5, 0), icon(Material.ARROW, "Previous page"))
                .next(GridSlot.of(5, 8), icon(Material.ARROW, "Next page"))
                .indicator(GridSlot.of(5, 4),
                        (page, pages) -> icon(Material.PAPER, page + " / " + pages))
                .build();
    }

    private static ItemSpec icon(Material material, String name) {
        return ItemSpec.builder(material).name(Text.plain(name)).build();
    }
}
```

`area(row, column, rows, columns)` 是条目逐行填充的矩形区域。`area` 与 `item` 必填，按钮和页码指示可选。`page(n)` 返回普通的 `Grid`，显示、更新和关闭的方式与本页其他部分相同。

页码从 1 开始，超出范围的页码会调整为第一页或最后一页。空列表有一页。某一页用不到的槽位保留框架网格在该处的内容，包括最后一个条目之后的区域槽位、第一页的上一页按钮和最后一页的下一页按钮。区域、按钮和页码指示不能共用槽位，也不能覆盖框架网格中绑定到容器的槽位，否则 `build()` 抛出 `IllegalArgumentException`。

列表会被复制。数据变化后，请构建新的 `PagedGrid`，并用 `pageOf` 让观看者留在同一页。读取当前页、绘制新页和更新这三步要在观看者实体上下文的同一个任务中完成：

```java
scheduler.entity(player).run(() ->
        session.update(menu(newWarps).page(PagedGrid.pageOf(session.current()))));
```

按钮也在这个上下文中运行，因此翻页不会插到这三步之间。如果在其他线程刷新，例如在异步加载的回调中，同一时刻的翻页可能让旧列表重新出现，或让观看者回到之前的页。点击动作已经在正确的上下文中运行，可以直接调用 `session.update`。

按钮从会话当前显示的页开始翻页，因此按上述方式刷新时，刷新前一刻的点击也会在新列表中翻页。按钮不受 250 毫秒检查限制，连续点击时每次点击翻一页。`item` 与 `indicator` 函数在每次绘制页面时运行，耗时的数据请在构建列表之前准备好。与其他重绘一样，对旧页面的点击可能执行该槽位现有条目的动作，因此条目要做无法撤销的操作时，请先显示 `Confirm`。

### 打开前与关闭时的光标 {#cursor-on-close}

自 v7.0.0 起，框架在显示箱子界面或对话框之前，会检查玩家当前打开的菜单。如果它是玩家自己的物品栏界面（生存或创造），且光标上或 2×2 合成格里有物品，框架先按原版方式关闭这个菜单：物品回到物品栏，放不下的掉在玩家脚下。这些物品不会被带进新界面。物品栏为空时不会有额外的关闭；玩家已经打开的其他容器按 Paper 的正常打开规则处理。

任何箱子网格都允许玩家从自己的物品栏拾取物品，没有绑定的网格也一样。关闭网格时，如果光标上有物品，原版会把它放回玩家物品栏，放不下的掉在玩家脚下。箱子物品栏中的物品是展示副本，从来不是真实物品。

### 识别自己的界面 {#own-screens}

自 v7.10.0 起，`ui.owns(inventory)` 可以判断某个物品栏是不是由你自己的服务显示的箱子界面。在 `InventoryOpenEvent` 期间，它的结果已经准确，因此登录或冻结功能可以拦下其他所有界面：

```java
@EventHandler
public void onOpen(InventoryOpenEvent event) {
    if (isFrozen(event.getPlayer()) && !ui.owns(event.getInventory())) {
        event.setCancelled(true);
    }
}
```

对其他模块和插件的界面，它返回 `false`。请不要改为比较物品栏持有者的类或类名：该类是内部类，类名在 v7.12.2 中有改动。对话框没有物品栏，也不会触发这个事件。

### 绑定容器与存储 {#bound-containers-and-storage}

真实物品存放在 `SlotContainer` 中，在服务器线程上用 `ui.container(ContainerSpec)` 创建。网格用 `bind(slot, container, index, mode)` 或 `bindRange(...)` 把槽位绑定到容器索引。`BindingMode.EDITABLE` 允许玩家放入和取出物品，受容器的传输策略（`TransferPolicy`） 与状态约束；`BindingMode.VIEW` 拒绝一切操作。容器比界面活得久，可以同时由多个界面显示。

自 v7.6.0 起，无论使用哪种手势，每次绑定槽位转移都会检查玩家当前打开的界面是否仍是同一个 `InventoryView` 对象（`isSameView`）。如果服务器分支每次调用 `getOpenInventory()` 都返回新的界面对象，框架会拒绝所有绑定槽位转移。

| 规格 | 用途 |
| --- | --- |
| `ContainerSpec.storage(size)` | 真实物品。需要 `Disposition` 与 `UndeliveredHandler` |
| `ContainerSpec.template(size)` | 编辑定义（例如礼包）用的副本；没有处置方式、存储或处理器 |

存储容器结束时执行其处置方式：`COMMIT` 通过 `ContainerStore` 写入内容（`COMMIT` 必须提供），`RETURN_TO_CONTRIBUTORS` 把物品还给放入它们的玩家。默认情况下，没有任何界面再显示容器时它就结束（`endWhenUnviewed(true)`）。自 v7.10.0 起，正在等待[自己的提问](#ask-from-grid)结束的网格仍算作显示着它的容器。

自 v7.10.1 起，提交被拒绝和 `RETURN_TO_CONTRIBUTORS` 退还给每名玩家的物品，最多为其放入的数量减去取出的数量。同类物品合并计算，与先后顺序无关，因此在容器内挪动原有物品不会得到退还。如果一名玩家取出原有物品，另一名玩家放入同类物品，后者会补上原有物品，不再退还。`ContainerChanges#putInBy()` 给出的就是这些净数量，其总和可能小于 `putIn()`。玩家取出并留下的物品，不会因提交被拒绝而收回。

```java
SlotContainer bag = ui.container(ContainerSpec.storage(27)
        .baseline(loadBag(player.getUniqueId()))
        .disposition(Disposition.COMMIT)
        .store(snapshot -> saveBag(player.getUniqueId(), snapshot)) // returns CompletionStage<StoreAnswer>
        .undelivered(owed.handler("bag"))
        .build());

ui.show(player, Grid.builder(Text.of(messages.key("bag.title")), 3)
        .bindRange(0, 0, 27, bag, 0, BindingMode.EDITABLE)
        .build());
```

自 v7.10.0 起，示例中的 `owed` 可以是注入的 [`OwedItems`](../essentials/items#owed-items)，它保存无法归还的物品，以后再发给玩家。也可以自己把处理器写成 `(playerId, items) -> …`。

存储的回答为 `StoreAnswer.written()`、`refused(current)` 或 `unknown(cause)`。晚于规格中提交超时（默认 30 秒，最长 10 分钟）的回答按未知处理；此时容器进入 `FAILED`，不退还任何物品，物品由存储负责。`ui.deliver(player, items)` 把物品放进玩家的物品栏，放不下的掉落在玩家脚下。自 v7.10.1 起，其他玩家捡不起这些掉落的物品。漏斗和会捡物品的生物仍能捡走，物品也照常会消失。完整规则见 `SlotContainer`、`ContainerSpec` 与 `ContainerStore` 的 Javadoc。

自 v7.10.0 起，`ui.canDeliver(player, items)` 可以事先判断 `deliver` 能否把全部物品放进物品栏而不掉落任何物品。请在扣款前一刻询问，并在同一个处理器里发放：

```java
if (!ui.canDeliver(player, goods)) {
    return; // 提示玩家腾出空间；此时没有扣款
}
charge(player, price);
ui.deliver(player, goods);
```

结果会计入你的服务已经为该玩家接受、但尚未完成的发放。它不预留空间：物品到达之前，其他插件或玩家自己仍可能改动物品栏，所以仍要处理 `Delivery.dropped()` 和 `Delivery.undelivered()`。

自 v7.14.0 起，其他模块或插件[保管着玩家的背包](./player-holds)期间，`canDeliver` 返回 `false`，`deliver` 把所有物品列入 `Delivery.undelivered()`，容器归还给该玩家的物品则交给它的 `UndeliveredHandler`。请像处理物品栏已满那样处理，或使用 [`OwedItems`](../essentials/items#owed-items)，它会等到玩家拿回自己的背包后再送达。

#### 死亡或重新进服的玩家 {#dead-or-rejoined-players}

玩家死亡约一秒后，服务器会移除其实体。在此之前由 `deliver` 放进物品栏的物品，重生后仍然保留。从实体移除到重生之前，以及播放片尾字幕期间，`deliver` 不发放任何物品，全部物品都列在 `Delivery.undelivered()` 中。请在重生后重新发放，或使用 [`OwedItems`](../essentials/items#owed-items)，它会自动补发。

自 v7.10.1 起，实体移除期间 `canDeliver` 返回 `false`，重生后两个方法都恢复正常。在 `PlayerRespawnEvent` 中，`canDeliver` 已按即将返回的玩家作答。在更早的版本中，如果在实体移除期间调用过 `deliver` 或 `show`，或者有容器向该玩家归还过物品，之后的发放会一直失败，直到玩家重新进服。

如果有一次发放恰好在重生前失败，其他发放在下一个 tick 之前仍可能失败，在此期间 `canDeliver` 返回 `false`。重生监听器用 `Bukkit.getScheduler().runTask` 提交的任务可能运行得太早。请改用 `scheduler.entity(player).run` 提交，或处理 `undelivered()`。

异步操作完成后，请用 `Bukkit.getPlayer(uuid)` 重新获取玩家。玩家退出并重新进服后，之前的 `Player` 对象的 `isOnline()` 仍返回 `true`。自 v7.10.1 起，这样的对象收不到任何内容：`deliver` 把全部物品报告为未送达，`canDeliver` 返回 `false`，`show` 以 `DISCONNECTED` 结束。在更早的版本中，`deliver` 可能报告物品已放入，而物品实际上已经丢失。

#### 按键打开容器 {#open-a-container-by-key}

自 v7.10.0 起，模块作者和已连接的外部插件都可以按键打开容器。调用会返回这个键当前的活动容器，没有时才加载，因此两名玩家不会各自编辑同一批物品的不同副本：

```java
ui.container("bag:" + ownerId + ":" + page, () -> loadPageSpec(ownerId, page)) // returns CompletionStage<ContainerSpec>
        .thenAccept(bag -> ui.show(player, bagGrid(bag)).result().thenRun(() -> {
            if (!bag.isViewed()) { bag.end(); } // the player left before the page was shown
        }));
```

- 已有活动容器时直接返回，不调用加载函数。它可能处于 `COMMITTING` 或 `FAILED`，需要区分时请检查 `state()`。
- 上一个容器还在保存时，会先等那个容器结束，再调用加载函数。
- 如果那次保存已经超时，而存储仍未回答，返回的阶段会以 `CommitPendingException` 失败，也不调用加载函数。存储回答后，这个键就能再次打开。请提示玩家稍后再试。
- 如果存储回答的是 `unknown(cause)`，仍会调用加载函数。加载函数须自行查明实际写入了什么。
- 加载期间的其他调用共用同一个结果。加载失败时本次调用失败，下一次调用会重新加载。
- 加载函数在服务器线程上运行，返回的阶段可以在任何线程完成。框架不限制加载时间。
- `ui.findContainer(key)` 只返回活动容器，不会加载。

键只属于一个模块或一个外部插件连接，并且只在一台服务器内有效。多台服务器共用数据库时，存储仍需拒绝过期的写入。

#### 玩家退出时归还物品 {#return-items-while-the-player-is-quitting}

默认情况下，欠退出玩家的物品会交给 `UndeliveredHandler`。自 v7.10.0 起，在 `RETURN_TO_CONTRIBUTORS` 容器上设置 `returnDuringQuit(true)`，物品会在 `PlayerQuitEvent` 中放回玩家的物品栏，赶在服务器保存玩家数据之前。模块作者和已连接的外部插件都可以使用。

框架在 `LOWEST` 优先级关闭该玩家显示此容器的界面，并在那时完成会话结果。容器若在此时结束，会立即归还物品。这个选项不会结束仍有其他玩家查看的容器，也不会结束设置了 `endWhenUnviewed(false)` 的容器；这两种情况请在会话结果的回调中，或在自己优先级低于 `MONITOR` 的 `PlayerQuitEvent` 监听器中调用 `end()`。

`UndeliveredHandler` 仍须正常工作。退出玩家的储物槽放不下的物品、玩家在死亡状态下退出时欠他的全部物品，以及欠其他离线玩家的物品，都会交给它。框架不会为退出的玩家把物品掉在地上。

自 v7.3.0 起，若保护插件拒绝生成掉落物，相应物品计入 `Delivery.undelivered()` 而非 `Delivery.dropped()`。归还存储物品时，`UndeliveredHandler` 也会收到这些物品。

自 v7.8.0 起，容器手势按需读取物品栈，只写回本次手势改动的玩家物品栏槽位和光标。模板容器手势不会写入玩家物品。传输策略与拒绝回调执行期间不得修改观看者的物品栏或光标。这些修改可能影响后续读取，也可能在手势提交时被覆盖。

自 v7.7.2 起，`Undelivered` 回调及 `Delivery` 结果中的每一堆物品都符合该物品的堆叠上限。同一贡献者的返还物品可能拆成多堆。如需总数，请在该贡献者的批次内加总同类物品。`ContainerChanges` 仍使用汇总数量。

#### 可选的存储手势 {#optional-storage-gestures}

自 v7.4.0 起，模块作者和已连接的外部插件可以按存储容器开启额外的箱子手势。在 `ContainerSpec.storage(...)` 的构建器上调用 `allowGestures(...)`，传入一个或多个 `ContainerSpec.StorageGesture` 枚举值。三种手势默认均关闭，模板容器不能开启。

| 开关 | 行为 |
| --- | --- |
| `COLLECT_TO_CURSOR` | 双击已开启此手势的可编辑绑定槽位，或在界面显示这类绑定槽位时双击玩家物品栏。从已开启此手势的可编辑绑定槽位和玩家物品栏收集相同物品，最多收集到光标物品的堆叠上限。 |
| `OFFHAND_SWAP` | 交换已开启此手势的可编辑绑定槽位与玩家副手中的物品。不涉及光标和玩家的其他槽位。 |
| `CROSS_DRAG` | 同时向可编辑存储绑定槽位和玩家物品栏拖拽物品。所有目标绑定槽位都必须开启此手势。左键拖拽按目标格数平分，右键拖拽每格放一个；受每格堆叠上限限制，剩余物品留在光标上。 |

框架仍会取消原版事件，展示副本不会被移动。绑定槽位的每一步转移都由 `TransferPolicy` 决定。如果策略拒绝或只批准部分数量，整个手势取消，容器、玩家物品栏和光标均不变。光标与玩家物品栏之间的转移不会调用容器的策略。

策略判断这些手势时，可以从容器的 `contents()` 和 `changes()` 读到之前已获批准的步骤。例如，副手交换的放入步骤能读到先前取出的结果，而玩家的实际物品还没有变化。所有绑定槽位的转移全部获准后才提交贡献账本并发送 `onChange` 通知；拒绝时恢复原本的内容和贡献记录。

已知限制：写入玩家的光标、物品栏格和副手不是原子操作。这些是由框架调用的服务器写入方法，不是模块作者或外部插件开发者可以实现的钩子。正常游玩时，Paper 的这些写入方法不会抛出异常。如果服务器实现的某个写入方法抛出异常，框架不保证物品守恒，物品可能丢失或被复制。

自 v7.5.0 起，策略可以调用 `GridSession.close()` 或 `SlotContainer.end()`。当前手势提交或回滚后，框架才会关闭会话或执行容器的结束处理。不要在策略内等待结果。策略仍不支持调用 `drain()` 等其他修改容器的方法。策略同步触发的代码也不支持调用 `drain()`，例如 `InventoryCloseEvent` 监听器。

自 v7.6.0 起，如果 `onChange` 监听器在手势提交后、延迟的 `end()` 执行前清空了容器，原先的 `end()` 将返回 `EndOutcome.DRAINED`。取出的物品归 `drain()` 的调用方，框架不再执行结束处理。

在传输策略中，请通过 `GridSession.close()` 请求关闭界面。策略内不支持调用 Bukkit 的 `Player.closeInventory()`：Bukkit 会立即关闭界面。如果 Bukkit 仍在策略执行期间关闭或替换了界面，框架会先回滚当前手势，再清理容器，不会覆盖光标或 Paper 从光标归还的物品。

### 从打开的网格提问 {#ask-from-grid}

自 v7.10.0 起，`GridSession.ask(question)` 可以从打开的网格弹出 `Form`、`Choice`、`Confirm` 或 `Notice`，提问结束后网格会自动回来。模块作者和外部插件开发者都可以使用。如果用 `ui.show(...)` 弹出提问，网格会以 `REPLACED` 结束，你必须在每种结束方式里自己重新打开它。

```java
private void askPrice(GridClick click) {
    GridSession sale = click.session();
    TextInput price = TextInput.builder("price", Text.of(messages.key("sale.price"))).build();
    Form form = Form.builder(Text.of(messages.key("sale.price-title"))).input(price).build();
    sale.ask(form).result().thenAccept(result -> {
        if (result instanceof UiResult.Completed<FormResponse> answer) {
            sale.update(saleGrid(answer.value().get(price)));
        }
    });
}
```

`ask(question, options)` 还可以为提问传入 `ShowOptions`。提问显示期间，网格自己的会话保持打开：它的结果不会完成，你为它设置的超时继续计时，`update(next)` 仍然有效。提问的结果完成之后，网格才带着最新的快照回来。因此上面这样的后续处理可以先更新网格、关闭网格或再次提问，玩家不会先看到旧画面。

| 提问期间发生了什么 | 提问的结果 | 网格 |
| --- | --- | --- |
| 玩家作答 | `Completed` | 回来（例外见下文） |
| 玩家点取消、提问超时，或代码关闭了提问 | `PLAYER`、`TIMED_OUT`、`CLOSED_BY_CODE` | 回来 |
| 同一个网格又提了一个问题 | `REPLACED` | 第二个问题结束后回来 |
| 没有后端支持这个提问 | `UNSUPPORTED` | 留在屏幕上 |
| 玩家死亡、换了世界，或打开了另一个物品栏 | `INTERRUPTED` | 以 `INTERRUPTED` 结束 |
| 网格结束：`close()`、网格自己的超时、玩家退出、`ui.show(...)` 或卸载 | 与网格的原因相同 | 结束 |

网格回来时也可能被拒绝，例如其他插件取消了打开事件，或玩家已经死亡。这时网格以 `INTERRUPTED` 结束，即使提问已经有了回答。

**要打开别的物品栏，先关闭网格。** 网格回来时会盖住当时打开的任何界面。如果提问结果的后续处理要绕过框架打开物品栏（例如其他插件的菜单），请先调用 `sale.close()`。

**给提问设一个较短的超时。** 如果其他插件的对话框盖住了提问，服务器不会发出任何通知。提问会一直保持打开，直到它自己的超时（默认 10 分钟），真实物品在这段时间里也一直留在容器中。请传入更短的超时，例如 `sale.ask(form, ShowOptions.builder().timeout(Duration.ofMinutes(2)).build())`。

**真实物品留在容器里。** 网格仍算作正在显示它绑定的容器，所以 `isViewed()` 保持 `true`，`endWhenUnviewed(true)` 不会结束容器，其他观看者可以继续编辑。如果网格在提问期间结束，每个容器照常释放，处置方式只执行一次。提问打开时，玩家光标上的物品会回到其物品栏，放不下的掉在脚下。

玩家输入期间，余额、物品和其他玩家的状态都可能改变，收到回答后请重新检查。

## 卸载与停服 {#unload-and-server-stop}

自 v7.0.0 起，`/upm uninstall <模块名>` 将卸载排到下次重启，不会卸载正在运行的模块或关闭它的界面。见[服务器上的模块变更](/zh/guide/advanced/module-versioning#在服务器上更新和卸载)。模块真正卸载时，例如服务器停止或取得界面服务后加载失败时，框架先结束它的界面，然后才取消模块的 `@Scheduled` 任务、运行 `onUnregister()`。在卸载线程上，框架依次执行待处理的发放，开始写入每个有改动的 `COMMIT` 容器，以 `Closed(OWNER_UNLOADED)`（或已经选定的结果）结束每个打开的会话，然后等待存储的回答。卸载期间或之后调用 `show`，返回的会话已经是 `Closed(OWNER_UNLOADED)`，不会打开任何界面。

自 v7.2.0 起，外部插件断开时（包括 Paper 禁用插件时）也按上述方式结束会话，且先于调度器退役及托管 Bean 的 `@PreDestroy`。断开后通过旧服务调用 `show` 会返回 `Closed(OWNER_UNLOADED)`，不会打开界面。请在服务器线程调用 `disconnect`。

存储等待有上限：

| 情形 | 等待 |
| --- | --- |
| 服务器运行时卸载单个模块或断开单个外部插件 | 每次写入最多等待其剩余的提交超时，或剩余的约 10 秒卸载等待，以先到者为准 |
| UltiTools 关闭 | 在 UltiTools 关闭期间清理的模块和外部连接共用约 10 秒的预算。只扣除界面存储卸载本身的耗时，不扣其他清理步骤的耗时；预算不会重新补满 |

存储等待用完关闭预算之后，后续清理的所有者没有等待时间，其写入立即按超时处理。未得到回答的写入按未知处理，这些容器以 `UNKNOWN_KEPT_BY_STORE` 结束：不退还物品，物品由存储负责。

::: warning 清理期间的存储资源
`ContainerStore` 使用的连接与线程池要一直保持打开，直到模块的 `onUnregister()` 运行，或外部插件的 `disconnect` 完成。完成存储返回的阶段时不要依赖服务器线程，因为它在清理期间会等待存储。
:::

## 已知限制 {#known-limitations}

- UltiTools 关闭时，上文所述的共用存储等待预算可能在某个模块或外部连接被清理前用完。
- 箱子物品栏里是展示副本。后端先取消点击与拖拽，再执行自己的转移。其他插件不得用 `setCancelled(false)` 或 `setResult(ALLOW)` 清掉取消状态，否则原版可能移动展示副本并复制物品。
- 数字键交换与 Shift 移动依赖 Paper 根据展示副本算出的 `InventoryAction`。重绘尚未到达时这次输入可能不生效；请等重绘完成后重试。
- 其他插件替换对话框时 Paper 不发出信号。如果其他插件在你的对话框之后显示了自己的对话框，你的对话框超时关闭时也会关掉那个对话框。
- 不要为同一个存储键同时打开两个界面。某个键的界面仍开着、还有未保存的改动时，再为同一个键打开另一个界面，新界面读到的是旧数据；框架不会合并两份副本。请先结束旧界面、等它提交完成，再读取该键并重新显示。自 v7.10.0 起，在单台服务器上可以直接[按键打开容器](#open-a-container-by-key)，由框架完成这些步骤。
- 自 v7.10.0 起，如果存储始终没有完成一次已超时写入的阶段，那个容器的键要到模块卸载或外部插件断开后才能再次打开。请为每次写入设置自己的时限，确保阶段总会完成。
- 框架拒绝某次点击时，客户端会先画出自己的预测，随后被服务器纠正，画面可能闪一下。这是游戏协议本身的特性。同一个容器的其他观看者比操作的玩家晚一个 tick 看到变化。
- 在运行中的服务器上实际卸载或重载模块，或断开外部插件时，框架在服务器线程上等待未保存的存储界面，最多约 10 秒。这与 Paper 默认的 `watchdog.early-warning-delay`（10000 毫秒）相同，等满时 Paper 可能打印 `The server has not responded for 10 seconds! Creating thread dump` 和一段线程转储。这条预警并不表示服务器崩溃，请检查没有答复的存储。停服过程中 Paper 不打印这种预警。

## 页面动作与结果 {#page-results}

自 7.16.0 起，`confirm.mapAnswer(yes -> yes ? Action.BUY : Action.BACK)` 让确认窗和选择窗共用同一种动作类型。关闭时仍然没有答案。映射函数应当没有副作用。返回空值或抛出异常时，会话中断，不调用动作。对 `UiIntent<?>` 使用 `switch` 时，请保留 `default` 分支以处理 `Confirm.Mapped` 等新增类型。

使用 `onAsyncWithContext((state, answer, context) -> ...)` 时，任何线程都可以用 `context.isCurrent()` 检查当前动作是否仍然有效。显示等待页时动作仍有效。换页、关闭、断开连接或卸载所有者后动作失效。结果返回得太晚仍可能超时。发放物品或扣款前，请在服务器线程再次检查，并按交易编号去重。直接调用 `page.on(state, answer)` 时没有当前会话。

需要指定结果类型时，请用 `onResult` 或 `onResultAsync`。返回 `UiPage.continueWith(state)` 重绘页面，返回 `UiPage.end(value)` 结束会话。调用 `show` 后，用 `result()` 读取结果，用 `session()` 获取原来的 `UiSession<Ack>`。会话关闭后，即使动作返回了值，仍保留关闭原因。
