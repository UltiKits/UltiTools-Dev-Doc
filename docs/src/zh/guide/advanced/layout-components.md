# 组件参考

以下实验性组件自 7.15.0 起提供，后续可能调整。导入方式见[第一个页面](./layout-pages)。每段示例都为视图构建节点。把当前值保存在页面状态中，收到动作后重新构建视图。 截图展示组件的不同状态，代码示例中的数据和选中项可能与截图不同。

## 按钮与控件

### 按钮

![白底确认按钮](./layout/button.webp)

![青绿色实底的确认主按钮](./layout/primary.webp)

~~~java
Node<String> actions = grid(2, 4,
    Controls.button(plain("Disabled"), null),
    Controls.primaryButton(plain("Go"), "Go"));
~~~

普通按钮 `Controls.button(Text name, A action)` 和主按钮 `Controls.primaryButton(Text name, A action)` 都返回 `PartComponent<A, ButtonPart, ControlState>`。要禁用控件，把动作或生成动作的函数设为 `null`。

禁用控件后，通过回调嵌入的按钮也不能点击。选择卡片两侧的 `leading` 和 `trailing` 是独立操作，卡片本身禁用时仍可使用。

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

![勾选礼物](./layout/checkbox.webp)

~~~java
Node<String> control = Controls.checkbox(plain("Gift"), false, v -> "gift" + v);
~~~

### 单选项

![选中橡木](./layout/radio.webp)

~~~java
var names = List.of(plain("Home"), plain("Shop"));
Node<String> control = Controls.radio(names, 1, i -> "destination" + i);
~~~

同时显示这七个控件时，使用间距为 2 的竖排，将外观设为 `FULL`。选项卡和单选项从 0 编号，单选项还可以用 −1 表示未选择。页码从 1 开始，超出范围时自动调整到最近的有效页，至少有一页。已选项和越界的增减操作不产生动作。无效的选项索引或超出上下限的数量会引发 `IllegalArgumentException`。

### 禁用控件

![禁用的选项卡、分页按钮、步进器、点选滑条和开关](./layout/disabled.webp)

禁用后，当前选项卡仍保留实底，方便玩家辨认当前页。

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

![橡木和两次航行](./layout/card.webp)

~~~java
Node<String> ports = SelectCard.list(List.of(
    SelectCard.of(plain("Lake"), "Lake"),
    SelectCard.of(plain("Bay"), "Bay"),
    SelectCard.of(plain("Sea"), "Sea")));
~~~

![橡木和松木](./layout/cards.webp)

卡片先为 `leading` 和 `trailing` 两侧的节点分配所需宽度。嵌套的点击区优先响应，即使它只用于显示悬停提示，也会阻止该区域触发卡片动作。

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

根据状态设置 `open`。收到 Drop 时展开，收到 Close 或选中选项时收起，选中后更新显示名称。省略号按钮使用 `trigger(PopupMenu.Trigger.MORE)`。横排里的下拉菜单用 `Node.fill` 包裹。菜单内边距共 4 像素，每项高 16，项间距 2，每行详情另加 9。两侧节点较高时还要增加高度。普通对话框直接列出展开的选项和关闭操作。位置限制见[弹层排版](./layout-guide)。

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
Node<String> help = new Tooltip<>(plain("Help"), plain("Pick one"), text(plain("Help")));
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
        new Label<>(plain("Monday Tuesday Wednesday Thursday"),
            FontSize.BODY, null, false, Overflow.ELLIPSIS)));
~~~

同一行标签可以使用多种颜色和粗体，其他格式会被忽略。悬停可以查看被截短的完整文字。以下示例还需导入 `net.kyori.adventure.text.Component`、`net.kyori.adventure.text.format.TextColor`、`net.kyori.adventure.text.format.TextDecoration`。

### 像素图

![橙发绿眼的像素头像](./layout/pixels.webp)

![画布中的红色方块](./layout/pixel.webp)

~~~java
var art = new PixelArt<String>(new int[][]{{0xff0000}}, 8, plain("Red square"));
Node<String> canvas = Canvas.<String>builder(32, 32)
    .at(0, 0, box(Style.builder().width(32).height(32).fill(0xffffff).build(),
        new Space<>(0, 0)))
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

![橡木展开，选中松木](./layout/tree.webp)

~~~java
var file = new TreeList.Entry<>("n", plain("Notes"), "child", List.of());
var folder = new TreeList.Entry<>("f", plain("Files"), "collapse", List.of(file));
var tree = new TreeList<>(List.of(folder), Set.of("f"), "n", 2, 1);
~~~

为每个条目指定唯一 ID。根列表之后的参数依次为展开的 ID 集合、选中项 ID、页码和每页行数。示例在第 2 页显示 Notes。每个可见行预留 14 像素，用 `page()` 和 `pageCount()` 判断能否翻页。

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
var table = new Table<String>(
    List.of(Table.Column.fixed(plain("Port"), 50), Table.Column.weighted(plain("Trips"), 1)),
    List.of(new Table.Row<>(plain("Oak"), List.of(plain("Oak"), plain("2")), "oak", true),
            new Table.Row<>(plain("Pine"), List.of(plain("Pine"), plain("4")), null, false)),
    plain("Empty"));
~~~

首列固定宽 50 像素，第二列占剩余空间。Oak 已选中且可点击，Pine 没有动作。

### 进度条

![进度条已填充 65%](./layout/progress.webp)

~~~java
Node<String> progress = new ProgressBar<>(0.25);
~~~

传入 0.25 时，进度条显示 25%。

### 步骤条

![选择、确认、完成三步中，当前为确认](./layout/steps.webp)

~~~java
Node<String> steps = new StepBar<>(List.of(plain("Pick"), plain("Pay")), 1);
~~~

步骤从 0 编号，索引 1 对应 Pay。

### 条形图

![条形图，航次 2 和 6](./layout/bars.webp)

~~~java
Node<String> bars = new BarChart<>(List.of(
    new BarChart.Bar(plain("Oak"), 2), new BarChart.Bar(plain("Pine"), 4)));
~~~

## 图表

### 折线图

![三个点连成的折线先上升再回落](./layout/line.webp)

图中从左到右的数值依次为 2、6、4。

~~~java
var data = List.of(new Chart.Entry(plain("A"), 1, 0xff0000),
                   new Chart.Entry(plain("B"), 3, 0x0000ff));
Node<String> line = Chart.line(data);
~~~

加载着色器小包后，如果折线过密，超出平滑绘制的计算量或数据大小上限，框架会改用像素方式重绘整页。

### 饼图

![蓝色四分之一，其余绿色](./layout/pie.webp)

~~~java
var data = List.of(new Chart.Entry(plain("A"), 1, 0xff0000),
                   new Chart.Entry(plain("B"), 3, 0x0000ff));
Node<String> pie = Chart.pie(data);
~~~

### 环图

![蓝色四分之一，其余绿色](./layout/ring.webp)

~~~java
var data = List.of(new Chart.Entry(plain("A"), 1, 0xff0000),
                   new Chart.Entry(plain("B"), 3, 0x0000ff));
Node<String> ring = Chart.ring(data);
~~~

示例中的三种图表分别放在不同页面。折线图最多接受 30 个点，饼图和环图各最多接受 16 项。绘制前可以合并较小的扇区。扇区边界按整度取整，悬停在图例上能查看准确数值。宽度不足或客户端未加载资源包时显示文字数值。


## 部件一览

表中各组件都支持 `style`、`render` 和 `layout`，最后一列列出 `items` 收到的条目。请先完成组件自身的配置，再调用[部件方法](./layout-custom)。`TogglePart` 使用 `ToggleState`，其余控件枚举使用 `ControlState`，数据组件的 `Piece` 使用 `ItemState`。

| 组件 | 枚举 | 部件 | `items` |
|---|---|---|---|
| `button / primaryButton` | `ButtonPart` | BODY, LABEL | 不支持 |
| `tabs` | `TabPart` | BODY, LABEL | 选项卡 |
| `pages` | `PagePart` | PREVIOUS, COUNTER, NEXT | 不支持 |
| `stepper` | `StepperPart` | LABEL, DECREASE, VALUE, INCREASE | 不支持 |
| `quantityBar` | `QuantityPart` | LABEL, CELL, NUMBER, TRACK | 格子 |
| `toggle` | `TogglePart` | TRACK, THUMB, LABEL | 不支持 |
| `checkbox` | `CheckboxPart` | MARK, LABEL | 不支持 |
| `radio` | `RadioPart` | BODY, MARK, LABEL | 选项 |
| `SelectCard` | `SelectCard.Piece` | CARD, LEADING, LABEL, DETAIL, TRAILING | 仅 list 的卡片 |
| `PopupMenu` | `PopupMenu.Piece` | TRIGGER, LABEL, MARKER, PANEL, OPTION | 菜单项 |
| `Tooltip` | `Tooltip.Piece` | CONTENT | 不支持 |
| `TreeList` | `TreeList.Piece` | ROW, SELECTION, EXPANDER, LABEL | 可见行 |
| `DatePicker` | `DatePicker.Piece` | PREVIOUS, TITLE, NEXT, WEEKDAY, DAY | 日期 |
| `Table` | `Table.Piece` | HEADER, ROW, CELL, EMPTY | 数据行 |
| `ProgressBar` | `ProgressBar.Piece` | TRACK, FILL | 不支持 |
| `StepBar` | `StepBar.Piece` | TRACK, LABEL, STEP | 步骤 |
| `BarChart` | `BarChart.Piece` | LABEL, VALUE, TRACK, BAR | 条目 |
| `Chart` | `Chart.Piece` | PLOT, LEGEND, MARKER, LABEL, EMPTY | 图例项 |
| `Spinner` | `Spinner.Piece` | INDICATOR | 不支持 |
| `Skeleton` | `Skeleton.Piece` | SHIMMER | 不支持 |

`items` 用在没有重复项的组件上会抛出 `IllegalArgumentException`。部件名列出所有状态的并集，例如未设置详情时不能用 `get` 读取 `SelectCard.Piece.DETAIL`。`Canvas`、`PixelArt`、`Shape` 和图片直接通过构造参数或构建器配置。需要边框或点击区时，在外层添加 `Node.box` 或 `Node.Target`。

用 `PopupMenu.Builder.optionParts` 修改每个选项内的 `SelectCard` 部件，例如文字、详情和选中标记。`Table.columnLayout` 分别排列标题行和各数据行中的单元格，`DatePicker.weekdayLayout` 排列星期标签。用 `Chart.lineWidth` 设置折线宽度，用 `Chart.innerDiameter` 设置环图内径。
