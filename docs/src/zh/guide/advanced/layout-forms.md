# 表单页

自 7.15.0 起，`FormPage` 可以在原生表单上方绘制页眉。这项实验性 API 后续可能调整。按[页面示例](./layout-pages)导入类型，在视图中返回 `page`。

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

## 空间与标签

没有页眉和校验规则时，两种外观都能放下 3 个带标签的单行文本框、5 个开关、4 个滑块或 4 个选择框。这些数量分别计算。混排时共用可用高度，文本框每行高 33，开关高 17，其余控件高 20，行间距为 10。还需为页眉和校验信息留出空间。控件放不下时构建失败。

请在服务器端完成标签翻译。原生标签保留颜色，使用常规字重。标签被截短时，将鼠标移到提交按钮上可查看全文。

## 提交与重试

绘制的表单页不显示 `body`、`status` 和 `summary`。普通表单不显示绘制的页眉和其中的导航。请在两种视图里都写明必要说明。只有提交按钮发送字段值。调用 `allowDiscardOnNavigation()` 可允许换页并丢弃尚未提交的修改。

数量填 6 后提交，页面显示 Too many 并保留输入。自定义备用页只用于首次显示。校验失败后如果无法绘制，框架会打开原表单，带上错误信息和已提交的值。

## 进程内测试

使用实验性[测试包](./testing)时，对已打开的表单调用 `dialogs.submit(player, Map.of("note", "Oak", "notify", false, "quantity", 6.0, "color", "Red"))`。每个键都要提供对应类型的值，选择框传选项值。检查错误后把数量改为 5.0 再提交，注意换页后的 300 毫秒保护时间。

要检查排版，可用 `TestLayout.scope(page, locale, resolve)` 创建绘制上下文，翻译函数的类型是 `Function<Text, Component>`。再调用 `TestLayout.record(page, scope)` 检查绘制结果。表单提交需要另行模拟。
