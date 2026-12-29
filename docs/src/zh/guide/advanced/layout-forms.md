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
        .style(ButtonPart.BODY, (s, st) -> s.height(20).radius(0))).build();
~~~

| 字段 | 部件与设置 |
|---|---|
| `TextInput` | `INPUT` 宽度为 106、194（默认）或 282，统一圆角半径为 0 至 8，`fill` 和 `border` 设置底色与边框。`textColor` 作用于全页输入框。 |
| `SliderInput` | `TRACK` 宽度为 110（默认）、178 或 266。`THUMB` 的填充色作用于全页滑块。 |
| `ToggleInput` | 用 `TOGGLE` 的 `c.state().on()` 区分开、关两种外观。 |
| `ChoiceInput` | `CHOICE` 通过 `c.state().value()` 和从 0 开始的 `index()` 提供各选项的值和序号。 |

两个资源包都加载后，滑块轨道（`TRACK` 的 `fill`）、输入框底色（`INPUT` 的 `fill`）和边框（`border`）都显示指定颜色。只加载主包时，半透明着色会让颜色偏暗。加宽滑块的实时数值仍为白字，请选用足够深的轨道颜色。

![确认按钮上方是空白备注输入框](./layout/input.webp)

![数量滑块的值为 3](./layout/slider.webp)

![礼物开关已开启，下方是确认按钮](./layout/switch.webp)

![左右箭头之间选中橡木](./layout/option.webp)

用 `TextInput.Builder.maxLines` 设置行数上限。上限为 2 至 3 行时，输入区高 38 像素，可完整显示 3 行。上限为 4 行或更多时，输入区高 56 像素，可完整显示 5 行。第 4 或第 6 个显示行可能只露出一部分，需要手动滚动才能看全。

加上标签后，两种字段分别占 51 和 69 像素。若还要留出与下一行之间的 10 像素间距，分别按 61 和 79 像素计算。

![公告输入框中显示三行文字](./layout/multiline.webp)

无论输入框多宽，自动折行都不会清空已有文字。退回原来的普通表单时，多行框保留面板上的宽度。手动换行使行数超过上限时，提交后会提示修改并保留输入，详见[长文本](./ui-service#long-text)。

用 `FormPart.LABEL` 改标签，原表单也要写清字段含义，供文字版使用。对 INPUT 或 TRACK 调用 `render` 可装饰标签，打字和拖动仍由原版处理。开关和选择框的外观占 278 × 20，提交占 108 × 15，退出占 108 × 20。外观节点不能再放动作。输入字色和手柄颜色需要[着色器小包](./layout-settings)。

退出、提交、底板、开关和单选的 `style` 都从默认外观开始修改。例如，只改 `LayoutPart.PLATE` 的边框就能保留原有底色。底板圆角半径只支持 0 至 7 像素，更大的圆角会露出原版按钮的白色焦点框。`LayoutPart` 回调收到 `LayoutPart.State`，调用 `title()` 可读取原页面标题。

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

每个 `below` 按钮占 278 × 20。自定义外观也要画满整格。面板外的退出按钮和附加按钮下面有不透明的原版按钮，建议设置 `radius(0)`，以免四角露出浅色底。面板内的提交按钮可以用圆角。

每个节点对应提交按钮下方的一个原版按钮，只能有一个动作，键必须非空且唯一。上例中的加号会发出 `"add"`，具体操作由页面处理。点击时会带回字段值，只有提交才执行校验。把 `Form` 保存在页面状态中，重绘时复用同一个实例以保留草稿和排队的点击。连续点击同一操作还要保持键和位置不变。最多可有 64 次点击等待处理。编辑另一条记录时新建 `Form`，即使复用了字段对象也一样。普通表单没有这些按钮，必要时提供备用页。

## 空间与标签

保留默认标题、不加页眉和校验规则时，第一个字段从 y = 28 开始。下表每行按只放一种字段计算。

| 字段 | 高度 | `PANEL` | `FULL` |
|---|---:|---:|---:|
| 单行输入框 | 33 | 3 | 3 |
| 2 至 3 行输入框 | 51 | 2 | 2 |
| 4 行以上输入框（含 4 行） | 69 | 1 | 1 |
| 滑块、开关或选择框 | 20 | 4 | 4 |

字段间留 10 像素。两个单行输入框、一个滑块和一个开关共需 136 像素，超过可用的 134。页眉和校验提示可能进一步减少可用高度。超高时构建失败，小窗口可能需要滚动。

请在服务器端翻译标签。两种外观都保留颜色和粗体。提交按钮在字段下方，标签截短时可悬停页脚的退出按钮查看全文。

![配送面板中备注为你好，通知关闭，数量为 1，选中红色](./layout/delivery.webp)

## 提交与重试

显式构建的 `FormPage` 在绘制时不显示 `body`、`status` 和 `summary`。普通表单不显示绘制的页眉和其中的导航。请在两种视图里都写明必要说明。调用 `allowDiscardOnNavigation()` 可允许换页并丢弃尚未提交的修改。

在首个示例中，数量填 6 后提交，页面显示 Too many 并保留输入。自定义备用页只用于首次显示。校验失败后如果无法绘制，框架会打开原表单，带上错误信息和已提交的值。

![数量超限后保留你好、已开启通知、数量 8 和蓝色](./layout/error.webp)

## 进程内测试

使用实验性[测试包](./testing)时，对首个示例中已打开的表单调用 `dialogs.submit(player, Map.of("note", "Oak", "notify", false, "quantity", 6.0, "color", "Red"))`。每个键都要提供对应类型的值，选择框传选项值。检查错误后把数量改为 5.0 再提交，注意换页后的 300 毫秒保护时间。

要检查排版，可用 `TestLayout.scope(page, locale, resolve)` 创建绘制上下文，翻译函数的类型是 `Function<Text, Component>`。再调用 `TestLayout.record(page, scope)` 检查绘制结果。表单提交需要另行模拟。

## 原版客户端限制

- 原版输入框负责打字，字体、字号和光标形状固定。它不逐键回传内容，无法边打边校验、自动联想或给密码打码。把提示放在标签上，提交时校验，固定选项用选择框。请勿在表单里收集密码。
- 原版滑块负责拖动，数值字体、颜色和已填充部分不能单独设置，也不能在拖动中更新其他组件。加宽后实时数值固定为白字，请配深色轨道。需要联动时可用点选式 `Controls.quantityBar`。
- 原版滑块约有 `(宽度 − 8) × 界面倍率 + 1` 个停靠位置。选项更多时，鼠标和方向键都可能跳过目标值。步长应整除跨度，且不小于 `跨度 ÷ (宽度 − 8)`。宽 110、范围 0 到 100 时，100 ÷ 102 约为 0.98，可用步长 1。需要更多精确值时，改用文本框并在提交时检查数字。
- 原版不能逐个指定输入框字色和滑块手柄色。框架通过着色器为整页选取最接近的预设，输入字色 8 种，滑块手柄色 4 种。这些档位由框架选定。请给同页字段配上对比清晰的底色。
- 合成控件每次点击都经过服务器，网络延迟高时反馈较慢。连续调值可用原版滑块。表单上要保留输入，请用字段下方的 `below` 按钮。原版只在点击时发回当时的值，重绘后保留这些文字和滑块位置，之后补打的字会丢失。等页面更新后再点输入框或按 Tab 继续，长文本会滚到末尾。
- 原版对话框没有上传文件的控件，可让玩家选择服务器已有的资源。

## 第一版的已知限制

- 原版客户端只能在绘制输入控件之前绘制淡入遮罩，因此遮罩盖不住这些控件。请省略 `fadeIn` 或传 `Duration.ZERO`。需要过渡效果时，可先淡入普通组件页，再打开表单。
- 原版把正文全部排在字段前，表单不接受自定义 `footer`。说明放进 `header`，额外操作放进 `below`。
- 框架为每种控件预设三档宽度。文本框可选 106、194、282，滑块可选 110、178、266。需要适配其他宽度时，请调整周围留白。
- 框架只提供预设的动画和悬停提示，不能任意设置悬停效果、动画或透明度。可用提示文字、实色和显式的选中状态表示变化。
- 框架将面板宽度固定为 308 像素。需要更窄的布局时，在内部放定宽盒子。内容太多时可以分页。
