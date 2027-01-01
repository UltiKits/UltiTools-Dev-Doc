# 占位符

服主在计分板、聊天格式和悬浮文字里写 `%mymine_coins%` 这样的占位符，由 [PlaceholderAPI](https://wiki.placeholderapi.com/) 换成实际的值。本页说明怎样提供自己的占位符，以及怎样[读取别人的](#reading)。你不需要依赖 PlaceholderAPI，服务器没装它时其他功能照常。

## 提供占位符 <Badge type="info" text="7.14+" /> {#basic-usage}

在带 `@Service` 这类注解的类里，给方法加上 `@Placeholder`：

<<< @/../examples/src/main/java/com/ultikits/docs/mine/CoinPlaceholders.java#example

`CoinBoard` 是你自己的组件，把这些数据放在内存里。模块名是 `MyMine` 时，得到三个占位符：

| 占位符 | 显示什么 |
|---|---|
| `%mymine_coins%` | 玩家的金币数 |
| `%mymine_top_3%` | 第 3 名的名字 |
| `%mymine_title%` | 玩家的称号 |

模块要在 `plugin.yml` 里声明 `api-version: 71400` 或更高。写低了，旧版框架会忽略注解，占位符不出现，也没有提示。

外部插件的写法相同，类要放在插件主类的包或子包里，连接时自动找到。前缀来自插件名。

## 值从哪里来 {#threads}

::: warning 不要在方法里读数据库或访问网络
计分板可能每秒请求很多次。请先把值放在内存里，方法只返回它。
:::

方法默认在服务器线程上运行，可以使用 Bukkit API。很多聊天、Tab 列表和计分板插件在别的线程上请求，它们得到的是上一次算出的文字：

- 某个玩家的某个占位符第一次被请求时，得到空文字，下一个 tick 才计算。
- 以后每次请求都返回上一次的文字，并开始下一次计算。每秒刷新的计分板晚一秒。聊天前缀是玩家上一次说话时的值。
- 每个模块或插件最多保存 10,000 条这样的文字，先丢掉最久没用的。

设 `anyThread = true` 后，方法直接在请求的线程上运行，值总是最新的。聊天前缀和称号应该用它。这时方法里不能调用 Bukkit API，只能读取 `ConcurrentHashMap` 这样线程安全的数据。模块卸载期间它可能还在运行。

::: danger 不要提供私密的数据
服务器上的任何插件和任何文字，都能读取任意玩家的任意占位符。
:::

## 前缀 {#prefix}

第一个 `_` 之前是前缀。框架把模块名或插件名改成小写，只留下字母和数字：`My_Shop` 变成 `myshop`。

想换一个时，写 `@Placeholder(value = "coins", prefix = "mine")`。前缀可以用字母、数字、`-` 和 `.`。名称全是中文时必须写 `prefix`。

- 不能用 `player`、`server`、`math`、`vault`、`localtime`、`rel` 和 `ultitools`。
- 别的扩展已经用了这个前缀时，你的占位符不注册，日志里有一条警告，写明是谁在用。

## 名称里的参数 {#parameters}

`top_{rank}` 里的 `{rank}` 传给方法的参数，类型是 `String`、`int` 或 `long`。

- 方法的第一个参数可以是玩家。`OfflinePlayer` 对不在线的玩家也有值，`Player` 对不在线的玩家是空文字。
- 参数的顺序要和名称里一样。两个参数之间要有固定的文字，例如 `{name}_{page}`。
- 请求不合要求时，占位符原样显示，例如 `%mymine_top_x%`。
- 前面的参数取尽量短的文字：`between_{a}:{b}` 遇到 `between_x:y:z` 时，得到 `x` 和 `y:z`。`{name}_{page}` 里 `page` 是 `int` 时，`a_b_3` 得到 `a_b` 和 `3`。
- 几个名称都符合时，先用没有参数的，再用固定文字更多的。两个名称的结构相同时，模块不加载。
- 固定的文字不分大小写，参数的值保留大小写。值里不要用 `??`，它是保留的写法。

## 返回值 {#results}

| 返回 | 显示 |
|---|---|
| `String` | 原样 |
| `int`、`long` | 数字，没有千位分隔符 |
| `double` | 最多两位小数。要别的格式时返回 `String` |
| `boolean` | PlaceholderAPI 里设置的词，默认是 `yes` 和 `no` |
| `null`、`NaN`、无穷大 | 空文字 |
| 抛出异常 | 空文字。日志里有警告，每个方法每分钟最多一条 |

## 占位符没有出现 {#registration}

执行 `/papi info mymine`，列出已经注册的名称。没有你的占位符时检查：

- 方法写在启动时创建的单例 [Bean](./ioc-container) 里。写在其他类、原型 Bean 或延迟创建的 Bean 里没有作用，也没有提示。方法不能是 `static`。
- 服主在服务器运行时安装、更换或重新启用了 PlaceholderAPI。这要重启。

声明写错时，或写在模块主类、插件主类里时，模块不加载，外部插件连接失败，原因里有方法名。没装 PlaceholderAPI 时也一样。

注册在加载的最后进行。`/papi reload` 后占位符还在，卸载时移除。

## 读取别的插件的占位符 <Badge type="info" text="7.10+" /> {#reading}

<<< @/../examples/src/main/java/com/ultikits/docs/mine/RankLine.java#read

再把结果作为参数发送：`messages.sendPath(player, "rank", Arg.string("rank", rank(player)))`。模块要声明 `api-version: 71000`。外部插件不用先连接框架。

::: danger 结果里可能有玩家写的内容
昵称、称号这类值由玩家自己填写。请用 `Arg.string` 传入，不要当作 MiniMessage 解析，也不要拼进消息。也不要把玩家输入的文字交给 `resolve`，否则他们能读取任何占位符。
:::

- 只能在服务器线程上调用，否则抛出 `IllegalStateException`，没装 PlaceholderAPI 时也一样。
- 没装 PlaceholderAPI，或没有扩展认识这个占位符时，原样返回。扩展抛出异常时也原样返回，日志里每分钟最多一条警告。
- 玩家可以是离线的或 `null`，这时很多扩展返回空文字。不要用「和原文一样」判断有没有值。
- 插件启动期间，很多扩展还没加载。请在显示的时候再读取。

值里有 `&` 颜色码、又要保留时，先转换：

```java
Component rank = LegacyComponentSerializer.legacyAmpersand()
        .deserialize(rank(player));
messages.sendPath(player, "rank", Arg.component("rank", rank));
```

扩展返回 `§` 时，用 `legacySection()`。

### 让服主选择占位符 {#owner-choice}

服主在 [`ConfigText`](../essentials/message/config-text) 里写的 `%…%` 不会替换。多数时候，提供你自己的 `{rank}`，传入读到的值就够了。

想让服主任意选择时，自己解析文字，让他们写 `<papi:vault_rank>`：

<<< @/../examples/src/main/java/com/ultikits/docs/mine/RankLine.java#tag

## 自己写的扩展 {#existing-expansions}

你写的 `PlaceholderExpansion` 类仍然可以用。它要重写 `persist()` 并返回 `true`，否则服主执行 `/papi reload` 后就消失了。

换成注解时，在同一个版本里删掉旧的注册代码，用 `prefix` 保留原来的前缀。旧扩展是 `expansions` 目录里的 JAR 时，请服主删掉它，一个前缀只能有一个扩展。

要等某个扩展加载好，就监听 PlaceholderAPI 的 `ExpansionRegisterEvent`。UltiTools 替服主下载的扩展不会触发 `ExpansionsLoadedEvent`。

## 旧链接去哪了 {#moved}

打开旧链接时，可以在这里找到原来的内容。

| 现在的页面 | 原来的标题 |
|---|---|
| 本页 | [基本用法](#basic-usage){#基本用法 .moved-anchor}、[模块](#basic-usage){#模块 .moved-anchor}、[外部插件](#basic-usage){#外部插件 .moved-anchor} |
