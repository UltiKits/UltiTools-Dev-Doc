# 图片与动画

7.15.0 的[整页组件界面](./layout-pages) API 仍处于实验阶段，后续可能调整。将 24 × 24 的徽章放在 `src/main/resources/dialog-images/badge.png`，背景图放在 `src/main/resources/dialog-images/background/sky.png`。

在徽章所在目录放入 100 × 100 的 `seal.png`。模块和独立 Paper 插件可以使用相同的文件名，各自显示自己资源包里的图片。

~~~java
var page = Layout.<String>builder(plain("Badge"))
    .theme(Theme.DARK)
    .appearance(Layout.Appearance.FULL).noTitle().backgroundImage("sky").contentFill(false)
    .root(row(12, Node.image("badge", 24, 24, plain("Badge")),
        Node.image("seal", 100, 100, plain("Seal")))).build();
~~~

示例用 `noTitle()` 隐藏标题，露出条纹背景。

徽章和印章之间可以看到条纹。

![模块的徽章和印章是白色菱形，背景为青绿色条纹](./layout/image-module.webp)

![独立插件的徽章和印章是白色圆形，背景为红色条纹](./layout/image-plugin.webp)

行内图片使用原始尺寸。图片缺失时显示占位图。请为普通对话框提供有意义的替代文字，把说明和操作放在背景图之外。

![图片面板中的青绿色方块上有一个白色菱形](./layout/image.webp)

例如，左侧引用不存在的 `unknown` 时，右侧的印章仍然可见。

![左侧徽章缺失，右侧的白色菱形印章仍然可见](./layout/missing.webp)

名称格式有误时，创建节点就会报错。格式正确但找不到图片时，在服务器日志中查找 `Dialog images for` 和 `Unknown image`，核对所有者和请求的图片名。每次注册后同名图片只提醒一次。传入 `badge` 时省略目录和 `.png`，并核对原图尺寸。

关闭内容底板后，占位图仍有自己的底色。

## 背景图

整屏外观下，`Layout.backgroundImage` 指定的背景图固定放大 3 倍，沿顶边居中，不随窗口缩放。两侧或底部未覆盖的区域会露出主题背景色。

按目标游戏界面的最大宽、高分别除以 3，向上取整后再留一些余量。例如，界面最大为 960 × 540 时，原图至少需要 320 × 180，准备一张 340 × 200 的图就能覆盖整个界面。

关闭底板并保留标题时，标题直接显示在图上，请让图片上方的图案尽量简洁，并选择 `text` 颜色与这部分背景对比清晰的主题。

内容区默认有底板。像上例一样在 `Layout` 构建器上调用 `contentFill(false)`，整屏（`FULL`）和面板（`PANEL`）都能从组件之间的空隙看到背景。关闭底板后，面板边框、圆角和淡入效果也会消失。表单里的原版控件和遮罩仍不透明。

![欢迎来到星港下方的青绿色条纹一直延伸到离开按钮](./layout/background.webp)

内容区外始终有一圈 1 像素宽的细线，用来遮住原版焦点框。把主题的 `background` 设为接近背景图的颜色，可以淡化这条线。

## 资源包生成

每个所有者有一个 `DialogImages` 服务。启动时在服务器线程调用一次。

- 模块在 `registerSelf()` 中用 `getBeanRegistry().getBean(DialogImages.class)` 获取服务。

- 独立 Paper 插件先调用 `UltiToolsAPI.connect(this)`，再用 `UltiToolsAPI.getBeanRegistry(this).getBean(DialogImages.class)` 获取服务。

首次调用 `generate()`，按日志给出的路径找到 ZIP 并原样上传。后续启动时把这次调用换成 `offer(httpsUrl, sha1)`。传入公开 HTTPS 直链和 ZIP 的 40 位十六进制 SHA-1。玩家直接连接下载站，地址中不要包含凭据。下载失败或校验不符时只保留本地资源。重复调用不生效。

## 图片限制

每包使用 1 至 32 张静态 PNG，扩展名前的文件名须符合 `[a-z0-9_-]{1,48}`。任一图片无效都会导致整包生成失败。像素越多，启动时生成资源包的耗时越长。

- 行内图片不超过 288 × 162，背景不超过 1024 × 1024，总计不超过 450,000 像素。

- 单张 PNG 和生成的 ZIP 各不超过 2,000,000 字节，所有 PNG 合计不超过 4,000,000 字节。

- 最多 128 块（行内按 256 × 256 切分，背景按 85 × 85 切分）、512 个位图提供器和 2,000,000 个字形像素。每块至少按 7 行计算。行内图片需要 9 种对齐位置，每块占 9 个提供器，字形像素也按 9 倍计。背景每块只计一次。

## 主题

用 `theme(Theme.LIGHT)` 或 `theme(Theme.DARK)` 选择浅色或深色主题。自定义底色时，请同时指定文字颜色，或从同一个 `Theme` 取用 `surface()` 和 `text()`，并在深浅两套主题下检查文字是否清晰。

可在组件页或 `Choice`、`Confirm`、`Notice`、`Form` 上设置 `theme`。例如，在同一个 `UiPage` 会话中，从浅色组件页打开未指定主题的确认框，确认框会沿用浅色主题。中途单独设色的通知不会改变来源。新的组件页重新确定主题来源。独立调用 `show` 会另开会话。文字版使用原版配色。

![按顺序取第一个适用的主题，依次为作者指定、同会话上一组件页、服主配置和默认配色](./layout/theme-order.webp)

![浅色到访对话框询问要去星港吗，按钮为是和否](./layout/solo-light.webp)

`FormPage.of` 沿用原表单声明的主题，页面可以覆盖。用 `explicitTheme()` 检查是否显式指定。未指定时，在显示前读取 `Layout.theme()` 得到 `Theme.LIGHT`。另见[服主配色](./layout-settings#colors)。

## 加载提示与淡入

左侧的旋转提示表示正在加载订单，右侧的占位条为汇总数据预留位置。下图使用浅色主题。

![浅色主题下的旋转提示和占位条](./layout/light.webp)

![深色主题下左侧为旋转提示，右侧为占位条](./layout/dark.webp)

~~~java
var page = Layout.<String>builder(plain("Orders")).theme(Theme.LIGHT)
    .fadeIn(Duration.ofMillis(300))
    .root(row(8, Spinner.of(plain("Loading orders")),
        Skeleton.<String>of(plain("Loading totals")).width(80))).build();
~~~

![青绿色的加载圆环](./layout/spinner.webp)

![灰色占位条上有两条深色渐变带](./layout/shimmer.webp)

要放大提示，设置部件的内容尺寸。转圈需要正方形，微光可以单独设置宽高。用 `textColor` 着色。尺寸和未装着色器时的效果见[组件自定义](./layout-custom)。

~~~java
var spin = Spinner.<String>of(plain("Loading"))
    .style(SpinnerPart.INDICATOR, (s, state) -> s.width(24).height(24).textColor(0x2158b2));
var loading = Skeleton.<String>of(plain("Loading")).width(101)
    .style(SkeletonPart.SHIMMER, (s, state) -> s.height(17).textColor(0x08785d));
~~~

数据就绪后替换占位组件。高 8 像素的加载提示会向最近的文字行对齐，最多偏移 4 像素。再次打开时从客户端当前帧继续。普通对话框显示传入的文字。

带底板的普通组件页在两种外观下都可在首次打开或标题变化时淡入。默认 300 毫秒，可设为 0 至 400 毫秒。占满 18 行时，需显式指定正时长才播放。同一会话内标题不变时跳过淡入。[表单页](./layout-forms)只接受零时长。

玩家进服后第一次打开整页界面时，客户端需要先加载字体。等页面显示出来，渐显时间可能已经结束，看起来就像页面直接出现。之后重新打开页面或更改标题时，渐显通常会正常播放。

## 服主配色 {#server-theme}

自 7.16.0 起，可用实验性的 `Theme.serverOr(Theme.DARK)` 在下次显示时采用有效的 `dialog-panel.colors` 配色。未设置有效配色时使用传入的主题。显示前读取的颜色来自后备主题。比较主题是否相等时也会检查是否跟随服务器配色。此接口后续可能调整。首个布局出现前，页面中未指定主题的对话框使用独立对话框的配色（默认深色）。
