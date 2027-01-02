# 组件 {#组件参考}

本页列出[整页界面](./layout-pages)里现成的组件，每个都有一段示例。把它们放进 `root(...)`，再用[横排、竖排和网格](./layout-guide)组合。

组件只显示你传入的值，不会自己变化。玩家点击以后，把新的值存进状态，页面重新生成，见[第一个页面](./layout-pages#第一个页面)。

## 组件一览 {#lookup}

| 想做什么 | 组件 |
|---|---|
| 组织内容 | [`Card`](#card)、[`Badge`](#badge)、[`Separator`](#separator)、[文字](#文字标签)、[像素图](#像素图)、[图片](./layout-images) |
| 说明情况 | [`Alert`](#alert)、[`EmptyState`](#emptystate)、[`Tooltip`](#悬停提示)、[加载提示](./layout-images#加载提示与淡入) |
| 点击和调整 | [按钮](#按钮)、[开关、步进器等](#controls)、[`ButtonGroup`](#buttongroup) |
| 选择 | [`SelectCard`](#选择卡片)、[`PopupMenu`](#下拉菜单)、[`DatePicker`](#日期选择器) |
| 展开和收起 | [`Accordion`](#accordion)、[`TreeList`](#树形列表) |
| 显示数据 | [`Table`](#表格)、[进度、步骤和条形图](#进度条)、[`Chart`](#图表) |
| 输入文字和数字 | [表单](./layout-forms) |

没有滚动区、边输入边筛选和右键菜单。列表很长时用分页，搜索时让玩家先提交关键词，再显示结果。

## 内容与操作 {#content-actions}

### Card

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#card

![航程卡片分三行显示渡轮、2 号码头和 09:00](./layout/trip-card.webp)

按钮放进 `footer`。空间不够时用 `compact()` <Badge type="info" text="7.16+" />，边距更小。整张卡片都要能点击时，用[选择卡片](#选择卡片)。

### Badge

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#badge

![状态页的渡轮右侧有绿色边框的就绪徽章](./layout/badge.webp)

### Separator

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#separator

![时刻表中，今天居中显示在两条横线之间](./layout/separator.webp)

在横排里用 `Node.fill(...)` 包住它，它才有宽度。竖线用 `Separator.vertical(高度)`。

### Alert

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#alert

![橙色边框内显示发船延误，提示下方是详情按钮](./layout/alert.webp)

### EmptyState

列表为空时，告诉玩家现在可以做什么：

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#empty

![暂无预订和下方的预订航程按钮居中显示](./layout/empty-state.webp)

### Accordion

点击标题展开一节，再点一次收起。状态是已经展开的那些 ID：

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#accordion

![码头一节已展开，标题前的折角箭头向下，下方显示 2 号入口](./layout/accordion-open.webp)

- `GroupItem.of(ID, 文字, 动作)` 的 ID 在一页里不能重复。动作写 `null` 就不能点击。
- 默认只能展开一节。要同时展开几节，先调用 `multiple()`。
- 展开的内容也算在页面高度里。放不下时，整页变成普通对话框。请按全部展开的情况检查。

### ButtonGroup

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#group

![左侧的列表已选中，右侧的网格未选中](./layout/button-group.webp)

可以选几项时，状态是 ID 的集合，用 `views.multiple(已选).toggle(点击的 ID)` 得到新的集合。

## 按钮与控件

### 按钮

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#buttons

![青绿色实底的确认主按钮](./layout/primary.webp)

第三个参数是用途：`PRIMARY`（主要操作）、`SUCCESS`、`WARNING`、`DANGER`（危险操作）、`INFO`。动作写 `null`，按钮就不能点击，这对下面的控件也有效。

### 开关、步进器和选项 {#controls}

最后一个参数把新的值变成动作：

| 控件 | 写法和样子 |
|---|---|
| 选项卡 | `Controls.tabs(names, 0, i -> ...)`<br>![橡木选项卡已选中，右侧为松木](./layout/tabs.webp) |
| 分页 | `Controls.pages(1, 5, page -> ...)`<br>![第 3 页，共 7 页](./layout/pages.webp) |
| 步进器 | `Controls.stepper(label, 2, 1, 5, n -> ...)`<br>![减号和加号之间的数量为 3](./layout/stepper.webp) |
| 数量条 | `Controls.quantityBar(label, 2, 1, 5, n -> ...)`<br>![数量 3，上限 7](./layout/quantity.webp) |
| 开关 | `Controls.toggle(label, true, on -> ...)`<br>![礼物开启](./layout/toggle.webp) |
| 复选框 | `Controls.checkbox(label, false, on -> ...)`<br>![礼物旁的圆角方框中显示对勾](./layout/checkbox.webp) |
| 单选 | `Controls.radio(names, 1, i -> ...)`<br>![橡木旁的圆环内有圆点，表示已选中](./layout/radio.webp) |

- 步进器和数量条的三个数字是当前值、最小值和最大值。
- 选项卡和单选从 0 开始数，写 -1 表示都没有选中。分页从 1 开始数。
- 已经选中的选项和超出范围的加减不能点击。
- 自 v7.19.0 起，没有资源包的玩家看不到走不通的翻页键，例如第一页上的「上一页」。分页条自己写了提示时，翻页键会保留。

## 选择和菜单 {#卡片、菜单与提示}

### 选择卡片

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#select

![橡木和松木](./layout/cards.webp)

`leading` 和 `trailing` 在卡片两侧放内容。里面如果有可以点击的内容或悬停提示，点那里不会选中卡片。

### 下拉菜单

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#menu

![展开橡木和松木](./layout/dropdown.webp)

- 是否展开由你的状态决定。收到 `"open"` 时展开，收到 `"close"` 或选中一项后收起。
- `dismiss` 必须写，否则 `build()` 抛出异常。`openAction` 也要写：不写时，收起的菜单点不开，展开的菜单抛出异常。
- 一页只能有一个展开的菜单，表单页里不能用。
- 省略号按钮：加上 `.trigger(PopupMenu.Trigger.MORE)`。

### 悬停提示

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#tooltip

![悬停礼物显示查看礼物](./layout/tooltip.webp)

提示里只能有文字。

### 日期选择器

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#date

![选中 9 月 2 日](./layout/date.webp)

- 第一个动作是选中日期，第二个是翻页。正在看的日期和选中的日期要分开存。
- 翻页时把收到的日期整个存下来，不要只存月份。普通对话框一次只显示一周。
- `today` 由你传入，请按你的业务使用的时区计算。

## 文字与像素图

### 文字标签

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#text

![同一行的两种颜色和截短的标签](./layout/label.webp)

一行里可以有几种颜色和粗体，其他格式没有效果。`Overflow.ELLIPSIS` 在放不下时显示省略号，悬停可以看到全文。

### 像素图

每个格子是一个颜色，第二个参数是格子的边长：

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#pixels

![橙发绿眼的像素头像](./layout/pixels.webp)

最多 32 × 32 格。图案很复杂时会超过 513 个色块，抛出异常，这时请缩小图案。

从图片读取时，颜色要先转换，直接传入 `getRGB` 的结果会抛出 `IllegalArgumentException`：

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#image-pixels

## 数据 {#表格与进度}

### 树形列表

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#tree

![橡木旁的向下折角箭头表示已展开，松木旁的竖条表示已选中](./layout/tree.webp)

每个条目的 ID 不能重复。`TreeList.of` 的第二个参数是每页的行数，用 `pageCount()` 得到总页数。每行高 14 像素。

### 表格

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#table

![选中橡木，航次 2 和 4](./layout/table.webp)

`fixed` 是固定宽度，`weighted` 按比例分配剩下的宽度。一行的最后两个参数是动作和是否选中。

### 进度、步骤和条形图 {#进度条}

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#progress

![选择、确认、完成三步中，当前为确认](./layout/steps.webp)

`0.25` 显示 25%。步骤从 0 开始数，示例里当前是 Pay。

### 图表

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Components.java#charts

| 图表 | 样子 |
|---|---|
| 折线图 | ![三个点连成的折线先上升再回落](./layout/line.webp){style="min-width:150px"} |
| 饼图 | ![饼图中蓝色占四分之一，其余为绿色](./layout/pie.webp){style="min-width:150px"} |
| 环图 | ![环图中蓝色占四分之一，其余为绿色](./layout/ring.webp){style="min-width:150px"} |

折线图超过 30 个点，饼图和环图超过 16 项时，改为列出数值。请先合并数据。

没有数据时，这些组件显示一条短横线，见[空数据和越界的值](./layout-parts#empty)。

## 旧链接去哪了 {#moved}

从旧链接点进来，页面会自动跳到新的位置。没有自动跳转时，从这里点过去：

| 原来的小节 | 现在的位置 |
|---|---|
| GroupItem | [Accordion](#accordion){#groupitem .moved-anchor} |
| 选项卡 | [开关、步进器和选项](#controls){#选项卡 .moved-anchor} |
| 分页 | [开关、步进器和选项](#controls){#分页 .moved-anchor} |
| 步进器 | [开关、步进器和选项](#controls){#步进器 .moved-anchor} |
| 数量条 | [开关、步进器和选项](#controls){#数量条 .moved-anchor} |
| 开关 | [开关、步进器和选项](#controls){#开关 .moved-anchor} |
| 复选框 | [开关、步进器和选项](#controls){#复选框 .moved-anchor} |
| 单选项 | [开关、步进器和选项](#controls){#单选项 .moved-anchor} |
| 禁用控件 | [按钮](#按钮){#禁用控件 .moved-anchor} |
| 省略号菜单 | [下拉菜单](#下拉菜单){#省略号菜单 .moved-anchor} |
| 物品图标 | [物品图标](./layout-guide#item-icons){#物品图标 .moved-anchor} |
| 树形列表与日期 | [树形列表](#树形列表){#树形列表与日期 .moved-anchor} |
| 步骤条 | [进度、步骤和条形图](#进度条){#步骤条 .moved-anchor} |
| 条形图 | [进度、步骤和条形图](#进度条){#条形图 .moved-anchor} |
| 折线图 | [图表](#图表){#折线图 .moved-anchor} |
| 饼图 | [图表](#图表){#饼图 .moved-anchor} |
| 环图 | [图表](#图表){#环图 .moved-anchor} |
| 空数据与越界值 | [空数据和越界的值](./layout-parts#empty){#空数据与越界值 .moved-anchor} |
| 部件一览 | [部件](./layout-parts#parts){#部件一览 .moved-anchor} |
