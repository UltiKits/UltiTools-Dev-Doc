# 整页组件界面

自 7.15.0 起，你可以在 `UiPage` 中返回一个 `Layout`，把文字、按钮和图片放在同一个对话框里。整页组件界面是实验性 API，后续版本可能调整。

## 第一个页面

在玩家命令的处理方法里调用 `Counter.open(ui, player)`。标题初始为 Count 0，每收到一次 Add 动作，数字就加 1。玩家可以按退出按钮或 Esc 关闭页面。

![加一按钮上方显示计数 0](./layout/count.webp)

~~~java
import com.ultikits.ultitools.ui.*;
import com.ultikits.ultitools.ui.layout.*;
import static com.ultikits.ultitools.text.Text.plain;
import org.bukkit.entity.Player;

public class Counter {
    public static void open(UiService ui, Player player) {
        UiPage.of(0).<Integer>view(n ->
            Layout.<Integer>builder(plain("Count " + n))
                .root(Controls.button(plain("Add"), 1, Tone.PRIMARY).key("count-add")).build())
            .on((n, step) -> UiPage.next(n + step))
            .show(ui, player);
    }
}
~~~

正式版使用默认配置时，服务器首次使用非表单对话框或组件页（含表单页）并写入标记后，控制台会提示一次。之后符合条件的玩家进服时可以选择下载资源包。此时已在线的玩家会先看到原版对话框。请用 Java 版 26.3 重新进服，接受资源包并等它加载完成，再打开页面就能看到上图中的面板。自 v7.15.1 起，快照版也可以从游戏服务器下载，详见[资源包来源](./layout-settings#pack-sources)。

模块作者可以在托管 Bean 中注入 `UiService`。独立 Paper 插件需要声明 `depend: [UltiTools]`，在 `onEnable()` 中调用 `UltiToolsAPI.connect(this)`，然后通过 `UltiToolsAPI.getBeanRegistry(this).getBean(UiService.class)` 获取服务。在 `onDisable()` 中断开连接。详见[获取服务](./ui-service#obtaining-the-service)。

每个现成控件都可以按部件调整外观、替换内容和重排。你也可以从零实现 `UiComponent`，例如[评分星星和方块开关](./layout-custom)。

用 `Card`、`Badge` 和 `Separator` 组织内容，用 `Alert` 和 `EmptyState` 说明当前状态，用 `Accordion` 和 `ButtonGroup` 提供折叠和成组操作。见[组件一览](./layout-components#lookup)和[用法示例](./layout-components#content-actions)。

## 直接显示

只需要一次回答时，把组件页直接传给 `show`，从会话结果中取得所选动作。需要根据动作重绘页面时用 `UiPage`。

~~~java
var page = Layout.<String>builder(plain("Order"))
    .root(Controls.button(plain("Save"), "save", Tone.SUCCESS)).build();
UiSession<String> session = ui.show(player, page);
~~~

## 状态与动作

示例里的 `n` 是页面状态。按钮把动作值 `1` 传给 `on`。返回 `UiPage.next(新状态)` 重绘页面，返回 `UiPage.end()` 结束会话。

### 连续点击 {#page-clicks}

普通按钮 `Controls.button` 和 `Alert`、`EmptyState` 的动作默认不保留跨页连点。需要连点时，给构建好的组件设置整页唯一的 `key`，如上例的 `.key("count-add")`。换记录或换操作时，即使文字不变也要换键。

翻页器、步进器和数量条会按方向或数值生成键。同页有多个同类控件时，用 `key` 分别指定不同前缀。`Accordion` 和 `ButtonGroup` 默认使用各自条目的 ID 作为键。

只有带点击目标的组件才能设置 `key` 和 `hint`，否则会报错。`tabs` 和 `radio` 会在显式指定的键后附加选项下标，重排选项时请更换前缀。

动作当场完成，且重绘前后的唯一键、可见点击区域和对齐偏移都不变时，从上一页发出的点击可以执行当前页的动作。目标改变时，服务器会忽略重绘后 300 毫秒内对该目标的点击。

行数按渲染后的文字行计算，包含对齐偏移。展开一节或增减内容时，即使按钮没有移动，行数也可能变化。

- 前后两页都没有表单输入时，如果行数发生变化，只有两页都不超过 13 行（117 像素）才保留连点。只要一页达到 14 行，行数变化就可能让整个面板在最小窗口中上移。为防止误点，即使点击的是原来的折叠标题，也会有 300 毫秒的保护期。
- 只要有一页带有表单输入，重绘前后的行数就必须相同，布局中的点击目标才能保留连点。

普通页上，满足上述条件的跨刻连点会逐次执行。每位玩家每个服务器刻（tick）最多处理一次点击。服务器卡顿时，集中在同一刻处理的几次点击只算一次。需要精确指定数量时，请用输入框或滑块。

[表单页](./layout-forms)的 `below` 按钮最多能排队保存 64 次点击，每刻处理一次。重绘同一条记录时，复用同一个 `Form`，保持按钮所在行和键不变。换记录时请更换表单实例和键。

如果动作需要等待，例如等待购买结果，连点只执行一次。框架丢弃排队的点击，并在动作完成换页后恢复 300 毫秒的保护期。跨会话的购买仍需按订单号去重。

## 普通对话框

玩家未能加载面板资源包时会看到普通对话框。你可以向 `Layout.Builder.fallback` 传入动作值相同的 `Choice` 作为备用页。未指定时，框架会把组件转换为文字和可选操作。对 `UiIntent`、`Node` 或布局枚举使用 `switch` 时请保留 `default` 分支。

普通组件页超过可用高度或绘制出错时，框架会记录警告并显示文字版。

自 7.16.0 起，自动生成的普通对话框每页最多显示八段正文和八个按钮，导航另算。八行文字和保存按钮能放在同一页。改成九行后，第九行和保存按钮出现在第二页。截图以灯塔建材清单为例，示例代码只显示序号。

![第一页底部的第八行和下一页按钮](./layout/fallback-1-716.webp)

![第二页的第九行、上一页和保存按钮](./layout/fallback-2-716.webp)

~~~java
var page = Layout.<String>builder(plain("Lines"))
    .root(Node.column(1, java.util.stream.IntStream.rangeClosed(1, 9)
        .mapToObj(i -> Node.<String>text(plain(Integer.toString(i)))).toList()))
    .footer(Controls.button(plain("Save"), "Save")).build();
~~~

下列各页的示例沿用上面的导入，另需导入 `com.ultikits.ultitools.text.Text`, `java.util.*`、`java.time.*`，并静态导入 `com.ultikits.ultitools.ui.layout.Node.*`。把节点传给 `root`，在 `view` 中返回构建好的布局。

[组件自定义](./layout-custom) · [页面排版](./layout-guide) · [组件参考](./layout-components) · [表单页](./layout-forms) · [图片与动画](./layout-images) · [服主设置](./layout-settings)

## 原版客户端限制 {#vanilla-limits}

- Java 版 26.3 将整页组件绘制为一段正文，只有一个键盘焦点。打开页面后按两次 Tab 再按回车，会触发正文中第一个可点击的控件。方向键不能在正文的按钮之间移动焦点。请勿把删除、付款等操作放在第一个可点击的位置，并为这些操作另设确认步骤。
- 原版输入框负责打字，字体、字号和光标形状固定。它不逐键回传内容，无法边打边校验、自动联想或给密码打码。把提示放在标签上，提交时校验，固定选项用选择框。请勿在表单里收集密码。
- 原版滑块负责拖动。拖动时不会把数值发给服务器，无法同步更新其他组件。需要联动时可用点选式 `Controls.quantityBar`。
- 原版滑块约有 `(宽度 − 8) × 界面倍率 + 1` 个停靠位置。选项更多时，鼠标和方向键都可能跳过目标值。步长应整除跨度，且不小于 `跨度 ÷ (宽度 − 8)`。宽 110、范围 0 到 100 时，100 ÷ 102 约为 0.98，可用步长 1。需要更多精确值时，改用文本框并在提交时检查数字。
- 合成控件每次点击都经过服务器，网络延迟高时反馈较慢。连续调值可用原版滑块。表单上要保留输入，请用字段下方的 `below` 按钮。原版只在点击时发回当时的值，重绘后保留这些文字和滑块位置，之后补打的字会丢失。等页面更新后再点输入框或按 Tab 继续，长文本会滚到末尾。每次重新发送[表单](./layout-forms)后，原版客户端都会回到顶部并清除输入焦点。
- 原版对话框没有上传文件的控件，可让玩家选择服务器已有的资源。
- 原版先绘制正文，再绘制表单字段。字段会盖住正文中的弹层和淡入遮罩。表单请省略 `fadeIn` 或传 `Duration.ZERO`。需要过渡效果时，可先淡入普通组件页，再打开表单。

## 第一版的已知限制 {#framework-limits}

- 深色主题下，表单的开关行和选项行的悬停外框偏淡。
- 这一版表单不支持自定义 `footer`。说明放进 `header`，额外操作放进 `below`。
- 框架通过着色器为整页选择最接近的预设颜色，输入字色有 8 种，滑块手柄色有 4 种。加宽滑块的实时数值显示为白字，请配深色轨道。
- 框架将提交和退出按钮的宽度设为 108 像素。底板可用 `style` 调整，不能用 `render` 整体替换。
- 框架为每种控件预设三档宽度。文本框可选 106、194、282，滑块可选 110、178、266。需要适配其他宽度时，请调整周围留白。
- 框架只提供预设的动画和悬停提示，不能任意设置悬停效果、动画或透明度。可用提示文字、实色和显式的选中状态表示变化。
- 框架将面板宽度固定为 308 像素。需要更窄的布局时，在内部放定宽盒子。内容太多时可以分页。

## 正文分页 {#paged-body}

自 7.16.0 起，`PagedBody.of` 按标签的文字尺寸换行。从零开始，每次将 `nextStart()` 返回的 UTF-16 偏移量传回同一份已解析的文字，返回空值时即为末页。要支持上一页，请保存经过的偏移量。宽度要能容纳每个字素，高度至少能放下一行。示例为正文预留 18 像素，在下一页按钮上方留 2 像素，避免遮住字母下沿。用 `Reader.open(ui, player, Text.plain(message))` 显示正文。

![中文正文分行显示，下方是下一页按钮](./layout/body-716.webp)

~~~java
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.*;
import com.ultikits.ultitools.ui.layout.*;
import org.bukkit.entity.Player;

public class Reader {
    public static void open(UiService ui, Player player, Text source) {
        UiPage.of(0).<Integer>view(start -> {
            UiComponent<Integer> body = scope -> {
                PagedBody<Integer> page = PagedBody.of(scope.withSize(scope.width(), 18), source, start);
                var next = page.nextStart();
                if (next.isEmpty()) return page;
                return Node.column(2, page, Controls.button(Text.plain("Next"), next.getAsInt()));
            };
            return Layout.<Integer>builder(Text.plain("Reader")).root(body).build();
        }).on((start, offset) -> UiPage.next(offset)).show(ui, player);
    }
}
~~~

### 显示限制 {#display-limits}

- 确认窗和通知窗中，面板字体无法绘制的斜体等正文用原版字体居中显示。组件页正文含斜体、下划线或删除线时，整页改用普通对话框。要保留面板，请使用常规字体。
- 原版按钮只能显示一行，过长的标签会缓慢横向滚动。请缩短标签，把明细移到正文。
- 原版输入框无法遮字。共用屏幕时请避免输入敏感信息。
- 服务器无法预先测量客户端译文，确认窗和通知窗为每条客户端译文预留两行。正文中由客户端翻译的物品名会单独占行。要让句子保持在同一行，请先在服务器上解析物品名。组件页可能直接显示翻译键名。请在布局或分页前在服务器上解析译文。
- 正文分页不保留链接、悬停事件、自定义字体和混淆效果。请把交互操作放到单独的按钮上。
- 从游戏画面打开对话框时没有预选按钮。第一次按 Tab 会选中标题旁的原版警告图标，此时按回车会打开原版说明页。请继续按 Tab 或直接点击目标按钮。
- 普通对话框、按钮、悬停提示和确认窗正文可以按玩家语言显示物品名。组件页正文需要能测量的文字，请先按玩家语言解析名称。
- 普通卡片和紧凑卡片叠放时，受 9 像素行距限制，8 像素图标可能偏移最多 4 像素。请按后台提示调整间距，或改用 16 像素物品图标。
