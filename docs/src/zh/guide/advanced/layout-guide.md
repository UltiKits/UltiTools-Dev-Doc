---
description: "怎样在整页界面里把内容摆到想要的位置：面板尺寸、自动排版、画布坐标和点击区。尺寸不随玩家的界面缩放变化。"
---

# 页面排版

本页说明怎样把内容摆到想要的位置。下面的尺寸以界面像素为单位，不随玩家的界面缩放变化。第一次写整页界面时，先看[第一个页面](./layout-pages)。

## 面板尺寸

![面板、标题带、卡片网格、翻页栏和预览卡的尺寸](./layout/boxes.webp)

- 内容区宽 288、高 162。标题占去 14，剩下 148。用 `noTitle()` 可以用满 162。
- 面板的宽度不能改。想要更窄，在里面放一个固定宽度的盒子。
- [表单页](./layout-forms)可以滚动，最高 540。

![18 行文字，相邻两排卡片的起点相隔 4 行](./layout/lines.webp)

客户端按行绘制，每行高 9。上下两排的起点相差 9 的倍数时，玩家头像和 8 像素图标才能对齐。图中卡片高 32，间距 4，加起来正好是 4 行。

### 物品图标 {#item-icons}

<Badge type="info" text="7.16+" /> `Node.icon16(UiIcon.item(material))` 显示 16 像素的物品图标，`Node.icon8(...)` 显示 8 像素的。玩家头像用 `UiIcon.head(uuid)`，总是 8 像素。

![浅色和深色面板上的 16 像素物品图标](./layout/items-716.webp)

有些物品没有合适的小图标，会换成别的图，日志里有 `Using substitute sprite`。这时改用 `icon16`。Minecraft 26.4 新增的 28 种物品也没有 16 像素的图标。1.21.9 以前的服务端上，物品图标和玩家头像会省掉。普通对话框不显示图标，请用文字说清楚。

## 自动排版

下面的示例都用这个小方法生成卡片：

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Arrange.java#card

### 横排和竖排 {#横排}

第一个参数是间距：

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Arrange.java#row

![航程面板中返回按钮较窄，预订下一班渡轮按钮较宽](./layout/row-natural.webp)

没有指定宽度时，横排里的内容按自己的大小排列，竖排里的内容占满宽度。要让两个按钮一样宽，用两列的网格。

### 网格

![宽 168 的网格分成等宽两列](./layout/grid.webp)

参数依次是列数、间距和内容。每一列一样宽：

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Arrange.java#grid

### 剩余空间

`Node.fill` 占满剩下的宽度，在竖排里占满剩下的高度：

![右栏宽度固定，左栏占满剩余的 168 像素](./layout/fill.webp)

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Arrange.java#fill

`Node.flexible` 也会分到剩余空间，但是只占内容的大小：

![fill 预留 86 像素，flexible 仅占 24 像素](./layout/flex.webp)

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Arrange.java#flexible

### 等高与逐行对齐

`crossAxis(Alignment.STRETCH)` 让同一排的盒子一样高，已经写了高度的不变。`weight(2)` 让左边占两份。`textAlign` 让每一行文字居中，`maxLines` 限制行数：

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Arrange.java#stretch

### 居中对齐

两个参数分别是水平和垂直方向：

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Arrange.java#center

## 画布坐标

需要自己指定位置时，用 `Canvas`。左上角是原点，x 向右，y 向下：

![正文左上角为原点，x 向右，y 向下](./layout/canvas-coordinates.webp)

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Arrange.java#canvas

放不下时会报错，错误里写明是哪个内容、需要多大、还剩多少。

图形重叠时，把前面的图形放在最后添加，并且它的起点不能比后面的图形高。否则重叠的部分会被盖住，也不报错。

## 点击区与弹层

`Node.target` 让整块区域都可以点击，文字旁边的空白也算：

![绿点在卡片内，红点在间距内](./layout/target.webp)

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Arrange.java#target

`Node.overlay` 在一个内容旁边展开弹层：

![弹层示意，选项遮住下方卡片，外侧是关闭区域](./layout/overlay.webp)

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Arrange.java#overlay

- 优先向下展开，放不下时向上。
- 点击弹层外面，得到最后一个参数，示例里是 `"close"`，不会点中下面的内容。
- 一页只能有一个弹层，表单页里不能用。

做下拉菜单有现成的[组件](./layout-components#下拉菜单)。

## 旧链接去哪了 {#moved}

从旧链接点进来，页面会自动跳到新的位置。没有自动跳转时，从这里点过去：

| 原来的小节 | 现在的位置 |
|---|---|
| 竖排 | [横排和竖排](#横排){#竖排 .moved-anchor} |
