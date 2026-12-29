# 整页组件界面

自 7.15.0 起，你可以在 `UiPage` 中返回一个 `Layout`，把文字、按钮和图片放在同一个对话框里。整页组件界面是实验性 API，后续版本可能调整。

## 第一个页面

在玩家命令的处理方法里调用 `Counter.open(ui, player)`。标题初始为 Count 0，每点一次 Add，数字就加 1。玩家可以按退出按钮或 Esc 关闭页面。

![首次点击前的计数和加一按钮](./layout/count.webp)

~~~java
import com.ultikits.ultitools.ui.*;
import com.ultikits.ultitools.ui.layout.*;
import static com.ultikits.ultitools.text.Text.plain;
import org.bukkit.entity.Player;
import com.ultikits.ultitools.text.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

public class Counter {
    public static void open(UiService ui, Player player) {
        var add = plain("Add");
        Node<Integer> button = new Node.Target<>(add, 1, null, "add",
            Node.box(Style.builder().width(96).height(20).fill(0x9addd1).build(),
                new Node.Align<>(Node.Alignment.CENTER, Node.Alignment.CENTER, Node.text(add))));
        UiPage.of(0).<Integer>view(n ->
            Layout.<Integer>builder(Text.literal(
                Component.text("Count ", TextColor.color(0x2165bf))
                    .append(Component.text(n.toString(), TextColor.color(0xf48923),
                        TextDecoration.BOLD))))
                .root(button)
                .build())
            .on((n, step) -> UiPage.next(n + step))
            .show(ui, player);
    }
}
~~~

模块作者可以在托管 Bean 中注入 `UiService`。独立 Paper 插件需要声明 `depend: [UltiTools]`，在 `onEnable()` 中调用 `UltiToolsAPI.connect(this)`，然后通过 `UltiToolsAPI.getBeanRegistry(this).getBean(UiService.class)` 获取服务。在 `onDisable()` 中断开连接。详见[获取服务](./ui-service#obtaining-the-service)。

## 状态与动作

示例里的 `n` 是页面状态。按钮把动作值 `1` 传给 `on`。返回 `UiPage.next(新状态)` 重绘页面，返回 `UiPage.end()` 结束会话。每次显示的页面只接受一次回答。需要连续点击时，给 `Node.Target` 指定唯一的键，在相邻两页保持键和显示位置不变。操作改变时换键，让换页后 300 毫秒内的误点失效。

## 普通对话框

玩家未能加载面板资源包时会看到普通对话框。你可以向 `Layout.Builder.fallback` 传入动作值相同的 `Choice` 作为备用页。未指定时，框架会把组件转换为文字和可选操作。对 `UiIntent`、`Node` 或布局枚举使用 `switch` 时请保留 `default` 分支。

例如，下面的页面包含八行文字和一个页脚按钮。在普通对话框中，玩家看完八行文字后，点击下一页就能看到 Save 按钮。

![普通对话框第一页显示第 1 至 8 行和下一页按钮](./layout/fallback-1.webp)

![第二页显示上一页和 Save 按钮](./layout/fallback-2.webp)

~~~java
var page = Layout.<String>builder(plain("Lines"))
    .root(Node.column(1, java.util.stream.IntStream.rangeClosed(1, 8)
        .mapToObj(i -> Node.<String>text(plain(Integer.toString(i)))).toList()))
    .footer(Node.button(plain("Save"), "Save")).build();
~~~

下列各页的示例沿用上面的导入，另需导入 `java.util.*`、`java.time.*`，并静态导入 `com.ultikits.ultitools.ui.layout.Node.*`。把节点传给 `root`，在 `view` 中返回构建好的布局。

[页面排版](./layout-guide) · [组件参考](./layout-components) · [表单页](./layout-forms) · [图片与动画](./layout-images) · [服主设置](./layout-settings)
