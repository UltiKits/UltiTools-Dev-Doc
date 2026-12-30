# 组件自定义

以下示例沿用[第一个页面](./layout-pages)的导入。接口自 7.15.0 起提供，后续可能调整。模块和独立 Paper 插件拿到 `UiService` 后，用同一套实验性 API 构建页面。下面用音乐开关说明如何逐步修改一个控件。

## 部件与样式

开关由轨道、手柄和标签组成。默认轨道宽 20、高 10。手柄边长为 8，四周留 1 像素。开启时手柄靠右。

![开关开启时的 TRACK 轨道、THUMB 手柄和 LABEL 标签，标签距轨道 4 像素](./layout/parts.webp)

把主题传给布局，让这一页的开关都使用方形手柄。再单独设置音乐开关的轨道，让它随状态变色。

~~~java
var theme = Theme.LIGHT.toBuilder()
    .style(TogglePart.THUMB, (s, state) -> s.radius(0)).build();
var music = Controls.toggle(plain("Music"), true, on -> on)
    .style(TogglePart.TRACK, (s, state) ->
        s.radius(0).fill(state.on() ? 0xbb3247 : 0x64748b));
var page = Layout.<Boolean>builder(plain("Audio")).theme(theme).root(music).build();
~~~

![音乐已开启，轨道为红色](./layout/part-color.webp)

框架先应用组件默认样式，再应用主题和实例上的 `style`。每次修改得到一个新组件。同一层对同一部件重复设置同一种回调时，最后一次生效。测量和绘制可能多次调用回调，请把状态更新留给 `UiPage.on`。普通对话框使用组件的文字版本。

`Style.Builder` 可以设置 `textColor`、`fontSize`、`bold`、宽高及其上下限、各边内外边距、边框颜色与宽度、各角圆角和阴影偏移。`fill` 使用 `0xRRGGBB`。`horizontalGradient` 和 `verticalGradient` 用色带绘制渐变，面积较大时请检查[页面大小](./layout-settings)。

在 `Theme.Builder.render` 中替换部件内容，就能让使用该主题的同类组件一起生效。下例在每个开关原有的标签后显示 On 或 Off。组件实例上的 `render` 优先于主题中的同一部件设置。

~~~java
var theme = Theme.LIGHT.toBuilder()
    .render(TogglePart.LABEL, c -> Node.row(3, c.content(),
        Node.text(plain(c.state().on() ? "On" : "Off"))))
    .build();
var page = Layout.<Boolean>builder(plain("Audio")).theme(theme)
    .root(Controls.toggle(plain("Music"), true, next -> next)).build();
~~~

在组件实例上新增动作时，用 `plain` 提供完整文字版，让没有资源包的玩家也能操作。缺少文字版时，框架会按部件提醒一次。

~~~java
var port = SelectCard.of(plain("Port"), "open")
    .render(SelectCardPart.TRAILING, c -> Controls.button(plain("Map"), "map"))
    .plain(scope -> Node.column(2, Controls.button(plain("Port"), "open"),
        Controls.button(plain("Map"), "map")));
~~~

![星港卡片带渐变底色、蓝色描边和阴影](./layout/style.webp)

## 标记样式 {#selection-marks}

要把单选标记的圆点和圆环都改成红色，请同时设置 `textColor` 和 `border`。

~~~java
var colors = Controls.radio(List.of(plain("Oak"), plain("Pine")), 0, i -> i)
    .style(RadioPart.MARK, (s, state) -> s.textColor(0xff0000).border(0xff0000));
~~~

`CheckboxPart.MARK`、`RadioPart.MARK`、`TreeListPart.SELECTION`、`TreeListPart.EXPANDER` 和 `AccordionPart.MARKER` 的 `textColor` 只改变对勾、圆点、竖条或箭头。`border` 设置外框，`fill` 设置底色。清除 `textColor` 可恢复当前状态的默认颜色。选中时，复选框的对勾默认使用主题的 `surface` 色。

单选、树和折叠面板的标记分别继承 `RadioPart.BODY`、`TreeListPart.ROW` 和 `AccordionPart.HEADER` 的自定义文字颜色。父部件使用默认文字颜色时，标记在启用时使用主题强调色，禁用时使用弱化色。只修改 `LABEL` 的文字颜色不会改变标记。只加载面板包时，标记按像素绘制。

标记默认在 `padding` 留出的区域内居中。有多余宽度时，用 `textAlign` 的 `START` 或 `END` 改变水平位置。用 `render` 替换图形，用 `layout` 移动部件。默认图形不接受 `bold` 或 `fontSize`，请在标签上设置这两项。

## 对话框主题 {#window-theme}

`Choice`、`Confirm` 和 `Notice` 共用同一套主题部件。下面的选择框分别设置标题、底板、按钮和离开按钮。离开按钮先应用普通按钮样式，再应用 `LEAVE`。

~~~java
var theme = Theme.DARK.toBuilder()
    .style(LayoutPart.TITLE, (s, st) -> s.textColor(0xffdf85))
    .style(LayoutPart.PLATE, (s, st) -> s.fill(0x192537))
    .style(ButtonPart.BODY, (s, st) -> s.fill(0x245691).textColor(0xffffff))
    .style(LayoutPart.LEAVE, (s, st) -> s.fill(0x374151).textColor(0xffffff))
    .build();
ui.show(player, Choice.<String>builder(plain("Delivery")).theme(theme)
    .option("collect", plain("Collect")).option("store", plain("Store")).build());
~~~

底板只支持 `style`。填色和边色覆盖整块底板，圆角、投影和自定义边宽只作用于标题栏。原版仍负责滚动、分列和点击。没有资源包时不调用主题函数。替换内容无法测量、放不下或回调出错时，框架改用原版对话框。

通知、确认和选择窗口默认使用直角标题栏。加载控件小包后，自定义圆角标题栏在界面倍率 1 至 4 下边缘平滑。

下面依次是使用同一主题的 `Choice`、`Confirm` 和 `Notice`。

![星港核对订单页中扣款和稍后上下排列，返回在页脚](./layout/window-choice.webp)

![星港核对订单页中扣款和否并排显示](./layout/window-confirm.webp)

![星港核对订单页只有一个扣款按钮](./layout/window-notice.webp)

## 内容和排列

组件、页面标题和按钮，以及 `Choice`、`Confirm` 和 `Notice` 都遵循同一条 `render` 规则。`ctx.content()` 已带有该部件的样式。直接返回它，或把它放进容器再返回，都能保留样式。返回全新的节点会替换整个部件，框架不会再次应用部件样式。离开按钮即使整块替换，仍有默认底色和边框。

下例只在开关开启时把手柄换成深蓝色方块。开关已为手柄留出外边距，替换节点要放在 8 × 8 的区域内。

~~~java
var music = Controls.toggle(plain("Music"), true, on -> on)
    .render(TogglePart.THUMB, c -> c.state().on()
        ? Node.box(Style.builder().width(8).height(8).fill(0x12294b).build(),
            Node.space(0, 0))
        : c.content());
~~~

![开关已开启，旁边显示声音已开](./layout/part-content.webp)

`layout` 排列单项内部的部件。`get` 只取当前项提供的部件，`wrapBody` 保留外层样式。`items` 排列整组条目。这个例子把单选标记移到文字后面，每项单独占一行。

~~~java
var ports = Controls.radio(List.of(plain("Lake"), plain("Bay")), 0, i -> i)
    .layout(c -> c.wrapBody(Node.row(2, c.get(RadioPart.LABEL), c.get(RadioPart.MARK))))
    .items((scope, options) -> Node.column(4, options));
~~~

![音乐标签位于开启的开关上方](./layout/part-layout.webp)

在[横排和竖排](./layout-guide)里，`fill` 和 `flexible` 都按权重分配剩余空间。`fill` 占满分到的位置，`flexible` 只占内容测量出来的大小。下例的横排宽 100，扣掉右侧方块和间距后剩 86。内容宽 24，右侧方块从横坐标 90 或 28 开始。

![fill 预留 86 像素，flexible 仅占 24 像素](./layout/flex.webp)

~~~java
Node<String> bar = Shape.rectangle().width(24).height(10).fill(0x2165bf).build();
Node<String> mark = Shape.rectangle().size(10).fill(0xe08336).build();
var rows = Node.box(Style.builder().width(100).build(),
    Node.column(6, Node.row(4, Node.fill(bar), mark),
                   Node.row(4, Node.flexible(bar), mark)));
~~~

## 从零实现评分星星

![三颗金星、两颗灰星，星角之间透出面板底色](./layout/rating.webp)

现成组件也使用公开的节点接口。实现 `UiComponent<Integer>`，用 `build` 把当前分数画成五颗星。每颗星都有独立的 `Target`，点击第三颗就把整数 3 交给页面。普通对话框调用 `buildPlain` 显示五个数字按钮。把以下代码放进接收 `ui` 和 `player` 的方法。

星形之外的格子用 `PixelArt.TRANSPARENT`，同一图案就能用于不同背景。每颗星的点击区仍覆盖整个正方形，包括透明的四角。

~~~java
record Stars(int score) implements UiComponent<Integer> {
    public Node<Integer> build(BuildScope scope) {
        var stars = new ArrayList<Node<Integer>>();
        String[] mask = {"000010000", "000111000", "000111000", "111111111",
            "011111110", "001111100", "001101100", "011000110", "010000010"};
        for (int i = 1; i <= 5; i++) {
            int ink = i <= score ? 0xeab443 : 0x9faec3;
            int[][] pixels = new int[9][9];
            for (int y = 0; y < 9; y++) {
                for (int x = 0; x < 9; x++) {
                    pixels[y][x] = mask[y].charAt(x) == '1' ? ink : PixelArt.TRANSPARENT;
                }
            }
            var name = plain(i + "/5");
            stars.add(Node.target(name, i, new PixelArt<>(pixels, 3, name)).hint(name).key("star" + i));
        }
        return Node.column(6, Node.row(4, stars), Node.text(plain(score + " / 5")));
    }
    public Node<Integer> buildPlain(BuildScope scope) {
        var choices = new ArrayList<Node<Integer>>();
        for (int i = 1; i <= 5; i++) choices.add(Controls.button(plain(i + " / 5"), i));
        return Node.column(2, choices);
    }
}
UiPage.of(3).<Integer>view(score -> Layout.<Integer>builder(plain("Rating"))
    .root(new Stars(score)).build())
    .on((score, choice) -> UiPage.next(choice)).show(ui, player);
~~~

`BuildScope` 提供当前主题和可用宽度。星星每颗占 27 × 27，间隔 4，共需 151 像素。窄栏里可以把每格边长从 3 改为 2。

自定义组件用 `Style.builder().width(scope.defaultWidth())` 跟随父布局。横排中默认宽度为 0，表示按内容取宽。`scope.width()` 是可用宽度上限。

## 蓝色方块开关

![信标蓝色方块打勾](./layout/square.webp)

只需要一个动作时，给方块包一层 `Target` 即可。用布尔值作页面状态，把收到的新值传回视图。

~~~java
record Square(boolean on) implements UiComponent<Boolean> {
    public Node<Boolean> build(BuildScope scope) {
        Node<Boolean> tile = Node.box(Style.builder().width(18).height(18)
            .border(0x2158b2).borderWidth(2).fill(on ? 0x2158b2 : 0xe5efff).build(),
            Node.align(Alignment.CENTER, Alignment.CENTER,
                on ? Shape.check().size(12).color(0xffffff).build() : Node.space(1, 1)));
        return Node.target(plain(on ? "Beacon +" : "Beacon -"), !on,
            Node.row(6, tile, Node.text(plain("Beacon")))).key(on ? "beacon-off" : "beacon-on");
    }
    public Node<Boolean> buildPlain(BuildScope scope) {
        return Controls.button(plain(on ? "Turn off" : "Turn on"), !on);
    }
}
UiPage.of(true).<Boolean>view(on -> Layout.<Boolean>builder(plain("Square"))
    .root(new Square(on)).build()).on((on, next) -> UiPage.next(next)).show(ui, player);
~~~

要让调用方用 `layout` 重排部件，在 `PartComponent` 构建器上声明 `arrangeable()`，再在 `packed` 中调用 `arrange`。未声明时调用 `layout` 会报错。用 `target(title, action, child)` 把子节点设为点击目标。需要区分多个目标时，用 `target(title, action, child, suffix, repeatLabel)`。`repeatLabel` 为 `null` 时不生成默认键，否则默认前缀为 `组件名.标签`。显式键替换前缀。前缀存在且 `suffix` 非空时，框架在末尾追加 `.suffix`。像素图也可以用 `PixelArt.of(rows, side, alternative)` 创建。

## 图形和动画尺寸

![红色实心圆、蓝绿两个圆环和圆角矩形](./layout/shape.webp)

图形以像素为单位。把下列节点放进有足够空间的容器。

~~~java
Node<String> shapes = Node.row(4,
    Shape.circle().size(20).fill(0x2165bf).build(),
    Shape.ring().size(24).innerDiameter(16).start(270).sweep(180).build(),
    Shape.sector().size(24).start(0).sweep(90).build(),
    Shape.polyline().width(32).height(20).point(1, 18).point(30, 2).lineWidth(2).build(),
    Shape.spinner().size(16).build(),
    Shape.shimmer().width(60).height(12).build());
~~~

- 矩形和折线宽 1 到 288，高 1 到 162。折线至少有两个画布内的整数点，线宽 1 到 162，越界的笔画会被裁切。勾号和箭头边长 4 到 162，箭头每次旋转 90 度。
- 圆、环和扇区直径 1 到 162。仅环可以设置内径，从 0 到外径减 1。角度从正上方顺时针计算。环和扇区的起始角为 0 到 359 度，扫过 1 到 360 度。
- 转圈边长 8 到 162，微光宽 8 到 288、高 8 到 162。平滑边缘和缩放动画需要[着色器小包](./layout-settings)。只加载面板包时，曲线按像素绘制，细弧可能消失。转圈按 8 × 8 居中，微光用整块 8 × 8 图块居中，布局仍保留请求的空间。普通对话框请通过 `buildPlain` 说明图形的含义。

![放大的橙色转圈和蓝色微光条](./layout/scaled.webp)

[部件一览](./layout-components) · [表单页](./layout-forms)
