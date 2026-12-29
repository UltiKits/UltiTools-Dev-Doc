# 表单页

以下接口后续可能调整。从 7.15.0 起，实验性 `FormPage` 可以在同一页组合原版字段和自定义控件。按[页面示例](./layout-pages)导入类型。下面的整屏表单在提交时检查数量。

~~~java
var note = TextInput.builder("note", plain("Note")).build();
var qty = SliderInput.builder("quantity", plain("Quantity"), 1, 10).step(1).initial(1).build();
var notify = ToggleInput.of("notify", plain("Notify"), false);
var color = ChoiceInput.of("color", plain("Color"), List.of(
    ChoiceOption.of("Red", plain("Red")), ChoiceOption.of("Blue", plain("Blue"))), "Red");
var form = Form.builder(plain("Delivery")).input(note).input(notify).input(qty).input(color)
    .check(qty, v -> v <= 5, plain("Too many")).submit(plain("Submit")).build();
var page = FormPage.of(form, r -> "submit=" + r.get(note) + "," + r.get(notify)
    + "," + r.get(qty).intValue() + "," + r.get(color))
    .appearance(Layout.Appearance.FULL).header(text(plain("Delivery")), 9).build();
~~~

在 7.15.0 中，整屏表单（`FULL`）的输入框、滑块、开关、选择框和页脚的两个按钮都保留原版外观。要自定义字段标签、颜色、宽度、圆角或字段和按钮的外观节点，请使用默认的面板外观（`PANEL`）。

## 面板字段

把加入 `Form` 的同一个字段对象传给样式方法。下图展示四种字段。图后的代码只用其中两种，让玩家编辑备注和数量，再点加号。

![备注为空，数量为 3，礼物已开启，选中橡木，下方是确认按钮](./layout/form.webp)

~~~java
var note = TextInput.builder("note", plain("Note")).build();
var qty = SliderInput.builder("quantity", plain("Quantity"), 0, 100).step(1).initial(1).build();
var form = Form.builder(plain("Order")).input(note).input(qty).submit(plain("Save")).build();
var page = FormPage.of(form, r -> "save=" + r.get(note) + "," + r.get(qty).intValue())
    .label(note, plain("Delivery note")).width(note, 194).radius(note, 4)
    .background(note, 0xeef4ff).border(note, 0x2165bf).textColor(0x132238)
    .width(qty, 110).track(qty, 0x253957).thumbColor(0xffffff)
    .below("add", Node.button(plain("+"), "add")).build();
~~~

| 字段 | 面板设置 |
|---|---|
| `TextInput` | 支持单行和多行。`width` 为 106、194（默认）或 282。`radius` 为 0 到 8。`background`、`border` 设置底色和边框，`textColor` 设置全页输入字色。 |
| `SliderInput` | `width` 为 110（默认）、178 或 266。`track` 设置轨道颜色，`thumbColor` 设置全页手柄颜色。 |
| `ToggleInput` | `render` 分别接收 `false` 和 `true`，返回对应外观。 |
| `ChoiceInput` | `render` 按选项顺序接收各选项的值，返回对应外观。 |

两个资源包都加载后，滑块轨道（`track`）、输入框底色（`background`）和边框（`border`）都显示指定颜色。只加载主包时，半透明着色会让颜色偏暗。加宽滑块的实时数值仍为白字，请选用足够深的轨道颜色。

![确认按钮上方是空白备注输入框](./layout/input.webp)

![数量滑块的值为 3](./layout/slider.webp)

![礼物开关已开启，下方是确认按钮](./layout/switch.webp)

![左右箭头之间选中橡木](./layout/option.webp)

面板支持多行文本框，如果文本框的 `maxLines` 大于 1，构建整屏表单时会抛出 `IllegalArgumentException`。用 `TextInput.Builder.maxLines` 设置行数上限。上限为 2 至 3 行时，输入区高 38 像素，可完整显示 3 行。上限为 4 行或更多时，输入区高 56 像素，可完整显示 5 行。第 4 或第 6 个显示行可能只露出一部分，需要手动滚动才能看全。

加上标签后，两种字段分别占 51 和 69 像素。若还要留出与下一行之间的 10 像素间距，分别按 61 和 79 像素计算。

![公告输入框中显示三行文字](./layout/multiline.webp)

无论输入框多宽，自动折行都不会清空已有文字。退回原来的普通表单时，多行框保留面板上的宽度。手动换行使行数超过上限时，提交后会提示修改并保留输入，详见[长文本](./ui-service#long-text)。

四种字段都可用 `label` 替换面板标签。保留原表单中的说明，供普通对话框使用。开关和选择框每个外观占 278 × 20。提交按钮的自定义外观 `submitFace` 可见区域为 108 × 15，高度超过 15 时排版会报错。退出按钮的 `leaveFace` 占 108 × 20。外观节点内不能再放动作。输入字色和手柄颜色需要[着色器小包](./layout-settings)。

~~~java
var notify = ToggleInput.of("notify", plain("Notify"), false);
var color = ChoiceInput.of("color", plain("Color"), List.of(
    ChoiceOption.of("Red", plain("Red")), ChoiceOption.of("Blue", plain("Blue"))), "Red");
var form = Form.builder(plain("Options")).input(notify).input(color).submit(plain("Save")).build();
var page = FormPage.of(form, r -> r.get(color) + ":" + r.get(notify))
    .render(notify, on -> Node.text(plain(on ? "Notify: yes" : "Notify: no")))
    .render(color, value -> Node.text(plain("Color: " + value)))
    .submitFace(Node.box(Style.builder().width(108).height(15).radius(4).fill(0x2165bf).build(),
        new Align<>(Alignment.CENTER, Alignment.CENTER,
            new Label<>(plain("Save"), FontSize.BODY, 0xffffff, false, Overflow.WRAP))))
    .leaveFace(Node.box(Style.builder().width(108).height(20).radius(0).fill(0x374151).build(),
        new Align<>(Alignment.CENTER, Alignment.CENTER,
            new Label<>(plain("Cancel"), FontSize.BODY, 0xffffff, false, Overflow.WRAP))))
    .build();
~~~

## 草稿与下方按钮

直接把 `Node.button(...)` 传给 `below`，按钮会铺满 278 × 20 的直角格，文字居中。自定义外观也要画满整格。面板外的退出按钮和附加按钮下面有不透明的原版按钮，建议设置 `radius(0)`，以免四角露出浅色底。面板内的提交按钮可以用圆角。

![数量加一（1），备注保留你好](./layout/add.webp)

使用 `below` 后构建整屏表单会抛出 `IllegalArgumentException`。每个节点对应提交按钮下方的一个原版按钮，只能有一个动作，键必须非空且唯一。上例中的加号会发出 `"add"`，具体操作由页面处理。点击时会带回字段值，只有提交才执行校验。把 `Form` 保存在页面状态中，重绘时复用同一个实例以保留草稿和排队的点击。连续点击同一操作还要保持键和位置不变。最多可有 64 次点击等待处理。编辑另一条记录时新建 `Form`，即使复用了字段对象也一样。普通表单没有这些按钮，必要时提供备用页。

## 空间与标签

没有页眉和校验规则时，面板可放 3 个带标签的单行文本框、4 个开关、4 个滑块或 4 个选择框。整屏 `FULL` 可放 5 个开关，其余数量相同。各项单独计算。混排时单行文本框高 33，滑块、选择框和面板开关高 20，整屏开关高 17，行间距 10。为页眉和错误消息留出空间，超高时构建失败。较小的窗口可能需要滚动。

面板上的每个开关高 20 像素。放入 5 个开关，或放入 2 个单行文本框、1 个滑块和 1 个开关，都会超高，构建表单页时报错。

请在服务器端翻译标签。面板标签保留颜色和粗体，提交按钮在字段后面，退出按钮在页脚。整屏标签使用常规字重，两个按钮都在页脚。标签截短时，在面板上悬停退出按钮，在整屏上悬停提交按钮，即可查看全文。

![配送面板中备注为你好，通知关闭，数量为 1，选中红色](./layout/delivery.webp)

## 提交与重试

绘制的表单页不显示 `body`、`status` 和 `summary`。普通表单不显示绘制的页眉和其中的导航。请在两种视图里都写明必要说明。调用 `allowDiscardOnNavigation()` 可允许换页并丢弃尚未提交的修改。

在首个示例中，数量填 6 后提交，页面显示 Too many 并保留输入。自定义备用页只用于首次显示。校验失败后如果无法绘制，框架会打开原表单，带上错误信息和已提交的值。

![数量超限后保留你好、已开启通知、数量 8 和蓝色](./layout/error.webp)

## 进程内测试

使用实验性[测试包](./testing)时，对首个示例中已打开的表单调用 `dialogs.submit(player, Map.of("note", "Oak", "notify", false, "quantity", 6.0, "color", "Red"))`。每个键都要提供对应类型的值，选择框传选项值。检查错误后把数量改为 5.0 再提交，注意换页后的 300 毫秒保护时间。

要检查排版，可用 `TestLayout.scope(page, locale, resolve)` 创建绘制上下文，翻译函数的类型是 `Function<Text, Component>`。再调用 `TestLayout.record(page, scope)` 检查绘制结果。表单提交需要另行模拟。

## 原版客户端限制

- 原版输入框负责打字，字体、字号和光标形状固定。它不逐键回传内容，无法边打边校验、自动联想或给密码打码。把提示放在标签上，提交时校验，固定选项用选择框。请勿在表单里收集密码。
- 原版滑块负责拖动，数值字体、颜色和已填充部分不能单独设置，也不能在拖动中更新其他组件。加宽后实时数值固定为白字，请配深色轨道。需要联动时可用点选式 `Controls.quantityBar`。
- 原版滑块约有 `(宽度 − 8) × 界面倍率 + 1` 个停靠位置。选项更多时，鼠标和方向键都可能跳过目标值。步长应整除跨度，且不小于 `跨度 ÷ (宽度 − 8)`。宽 110、范围 0 到 100 时，100 ÷ 102 约为 0.98，可用步长 1。需要更多精确值时，改用文本框并在提交时检查数字。
- 原版不能逐个指定输入框字色和滑块手柄色。在面板上，框架通过着色器为整页选取最接近的预设，输入字色 8 种，滑块手柄色 4 种。这些档位由框架选定。请给同页字段配上对比清晰的底色。
- 合成控件每次点击都经过服务器，网络延迟高时反馈较慢。连续调值可用原版滑块。面板上要保留输入，请用字段下方的 `below` 按钮。原版只在点击时发回当时的值，重绘后保留这些文字和滑块位置，之后补打的字会丢失。等页面更新后再点输入框或按 Tab 继续，长文本会滚到末尾。
- 原版对话框没有上传文件的控件，可让玩家选择服务器已有的资源。

## 第一版的已知限制

- 第一版的面板只支持预设宽度，文本框可选 106、194、282，滑块可选 110、178、266。
- 框架只提供预设的动画和悬停提示，不能任意设置悬停效果、动画或透明度。可用提示文字、实色和显式的选中状态表示变化。
