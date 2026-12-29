# 图片与动画

7.15.0 的[整页组件界面](./layout-pages) API 仍处于实验阶段，后续可能调整。将 24 × 24 的徽章放在 `src/main/resources/dialog-images/badge.png`，背景图放在 `src/main/resources/dialog-images/background/sky.png`。

在徽章所在目录放入 100 × 100 的 `seal.png`。模块和独立 Paper 插件可以使用相同的文件名，各自显示自己资源包里的图片。

~~~java
var page = Layout.<String>builder(plain("Badge"))
    .theme(Theme.DARK)
    .appearance(Layout.Appearance.FULL).backgroundImage("sky").contentFill(false)
    .root(row(12, Images.image("badge", 24, 24, plain("Badge")),
        Images.image("seal", 100, 100, plain("Seal")))).build();
~~~

标题直接画在深色斜纹上，因此示例选用 `Theme.DARK`，让浅色标题更容易辨认。

![斜纹背景上，细线围住模块的徽章和印章，两者均为青绿色底、白色菱形](./layout/image-module.webp)

![斜纹背景上，细线围住独立插件的徽章和印章，两者均为酒红色底、白色圆形](./layout/image-plugin.webp)

徽章和印章之间可以看到条纹。背景图固定按 3 倍大小显示，不会拉伸铺满窗口，请准备足够大的图片。

行内图片使用原始尺寸。图片缺失时显示占位图。请为普通对话框提供有意义的替代文字，把说明和操作放在背景图之外。

![青绿色底上带白色菱形的印章](./layout/image.webp)

例如，左侧引用不存在的 `unknown` 时，右侧的印章仍然可见。

![斜纹背景上，细线围住内容区，左侧为深色描边占位图，右侧为白色菱形印章](./layout/missing.webp)

关闭内容底板后，占位图仍有自己的底色。条纹背景固定按 3 倍大小显示，不会拉伸铺满窗口，请按目标窗口准备足够大的图片。

## 背景图

整屏外观下，背景图按原图的三倍大小在顶边居中绘制，不随窗口大小缩放，两侧或底部按钮附近未覆盖的区域会露出主题背景色。标题直接显示在图上，请让图片上方的图案尽量简洁，并选择 `text` 颜色与这部分背景对比清晰的主题。

![细线围住内容区，“欢迎来到星港”后方透出斜纹背景](./layout/background.webp)

内容区默认有底板。像上例一样在 `Layout` 构建器上调用 `contentFill(false)`，整屏（`FULL`）和面板（`PANEL`）都能从组件之间的空隙看到背景。关闭底板后，面板边框、圆角和淡入效果也会消失。原版字段需要底板，因此以 `FormPage` 为根节点时关闭底板会在构建时抛出 `IllegalArgumentException`。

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

## 加载提示与淡入

左侧的旋转提示表示正在加载订单，右侧的占位条为汇总数据预留位置。下图使用浅色主题。

![浅色主题下的旋转提示和占位条](./layout/light.webp)

![深色主题下左侧为旋转提示，右侧为占位条](./layout/dark.webp)

~~~java
var page = Layout.<String>builder(plain("Orders")).theme(Theme.LIGHT)
    .fadeIn(Duration.ofMillis(300))
    .root(row(8, new Spinner<>(plain("Loading orders")),
        new Skeleton<>(plain("Loading totals"), 80))).build();
~~~

![青绿色的加载圆环](./layout/spinner.webp)

![灰色占位条上有浅色光带](./layout/shimmer.webp)

要放大提示，设置部件的内容尺寸。转圈需要正方形，微光可以单独设置宽高。用 `textColor` 着色。尺寸和未装着色器时的效果见[组件自定义](./layout-custom)。

~~~java
var spin = new Spinner<String>(plain("Loading"))
    .style(Spinner.Piece.INDICATOR, (s, state) -> s.width(24).height(24).textColor(0x2158b2));
var loading = new Skeleton<String>(plain("Loading"), 101)
    .style(Skeleton.Piece.SHIMMER, (s, state) -> s.height(17).textColor(0x08785d));
~~~

数据就绪后替换占位组件。高 8 像素的加载提示会向最近的文字行对齐，最多偏移 4 像素。再次打开时从客户端当前帧继续。普通对话框显示传入的文字。

首次打开面板或标题改变时播放淡入，默认 300 毫秒，可设为 0 至 400 毫秒。同一会话内标题不变、使用整屏外观或正文超过 17 行时跳过淡入。另见[服主设置](./layout-settings)。首次打开时客户端可能短暂停顿，淡入动画有时来不及显示，但不影响页面内容。
