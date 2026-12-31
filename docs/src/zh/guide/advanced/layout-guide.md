# 页面排版

[整页组件界面](./layout-pages)自 7.15.0 起提供，仍处于实验阶段，后续可能调整。下图的尺寸以界面像素为单位。调整界面缩放比例后，每个单位对应的屏幕像素数会变化。

## 面板尺寸

以下尺寸图以收藏页为例，标出各区域的边界和间距。

![面板、标题带、卡片网格、翻页栏和预览卡的尺寸](./layout/boxes.webp)

框架将面板宽度定为 308 像素（含边距），这是框架的选择。普通页面的 `PANEL` 和 `FULL` 内容区都是 288 × 162。标题高 10，下方留空 4，正文和页脚共用余下的 148，两者之间另留 4。调用 `noTitle()` 可用满 162 像素，文字版仍有标题。需要较窄的布局时，在页内放一个定宽盒子。

[表单页](./layout-forms)可以滚动显示最多 540 像素的内容，包括页头和字段。

![18 行文字，相邻两排卡片的起点相隔 4 行](./layout/lines.webp)

客户端按 18 行绘制，每行高 9。卡片高 32，加上间距 4，下一排正好下移 4 行。使用玩家头像和 8 像素图标时，让相邻两排起点之间的距离为 9 的倍数，图标的位置就能对齐。支持 16 像素规格的静态物品图标无需这样调整。

### 物品图标 {#item-icons}

自 v7.15.2 起，如果物品没有同名的平面贴图，面板会先查找模型使用的贴图，例如时钟的第一帧或熔炉的正面。使用这些贴图时不会发出警告。空气仍留空。

自 7.16.0 起，`Node.icon16(UiIcon.item(material))` 显示完整的 16 像素图标，`Node.icon8(UiIcon.item(material))` 使用 8 像素槽位。这两个方法仍处于实验阶段，后续可能调整。原有的整数重载仍可用。大图标使用客户端贴图（如未上弦的弩），箱子、盾牌、床和旗帜等模型使用单独绘制的图标。玩家头颅物品显示通用头像。要显示玩家头像，请用 `UiIcon.head(uuid)`，服务器不会查询皮肤。即使用 `Node.icon16`，玩家头像仍以 8 像素居中显示。

![浅色和深色面板上的 16 像素物品图标](./layout/items-716.webp)

在 8 像素槽位中，箱子可用运输矿车代替，旗帜用同色羊毛代替，玩家头颅物品用皮革帽子代替。找不到替代图时使用屏障。服务器每次启动后对每种需要替代图的物品只记录一次 `Using substitute sprite` 警告。普通对话框不显示图标，请用文字说明操作。

## 自动排版

下面的示例按图中的尺寸排列收藏卡片。把这个辅助方法放在同一个类里。图中卡片内有自定义徽章，示例用文字代替徽章。

~~~java
static Node<String> card(String name) {
    return box(Style.builder().width(82).height(32)
        .fill(0xffffff).border(0xbdd3ea).build(), text(plain(name)));
}
~~~

### 横排

未指定宽度的组件在横排中按内容宽度排列，在竖排中撑满可用宽度。要让两项等宽，可以用两列网格。

![航程面板中返回按钮较窄，预订下一班渡轮按钮较宽](./layout/row-natural.webp)

![两张卡片左右相隔 4 像素](./layout/row.webp)

~~~java
Node<String> pair = row(4, card("A"), card("B"));
~~~

### 竖排

![竖排两张卡片共高 68 像素](./layout/column.webp)

~~~java
Node<String> pair = column(4, card("A"), card("C"));
~~~

### 网格

![宽 168 的网格分成等宽两列](./layout/grid.webp)

把网格宽度设为 168。网格扣除间距后将剩余宽度平均分给各列。

~~~java
Node<String> cards = box(Style.builder().width(168).build(),
    grid(2, 4, card("A"), card("B"), card("C"), card("D")));
~~~

### 剩余空间

![右栏宽度固定，左栏占满剩余的 168 像素](./layout/fill.webp)

在横排中，`fill` 分配剩余宽度，在竖排中则分配剩余高度。这里预览卡占 114，栏间距占 6。

~~~java
Node<String> body = row(6,
    Node.fill(grid(2, 4, card("A"), card("B"), card("C"),
        card("D"), card("E"), card("F"))),
    Node.space(114, 130));
~~~

### 等高与逐行对齐

`STRETCH` 在尺寸上限内将自动高度的盒子拉伸到行高，固定高度不变。两个盒子按 2 比 1 分配剩余宽度。`textAlign` 让每行文字分别居中，`maxLines` 限制最多显示两行。

~~~java
var style = Style.builder().padding(4).fill(0xeef4ff).textColor(0x132238)
    .textAlign(Alignment.CENTER).maxLines(2).build();
var left = Node.box(style, Node.<String>text(plain("North station and harbor")));
var right = Node.box(style, Node.<String>text(plain("East")));
var cards = Node.row(4, Node.fill(left).weight(2), Node.fill(right))
    .crossAxis(Alignment.STRETCH);
~~~

### 居中对齐

![宽 16 的星形图标左右各留 49 像素](./layout/center.webp)

~~~java
Node<String> preview = Canvas.<String>builder(114, 130)
    .at(0, 23, box(Style.builder().width(114).height(16).build(),
        Node.align(Alignment.CENTER, Alignment.CENTER,
            Node.icon(UiIcon.item(org.bukkit.Material.NETHER_STAR), 16))))
    .build();
~~~

## 画布坐标

![正文左上角为原点，x 向右，y 向下](./layout/canvas-coordinates.webp)

图中辅助线相隔 18 个单位。`at` 指定子节点左上角的位置。子节点放不下时，布局错误会指出节点路径、所需空间和可用空间。

~~~java
Node<String> body = Canvas.<String>builder(288, 148)
    .at(0, 18, card("A")).at(86, 18, card("B"))
    .at(174, 18, Node.space(114, 130)).build();
~~~

![橡木与蓝色圆形](./layout/canvas.webp)

图形重叠时，最后添加前景，让它从背景所在的文字行或更低的行开始。客户端先画上面的行。高图形如果从更高的行开始，重叠部分可能被背景遮住。

## 点击区与弹层

![绿点在卡片内，红点在间距内](./layout/target.webp)

用点击区包住整张卡片，文字旁边的空白处也能点中。图中左上角和右下角的两个点都在卡片内，右侧间距里的点不会触发动作。

~~~java
Node<String> pick = Node.target(plain("A"), "select", card("A")).key("a");
~~~

![弹层示意，选项遮住下方卡片，外侧是关闭区域](./layout/overlay.webp)

只有锚点参与排版。弹层优先在锚点下方展开，放不下时改在上方。点击选项时由弹层响应。点击外部会关闭弹层，不会选中下层卡片。页面高 154 至 162 像素时，如果弹层上方只剩 1 至 7 像素，这条窄带不响应点击，其余露出的区域仍可关闭弹层。每页只能打开一个弹层，不能同时放原生输入控件。

~~~java
Node<String> popup = Node.overlay(card("A"),
    Node.target(plain("Option"), "pick", card("Option")).key("pick"),
    plain("Close"), "close");
~~~
