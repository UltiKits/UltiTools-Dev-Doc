# 命令参数

玩家输入的文字，由 UltiTools 按方法参数的 Java 类型来读取。读不出来时，框架告诉发送者哪里不对，你的方法不会运行。

## 选择类型 {#types}

| 要读取的内容 | Java 类型 | 玩家怎么输入 |
|---|---|---|
| 一个词，或引号里的一句话 | `String` | `base`、`"my home"` |
| 余下的全部文字 | `String` 配 `<text...>` | `hello there all` |
| 整数、小数 | `int`、`long`、`double` 等 | `5`、`2.5` |
| 是或否 | `boolean` | `true`、`false` |
| 在线玩家 | `Player` | 玩家名，或 `@p` 这样的选择器 |
| 可能离线的玩家 | [`OfflinePlayer`](#offline-players) | 玩家名 |
| 物品或方块种类 | `Material` | `diamond`、`minecraft:diamond` |
| 附魔、游戏模式 | `Enchantment`、`GameMode` | `sharpness`、`creative` |
| 世界 | [`World`](#worlds) | 世界的名称或资源键 |
| 坐标 | `Location` | `100 64 -20`、`~ ~5 ~` |
| 时长 <Badge type="info" text="7.10+" /> | [`Duration`](#durations) | `1d12h30m` |
| 几个固定选项 <Badge type="info" text="7.10+" /> | [你的枚举](#enums) | `hard` |
| 你自己的东西，例如传送点 | [自定义类型](#custom-type-parsers) | 由你决定 |

带空格的值要加双引号，例如 `/home set "my home"`。引号没有闭合时，命令不会运行。

## 余下的文字 {#rest}

`<text...>` 放在格式最后，收到后面的全部内容，不需要引号：

<<< @/../examples/src/main/java/com/ultikits/docs/town/StaffCommand.java#rest

- 参数写成数组时，按空格拆成几个值，例如 `<players...>` 配 `Player[]`。普通的 `<name>` 不能用数组。
- 什么都没输入时，收到空字符串或空数组。
- 后面还有别的参数时不能用它。改用 `<reason> silent`，由发送者给带空格的理由加引号。

## 可以省略的参数 <Badge type="info" text="7.10+" /> {#optional-last-parameter}

方括号表示这个参数可以不写，不写时收到 `null`：

<<< @/../examples/src/main/java/com/ultikits/docs/town/StaffCommand.java#optional

- 一个格式只能有一个，而且在最后。
- 类型不能是 `int` 这样的基本类型，要写 `Integer`。
- 不要再写一个省略它的格式，例如同时有 `heal` 和 `heal [player]`。也不要在同一位置写固定的词，例如 `heal all`。这样会有歧义，命令会被拒绝。

## 离线玩家 {#offline-players}

`OfflinePlayer` 参数怎么查找玩家，取决于方法是不是[异步](./async)的：

| 方法 | 能找到谁 |
|---|---|
| 普通方法 | 在线玩家，以及服务器名字缓存里的玩家 |
| `@RunAsync`、`@AsyncCommand` | 还会向 Mojang 或代理查询其他名字 |

找不到时，发送者看到「没找到这个玩家」，方法不会运行。名字要写完整，不区分大小写。名字缓存默认最多 1,000 个，来过服务器的玩家也可能不在里面，所以封禁、转账这类命令请用异步方法。

::: danger 转账和封禁前，检查玩家是否来过
异步查询时，名字不存在或网络出错，服务器都可能返回一个临时编出来的 UUID，方法照常运行。请先用 `hasPlayedBefore()` 检查，或在自己的数据里核对这个 UUID。
:::

- 每个发送者同时只能查一个名字，全服最多四个。超过时提示稍后重试。
- 服务器没有开启正版验证时，UUID 由输入的名字算出来，大小写不同，UUID 也不同。

### 在命令之外查找玩家 <Badge type="info" text="7.10+" /> {#finding-players}

`Bukkit.getOfflinePlayer(名字)` 可能让主线程等待网络。服务和监听器里用 `PlayerLookup`，它可以注入：

```java
public void open(CommandSender sender, String name) {
    players.find(name).thenAcceptAsync(found -> {
        if (found.isEmpty()) {
            sender.sendMessage("No player has this name.");
            return;
        }
        showProfile(sender, found.get());
    }, scheduler.global()).exceptionally(failure -> {
        logger.warning("Player lookup failed: " + failure);
        return null;
    });
}
```

- 传入你自己的 `scheduler.global()`，后面的代码才在主线程运行，而且模块卸载后不再运行。
- 名字不存在和网络不通，得到的都是空结果。查询出错时，只有 `exceptionally` 或 `whenComplete` 会运行。
- 没缓存的名字一个一个排队查询。请给触发它的命令加上[冷却](./guards#cooldown)。
- 找到的玩家可能从没来过，同样用 `hasPlayedBefore()` 检查。

## 世界 {#worlds}

`World` 参数默认读取 `minecraft:the_nether` 这样的资源键。加上 `byName = true`，就能输入世界的名称 <Badge type="info" text="7.10+" />：

<<< @/../examples/src/main/java/com/ultikits/docs/town/StaffCommand.java#world

名称不区分大小写，带空格时要加引号。只能找到已经加载的世界。处理没加载的世界时，请用 `String`。

## 时长 <Badge type="info" text="7.10+" /> {#durations}

<<< @/../examples/src/main/java/com/ultikits/docs/town/StaffCommand.java#duration

单位是 `w`（周）、`d`（天）、`h`（小时）、`m`（分钟）和 `s`（秒），从大到小写，每个最多用一次。`30`、`1.5h`、`1m1h` 都会被拒绝，并告诉发送者正确的写法。

- `0s` 可以通过。不允许为零时请自己检查。
- 没有表示「永久」的写法。另写一个格式，例如 `tempban <player> permanent`。
- 时长有上限，所以例子里的加法不会溢出。

## 枚举 <Badge type="info" text="7.10+" /> {#enums}

<<< @/../examples/src/main/java/com/ultikits/docs/town/StaffCommand.java#enum

玩家输入 `hard` 或 `HARD` 都可以，补全列出全部小写的名称。输错时，回复列出可用的值，最多 20 个。

常量名就是玩家要输入的内容，改名会改变命令。要排除某几个值或换成别的名称，就写一个下面的解析器。

## 自定义类型 {#custom-type-parsers}

命令要读取你自己的类型时，写一个 `TypeParser`，加上 `@Component` <Badge type="info" text="7.10+" />：

<<< @/../examples/src/main/java/com/ultikits/docs/town/WarpParser.java

然后命令里直接写这个类型：

<<< @/../examples/src/main/java/com/ultikits/docs/town/WarpCommand.java#go

- `localized` 让每名玩家看到自己语言的提示。
- `suggestions` 是这个类型默认的补全。发送者可能是控制台或面板，用玩家的数据前先检查类型。
- `parse` 返回 `null` 时，发送者看到「不是有效的值」，命令不运行。
- 只影响你自己的命令。两个模块可以为同一个类型写不同的解析器。自己有几个时，`getPriority()` 大的生效。
- 参数写成 `<warps...>` 和 `Warp[]` 时，每个值分别读取。有一个读不出来，整条命令都不运行。
- 外部插件的解析器要放在主类所在的包或它的子包里。

::: danger 只查内存里的数据
`parse` 和 `suggestions` 在主线程运行，玩家每按一个键都可能调用。不要在里面查数据库、读文件或访问网络。
:::

需要让所有模块和插件都用同一个解析器时，在注册命令之前调用 `TypeParserRegistry.getInstance().register(…)`，停止时再注销它。类型相同时，优先使用你自己的 `@Component` 解析器。

## 保留引号和反斜杠 {#raw}

`String` 参数会去掉外面的引号，并处理 `\`。要一字不差地收到玩家输入的那个词，加上 `raw = true`：

```java
@CmdParam(value = "pattern", raw = true) String pattern
```

- 这时引号不能再包住空格，一次只读一个词。
- 只对 `String` 和有解析器的类型有效。写在别的类型或 `<text...>` 上时不起作用，控制台有一条警告。
- 输入 `"`、`@` 或 `\` 时，客户端可能标红，但命令仍能发送。
- 不换行空格（`U+00A0`）从控制台和面板发送时，会变成普通空格，一个词就成了两个。
