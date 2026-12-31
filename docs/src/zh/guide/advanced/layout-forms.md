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
    .appearance(Layout.Appearance.FULL).noTitle().header(text(plain("Delivery")), 9).build();
ui.show(player, page);
~~~

整屏 `FULL` 和默认面板 `PANEL` 共用字段、部件和间距。这里用 `noTitle()` 腾出 14 像素，留给自定义页眉和校验提示。样式按主题、页面、字段的顺序应用，省略字段参数就作用于整页。同一层同一部件的同类回调只保留最后一次注册，请把多项修改写在一起。

如果只需要收集字段值，可直接调用 `ui.show(player, form)`。面板资源包已加载且内容能完整显示时，框架会把说明和字段一起画在面板上。需要自定义页眉、部件或下方按钮时，用 `FormPage`。

## 字段部件

把加入 `Form` 的同一个字段对象传给样式方法。下图展示四种字段。图后的代码只用其中两种，让玩家编辑备注和数量，再点加号。

![备注为空，数量为 3，礼物已开启，选中橡木，下方是确认按钮](./layout/form.webp)

~~~java
var note = TextInput.builder("note", plain("Note")).build();
var qty = SliderInput.builder("quantity", plain("Quantity"), 0, 100).step(1).initial(1).build();
var form = Form.builder(plain("Order")).input(note).input(qty).submit(plain("Save")).build();
var page = FormPage.of(form, r -> "save=" + r.get(note) + "," + r.get(qty).intValue())
    .render(note, FormPart.LABEL, c -> Node.text(plain("Delivery note")))
    .style(note, FormPart.INPUT, (s, st) -> s.width(194).radius(4)
        .fill(0xeef4ff).border(0x2165bf))
    .style(FormPart.INPUT, (s, st) -> s.textColor(0x132238))
    .style(qty, FormPart.TRACK, (s, st) -> s.width(110).fill(0x253957))
    .style(FormPart.THUMB, (s, st) -> s.fill(0xffffff))
    .below("add", Controls.button(plain("+"), "add")
        .style(ButtonPart.BODY, (s, st) -> s.height(15).radius(0)),
        r -> "add=" + r.get(note)).build();
~~~

| 字段 | 部件与设置 |
|---|---|
| `TextInput` | `INPUT` 宽度为 106、194（默认）或 282，统一圆角半径为 0 至 8，`fill` 和 `border` 设置底色与边框。`textColor` 作用于全页输入框。 |
| `SliderInput` | `TRACK` 宽度为 110（默认）、178 或 266。`THUMB` 的填充色作用于全页滑块。 |
| `ToggleInput` | 用 `TOGGLE` 的 `c.state().on()` 区分开、关两种外观。 |
| `ChoiceInput` | `CHOICE` 通过 `c.state().value()` 和从 0 开始的 `index()` 提供各选项的值和序号。 |

两个资源包都加载后，滑块轨道（`TRACK` 的 `fill`）、输入框底色（`INPUT` 的 `fill`）和边框（`border`）都显示指定颜色。只加载主包时，半透明着色会让颜色偏暗。

原版客户端绘制滑块数值和输入文字，不能为单个控件单独设置字色。默认情况下，框架为白色滑块数值选用深色背景，并根据全页输入字色为输入框选择黑色或白色背景。自定义 `FormPart.TRACK` 和 `FormPart.INPUT` 的底色时，请分别检查它们与白色数值、全页共用的输入字色是否有足够的对比度。

![确认按钮上方是空白备注输入框](./layout/input.webp)

![数量滑块的值为 3](./layout/slider.webp)

![确认按钮上方的圆角礼物开关已开启](./layout/switch.webp)

![左右箭头之间选中橡木](./layout/option.webp)

用 `TextInput.Builder.maxLines` 设置行数上限。上限为 2 至 3 行时，输入区高 38 像素，可完整显示 3 行。上限为 4 行或更多时，输入区高 56 像素，可完整显示 5 行。第 4 或第 6 个显示行可能只露出一部分，需要手动滚动才能看全。

加上标签后，两种字段分别占 51 和 69 像素。若还要留出与下一行之间的 10 像素间距，分别按 61 和 79 像素计算。

![预留提示区下方的公告输入框显示三行文字](./layout/multiline.webp)

无论输入框多宽，自动折行都不会清空已有文字。退回原来的普通表单时，多行框保留面板上的宽度。手动换行使行数超过上限时，提交后会提示修改并保留输入，详见[长文本](./ui-service#long-text)。

用 `FormPart.LABEL` 改标签，原表单也要写清字段含义，供文字版使用。对 INPUT 或 TRACK 调用 `render` 可装饰标签，打字和拖动仍由原版处理。开关和选择框的外观占 278 × 20，提交占 108 × 15，退出占 108 × 20。外观节点不能再放动作。输入字色和手柄颜色需要[着色器小包](./layout-settings)。

退出、提交、底板、开关和单选的 `style` 都从默认外观开始修改。例如，只改 `LayoutPart.PLATE` 的边框就能保留原有底色。底板圆角半径只支持 0 至 7 像素，更大的圆角会露出原版按钮的白色焦点框。`LayoutPart` 回调收到 `LayoutPart.State`，调用 `title()` 可读取原页面标题。

直接调用 `ui.show(player, form)` 打开的 `Form` 和 `FormPage` 都支持平滑边缘。加载控件小包后，界面倍率为 1 至 4 时，默认开关、开关行和选项行的边框、输入框圆角及面板外圈都使用平滑边缘。开关行和选项行悬停时只有直边变亮。默认整屏背景仍为直角。为遮住原版焦点框，底板半径设为 5 至 7 像素时，纵向保留设定值，横向最多为 4 像素。

只加载面板包或界面倍率达到 5 时，曲线按像素绘制。在倍率 5 及以上使用控件小包时，自定义底板或表单按钮区圆角的个别行可能横移 1 个屏幕像素。开关和点击区域保持原位。

~~~java
var notify = ToggleInput.of("notify", plain("Notify"), false);
var color = ChoiceInput.of("color", plain("Color"), List.of(
    ChoiceOption.of("Red", plain("Red")), ChoiceOption.of("Blue", plain("Blue"))), "Red");
var form = Form.builder(plain("Options")).input(notify).input(color).submit(plain("Save")).build();
var page = FormPage.of(form, r -> r.get(color) + ":" + r.get(notify))
    .render(notify, FormPart.TOGGLE, c -> Node.text(plain(c.state().on() ? "Yes" : "No")))
    .render(color, FormPart.CHOICE, c -> Node.text(plain("Color: " + c.state().value())))
    .style(LayoutPart.TITLE, (s, state) -> s.bold(true))
    .style(LayoutPart.PLATE, (s, state) -> s.border(0x2165bf).borderWidth(2).radius(4))
    .render(FormPart.SUBMIT, c -> Node.box(Style.builder().width(108).height(15)
        .radius(4).fill(0x2165bf).textColor(0xffffff).build(),
        Node.align(Alignment.CENTER, Alignment.CENTER, Node.text(plain("Save")))))
    .render(LayoutPart.LEAVE, c -> Node.box(Style.builder().width(108).height(20)
        .radius(0).fill(0x374151).textColor(0xffffff).build(),
        Node.align(Alignment.CENTER, Alignment.CENTER, Node.text(plain("Cancel")))))
    .build();
~~~

## 草稿与下方按钮

自 7.16.0 起，敏感字段请用 `TextInput.Builder.sensitive()`。同时设置 `initial(...)` 时，即使初始值为空字符串，调用 `build()` 也会抛出 `IllegalArgumentException`。提交校验和提交结果可以读取输入，草稿动作读到空字符串。重试和重绘时该字段留空。页面提交失败时，框架只记录异常类型和堆栈，省略异常消息，你也应避免将它写入日志、异常和校验提示。

原版输入框不能遮字，看到玩家屏幕的人都能读到输入。点击其他按钮时客户端也可能发送输入。返回时如需放弃全部编辑，请用 `FormPage.Builder.belowDiscarding(key, node)`，只发送动作。这两个接口仍处于实验阶段，后续可能调整。

每个 `below` 按钮都显示在提交按钮下方，可见尺寸为 278 × 15，与提交按钮等高。原版点击区域为 278 × 20。禁用的按钮仍占一行，玩家无法点击。未加载资源包时，禁用的按钮显示为一行文字。

![包裹表单中备注为你好，确认按钮下方是数量加一按钮](./layout/add.webp)

离开按钮在底板外，使用 `radius(0)` 可以遮住下层原版按钮的浅色边角。

每个按钮需要一个唯一的非空白键和一个动作。上例中输入 Oak 后点击加号，页面收到 `"add=Oak"`。省略第三个参数时，页面收到固定动作 `"add"`。如果动作取决于玩家刚填的内容，请用三参数的 `below`，在第三个参数中把点击时的字段值转换成动作。字段值不会是 `null`，文本可以是空串。缺少字段或响应格式无效时，框架不调用转换函数。转换函数必须返回非空动作。只有提交才执行表单校验。

把 `Form` 保存在页面状态中，重绘时复用同一实例以保留普通字段的输入。为每条记录创建单独的 `Form`，即使它们共用字段对象。连点规则见[页面动作](./layout-pages#page-clicks)。

同一个 `Form` 中，框架按行位置和键识别 `below` 按钮，禁用的行也占位。动作当场完成时，保留加号和减号所在的两行，启用或禁用减号就不会影响连点加号。

## 空间与标签

### 框架画布

`Form` 和 `FormPage` 分别检查总高度、页头高度和组件 JSON 大小。表单从顶部到最后一个字段底部最多可用 540 像素。其中页头最多占 162 像素。提交按钮和 `below` 按钮不计入这两项上限。普通组件页的整页上限仍为 162 像素。放大客户端窗口也不会提高这些上限。

从面板顶部算到最后一个字段的底部，就能估算表单需要的高度。

1. 标题占 14 像素（隐藏时为 0），再加上自定义页眉的高度。状态 `status`、摘要 `summary` 和 `body` 中的每一项分别计作一个文字项。折行后每行占 8 像素，相邻文字项之间留 2 像素。有图标时，图标与文字并排，文字部分至少占 8 像素。
2. 如果表单有校验规则，或有多行框满足 `maxLength >= maxLines`，从首次显示起就用提示区代替状态计入高度。提示区取 16 像素与状态折行后高度中的较大值，即使没有状态也算一个文字项。其他表单按状态的实际高度计算，没有状态时不留位置。将整个页头的高度向上取整到 9 的倍数，至少为 18。检查是否超过 162 像素，再在首个字段前留 10 像素。
3. 开关、滑块和选择框各占 20。文本框的标签占 13，输入区按 `maxLines` 计算，单行占 20，2 至 3 行占 38，4 行及以上占 56。相邻字段之间各留 10。

只有标题和校验规则时，页头高 `14 + 16 = 30` 像素，向上取整为 36。首个字段从 `36 + 10 = 46` 开始。加上单行姓名框、开关、滑块和选择框，总高度为 `46 + 33 + 3 × 20 + 3 × 10 = 169` 像素。

有标题、一行状态、一行摘要和校验规则时，状态所在的提示区占 16 像素。页头高 `14 + 16 + 2 + 8 = 40` 像素，向上取整为 45。加上六个 `maxLines` 为 6 的文本框，总高度为 `45 + 6 × (10 + 13 + 56) = 519`，可以绘制。第七个文本框会使总高度达到 598，需要分步填写。

仅按 540 像素的高度上限计算，只有标题、不带校验规则和提示区时，页头高 18 像素，可放 12 个单行文本框或 17 个开关。只有标题和 16 像素的提示区时，页头高 36 像素，可放 11 个单行文本框或 16 个开关。

如果仍把七个文本框放在同一页，未指定备用页时，玩家会看到原版表单。

![原版订单表单底部显示字段 6 和字段 7，下方是保存和取消按钮](./layout/long-native.webp)

### 组件 JSON 大小

每张表单的组件 JSON 最多为 512 KiB。提交按钮和 `below` 按钮不占用上述高度，但会和绘制内容、提示、选项及字段当前值一起计入数据量。即使高度合适，选项或按钮过多也可能超限。玩家输入较长的文字后，原本能打开的表单也可能在重画时超限。

下表只加载面板包，使用默认底板和短标签，不带校验规则。自定义样式或更长的文字会改变实际大小。

| 表单内容 | 组件 JSON（约） |
|---|---:|
| 12 个单行文本框，另加 4 个 `below` 按钮 | 251 KiB |
| 10 个单选框，每个 10 项 | 288 KiB |
| 17 个单选框，每个 5 项 | 277 KiB |
| 17 个单选框，每个 10 项 | 455 KiB |

将最后一种表单的每个单选框增加到 12 个短选项时，高度仍为 528 像素，但数据量可能超过 512 KiB，触发回退。同时加载两个包时，平滑底板占用的数据量较少，直接打开同样的 `Form` 可能仍能显示面板。可以分步填写，或减少每一步的选项和按钮。

### 超限与日志

直接打开 `Form` 时，如果平滑绘制的数据量超限或曲线编码失败，框架会用像素图形重绘一次。主题回调可能再次执行，请避免在回调中修改状态。

高度超限或最终数据量超限时，框架改用带原版控件的表单，已指定备用页时优先使用备用页。若总高度和页头高度同时超限，同一条日志会列出两项实测高度及各自的上限。数据量超限时，日志按字节列出实测大小和上限。高度和数据量两类日志各按所有者记录一次，直接显示 `Form` 时使用 `FINE` 级别，`FormPage` 则发出警告。

### 客户端滚动

原版默认窗口的界面高 240 单位，上下各留 33，正文可用 174。下表对比默认面板只有标题和另有 16 像素提示区时的高度，两种表单都没有附加按钮。第一个字段是单行文本框（含标签高 33），其余是开关、滑块或选择框（各高 20）。

| 字段数 | 无提示区时含提交按钮的高度 | 看全提交按钮需滚动的距离 | 有提示区时含提交按钮的高度 | 看全提交按钮需滚动的距离 |
|---:|---:|---:|---:|---:|
| 1 | 99 | 0 | 117 | 0 |
| 2 | 129 | 0 | 147 | 0 |
| 3 | 159 | 0 | 177 | 3 |
| 4 | 189 | 15 | 207 | 33 |

标题和提交按钮连同间距共占 56 像素，有 16 像素提示区时共占 74 像素。默认面板从最后一个字段底部再算上间距和提交按钮，共增加 38 像素。每个 `below` 按钮再增加 22。总高度超过窗口可用高度时，客户端就会滚动。上面的六字段表单共需 `519 + 38 = 557` 像素。可用高度为 174 时，向下滚动 383 像素才能看全提交按钮。

下面两张图展示同一张六字段表单在 1280 × 800 窗口、界面倍率为 3 时的顶部和底部。

![提示区显示就绪，下方是渡轮摘要和订单开头的字段](./layout/long-top.webp)

![滚动到底部后，字段 5 和字段 6 下方显示完整的保存按钮，离开按钮仍在面板外](./layout/long-bottom.webp)

请在服务器端翻译标签。两种外观都保留颜色和粗体。提交按钮在字段下方，标签截短时可悬停页脚的退出按钮查看全文。

![配送面板的提示区为空，下方显示你好、通知关闭、数量 1 和红色](./layout/delivery.webp)

## 提交与重试

面板和普通对话框依次显示状态 `status`、摘要 `summary`、自定义页眉和正文 `body`。面板校验失败时，第一条错误在摘要上方原位替换状态，超出提示区的文字以省略号结尾。字段、提交按钮和附加按钮在表单中的位置不变。

要允许页眉操作在换页时丢弃未提交的输入，请调用 `allowDiscardOnNavigation()`。页眉有操作却未声明时，框架会发出警告并改用备用显示方式。普通对话框中，这些控件显示为文字，提示另起一行。未加载资源包时也遵循这项规则。

在首个示例中，数量填 6 后提交，页面显示 Too many。校验失败后重新打开表单时，已提交的非敏感字段值都会保留，但页面会回到顶部，输入框会失去焦点。请重新选中输入框再修改。首次显示或普通重绘时如果无法绘制，优先使用自定义备用页。校验失败后如果无法绘制，框架会打开原表单，带上错误信息和已提交的值。

![提示区显示数量超限，下方保留你好、已开启通知、数量 8 和蓝色](./layout/error.webp)

## 进程内测试

使用实验性[测试包](./testing)时，对首个示例中已打开的表单调用 `dialogs.submit(player, Map.of("note", "Oak", "notify", false, "quantity", 6.0, "color", "Red"))`。每个键都要提供对应类型的值，选择框传选项值。检查错误后把数量改为 5.0 再提交，注意换页后的 300 毫秒保护时间。

要检查排版，可用 `TestLayout.scope(page, locale, resolve)` 创建绘制上下文，翻译函数的类型是 `Function<Text, Component>`。再调用 `TestLayout.record(page, scope)` 检查绘制结果。表单提交需要另行模拟。预检使用默认导航文字，字段或按钮放不下时会报错。`Shown.body()` 只包含绘制的正文，完整文字见 `dialogs.layout(player).orElseThrow().lines()`。

## 表单限制

滑块加宽到 178 或 266 像素时，初始数值文字可能与手柄重叠。

连续放置多个宽 110 像素的滑块时，部分行的数值框会从 56 像素加宽到 92 像素，以容纳右对齐的长数值。这些行的标签位置固定，旁白可能会把数值念两遍。客户端仍为每个滑块只提交一个数值。

在 Java 版 26.3 的绘制表单中，每个禁用的 `below` 按钮仍占一个不可见的键盘焦点。再按一次 Tab 即可跳过，按回车不会触发操作。

加载面板包后，如果表单使用默认底板和默认提交按钮，且没有通过 `below` 添加按钮，鼠标悬停在提交按钮上或用键盘选中它时，按钮的上、左、右三边会变白，下边仍为黑色。开关行和选项行的四个角保持原色。

如果通过 `below` 添加了按钮、自定义了底板或更改了提交按钮的外观，提交按钮仍可点击，但悬停或用键盘选中时外观没有变化。附加按钮也没有这两种提示。服务器绘制这些按钮时无法获取客户端的悬停状态，只用键盘的玩家看不出选中了哪个按钮。

输入回传、滑块精度和弹层顺序见[原版客户端限制](./layout-pages#vanilla-limits)。页脚、控件宽度和颜色预设见[第一版的已知限制](./layout-pages#framework-limits)。
