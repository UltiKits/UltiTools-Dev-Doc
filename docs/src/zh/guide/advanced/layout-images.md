# 图片与动画

本页说明怎样在[整页界面](./layout-pages)里显示自己的图片和加载动画。图片要经过资源包，玩家下载以后才能看到。

## 显示自己的图片 {#资源包生成}

1. 把 PNG 放进 `src/main/resources/dialog-images/`，例如 `badge.png`。

2. 启动时在服务器线程上生成资源包。模块写在 `registerSelf()` 里：

   ```java
   getBeanRegistry().getBean(DialogImages.class).generate();
   ```

   外部插件写在 `UltiToolsAPI.connect(this)` 之后：

   ```java
   UltiToolsAPI.getBeanRegistry(this).getBean(DialogImages.class).generate();
   ```

3. 启动一次服务器，日志里有 ZIP 文件的路径和 SHA-1。把 ZIP 原样上传到一个公开的 HTTPS 地址。

4. 把 `generate()` 换成 `offer(地址, sha1)`，以后都用它。

::: warning 换了图片要重新上传
改动任何一张图片，SHA-1 都会变。请重新生成、上传，并修改 `offer` 的参数。不一致时日志里有提示，玩家看不到新图片。
:::

地址会发给玩家的客户端，里面不要放密码或令牌。启动后只有第一次调用有效。

服主要做什么，见[插件的图片](../server/ui-and-items#images)。

## 在页面里使用

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Pictures.java#image

![图片面板中的青绿色方块上有一个白色菱形](./layout/image.webp)

- 宽和高要和原图一样，不会缩放。
- 名称不写目录和 `.png`。名称只能有小写字母、数字、`_` 和 `-`，写错时抛出异常。
- 最后一个参数是替代文字。普通对话框不显示图片，只显示这段文字。
- 找不到图片时显示占位图，日志里有 `Unknown image`。
- 每个模块和插件只能用自己的图片，名称相同也不会冲突。

![左侧徽章缺失，右侧的白色菱形印章仍然可见](./layout/missing.webp)

## 背景图

背景图放在 `dialog-images/background/` 里，例如 `background/sky.png`：

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Pictures.java#background

![模块的徽章和印章是白色菱形，背景为青绿色条纹](./layout/image-module.webp)

- 只有整屏外观 `Layout.Appearance.FULL` 才能铺满窗口。
- 图片放大 3 倍，从顶部居中显示，不随窗口缩放。要盖住 960 × 540 的界面，原图至少要 320 × 180。
- `contentFill(false)` 去掉内容后面的底板，这时边框、圆角和淡入也没有了。
- 图片没有盖住的地方显示主题的背景色。

## 图片限制

- 最多 32 张静态 PNG。有一张不符合要求，整个资源包都不生成。
- 页面里的图片最大 288 × 162，背景图最大 1024 × 1024。
- 所有图片加起来不超过 450,000 像素。

文件大小的上限见[图片的上限](./layout-parts#images)。

## 加载提示与淡入

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Pictures.java#loading

![浅色主题下的旋转提示和占位条](./layout/light.webp)

- `Spinner` 是旋转的圆环，`Skeleton` 是占位的横条。括号里的文字显示给看普通对话框的玩家。
- 圆环的宽和高要一样。
- 数据准备好以后，用 `UiPage` 换成真正的内容。
- `fadeIn` 是淡入的时间，0 到 400 毫秒，默认 300。只在打开页面或标题变化时播放。页面占满 18 行高度时默认不淡入，需要时明确写出 `fadeIn`。表单页只能设为 0。

颜色和主题见[自定义组件](./layout-custom#theme)。

## 旧链接去哪了 {#moved}

从旧链接点进来，页面会自动跳到新的位置。没有自动跳转时，从这里点过去：

| 原来的小节 | 现在的位置 |
|---|---|
| 主题 | [主题](./layout-custom#theme){#主题 .moved-anchor} |
| 服主配色 | [使用服主的颜色](./layout-custom#server-theme){#server-theme .moved-anchor} |
