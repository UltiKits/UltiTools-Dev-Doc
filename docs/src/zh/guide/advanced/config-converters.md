# 自定义配置转换器

框架已经认识[常用的类型](../essentials/config/types)和 [record](../essentials/config/records)。只有文件里的写法和 Java 对象对不上时，才需要自己写转换器，例如文件里是一行 `10,64,-20`，代码里要一个坐标对象。模块和外部插件都能用。

## 基本用法 {#basic-usage}

这是代码里要用的类型：

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/BlockPoint.java

转换器负责两个方向，`toPlain` 写进文件，`fromPlain` 从文件读取：

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/BlockPointConverter.java

加上 `@ConfigConverterFor` 以后，不用注册，设置可以直接用这个类型：

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/TypesConfig.java#converter

```yaml
# x,y,z
portal: 10,64,-20
```

列表、映射和 record 里也能用，例如 `List<BlockPoint>`。

## 转换器的要求 {#rules}

- 类是公开的顶层类，有公开的无参构造函数。
- 放在会被扫描的包里，默认是主类所在的包和它的子包，见[扫描范围](./auto-register#packages)。
- 它不是 Bean，不能注入别的对象。它在配置读取之前创建，也不能使用配置和数据库。
- 同一个类型有两个转换器时，模块不加载。

`toPlain` 只能返回 `null`、文字、数字、`true`／`false`、列表，以及键是文字的映射。

::: warning 写出去再读回来，要得到相等的对象
`fromPlain(toPlain(x))` 必须 `equals` 原来的 `x`。不相等时，重载会把没有改过的设置当成改过，还可能盖掉服主的修改。类型要正确实现 `equals`，用 record 最省事。
:::

两个方法都要能处理 `null`。文件里只写了键、没有值时，`fromPlain` 收到 `null`。

## 报告错误 {#errors}

服主写错时，抛出 `ConversionException`，像上面的例子那样填四个参数：原因、文件、键的路径、声明的类型。

原因会显示在日志里，所以写清楚应该填什么。设置会改用默认值，在列表或映射里只跳过这一项，文件不改。

## 包含其他类型 {#nested}

你的类型里还有 `Location`、枚举等框架认识的类型时，不要自己转换，交给 `context`：

| 方法 | 用在 |
|---|---|
| `context.toPlain(value)` | `toPlain` 里，转换里面的一个值 |
| `context.fromPlain(plain, type)` | `fromPlain` 里，按指定的类型读出来 |

## 优先顺序 {#lookup}

你的转换器优先于框架自带的。给 `Sound` 写一个转换器，就能接受已经改过名的旧常量。

- 默认也用于子类。只用于这一个类时，写 `@ConfigConverterFor(value = Shape.class, exact = true)`。
- 给 `Duration` 写了自己的转换器后，不能再用 [`bareNumber`](../essentials/config/types#bare-numbers)。
- 字段的类型没有任何转换器能处理时，模块在读取文件之前就停止加载，日志代码是 `ULTI-5007`，并写明字段。

## 旧链接去哪了 {#moved}

本页的标题改过，record 有了自己的页面。打开旧链接会自动转到新位置；没有转过去时，在这里查找。

| 现在的页面 | 原来的标题 |
|---|---|
| 用 record 保存一组值 | [不写转换器的 record](../essentials/config/records){#records .moved-anchor} |
| 本页 | [转换器 API](#basic-usage){#转换器-api .moved-anchor}、[普通数据与往返](#rules){#普通数据与往返 .moved-anchor}、[注册与查找](#rules){#注册与查找 .moved-anchor}、[转换器示例](#basic-usage){#转换器示例 .moved-anchor} |
