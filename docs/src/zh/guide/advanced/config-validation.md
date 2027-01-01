# 配置校验

在设置的字段上加注解，就能限制服主可以填的值。填错时，框架指出是哪个文件、哪个键，并拒绝使用这个文件。模块和外部插件的用法相同。

## 基本用法 {#basic-usage}

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/AutoReplyConfig.java#constraints

`max-per-minute` 填 99 时，模块不加载，日志里写着（实际是一行）：

```text
Module 'MyModule' refused to load: configuration file
'config/auto-reply.yml' violates its validation constraints (1):
field 'maxPerMinute' (key 'max-per-minute') value 99 is out of range
[1.0, 10.0]. The file was not modified - fix the value(s) and restart.
```

`prefix` 太长时，改用默认值并警告，模块照常加载。这是因为它写了 [`USE_DEFAULT`](#use-default)。

## 填错以后 {#outcomes}

| 什么时候填错 | 默认的结果 | 怎样恢复 |
|---|---|---|
| 启动 | 模块不加载，外部插件的 `connect` 失败 | 改好文件，重启服务器 |
| 重载 | 整个文件保持原来的值 | 改好文件，再重载 |
| 面板编辑 | 不保存，面板显示原因 | 换一个值 |
| `changeAndSave` 等[写入方法](../essentials/config/saving) | 抛出 `ConfigurationException`，不保存 | 换一个值 |

任何一种情况都不会修改服主的文件。模块没有加载时，`/ul list` 会显示原因，`/ul reload` 不能把它加载回来。

## 注解 {#annotations}

注解都在 `com.ultikits.ultitools.annotations.config` 包里。

| 注解 | 检查什么 | 能用在 |
|---|---|---|
| `@Range(min = 1, max = 10)` | 数值的范围，包含两端 | 数字 |
| `@Size(min = 1, max = 16)` | 文字的长度，或有几项 | `String`、列表、映射、数组 |
| `@Pattern(regex = "^#[0-9A-Fa-f]{6}$")` | 整段文字符合正则表达式 | `String` |
| `@NotEmpty` | 不为空，只有空格也算空 | `String`、列表、映射、数组 |

- 一个字段上可以写几个注解，要全部满足。
- 只能从几个值里选时，不要用 `@Pattern`，用[枚举](../essentials/config/types#enums)。
- 用错类型时，例如在 `String` 上写 `@Range`，模块不加载，日志写明字段和原因。
- `Duration` 不能用 `@Range`，要在 [`check`](#check) 里限制。`ConfigText` 不能用 `@Size`、`@Pattern` 和 `@NotEmpty`。`List<ConfigText>` 可以用 `@Size` 和 `@NotEmpty`，按行数算。
- 默认值也要满足这些注解，否则不论服主怎么填，模块都不加载。

::: warning 普通类里的注解不检查
注解只对带 `@ConfigEntry` 的字段和 [record 的组件](../essentials/config/records#validation)有效。写在别的类的字段上时，既不检查，也不提示。把那个类改成 record，或在[转换器](./config-converters)里检查。
:::

### 空的列表 {#not-empty}

文字为空时，`@NotEmpty` 拒绝。列表、映射或数组为空时不同：它改用默认值并警告，模块照常加载。列表里的每一项都读不出来时，也算空。

服主删掉了整个键，不算空，直接用默认值。

## 改用默认值 <Badge type="info" text="7.10+" /> {#use-default}

一个声音的音量填错，不值得让整个模块停下。加上 `onViolation = OnViolation.USE_DEFAULT`，填错时用默认值，并写一条警告。重载时，回复里也会列出它。

`@Range`、`@Size`、`@Pattern` 都可以用。文字为空时想用默认值，写 `@Size(min = 1, onViolation = OnViolation.USE_DEFAULT)`。

::: danger 价格和权限不要改用默认值
服主把价格填错时，带着另一个价格运行，可能比不启动更糟。这类设置保留默认的拒绝。
:::

- 文件不改，服主写的内容还在。
- 在服主改好之前，命令不能修改这个设置，会抛出 [`ConfigWriteRefusedException`](../essentials/config/saving#failures)。面板可以把它改成正确的值。
- 面板编辑和命令传入的新值仍然会被拒绝，不会换成默认值。
- 同一个字段上的另一个注解要求拒绝时，仍然拒绝。

## 检查几个设置之间的关系 <Badge type="info" text="7.10+" /> {#check}

重写 `check`，可以比较几个设置，也可以检查没有注解可用的设置：

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/AutoReplyConfig.java#check

| 方法 | 效果 |
|---|---|
| `problems.refuse("…")` | 和违反注解一样，拒绝这些值 |
| `problems.warn("…")` | 接受这些值，写一条警告，并列在重载的回复里 |

框架会加上文件名。这段文字是给服主看的，写清楚怎么改，不要写进密码。

限制时长也在这里做：

```java
if (warmup.compareTo(Duration.ofMinutes(5)) > 0) {
    problems.refuse("warmup must not be longer than 5m");
}
```

- 所有注解都通过以后，`check` 才运行。启动、重载、面板编辑、`changeAndSave`、`putOperatorEntry` 和 `removeOperatorEntry` 都会运行它。
- 服主清空的设置可能是 `null`，要像例子那样先处理。`check` 抛出异常时，整个重载失败。
- 只读取自己的设置，不要在里面修改字段。
- 文件被改过而没有重载时，命令和面板不能写入这个文件，要先重载。

::: warning save() 和 saveOperatorChange 不运行 check
`saveOperatorMapEntry` 也不运行。它们写进去的值可能让下次启动失败，请用[先写文件的方法](../essentials/config/saving#choosing)。
:::

## 日志里隐藏的值 {#redacted}

设置的名字像密码时，日志用 `<redacted>` 代替它的值。名字里有下面任何一个词就算，不分大小写：`password`、`passwd`、`pwd`、`secret`、`token`、`credential`、`key`、`auth`、`private`、`cert`。最后一层的名字恰好是 `pass` 或 `pin` 时也算。

不在这些名字里的密码会显示出来，所以请按上面的词给密码设置取名。

## 旧链接去哪了 {#moved}

本页的标题改过。打开旧链接会自动转到新位置；没有转过去时，在这里查找。

| 现在的页面 | 原来的标题 |
|---|---|
| 本页 | [可用注解](#annotations){#可用注解 .moved-anchor}、[@Range](#annotations){#range .moved-anchor}、[@NotEmpty](#not-empty){#notempty .moved-anchor}、[@Size](#annotations){#size .moved-anchor}、[@Pattern](#annotations){#pattern .moved-anchor}、[支持的值类型](#annotations){#支持的值类型 .moved-anchor}、[无法检查的声明](#annotations){#无法检查的声明 .moved-anchor}、[组合使用](#annotations){#组合使用 .moved-anchor}、[改用默认值而不是拒绝](#use-default){#改用默认值而不是拒绝 .moved-anchor}、[检查设置之间的关系](#check){#检查设置之间的关系 .moved-anchor}、[完整示例](#basic-usage){#完整示例 .moved-anchor}、[行为说明](#outcomes){#行为说明 .moved-anchor} |
