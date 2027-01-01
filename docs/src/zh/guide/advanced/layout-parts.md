# 部件与限制

本页是[整页界面](./layout-pages)的查表页：部件的名字、大小和数量的上限。写法见[组件](./layout-components)和[自定义组件](./layout-custom)。

## 部件 {#parts}

`style` 和 `render` 的第一个参数是下面的名字。「`items`」一列写明 `items` 排列的是什么，没有的组件调用 `items` 会抛出 `IllegalArgumentException`。

| 组件 | 枚举 | 部件 | `items` |
|---|---|---|---|
| `Card` | `CardPart` | BODY, TITLE, DESCRIPTION, CONTENT, FOOTER | 没有 |
| `Badge` | `BadgePart` | BODY, LABEL | 没有 |
| `Separator` | `SeparatorPart` | LINE, LABEL | 没有 |
| `Alert` | `AlertPart` | BODY, ICON, TITLE, DESCRIPTION, ACTION | 没有 |
| `EmptyState` | `EmptyStatePart` | BODY, ICON, TITLE, DESCRIPTION, ACTION | 没有 |
| `Accordion` | `AccordionPart` | HEADER, MARKER, LABEL, CONTENT | 每一节 |
| `ButtonGroup` | `ButtonGroupPart` | BUTTON, LABEL | 按钮 |
| `button` | `ButtonPart` | BODY, LABEL | 没有 |
| `tabs` | `TabPart` | BODY, LABEL, EMPTY | 选项卡 |
| `pages` | `PagePart` | PREVIOUS, COUNTER, NEXT | 没有 |
| `stepper` | `StepperPart` | LABEL, DECREASE, VALUE, INCREASE | 没有 |
| `quantityBar` | `QuantityPart` | LABEL, CELL, NUMBER, TRACK | 格子 |
| `toggle` | `TogglePart` | TRACK, THUMB, LABEL | 没有 |
| `checkbox` | `CheckboxPart` | MARK, LABEL | 没有 |
| `radio` | `RadioPart` | BODY, MARK, LABEL, EMPTY | 选项 |
| `SelectCard` | `SelectCardPart` | CARD, LEADING, LABEL, DETAIL, TRAILING | 卡片，只有 `list` 可用 |
| `PopupMenu` | `PopupMenuPart` | TRIGGER, LABEL, MARKER, PANEL, OPTION, EMPTY | 菜单项 |
| `Tooltip` | `TooltipPart` | CONTENT | 没有 |
| `TreeList` | `TreeListPart` | ROW, SELECTION, EXPANDER, LABEL | 显示的行 |
| `DatePicker` | `DatePickerPart` | PREVIOUS, TITLE, NEXT, WEEKDAY, DAY | 日期 |
| `Table` | `TablePart` | HEADER, ROW, CELL, EMPTY | 数据行 |
| `ProgressBar` | `ProgressBarPart` | TRACK, FILL, EMPTY | 没有 |
| `StepBar` | `StepBarPart` | TRACK, LABEL, STEP, EMPTY | 步骤 |
| `BarChart` | `BarChartPart` | LABEL, VALUE, TRACK, BAR, EMPTY | 条目 |
| `Chart` | `ChartPart` | PLOT, LEGEND, MARKER, LABEL, EMPTY | 图例 |
| `Spinner` | `SpinnerPart` | INDICATOR | 没有 |
| `Skeleton` | `SkeletonPart` | SHIMMER | 没有 |
| [表单](./layout-forms) | `FormPart` | LABEL, INPUT, TRACK, THUMB, TOGGLE, CHOICE, SUBMIT | 没有 |
| 页面 | `LayoutPart` | TITLE, LEAVE, PLATE | 没有 |

- `state` 都有 `selected()`、`enabled()`、`clickable()` 和 `index()`。`index()` 从 0 开始，不在列表里时是 -1。
- 开关用 `state.on()`。表格另有 `state.column()`，页面标题用 `LayoutPart.State` 的 `title()`。
- 按钮的 `state.tone()` 是它的用途。给危险按钮单独设置样式时用它判断，不要用 `index()`，因为「是」和「否」的先后会变。
- 单张 `SelectCard` 没有写详情时，也没有 `DETAIL` 这个部分，设置它会报错。在列表上设置时，没有这个部分的卡片会跳过。
- `THUMB`（表单）和 `PLATE` 只能用 `style`。
- 单元格用 `table.items(TablePart.CELL, ...)` 排列，星期用 `picker.items(DatePickerPart.WEEKDAY, ...)`。
- 折线的粗细用 `Chart.lineWidth`，环图的内径用 `Chart.innerDiameter`。

### 标记的颜色 {#marks}

标记是 `CheckboxPart.MARK`、`RadioPart.MARK`、`TreeListPart.SELECTION`、`TreeListPart.EXPANDER` 和 `AccordionPart.MARKER`。

| 设置 | 改变什么 |
|---|---|
| `textColor` | 对勾、圆点、竖条或箭头 |
| `border` | 外框 |
| `fill` | 底色 |
| `textAlign` | 有多余宽度时的左右位置，`START` 或 `END` |

- 标记会跟着 `RadioPart.BODY`、`TreeListPart.ROW`、`AccordionPart.HEADER` 的文字颜色变化，不跟着 `LABEL` 变化。
- `bold` 和 `fontSize` 对标记没有效果。

## 页面大小 {#page-size}

| 内容 | 上限 | 超过以后 |
|---|---|---|
| 页面高度 | 148 像素，`noTitle()` 时 162 | 显示普通对话框 |
| 表单页到最后一个字段的高度 | 540 像素，其中页头 162 | 显示普通对话框 |
| 整页界面的数据 | 256 KiB，超过 160 KiB 时警告一次 | 显示普通对话框 |
| 表单页的数据 | 512 KiB | 显示普通对话框 |
| 一段文字 | 65,535 字节 | 对话框不显示 |

数据的大小主要由文字、悬停提示、图形和选项决定。例如 32 个带提示的单选就可能超过 256 KiB。超过时，日志里写明大小和模块或插件的名字。直接用 `ui.show(player, form)` 显示的表单只在 `FINE` 级别记录。

把选项分到几页，或者减少提示和图形，可以减小页面。

## 连续点击的条件 {#clicks}

换页后的 0.3 秒内，只有同时满足下面的条件，点击才有效：

- 动作立即完成，没有等待。
- 按钮有键，键在一页里唯一，前后两页相同。
- 按钮的位置和大小没有变。
- 两页的行数相同，或者两页都没有输入框，并且都不超过 13 行。一行高 9 像素。

表单页的附加按钮最多排队 64 次点击，每个 tick 处理一次。动作需要等待时，排队的点击会丢掉。

## 表单的尺寸 {#forms}

| 内容 | 高度（像素） |
|---|---|
| 标题 | 14 |
| 页头里的每行文字 | 8，文字之间隔 2 |
| 错误提示的位置 | 至少 16。表单有检查规则，或有多行输入框时预留 |
| 开关、滑块、单选 | 20 |
| 单行输入框 | 33，包括名称 |
| 2 到 3 行的输入框 | 51 |
| 4 行以上的输入框 | 69 |
| 字段之间，页头和第一个字段之间 | 10 |

页头的高度向上取到 9 的倍数，至少 18。

| 部件 | 宽 × 高 |
|---|---|
| 开关、单选 | 278 × 20 |
| 提交按钮 | 108 × 15 |
| 离开按钮 | 108 × 20 |
| 附加按钮 | 278 × 15 |

- 输入框的宽度只能是 106、194 或 282，滑块是 110、178 或 266。
- 输入文字只能用 8 种颜色，滑块手柄 4 种，框架选最接近的一种。
- 表单页没有 `footer`，也不能淡入。说明写在 `header` 里，操作用 `below`。
- 宽滑块开始时，数值可能和手柄重叠。

## 图形的尺寸 {#shapes}

| 图形 | 范围（像素） |
|---|---|
| 矩形、折线 | 宽 1 到 288，高 1 到 162 |
| 折线的粗细 | 1 到 162，至少两个点 |
| 对勾、箭头 | 边长 4 到 162。箭头每次转 90 度 |
| 圆、圆环、扇形 | 直径 1 到 162 |
| 圆环的内径 | 0 到外径减 1 |
| 角度 | 起点 0 到 359，扫过 1 到 360 |
| 旋转的圆环 `spinner` | 边长 8 到 162 |
| 占位横条 `shimmer` | 宽 8 到 288，高 8 到 162 |

超出范围时抛出异常，里面写明允许的范围。没有控件包时，`spinner` 总是按 8 × 8 显示，占用的位置不变。

## 图片的上限 {#images}

| 内容 | 上限 |
|---|---|
| 图片数量 | 32 张 |
| 页面里的图片 | 288 × 162 |
| 背景图 | 1024 × 1024 |
| 所有图片的像素 | 450,000 |
| 一张 PNG，生成的 ZIP | 各 2,000,000 字节 |
| 所有 PNG | 4,000,000 字节 |

文件名不含扩展名，最长 48 个字符，只能有小写字母、数字、`_` 和 `-`。图片还会被切成小块，块数太多时也会失败，日志里有具体的数字。

## 空数据和越界的值 {#empty}

没有数据时，条形图、步骤条、菜单、选项卡和单选显示 `EMPTY` 部件，默认是一条短横线。进度是 `NaN` 或无穷大时也这样。

![选项卡、单选组、步骤条和柱状图都没有数据，各显示一条短横线](./layout/empty.webp)

| 情况 | 结果 |
|---|---|
| 日期、进度、步骤、步进器、数量条的值超出范围 | 取最近的有效值 |
| 图表里有无效的数值，柱形和扇形是负数 | 按 0 处理。折线可以是负数 |
| 数量条的范围太大 | 换成步进器，只保留 `LABEL` 的样式，键的后缀变成 `DECREASE` 和 `INCREASE` |
| 步骤条、条形图、折线图放不下 | 改为列表，没有图形部件 |
| 8 像素图标和文字行没有对齐 | 最多偏 4 像素。调整间距，或改用 16 像素图标 |

## 页面上的固定文字 {#labels}

「上一页」「下一页」和「离开」这些文字来自框架的消息目录。只改自己的页面时，用 `labels`：

```java
page.labels(UiPage.Labels.DEFAULT
        .withLeave(plain("Exit"))
        .withNext(plain("More")))
```

服主可以修改全服的文字，见[消息与语言](../essentials/messages)。
