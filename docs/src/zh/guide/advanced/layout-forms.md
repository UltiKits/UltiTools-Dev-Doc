# 表单排版 {#表单页}

`FormPage` 在[表单](./ui/forms)上加页头、附加的按钮和自己的样式。

只需要收集几项内容时，直接用 `ui.show(player, form)`。加载了资源包的玩家会看到面板样式，不需要本页的写法。

## 保留已填内容的附加按钮 {#draft}

下面的表单多了一个「加一箱」按钮。点击它以后，玩家已经写好的备注还在：

<<< @/../examples/src/main/java/com/ultikits/docs/layout/OrderForm.java#page

![包裹表单中备注为你好，确认按钮下方是数量加一按钮](./layout/add.webp)

- `FormPage.of(form, ...)` 的第二个参数把提交的内容变成一个动作。
- `header(内容, 高度)` 在字段上方放自己的内容。
- `below(键, 按钮)` 在提交按钮下方加一个按钮。键在这一页里不能重复。
- 附加的按钮不检查表单，只有提交才检查。
- 附加的按钮要用到已填的内容时，加第三个参数：`.below("add", button, answer -> ...)`。

::: danger 重新创建表单会清空内容
把 `Form` 存进状态，每次都用同一个对象。在 `view` 里重新创建 `Form`，玩家填的内容就没有了，也不报错。换到另一条记录时，再创建新的。
:::

需要连点的附加按钮保持在原来的位置。暂时不能用的按钮把动作写成 `null`，不要去掉它。

想让按钮丢弃已填的内容，用 `belowDiscarding(键, 按钮)` <Badge type="info" text="7.16+" />。页头里有可以点击的内容时，要调用 `allowDiscardOnNavigation()`，说明你知道点击它会丢掉已填的内容，否则整页改用备用的显示方式。

密码这类内容用 `sensitive()`，见[密码和敏感内容](./ui/forms#sensitive)。附加按钮读到的是空字符串。

## 样式 {#字段部件}

表单由下面几个部分组成，每个部分都有名字：

![表单页从上到下是页头、字段名称、字段、提交和附加按钮，离开按钮在面板外面。右侧标出每个部分的名字。](./layout/form-parts.svg)

`style` 改颜色和大小，`render` 换掉显示的内容。写上字段就只改这一个，不写就改整页：

<<< @/../examples/src/main/java/com/ultikits/docs/layout/OrderForm.java#style

![备注为空，数量为 3，礼物已开启，选中橡木，下方是确认按钮](./layout/form.webp)

| 字段 | 可以改什么 |
|---|---|
| `TextInput` | `INPUT` 的宽度（106、194、282）、圆角（0 到 8）、底色和边框 |
| `SliderInput` | `TRACK` 的宽度（110、178、266）和底色 |
| `ToggleInput` | `TOGGLE`，用 `part.state().on()` 判断开关 |
| `ChoiceInput` | `CHOICE`，用 `part.state().value()` 得到选项的值 |

- 输入框的文字颜色和滑块手柄的颜色是整页共用的，不能单独设置。滑块的数值总是白色，底色请用深色。
- 同一个部分的同一种设置写两次，只有最后一次有效。
- 提交、开关、选项的外观里不能再放可以点击的内容。
- 整块底板 `LayoutPart.PLATE` 只能用 `style`，圆角 0 到 7。

滑块手柄、按钮尺寸和其他数字见[表单的尺寸](./layout-parts#forms)。

## 放不下的表单 {#空间与标签}

带一个标题时，大约可以放 12 个单行输入框，或者 17 个开关。放不下时，玩家看到的是普通对话框，功能不受影响，`FormPage` 会在日志里写一条警告。内容多时，分成几步更好填写，见[连续页面](./ui/pages)。

默认大小的窗口里，三个字段以内不用滚动就能看到提交按钮。

## 检查没有通过时 {#提交与重试}

第一条错误显示在页头的位置，已填的内容保留，字段和按钮不移动：

![提示区显示数量超限，下方保留你好、已开启通知、数量 8 和蓝色](./layout/error.webp)

客户端会回到页面顶部，玩家要重新点一下输入框。

## 键盘操作 {#表单限制}

加了附加按钮，或者改了提交按钮和底板的样式以后，用键盘选中提交按钮时外观不变。只用键盘的玩家看不出选中了哪个按钮。

## 在测试里填写表单 {#进程内测试}

用[测试包](./testing)的 `TestDialogs` 提交，每个字段都要给一个值。换页后等 300 毫秒再操作：

```java
dialogs.clickKey(player, "add", Map.of("note", "Oak")); // 点击附加按钮
time.advance(Duration.ofSeconds(1));
dialogs.submit(player, Map.of("note", "Oak"));
```

只想检查能不能放下，用 `TestLayout.record(page, TestLayout.scope(page, locale, resolve))`。字段或按钮放不下时会报错。

## 旧链接去哪了 {#moved}

从旧链接点进来，页面会自动跳到新的位置。没有自动跳转时，从这里点过去：

| 原来的小节 | 现在的位置 |
|---|---|
| 草稿与下方按钮 | [保留已填内容的附加按钮](#draft){#草稿与下方按钮 .moved-anchor} |
| 框架画布 | [表单的尺寸](./layout-parts#forms){#框架画布 .moved-anchor} |
| 组件 JSON 大小 | [页面大小](./layout-parts#page-size){#组件-json-大小 .moved-anchor} |
| 超限与日志 | [页面大小](./layout-parts#page-size){#超限与日志 .moved-anchor} |
| 客户端滚动 | [放不下的表单](#空间与标签){#客户端滚动 .moved-anchor} |
