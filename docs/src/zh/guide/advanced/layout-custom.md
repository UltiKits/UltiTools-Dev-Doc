---
description: "修改现成页面组件的样式、主题、内容和排列，或者从头写一个自己的组件。"
---

# 自定义组件 {#组件自定义}

[现成的组件](./layout-components)不合适时，按下面的顺序试，前面的更简单：

| 想改什么 | 用什么 |
|---|---|
| 颜色、大小、圆角 | [`style`](#部件与样式) |
| 整页或所有同类组件的样子 | [主题](#theme) |
| 一个部分里显示的内容 | [`render`](#内容和排列) |
| 各个部分的位置 | [`layout` 和 `items`](#arrange) |
| 都不够用 | [自己写一个组件](#从零实现评分星星) |

## 颜色和样式 {#部件与样式}

每个组件由几个部分组成，每个部分都有名字。例如开关有轨道、手柄和文字：

![开关开启时的 TRACK 轨道、THUMB 手柄和 LABEL 标签，标签距轨道 4 像素](./layout/parts.webp)

用 `style` 修改其中一个部分。`state` 说明它现在的状态：

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Custom.java#style

![音乐已开启，轨道为红色](./layout/part-color.webp)

- 颜色写成 `0xRRGGBB`。
- 先用组件的默认样式，再用主题，最后用组件自己的 `style`。
- 同一个部分写两次 `style`，只有最后一次有效。
- 这些函数会被调用很多次，里面不要修改数据。

所有部分的名字见[部件](./layout-parts#parts)。

### 选项前面的标记 {#selection-marks}

单选的圆点和圆环要分别改颜色，`textColor` 是圆点，`border` 是圆环：

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Custom.java#marks

复选框、树形列表和 `Accordion` 的标记也这样改，规则见[标记的颜色](./layout-parts#marks)。

## 主题 {#theme}

`theme(Theme.LIGHT)` 和 `theme(Theme.DARK)` 选择浅色或深色。整页界面和 `Choice`、`Confirm`、`Notice`、`Form` 都可以设置。没有设置时，按这个顺序决定：

![按顺序取第一个适用的主题，依次为作者指定、同会话上一组件页、服主配置和默认配色](./layout/theme-order.webp)

换了底色，也要一起换文字的颜色，并且在深浅两种主题下看一遍。普通对话框总是原版的颜色。

### 使用服主的颜色 {#server-theme}

<Badge type="info" text="7.16+" /> `Theme.serverOr(Theme.DARK)` 使用服主在[设置](../server/ui-and-items#colors)里写的颜色。服主没有设置时，用括号里的主题。

### 对话框的样式 {#window-theme}

`Choice`、`Confirm` 和 `Notice` 也可以改样式：

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Custom.java#window

![星港核对订单页中扣款和稍后上下排列，返回在页脚](./layout/window-choice.webp)

底板 `LayoutPart.PLATE` 只能用 `style`。没有资源包的玩家看不到这些样式。

## 换掉内容 {#内容和排列}

`render` 决定一个部分里显示什么。`part.content()` 是原来的内容，可以在旁边加东西：

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Custom.java#render

也可以整个换掉。这时原来的样式不再生效，大小和颜色要自己写：

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Custom.java#replace

![开关已开启，旁边显示声音已开](./layout/part-content.webp)

::: warning 新增的按钮要有文字版
没有资源包的玩家看不到你用 `render` 添加的按钮。请用 `plain` 给出文字版，里面包含全部操作。
:::

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Custom.java#plain

### 改变位置 {#arrange}

`layout` 排列一项里的各个部分，`items` 排列所有的项。下面把单选的圆圈放到文字后面，每项占一行：

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Custom.java#arrange

`wrapBody` 保留外层原来的样式。

## 自己写一个组件 {#从零实现评分星星}

实现 `UiComponent`。`build` 返回要显示的内容，`buildPlain` 返回没有资源包时的内容。下面是可以点击的五颗星：

![三颗金星、两颗灰星，星角之间透出面板底色](./layout/rating.webp)

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Stars.java#stars

- `Node.target(名称, 动作, 内容)` 让内容可以点击。名称也会读给使用旁白的玩家。
- `scope.width()` 是最多能用的宽度。五颗星要 151 像素，放不下时会报错。
- 想占满父级的宽度，用 `Style.builder().width(scope.defaultWidth())`。在横排里它是 0，表示按内容决定宽度。
- `scope.theme()` 是当前的主题，用它的颜色可以适应深浅两种主题。

想把组件交给别人用，或者让别人也能改它的颜色和内容，见[发布自己的组件库](./layout-library)。

## 图形 {#图形和动画尺寸}

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Custom.java#shapes

![红色实心圆、蓝绿两个圆环和圆角矩形](./layout/shape.webp)

- 圆环和扇形的角度从正上方开始，顺时针计算。
- 边缘在加载了控件包以后才平滑，否则按像素绘制，很细的弧可能看不到。
- 普通对话框不显示图形，请在 `buildPlain` 里用文字说明。

大小的范围见[图形的尺寸](./layout-parts#shapes)。

## 旧链接去哪了 {#moved}

从旧链接点进来，页面会自动跳到新的位置。没有自动跳转时，从这里点过去：

| 原来的小节 | 现在的位置 |
|---|---|
| 蓝色方块开关 | [自己写一个组件](#从零实现评分星星){#蓝色方块开关 .moved-anchor} |
