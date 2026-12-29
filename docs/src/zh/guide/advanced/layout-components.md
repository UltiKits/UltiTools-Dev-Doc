# 组件参考

以下实验性组件自 7.15.0 起提供，后续可能调整。导入方式见[第一个页面](./layout-pages)。每段示例都为视图构建节点。把当前值保存在页面状态中，收到动作后重新构建视图。

## 按钮与控件

普通按钮 `Controls.button(Text name, A action)` 和主按钮 `Controls.primaryButton(Text name, A action)` 都返回 `UiComponent<A>`。要禁用控件，把动作或生成动作的函数设为 `null`。

~~~java
Node<String> actions = grid(2, 4,
    Controls.button(plain("Disabled"), null),
    Controls.primaryButton(plain("Go"), "Go"));
~~~

~~~java
var names = List.of(plain("Home"), plain("Shop"));
var count = plain("Tickets");
Node<String> controls = column(2,
    Controls.tabs(names, 0, i -> "tab" + i),
    Controls.pages(1, 5, i -> "page" + i),
    Controls.stepper(count, 2, 1, 5, i -> "count" + i),
    Controls.quantityBar(count, 2, 1, 5, i -> "count" + i),
    Controls.toggle(plain("Music"), true, v -> "music" + v),
    Controls.checkbox(plain("Gift"), false, v -> "gift" + v),
    Controls.radio(names, 1, i -> "destination" + i));
~~~

这七行使用 `FULL`。选项卡和单选项从 0 编号，单选项还可以用 −1 表示未选择。页码从 1 开始，超出范围时自动调整到最近的有效页，至少有一页。已选项和越界的增减操作不产生动作。无效的选项索引或超出上下限的数量会引发 `IllegalArgumentException`。

分页文字使用 `ui.page`、`ui.previous_page` 和 `ui.next_page`。宽度不足时按钮改用 `<` 和 `>`。要单独修改页面会话的文字，可向页面的 `labels` 方法传入 `UiPage.Labels.DEFAULT.withLeave(plain("Exit")).withNext(plain("More"))`。

## 卡片、菜单与提示

~~~java
var day = SelectCard.of(plain("Day"), "Day").selected(true);
var night = SelectCard.of(plain("Night"), "Night");
var vip = SelectCard.<String>of(plain("VIP"), null).hint(plain("Needs rank"));
var menu = PopupMenu.builder(plain("Day"), List.of(day, night, vip))
    .open(true).openAction("Drop").dismiss(plain("Close"), "Close").build();
Node<String> help = new Tooltip<>(plain("Help"), plain("Pick one"), text(plain("Help")));
Node<String> port = SelectCard.of(plain("Lake"), "Lake")
    .leading(text(plain("1"))).trailing(text(plain("Open")));
~~~

根据状态设置 `open`。收到 Drop 时展开，收到 Close 或选中选项时收起，选中后更新显示名称。省略号按钮使用 `trigger(PopupMenu.Trigger.MORE)`。横排里的下拉菜单用 `Node.fill` 包裹。菜单内边距共 4 像素，每项高 16，项间距 2，每行详情另加 9。两侧节点较高时还要增加高度。普通对话框直接列出展开的选项和关闭操作。位置限制见[弹层排版](./layout-guide)。

卡片先为 `leading` 和 `trailing` 两侧的节点分配所需宽度。嵌套的点击区优先响应，即使它只用于显示悬停提示，也会阻止该区域触发卡片动作。

## 文字与像素图

同一行标签可以使用多种颜色和粗体，其他格式会被忽略。悬停可以查看被截短的完整文字。以下示例还需导入 `net.kyori.adventure.text.Component` 和 `net.kyori.adventure.text.format.TextColor`, `net.kyori.adventure.text.format.TextDecoration`。

~~~java
var words = Component.text("Blue ", TextColor.color(0x2165bf))
    .append(Component.text("Orange", TextColor.color(0xf48923), TextDecoration.BOLD));
Node<String> label = text(com.ultikits.ultitools.text.Text.literal(words));
var art = new PixelArt<String>(new int[][]{{0xff0000}}, 8, plain("Red square"));
var tile = new Sprite<String>("solid/8x16", 8, 16, 0x2165bf);
~~~

向 `PixelArt` 依次传入从上到下的 RGB 行、每格边长和替代文字。最多使用 32 × 32 格，合并后不超过 513 个矩形。`solid/WxH` 的宽高分别从 1、2、4、8、16、32、64、128 中选择。

## 树形列表与日期

~~~java
var file = new TreeList.Entry<>("n", plain("Notes"), "child", List.of());
var folder = new TreeList.Entry<>("f", plain("Files"), "collapse", List.of(file));
var tree = new TreeList<>(List.of(folder), Set.of("f"), "n", 2, 1);
~~~

为每个条目指定唯一 ID。根列表之后的参数依次为展开的 ID 集合、选中项 ID、页码和每页行数。示例在第 2 页显示 Notes。每个可见行预留 14 像素，用 `page()` 和 `pageCount()` 判断能否翻页。

~~~java
var start = LocalDate.of(2024, 9, 1);
var dates = DatePicker.builder(start, d -> "pick=" + d, d -> "browse=" + d)
    .weekStart(DayOfWeek.MONDAY).today(start).selected(start.plusDays(1))
    .min(start).max(start.plusMonths(1)).disabled(Set.of(start.plusDays(2))).build();
~~~

浏览日期与选中日期分开保存。普通对话框一次只显示一周，因此翻页时要保存包含日的完整日期。可选范围包含两端。按业务所用时区传入当天日期。服主可以在 `plugins/UltiTools/messages/<语言>.yml` 中覆盖 `ui.date_picker.today`、`ui.date_picker.next_month` 等文字，再执行 `/ul reload`。

## 表格与进度

~~~java
var table = new Table<String>(
    List.of(Table.Column.fixed(plain("Port"), 50), Table.Column.weighted(plain("Trips"), 1)),
    List.of(new Table.Row<>(plain("Oak"), List.of(plain("Oak"), plain("2")), "oak", true),
            new Table.Row<>(plain("Pine"), List.of(plain("Pine"), plain("4")), null, false)),
    plain("Empty"));
Node<String> trips = column(3, table, new ProgressBar<>(0.25),
    new StepBar<>(List.of(plain("Pick"), plain("Pay")), 1),
    new BarChart<>(List.of(new BarChart.Bar(plain("Oak"), 2), new BarChart.Bar(plain("Pine"), 4))));
~~~

首列固定宽 50 像素，第二列占剩余空间。Oak 已选中且可点击，Pine 没有动作。进度条显示 25%，步骤索引 1 对应 Pay。

## 图表

~~~java
var data = List.of(new Chart.Entry(plain("A"), 1, 0xff0000),
                   new Chart.Entry(plain("B"), 3, 0x0000ff));
Node<String> line = Chart.line(data);
Node<String> pie = Chart.pie(data);
Node<String> ring = Chart.ring(data);
~~~

示例中的三种图表分别放在不同页面。折线图最多接受 30 个点，饼图和环图各最多接受 16 项。绘制前可以合并较小的扇区。扇区边界按整度取整，悬停在图例上能查看准确数值。宽度不足或客户端未加载资源包时显示文字数值。
