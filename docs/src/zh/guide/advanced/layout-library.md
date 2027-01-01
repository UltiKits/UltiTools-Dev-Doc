# 发布自己的组件库

<Badge type="info" text="7.15+" /> 你可以把自己写的[整页界面](./layout-pages)组件做成一个库，给其他模块和[外部插件](./external-plugin-api)使用。本页说明库里放什么、怎样交给别人，以及使用者怎样引入。

这些接口还是实验性的，以后的 7.x 版本可能修改。UltiTools 每出一个新版本，都要重新编译并测试你的库。

## 库里可以放什么

| 内容 | 适合什么情况 |
|---|---|
| [`UiComponent`](./layout-custom#从零实现评分星星) | 样子固定，使用者只传数据 |
| [`PartComponent`](#parts) | 使用者还要改颜色、内容或位置 |
| [`Theme`](#theme) | 给一整页换上统一的样子 |

库的 `pom.xml` 里，`UltiTools-API` 和 `paper-api` 都写 `<scope>provided</scope>`，不要打包进去。

## 可以修改的组件 {#parts}

先用枚举列出组件的各个部分。`Offer` 是使用者修改样式时能看到的数据：

<<< @/../examples/src/main/java/com/ultikits/docs/widgets/PriceTagPart.java#parts

再用 `PartComponent` 写组件。下面是一个价格标签，玩家的钱够时可以点击：

<<< @/../examples/src/main/java/com/ultikits/docs/widgets/PriceTag.java#component

`packed` 是整页界面里的样子，`plain` 是普通对话框里的样子，两个都要写。没有资源包的玩家只能看到 `plain`，所以动作也要放进去。

用 `parts.part(...)` 画的部分，使用者都能用 `style` 和 `render` 修改。其他修改要先声明，再在 `packed` 里调用对应的方法：

| 声明 | 使用者可以用 | 你要调用 |
|---|---|---|
| `arrangeable()` | `layout`，改变各部分的位置 | `parts.arrange(...)` |
| `repeated()` | `items`，排列重复的项 | `parts.arrangeItems(...)` |
| `targets()` | `key` 和 `hint`，设置标识和提示 | `parts.target(...)`，`plain` 里也要 |

没有声明时，使用者调用这些方法会抛出异常。

使用者的写法和自带组件一样：

<<< @/../examples/src/main/java/com/ultikits/docs/widgets/SwordShop.java#use

## 整套主题 {#theme}

一个主题可以同时修改自带组件和你的组件：

<<< @/../examples/src/main/java/com/ultikits/docs/widgets/WidgetThemes.java#theme

使用者把它传给页面的 `theme(...)`，也可以用 `toBuilder()` 接着改。

## 选择分发方式 {#distribution}

| 方式 | 谁能用 | 服主要装什么 | 库的版本 |
|---|---|---|---|
| [打进使用者的 JAR](#shade)（推荐） | 模块和外部插件 | 不用另外装 | 每个使用者用自己的 |
| [单独的模块](#module) | 只有模块 | 库的模块 | 全服务器共用一份 |
| [单独的 Paper 插件](#plugin) | 模块和外部插件 | 库的插件 | 全服务器共用一份 |

小的库选第一种。后两种适合需要统一更新的库，但你每次更新都会影响所有使用者，不能随意删除或修改公开的方法，见[二进制兼容](./binary-compatibility)。

## 打进使用者的 JAR {#shade}

库就是一个普通的 JAR，没有主类，也没有 `plugin.yml`。先用 `mvn install` 把它装到本机，或者发布到使用者能访问的 Maven 仓库，否则使用者构建时找不到它。

使用者在自己的 `pom.xml` 里这样写，并把 `shop` 换成自己的名字：

```xml
<dependencies>
    <dependency>
        <groupId>com.example</groupId>
        <artifactId>widgets</artifactId>
        <version>1.0.0</version>
    </dependency>
</dependencies>

<build>
    <plugins>
        <plugin>
            <groupId>org.apache.maven.plugins</groupId>
            <artifactId>maven-shade-plugin</artifactId>
            <version>3.6.2</version>
            <executions>
                <execution>
                    <phase>package</phase>
                    <goals><goal>shade</goal></goals>
                    <configuration>
                        <artifactSet>
                            <includes>
                                <include>com.example:widgets</include>
                            </includes>
                        </artifactSet>
                        <relocations>
                            <relocation>
                                <pattern>com.example.widgets</pattern>
                                <shadedPattern>com.example.libs.shop.widgets</shadedPattern>
                            </relocation>
                        </relocations>
                    </configuration>
                </execution>
            </executions>
        </plugin>
    </plugins>
</build>
```

::: warning 模块必须改包名
所有模块共用一个类加载器。两个模块带着同名的类时，只有文件名靠前的 JAR 里那一份有效。
:::

不改包名，另一个模块会用到版本不对的库：界面可能变成别的样子，也可能在打开页面时报 `NoSuchMethodError`。改名后，每个模块用自己的那一份。

新的包名要放在主类所在的包之外。例如主类在 `com.example.shop`，库放在 `com.example.libs.shop`，这样框架不会把库当成你的代码来扫描。

你的库还依赖别的库时，使用者要把它们也写进 `<includes>`，并同样加一条 `<relocation>`。漏写时构建不会报错，运行时才报 `NoClassDefFoundError`。

外部插件先用自己 JAR 里的类，不改包名也不会冲突。改了也可以正常使用。

## 单独的模块 {#module}

给库加上 `plugin.yml` 和一个[模块主类](./ulti-tools-plugin)，`registerSelf()` 返回 `true` 就可以。使用者把依赖写成 `<scope>provided</scope>`，并在主类上[声明依赖](./module-dependencies)：

```java
@PluginDependency(depends = "WidgetsModule")
```

没有安装库时，使用者的模块不会加载，日志里会写明缺了什么。外部插件看不到模块里的类，不能用这种方式。

## 单独的 Paper 插件 {#plugin}

库是一个普通的 `JavaPlugin`，不需要调用 `UltiToolsAPI.connect(this)`。假设它叫 `Widgets`，几个 `plugin.yml` 分别这样写：

| 谁的 `plugin.yml` | 要写的内容 |
|---|---|
| 库 | `depend: [UltiTools]` |
| 使用它的模块 | `depend: [Widgets]` |
| 使用它的外部插件 | `depend: [UltiTools, Widgets]` |

外部插件用 `paper-plugin.yml` 时，把两个插件都写进 `dependencies.server`，格式见[外部插件](./external-plugin-api)。

使用者的依赖同样写成 `<scope>provided</scope>`。组件不要依赖库的 `onEnable()` 先运行，模块可能更早用到它的类。

## 库里的图片 {#images}

图片按显示页面的模块或插件来找，库不能单独登记一套图片：

- 打进使用者的 JAR 时，库的 `dialog-images/` 也会一起打进去。使用者[生成资源包](./layout-images#资源包生成)时会包含这些图片，并且计入图片的数量限制。
- 单独的模块或插件里的图片，使用者用不到。请让使用者把图片复制到自己的 `dialog-images/`。

图片名加上库的名字，例如 `widgets-coin.png`，避免和使用者的图片重名。小图案可以用 [`PixelArt`](./layout-components#像素图) 画，不需要资源包里的图片。
