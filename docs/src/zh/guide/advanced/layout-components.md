# 组件参考

以下实验性组件自 7.15.0 起提供，后续可能调整。导入方式见[第一个页面](./layout-pages)。每段示例都为视图构建节点。把当前值保存在页面状态中，收到动作后重新构建视图。 截图展示组件的不同状态，代码示例中的数据和选中项可能与截图不同。

## 组件一览 {#lookup}

下表按 shadcn/ui 的组件名列出对应写法。没有直接对应组件时，最后一列给出替代做法。

| shadcn/ui | 整页组件界面 | 用法 |
|---|---|---|
| Card / Badge / Separator | `Card` / `Badge` / `Separator` | 组合内容、标记状态或分隔章节。 |
| Alert / Empty | `Alert` / `EmptyState` | 说明变化或提供下一步操作。 |
| Accordion / Collapsible | `Accordion` | 只用一节即可单独展开或收起。 |
| Button Group / Toggle Group | `ButtonGroup` | 可只触发动作，也可单选或多选。 |
| Button / Tabs / Pagination | `Controls.button` / `tabs` / `pages` | 根据页面状态重绘。 |
| Checkbox / Switch / Radio Group | `Controls.checkbox` / `toggle` / `radio` | 通过动作更新值。 |
| Input / Textarea / Slider | `TextInput` / `SliderInput` | 用表单文本框的 `maxLines` 指定行数。 |
| Dropdown Menu / Tooltip | `PopupMenu` / `Tooltip` | 打开菜单或显示文字提示。 |
| Table | `Table` | 按行和列排列数据。 |
| Chart | `Chart` / `BarChart` | 绘制折线图、饼图、环图或条形图。 |
| Progress | `ProgressBar` | 显示任务的完成进度。 |
| Skeleton / Spinner | `Skeleton` / `Spinner` | 显示[加载动画](./layout-images)。 |
| Calendar / Date Picker | `DatePicker` | 选择日期。 |
| Select | `ChoiceInput` / `PopupMenu` | 在表单中使用选择框，或通过菜单操作更新选中项。 |
| Scroll Area | 无直接对应 | 列表用分页。长表单可以整体滚动。 |
| Combobox | 无直接对应 | 无法边输入边筛选。提交搜索词后再显示筛选结果。 |
| Input OTP | 无直接对应 | 用一个输入框接收完整验证码，提交时校验。 |
| Input Group | 无直接对应 | 按钮不能紧贴输入框放在同一行，可用 `FormPage.below` 放在字段下方。 |
| Resizable | 无直接对应 | 用按钮切换预设尺寸，不能拖动调整。 |
| Context Menu | 无直接对应 | 用可见的菜单按钮代替右键菜单。 |
| Hover Card | 无直接对应 | 悬停时只显示文字提示，图文详情放入折叠区。 |
| Sheet | 无直接对应 | 用带返回按钮的详情页代替滑入侧栏。 |
| Sonner / Toast | 无直接对应 | 用页内提示代替短暂通知，在下次状态变化时移除。 |

## 内容与操作 {#content-actions}

在第一个页面的导入基础上，另导入 `java.util.List` 和 `java.util.Set`。可调整的部件见[部件一览](#部件一览)。

### Card

自 7.16.0 起，`Card.<String>builder().compact()` 将面板卡片的内边距从 6 像素减至 3 像素，间距从 4 像素减至 2 像素。普通对话框中的文字不变。此选项仍处于实验阶段，后续可能调整。

![上方为普通卡片，下方为紧凑卡片](./layout/cards-716.webp)

用卡片组合标题、说明和相关节点。需要操作时用 `footer` 放入按钮。要让玩家选择整张卡片，请用 `SelectCard`。

~~~java
var trip = Card.<String>builder().title(plain("Ferry"))
    .description(plain("Pier 2")).content(Node.text(plain("09:00"))).build();
~~~

![航程卡片分三行显示渡轮、2 号码头和 09:00](./layout/trip-card.webp)

### Badge

在名称旁显示简短状态。用文字写清状态，方便玩家在看不清颜色时辨认。

~~~java
var ready = Badge.<String>of(plain("Ready"), Tone.SUCCESS);
~~~

![状态页的渡轮右侧有绿色边框的就绪徽章](./layout/badge.webp)

### Separator

用分隔线区分条目组。横排中用 `Node.fill(today)` 给横线分配宽度。竖线用 `Separator.vertical(40)` 指定高度。普通对话框只保留标签。

~~~java
var today = Separator.<String>horizontal(plain("Today"));
~~~

![时刻表中，今天居中显示在两条横线之间](./layout/separator.webp)

### Alert

在页面内保留警告信息，需要时提供查看详情的操作。

~~~java
var delay = Alert.<String>builder(plain("Departure delayed"))
    .tone(Tone.WARNING).action(plain("Details"), "details").build();
~~~

![橙色边框内显示发船延误，提示下方是详情按钮](./layout/alert.webp)

### EmptyState

查询结果为空时，说明当前状态，并提供下一步操作。

~~~java
var empty = EmptyState.<String>builder(plain("No bookings"))
    .action(plain("Book a trip"), "book").build();
~~~

![暂无预订和下方的预订航程按钮居中显示](./layout/empty-state.webp)

### GroupItem

下面两个组件共用 `GroupItem.of(id, label, action)`。请使用唯一的非空白 ID。点击键默认取 ID，须在整页唯一。换记录或换操作时用 `key` 换键。详见[连续点击](./layout-pages#page-clicks)。动作传 `null` 可禁用该项。两例都用 ID 作为动作。

### Accordion

详情默认收起。页面保存展开的 ID 集合。点击标题后，先用当前集合恢复展开状态，再把 `toggle(id)` 返回的新集合交给页面重绘。再次点击会收起该节。默认最多展开一节，要同时展开多节，在 `expanded` 前调用 `multiple()`。

~~~java
var pier = GroupItem.of("pier", plain("Pier"), "pier");
var section = Accordion.Section.of(pier, Node.text(plain("Gate 2")));
var faq = Accordion.of(List.of(section));
UiPage.of(Set.<String>of()).<String>view(open ->
    Layout.<String>builder(plain("Boarding")).root(faq.expanded(open)).build())
    .on((open, id) -> UiPage.next(faq.expanded(open).toggle(id)))
    .show(ui, player);
~~~

加载面板包后，标题前的折角箭头在收起时向右，展开时向下。文字版对话框用 `+` 标记收起的标题，用 `-` 标记展开的标题。展开的内容也计入整页 162 像素的上限。允许同时展开多节时，请检查全部展开后的高度，否则整页可能退回文字版。

![码头一节已收起，标题前的折角箭头向右](./layout/accordion-closed.webp)

![码头一节已展开，标题前的折角箭头向下，下方显示 2 号入口](./layout/accordion-open.webp)

### ButtonGroup

将相关操作排列在同一行。默认只发送动作。单选时，页面保存点击的 ID，重绘时传给 `single`，再次点击仍选中。多选时保存 ID 集合，点击后返回 `UiPage.next(views.multiple(ids).toggle(clicked))`。

~~~java
var list = GroupItem.of("list", plain("List"), "list");
var grid = GroupItem.of("grid", plain("Grid"), "grid");
var views = ButtonGroup.of(List.of(list, grid));
UiPage.of("list").<String>view(id ->
    Layout.<String>builder(plain("View")).root(views.single(id)).build())
    .on((current, clicked) -> UiPage.next(clicked))
    .show(ui, player);
~~~

文字版对话框中，单选用 `(*)` 和 `( )` 分别标记已选和未选，多选用 `[x]` 和 `[ ]`。普通操作按钮没有选择标记。

![左侧的列表已选中，右侧的网格未选中](./layout/button-group.webp)

## 按钮与控件

### 按钮

横排中的组件默认按内容取宽，竖排中则占满可用宽度。`row(4, yes, no)` 在两个按钮之间留 4 像素。要平分剩余宽度，使用 `row(4, Node.fill(yes), Node.fill(no))`，也可以用两列网格 `grid(2, 4, yes, no)`。

![白底确认按钮](./layout/button.webp)

![青绿色实底的确认主按钮](./layout/primary.webp)

~~~java
Node<String> actions = grid(2, 4,
    Controls.button(plain("Disabled"), null),
    Controls.button(plain("Go"), "Go", Tone.PRIMARY));
~~~

`Controls.button` 省略语气时使用 `Tone.DEFAULT`。主要操作用 `PRIMARY`，成功用 `SUCCESS`，提醒用 `WARNING`，破坏性操作用 `DANGER`，信息提示用 `INFO`。按钮文字也要说明操作含义。要禁用控件，把动作或生成动作的函数设为 `null`。

禁用控件后，通过回调嵌入的按钮也不能点击。选择卡片两侧的 `leading` 和 `trailing` 是独立操作，卡片本身禁用时仍可使用。

![禁用状态下选中首页，票数为 2，音乐开关已开启，单选组选中商店](./layout/disabled.webp)

### 选项卡

![橡木选项卡已选中，右侧为松木](./layout/tabs.webp)

~~~java
var names = List.of(plain("Home"), plain("Shop"));
Node<String> control = Controls.tabs(names, 0, i -> "tab" + i);
~~~

### 分页

![第 3 页，共 7 页](./layout/pages.webp)

~~~java
Node<String> control = Controls.pages(1, 5, i -> "page" + i);
~~~

分页文字使用 `ui.page`、`ui.previous_page` 和 `ui.next_page`。宽度不足时按钮改用 `<` 和 `>`。要单独修改页面会话的文字，可向页面的 `labels` 方法传入 `UiPage.Labels.DEFAULT.withLeave(plain("Exit")).withNext(plain("More"))`。

### 步进器

![减号和加号之间的数量为 3](./layout/stepper.webp)

~~~java
var count = plain("Tickets");
Node<String> control = Controls.stepper(count, 2, 1, 5, i -> "count" + i);
~~~

### 数量条

![数量 3，上限 7](./layout/quantity.webp)

~~~java
var count = plain("Tickets");
Node<String> control = Controls.quantityBar(count, 2, 1, 5, i -> "count" + i);
~~~

### 开关

![礼物开启](./layout/toggle.webp)

~~~java
Node<String> control = Controls.toggle(plain("Music"), true, v -> "music" + v);
~~~

### 复选框

![礼物旁的圆角方框中显示对勾](./layout/checkbox.webp)

~~~java
Node<String> control = Controls.checkbox(plain("Gift"), false, v -> "gift" + v);
~~~

### 单选项

![橡木旁的圆环内有圆点，表示已选中](./layout/radio.webp)

加载面板包后，复选框用圆角方框和对勾表示选中，单选项用圆环和圆点。文字版保留本地化的选项状态。参见[标记样式](./layout-custom#selection-marks)。

~~~java
var names = List.of(plain("Home"), plain("Shop"));
Node<String> control = Controls.radio(names, 1, i -> "destination" + i);
~~~

同时显示这七个控件时，使用间距为 2 的竖排，将外观设为 `FULL` 并调用 `noTitle()`。选项卡和单选项从 0 编号，索引越界（包括 −1）表示未选择。页码从 1 开始，超出范围时自动调整到最近的有效页，至少有一页。已选项和越界的增减操作不产生动作。

### 禁用控件

禁用后，当前选项卡仍保留实底，方便玩家辨认当前页。

~~~java
var names = List.of(plain("Home"), plain("Shop"));
var count = plain("Tickets");
var page = Layout.<String>builder(plain("Disabled"))
    .appearance(Layout.Appearance.FULL).noTitle()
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

![橡木和两次航行](./layout/card.webp)

~~~java
Node<String> ports = SelectCard.list(List.of(
    SelectCard.of(plain("Lake"), "Lake"),
    SelectCard.of(plain("Bay"), "Bay"),
    SelectCard.of(plain("Sea"), "Sea")));
~~~

![橡木和松木](./layout/cards.webp)

卡片先为 `leading` 和 `trailing` 两侧的节点分配所需宽度。嵌套的点击区优先响应，即使它只用于显示悬停提示，也会阻止该区域触发卡片动作。

统一设置卡片列表的样式时，每张卡片会跳过自己没有的部件。单独设置一张卡片时，指定未声明的部件会报错。例如，先添加详情文字，再设置这张卡片的 `SelectCardPart.DETAIL`。

~~~java
Node<String> port = SelectCard.of(plain("Lake"), "Lake")
    .leading(text(plain("1"))).trailing(text(plain("Open")));
~~~

### 下拉菜单

![展开橡木和松木](./layout/dropdown.webp)

~~~java
var day = SelectCard.of(plain("Day"), "Day").selected(true);
var night = SelectCard.of(plain("Night"), "Night");
var vip = SelectCard.<String>of(plain("VIP"), null).hint(plain("Needs rank"));
var menu = PopupMenu.builder(plain("Day"), List.of(day, night, vip))
    .open(true).openAction("Drop").dismiss(plain("Close"), "Close").build();
Node<String> dropdown = box(Style.builder().width(105).build(), menu);
~~~

根据状态设置 `open`。收到 Drop 时展开，收到 Close 或选中选项时收起，选中后更新显示名称。省略号按钮使用 `trigger(PopupMenu.Trigger.MORE)`。横排中的下拉菜单默认按内容取宽。菜单内边距共 4 像素，每项高 16，项间距 2，每行详情另加 9。两侧节点较高时还要增加高度。普通对话框直接列出展开的选项和关闭操作。位置限制见[弹层排版](./layout-guide)。

### 省略号菜单

![展开的省略号菜单列出橡木和松木](./layout/menu.webp)

~~~java
var day = SelectCard.of(plain("Day"), "Day");
var night = SelectCard.of(plain("Night"), "Night").selected(true);
var vip = SelectCard.<String>of(plain("VIP"), null).hint(plain("Needs rank"));
var more = PopupMenu.builder(plain("More"), List.of(day, night, vip))
    .trigger(PopupMenu.Trigger.MORE).open(true).openAction("More")
    .dismiss(plain("Close"), "Close").build();
~~~

![省略号菜单已展开，夜晚已选中，白天可选，VIP 已禁用](./layout/more.webp)

### 悬停提示

![悬停礼物显示查看礼物](./layout/tooltip.webp)

~~~java
Node<String> help = Tooltip.of(plain("Help"), plain("Pick one"), text(plain("Help")));
~~~

## 文字与像素图

### 文字标签

![蓝色的航次和橙色的 12](./layout/text.webp)

![同一行的两种颜色和截短的标签](./layout/label.webp)

~~~java
var words = Component.text("Blue ", TextColor.color(0x2165bf))
    .append(Component.text("Orange", TextColor.color(0xf48923), TextDecoration.BOLD));
Node<String> label = text(com.ultikits.ultitools.text.Text.literal(words));
Node<String> labels = column(4, label,
    text(plain("星港 • 龘 • かな • Привет • café")),
    box(Style.builder().width(64).build(),
        Node.<String>text(plain("Monday Tuesday Wednesday Thursday"))
            .overflow(Overflow.ELLIPSIS)));
~~~

同一行标签可以使用多种颜色和粗体，其他格式会被忽略。悬停可以查看被截短的完整文字。以下示例还需导入 `net.kyori.adventure.text.Component`、`net.kyori.adventure.text.format.TextColor`、`net.kyori.adventure.text.format.TextDecoration`。

### 像素图

![橙发绿眼的像素头像](./layout/pixels.webp)

![画布中的红色方块](./layout/pixel.webp)

~~~java
var art = new PixelArt<String>(new int[][]{{0xff0000}}, 8, plain("Red square"));
Node<String> canvas = Canvas.<String>builder(32, 32)
    .at(0, 0, box(Style.builder().width(32).height(32).fill(0xffffff).build(),
        Node.space(0, 0)))
    .at(4, 4, art).build();
Node<String> tile = Shape.rectangle().width(8).height(16).fill(0x2165bf).build();
~~~

向 `PixelArt` 依次传入从上到下的各行、每格边长和替代文字。可见格使用 24 位 RGB，透出背景的格子用 `PixelArt.TRANSPARENT`。网格最大为 32 × 32 格。图中有透明格时，框架只绘制连续的可见色块，复杂图案可能更早达到合并后 513 个矩形的上限。可以缩小网格或把同色格排在一起。

导入由透明和不透明像素组成的图片时，先转换 `BufferedImage.getRGB(x, y)` 返回的 ARGB 值。直接传入不透明白色的原始值 `-1` 会抛出 `IllegalArgumentException`。下面的写法把白色保留为 `0xffffff`，将所有透明度通道非零的像素视为不透明。

~~~java
var image = new java.awt.image.BufferedImage(2, 1, java.awt.image.BufferedImage.TYPE_INT_ARGB);
image.setRGB(1, 0, 0xffffffff);
int[][] cells = new int[1][2];
for (int x = 0; x < 2; x++) {
    int argb = image.getRGB(x, 0);
    cells[0][x] = (argb >>> 24) == 0 ? PixelArt.TRANSPARENT : argb & 0xffffff;
}
var art = new PixelArt<String>(cells, 8, plain("White square on the right"));
~~~

### 物品图标

![16 像素下界之星](./layout/icon.webp)

## 树形列表与日期

### 树形列表

![橡木旁的向下折角箭头表示已展开，松木旁的竖条表示已选中](./layout/tree.webp)

树节点收起时折角箭头向右，展开时向下，选中行旁显示竖条。文字版用 `+` 表示收起，用 `-` 表示展开。默认情况下，每行在缩进后、标签前预留 14 像素，叶节点也一样。窄列中的标签可能更早截短，悬停可查看全名。

~~~java
var file = TreeList.Entry.of("n", plain("Notes"), "child", List.of());
var folder = TreeList.Entry.of("f", plain("Files"), "collapse", List.of(file));
var tree = TreeList.of(List.of(folder), 1).expanded(Set.of("f")).selected("n").page(2);
~~~

为每个条目指定唯一 ID。`TreeList.of` 的第二个参数是每页行数，`expanded`、`selected` 和 `page` 分别设置展开的 ID 集合、选中项和页码。示例在第 2 页显示 Notes。每个可见行预留 14 像素，用 `page()` 和 `pageCount()` 判断能否翻页。

### 日期选择器

![选中 9 月 2 日](./layout/date.webp)

~~~java
var start = LocalDate.of(2024, 9, 1);
var dates = DatePicker.builder(start, d -> "pick=" + d, d -> "browse=" + d)
    .weekStart(DayOfWeek.MONDAY).today(start).selected(start.plusDays(1))
    .min(start).max(start.plusMonths(1)).disabled(Set.of(start.plusDays(2))).build();
~~~

浏览日期与选中日期分开保存。普通对话框一次只显示一周，因此翻页时要保存包含日的完整日期。可选范围包含两端。按业务所用时区传入当天日期。服主可以在 `plugins/UltiTools/messages/<语言>.yml` 中覆盖 `ui.date_picker.today`、`ui.date_picker.next_month` 等文字，再执行 `/ul reload`。

## 表格与进度

### 表格

![选中橡木，航次 2 和 4](./layout/table.webp)

~~~java
var table = Table.<String>of(
    List.of(Table.Column.fixed(plain("Port"), 50), Table.Column.weighted(plain("Trips"), 1)),
    List.of(Table.Row.of(plain("Oak"), List.of(plain("Oak"), plain("2")), "oak", true),
            Table.Row.of(plain("Pine"), List.of(plain("Pine"), plain("4")), null, false)),
    plain("Empty"));
~~~

首列固定宽 50 像素，第二列占剩余空间。Oak 已选中且可点击，Pine 没有动作。

### 进度条

![进度条已填充 65%](./layout/progress.webp)

~~~java
Node<String> progress = ProgressBar.of(0.25);
~~~

传入 0.25 时，进度条显示 25%。

### 步骤条

![选择、确认、完成三步中，当前为确认](./layout/steps.webp)

~~~java
Node<String> steps = StepBar.of(List.of(plain("Pick"), plain("Pay")), 1);
~~~

步骤从 0 编号，索引 1 对应 Pay。

### 条形图

![条形图，航次 2 和 6](./layout/bars.webp)

~~~java
Node<String> bars = BarChart.of(List.of(
    BarChart.Bar.of(plain("Oak"), 2), BarChart.Bar.of(plain("Pine"), 4)));
~~~

## 图表

### 折线图

![三个点连成的折线先上升再回落](./layout/line.webp)

图中从左到右的数值依次为 2、6、4。

~~~java
var data = List.of(Chart.Entry.of(plain("A"), 1, 0xff0000),
                   Chart.Entry.of(plain("B"), 3, 0x0000ff));
Node<String> line = Chart.line(data);
~~~

加载着色器小包后，如果折线过密，超出平滑绘制的计算量或数据大小上限，框架会改用像素方式重绘整页。

### 饼图

![蓝色四分之一，其余绿色](./layout/pie.webp)

~~~java
var data = List.of(Chart.Entry.of(plain("A"), 1, 0xff0000),
                   Chart.Entry.of(plain("B"), 3, 0x0000ff));
Node<String> pie = Chart.pie(data);
~~~

### 环图

![蓝色四分之一，其余绿色](./layout/ring.webp)

~~~java
var data = List.of(Chart.Entry.of(plain("A"), 1, 0xff0000),
                   Chart.Entry.of(plain("B"), 3, 0x0000ff));
Node<String> ring = Chart.ring(data);
~~~

示例中的三种图表分别放在不同页面。折线图超过 30 个点、饼图或环图超过 16 项时，组件改为列出数值。绘制前可以合并较小的扇区。扇区边界按整度取整，悬停在图例上能查看准确数值。宽度不足或客户端未加载资源包时显示文字数值。

## 空数据与越界值

柱状图、步骤条、菜单、选项卡和单选组没有数据时显示 `EMPTY` 部件，默认是短横线（—）。空步骤条的 `current` 为 −1。进度值为 NaN 或无穷大时也显示 `EMPTY`，进度为 0 时仍显示轨道。

![选项卡、单选组、步骤条和柱状图都没有数据，各显示一条短横线](./layout/empty.webp)

日期游标、有限进度、步骤、步进器和数量条的值会调整到最近的有效值。图表将非有限值、负柱值和负扇区值按 0 处理，折线保留负值。空间不足时，选项卡会换行。

`quantityBar` 的范围太大时，框架改用步进器，保留 `key`、`hint` 和 `LABEL` 的样式。两个按钮的键后缀改为 `DECREASE` 和 `INCREASE`。步进器没有对应的 `CELL`、`NUMBER` 或 `TRACK` 部件。

空间不足时，以下组件改用列表显示。

- 步骤条保留 `STEP` 和 `LABEL`，不显示 `TRACK`。
- 柱状图保留 `LABEL` 和 `VALUE`，不显示 `TRACK` 和 `BAR`。
- 折线图保留 `LEGEND` 和 `LABEL`，不显示 `PLOT` 和 `MARKER`。

以下写法仍会报错。

- 必填参数为 `null`，显式指定空键、空树节点 ID 或重复的树节点 ID。
- 每页容量不为正数，上下限颠倒，颜色、尺寸或像素矩阵无效，表格没有列或行与列数不符。
- 固定列或自定义布局放不下，非空菜单缺少打开动作，构建菜单时缺少 `dismiss`，图形属性与类型不匹配。
- 使用未声明的能力或无效部件，回调返回 `null` 或抛出异常。


## 部件一览

下表组件都支持 `style`、`render` 和 `layout`，最后一列列出 `items` 的条目。[部件方法](./layout-custom)保留组件类型。开关的 `ToggleState`、其他控件的 `ControlState` 和数据组件的 `ItemState` 都实现 `PartState`，可读取 `selected()`、`enabled()`、`clickable()` 和 `index()`。序号从 0 开始，不属于集合时为 −1。`ItemState.index()` 表示条目在集合里的位置。表格的列号另用 `column()` 读取。

| 组件 | 枚举 | 部件 | `items` |
|---|---|---|---|
| `Card` | `CardPart` | BODY, TITLE, DESCRIPTION, CONTENT, FOOTER | 不支持 |
| `Badge` | `BadgePart` | BODY, LABEL | 不支持 |
| `Separator` | `SeparatorPart` | LINE, LABEL | 不支持 |
| `Alert` | `AlertPart` | BODY, ICON, TITLE, DESCRIPTION, ACTION | 不支持 |
| `EmptyState` | `EmptyStatePart` | BODY, ICON, TITLE, DESCRIPTION, ACTION | 不支持 |
| `Accordion` | `AccordionPart` | HEADER, MARKER, LABEL, CONTENT | 章节 |
| `ButtonGroup` | `ButtonGroupPart` | BUTTON, LABEL | 按钮 |
| `button` | `ButtonPart` | BODY, LABEL | 不支持 |
| `tabs` | `TabPart` | BODY, LABEL, EMPTY | 选项卡 |
| `pages` | `PagePart` | PREVIOUS, COUNTER, NEXT | 不支持 |
| `stepper` | `StepperPart` | LABEL, DECREASE, VALUE, INCREASE | 不支持 |
| `quantityBar` | `QuantityPart` | LABEL, CELL, NUMBER, TRACK | 格子 |
| `toggle` | `TogglePart` | TRACK, THUMB, LABEL | 不支持 |
| `checkbox` | `CheckboxPart` | MARK, LABEL | 不支持 |
| `radio` | `RadioPart` | BODY, MARK, LABEL, EMPTY | 选项 |
| `SelectCard` | `SelectCardPart` | CARD, LEADING, LABEL, DETAIL, TRAILING | 仅 list 的卡片 |
| `PopupMenu` | `PopupMenuPart` | TRIGGER, LABEL, MARKER, PANEL, OPTION, EMPTY | 菜单项 |
| `Tooltip` | `TooltipPart` | CONTENT | 不支持 |
| `TreeList` | `TreeListPart` | ROW, SELECTION, EXPANDER, LABEL | 可见行 |
| `DatePicker` | `DatePickerPart` | PREVIOUS, TITLE, NEXT, WEEKDAY, DAY | 日期 |
| `Table` | `TablePart` | HEADER, ROW, CELL, EMPTY | 数据行 |
| `ProgressBar` | `ProgressBarPart` | TRACK, FILL, EMPTY | 不支持 |
| `StepBar` | `StepBarPart` | TRACK, LABEL, STEP, EMPTY | 步骤 |
| `BarChart` | `BarChartPart` | LABEL, VALUE, TRACK, BAR, EMPTY | 条目 |
| `Chart` | `ChartPart` | PLOT, LEGEND, MARKER, LABEL, EMPTY | 图例项 |
| `Spinner` | `SpinnerPart` | INDICATOR | 不支持 |
| `Skeleton` | `SkeletonPart` | SHIMMER | 不支持 |

`items` 用在没有重复项的组件上会抛出 `IllegalArgumentException`。部件名列出所有状态的并集，例如未设置详情时不能用 `get` 读取 `SelectCardPart.DETAIL`。`Canvas`、`PixelArt`、`Shape` 和图片直接通过构造参数或构建器配置。需要边框或点击区时，在外层添加 `Node.box` 或 `Node.target`。

先定制每张 `SelectCard`，再把列表传给 `PopupMenu.builder`。用 `table.items(TablePart.CELL, …)` 排列单元格，用 `picker.items(DatePickerPart.WEEKDAY, …)` 排列星期标签。用 `Chart.lineWidth` 设置线宽，`Chart.innerDiameter` 设置环图内径。

[表单页](./layout-forms)的 `FormPart` 包括 LABEL、INPUT、TRACK、THUMB、TOGGLE、CHOICE、SUBMIT，状态为 `FormPart.State`。`LayoutPart` 包括 TITLE、LEAVE、PLATE，状态为 `LayoutPart.State`，可用 `title()` 读取页面标题。两组都支持 `style` 和 `render`，其中 THUMB 和 PLATE 只支持 `style`。
