# 组件参考

以下实验性组件自 7.15.0 起提供，后续可能调整。导入方式见[第一个页面](./layout-pages)。每段示例都为视图构建节点。把当前值保存在页面状态中，收到动作后重新构建视图。

## 按钮与控件

### 按钮

![禁用的普通按钮和可用的主按钮](./layout/buttons.webp)

~~~java
Node<String> actions = grid(2, 4,
    Controls.button(plain("Disabled"), null),
    Controls.primaryButton(plain("Go"), "Go"));
~~~

普通按钮 `Controls.button(Text name, A action)` 和主按钮 `Controls.primaryButton(Text name, A action)` 都返回 `UiComponent<A>`。要禁用控件，把动作或生成动作的函数设为 `null`。

### 选项卡

![选中首页的选项卡](./layout/tabs.webp)

~~~java
var names = List.of(plain("Home"), plain("Shop"));
Node<String> control = Controls.tabs(names, 0, i -> "tab" + i);
~~~

### 分页

![五页中的第一页](./layout/pages.webp)

~~~java
Node<String> control = Controls.pages(1, 5, i -> "page" + i);
~~~

分页文字使用 `ui.page`、`ui.previous_page` 和 `ui.next_page`。宽度不足时按钮改用 `<` 和 `>`。要单独修改页面会话的文字，可向页面的 `labels` 方法传入 `UiPage.Labels.DEFAULT.withLeave(plain("Exit")).withNext(plain("More"))`。

### 步进器

![数量为二的减加按钮](./layout/stepper.webp)

~~~java
var count = plain("Tickets");
Node<String> control = Controls.stepper(count, 2, 1, 5, i -> "count" + i);
~~~

### 数量条

![数量条的五格中填充两格](./layout/quantity.webp)

~~~java
var count = plain("Tickets");
Node<String> control = Controls.quantityBar(count, 2, 1, 5, i -> "count" + i);
~~~

### 开关

![音乐开关开启](./layout/toggle.webp)

~~~java
Node<String> control = Controls.toggle(plain("Music"), true, v -> "music" + v);
~~~

### 复选框

![未勾选礼物](./layout/checkbox.webp)

~~~java
Node<String> control = Controls.checkbox(plain("Gift"), false, v -> "gift" + v);
~~~

### 单选项

![单选项选中商店](./layout/radio.webp)

~~~java
var names = List.of(plain("Home"), plain("Shop"));
Node<String> control = Controls.radio(names, 1, i -> "destination" + i);
~~~

同时显示这七个控件时，使用间距为 2 的竖排，将外观设为 `FULL`。选项卡和单选项从 0 编号，单选项还可以用 −1 表示未选择。页码从 1 开始，超出范围时自动调整到最近的有效页，至少有一页。已选项和越界的增减操作不产生动作。无效的选项索引或超出上下限的数量会引发 `IllegalArgumentException`。

### 禁用控件

![禁用状态下的各项控件](./layout/disabled.webp)

~~~java
var names = List.of(plain("Home"), plain("Shop"));
var count = plain("Tickets");
var page = Layout.<String>builder(plain("Disabled"))
    .appearance(Layout.Appearance.FULL)
    .root(column(2,
        Controls.tabs(names, 0, null),
        Controls.pages(2, 5, null),
        Controls.stepper(count, 2, 1, 5, null),
        Controls.quantityBar(count, 2, 1, 5, null),
        Controls.toggle(plain("Music"), true, null),
        Controls.checkbox(plain("Gift"), false, null),
        Controls.radio(names, 1, null)))
    .build();
~~~

## 卡片、菜单与提示

### 选择卡片

![湖泊和海湾选择卡片](./layout/card.webp)

~~~java
Node<String> ports = SelectCard.list(List.of(
    SelectCard.of(plain("Lake"), "Lake"),
    SelectCard.of(plain("Bay"), "Bay"),
    SelectCard.of(plain("Sea"), "Sea")));
~~~

卡片先为 `leading` 和 `trailing` 两侧的节点分配所需宽度。嵌套的点击区优先响应，即使它只用于显示悬停提示，也会阻止该区域触发卡片动作。

~~~java
Node<String> port = SelectCard.of(plain("Lake"), "Lake")
    .leading(text(plain("1"))).trailing(text(plain("Open")));
~~~

### 下拉菜单

![下拉菜单选中白天，VIP 不可选](./layout/menu.webp)

~~~java
var day = SelectCard.of(plain("Day"), "Day").selected(true);
var night = SelectCard.of(plain("Night"), "Night");
var vip = SelectCard.<String>of(plain("VIP"), null).hint(plain("Needs rank"));
var menu = PopupMenu.builder(plain("Day"), List.of(day, night, vip))
    .open(true).openAction("Drop").dismiss(plain("Close"), "Close").build();
Node<String> dropdown = box(Style.builder().width(105).build(), menu);
~~~

根据状态设置 `open`。收到 Drop 时展开，收到 Close 或选中选项时收起，选中后更新显示名称。省略号按钮使用 `trigger(PopupMenu.Trigger.MORE)`。横排里的下拉菜单用 `Node.fill` 包裹。菜单内边距共 4 像素，每项高 16，项间距 2，每行详情另加 9。两侧节点较高时还要增加高度。普通对话框直接列出展开的选项和关闭操作。位置限制见[弹层排版](./layout-guide)。

### 省略号菜单

![展开的省略号菜单，Night 已选中，VIP 已禁用](./layout/more.webp)

~~~java
var day = SelectCard.of(plain("Day"), "Day");
var night = SelectCard.of(plain("Night"), "Night").selected(true);
var vip = SelectCard.<String>of(plain("VIP"), null).hint(plain("Needs rank"));
var more = PopupMenu.builder(plain("More"), List.of(day, night, vip))
    .trigger(PopupMenu.Trigger.MORE).open(true).openAction("More")
    .dismiss(plain("Close"), "Close").build();
~~~

### 悬停提示

![鼠标悬停时的帮助提示](./layout/tooltip.webp)

~~~java
Node<String> help = new Tooltip<>(plain("Help"), plain("Pick one"), text(plain("Help")));
~~~

## 文字与像素图

### 文字标签

![同一行的两种颜色和截短的标签](./layout/label.webp)

~~~java
var words = Component.text("Blue ", TextColor.color(0x2165bf))
    .append(Component.text("Orange", TextColor.color(0xf48923), TextDecoration.BOLD));
Node<String> label = text(com.ultikits.ultitools.text.Text.literal(words));
Node<String> labels = column(4, label,
    text(plain("星港 • 龘 • かな • Привет • café")),
    box(Style.builder().width(64).build(),
        new Label<>(plain("Monday Tuesday Wednesday Thursday"),
            FontSize.BODY, null, false, Overflow.ELLIPSIS)));
~~~

同一行标签可以使用多种颜色和粗体，其他格式会被忽略。悬停可以查看被截短的完整文字。以下示例还需导入 `net.kyori.adventure.text.Component`、`net.kyori.adventure.text.format.TextColor`、`net.kyori.adventure.text.format.TextDecoration`。

### 像素图

![画布中的红色方块](./layout/pixel.webp)

~~~java
var art = new PixelArt<String>(new int[][]{{0xff0000}}, 8, plain("Red square"));
Node<String> canvas = Canvas.<String>builder(32, 32)
    .at(0, 0, box(Style.builder().width(32).height(32).fill(0xffffff).build(),
        new Space<>(0, 0)))
    .at(4, 4, art).build();
var tile = new Sprite<String>("solid/8x16", 8, 16, 0x2165bf);
~~~

向 `PixelArt` 依次传入从上到下的 RGB 行、每格边长和替代文字。最多使用 32 × 32 格，合并后不超过 513 个矩形。`solid/WxH` 的宽高分别从 1、2、4、8、16、32、64、128 中选择。

## 树形列表与日期

### 树形列表

![第二页选中笔记](./layout/tree.webp)

~~~java
var file = new TreeList.Entry<>("n", plain("Notes"), "child", List.of());
var folder = new TreeList.Entry<>("f", plain("Files"), "collapse", List.of(file));
var tree = new TreeList<>(List.of(folder), Set.of("f"), "n", 2, 1);
~~~

为每个条目指定唯一 ID。根列表之后的参数依次为展开的 ID 集合、选中项 ID、页码和每页行数。示例在第 2 页显示 Notes。每个可见行预留 14 像素，用 `page()` 和 `pageCount()` 判断能否翻页。

### 日期选择器

![9 月 2 日选中，3 日不可选](./layout/date.webp)

~~~java
var start = LocalDate.of(2024, 9, 1);
var dates = DatePicker.builder(start, d -> "pick=" + d, d -> "browse=" + d)
    .weekStart(DayOfWeek.MONDAY).today(start).selected(start.plusDays(1))
    .min(start).max(start.plusMonths(1)).disabled(Set.of(start.plusDays(2))).build();
~~~

浏览日期与选中日期分开保存。普通对话框一次只显示一周，因此翻页时要保存包含日的完整日期。可选范围包含两端。按业务所用时区传入当天日期。服主可以在 `plugins/UltiTools/messages/<语言>.yml` 中覆盖 `ui.date_picker.today`、`ui.date_picker.next_month` 等文字，再执行 `/ul reload`。

## 表格与进度

### 表格

![已选中的 Oak 行和禁用的 Pine 行](./layout/table.webp)

~~~java
var table = new Table<String>(
    List.of(Table.Column.fixed(plain("Port"), 50), Table.Column.weighted(plain("Trips"), 1)),
    List.of(new Table.Row<>(plain("Oak"), List.of(plain("Oak"), plain("2")), "oak", true),
            new Table.Row<>(plain("Pine"), List.of(plain("Pine"), plain("4")), null, false)),
    plain("Empty"));
~~~

首列固定宽 50 像素，第二列占剩余空间。Oak 已选中且可点击，Pine 没有动作。

### 进度条

![进度条填充四分之一](./layout/progress.webp)

~~~java
Node<String> progress = new ProgressBar<>(0.25);
~~~

传入 0.25 时，进度条显示 25%。

### 步骤条

![付款为当前步骤](./layout/steps.webp)

~~~java
Node<String> steps = new StepBar<>(List.of(plain("Pick"), plain("Pay")), 1);
~~~

步骤从 0 编号，索引 1 对应 Pay。

### 条形图

![两次和四次航行的条形图](./layout/bars.webp)

~~~java
Node<String> bars = new BarChart<>(List.of(
    new BarChart.Bar(plain("Oak"), 2), new BarChart.Bar(plain("Pine"), 4)));
~~~

## 图表

### 折线图

![从 1 上升到 3 的折线](./layout/line.webp)

~~~java
var data = List.of(new Chart.Entry(plain("A"), 1, 0xff0000),
                   new Chart.Entry(plain("B"), 3, 0x0000ff));
Node<String> line = Chart.line(data);
~~~

### 饼图

![红色占四分之一的饼图](./layout/pie.webp)

~~~java
var data = List.of(new Chart.Entry(plain("A"), 1, 0xff0000),
                   new Chart.Entry(plain("B"), 3, 0x0000ff));
Node<String> pie = Chart.pie(data);
~~~

### 环图

![红色占四分之一的环图](./layout/ring.webp)

~~~java
var data = List.of(new Chart.Entry(plain("A"), 1, 0xff0000),
                   new Chart.Entry(plain("B"), 3, 0x0000ff));
Node<String> ring = Chart.ring(data);
~~~

示例中的三种图表分别放在不同页面。折线图最多接受 30 个点，饼图和环图各最多接受 16 项。绘制前可以合并较小的扇区。扇区边界按整度取整，悬停在图例上能查看准确数值。宽度不足或客户端未加载资源包时显示文字数值。
