# 占位符

自 v7.14.0 起，`@Placeholder` 可以把一个方法变成 PlaceholderAPI 占位符。服主可以在计分板、聊天格式或全息文字中显示你的数据，例如 `%mymine_coins%`。你不需要编写 `PlaceholderExpansion` 类，不需要调用注册方法，也不需要依赖 PlaceholderAPI。

如果要在自己的文字中读取其他插件的占位符，请使用 [`PlaceholderApiText`](../essentials/messages#placeholderapi-text)。

## 基本用法

给[单例 Bean](./ioc-container)（例如 `@Service` 类）的方法加上注解：

```java
package com.example.mine;

import com.ultikits.ultitools.annotations.Placeholder;
import com.ultikits.ultitools.annotations.Service;
import org.bukkit.OfflinePlayer;

@Service
public class CoinPlaceholders {
    private final CoinStore coins;

    public CoinPlaceholders(CoinStore coins) {
        this.coins = coins;
    }

    @Placeholder("coins")
    long coins(OfflinePlayer player) {
        return coins.balance(player.getUniqueId());
    }

    @Placeholder("top_{rank}")
    String top(int rank) {
        return coins.nameAtRank(rank);
    }

    @Placeholder(value = "title", anyThread = true)
    String title(OfflinePlayer player) {
        return coins.title(player.getUniqueId());
    }
}
```

`CoinStore` 代表你自己的一个组件，它把这些数据保存在内存中。在名为 `MyMine` 的模块里，这个类提供三个占位符：

| 占位符 | 结果 |
| --- | --- |
| `%mymine_coins%` | 玩家的金币数 |
| `%mymine_top_3%` | 第 3 名的名字 |
| `%mymine_title%` | 玩家的称号，在其他线程上也会当场计算 |

### 模块

请在模块的 `plugin.yml` 中声明 `api-version: 71400`。旧版框架会忽略这个注解，占位符会缺失而没有任何报错。见[按 API 级别选择版本](./module-versioning#按-api-级别选择版本)。

### 外部插件

同样的类可以用于继承 `JavaPlugin`、声明 `depend: [UltiTools]` 并连接到框架的插件。请把它放在插件主类所在的包或其子包中：

```java
package com.example.myplugin;

import com.ultikits.ultitools.api.UltiToolsAPI;
import org.bukkit.plugin.java.JavaPlugin;

public final class PlaceholderPlugin extends JavaPlugin {
    @Override
    public void onEnable() {
        // Finds the @Service classes in this package and below, and registers their placeholders.
        UltiToolsAPI.connect(this);
    }

    @Override
    public void onDisable() {
        UltiToolsAPI.disconnect(this);
    }
}
```

此时前缀来自插件名。请在你的文档中写明插件需要 UltiTools 7.14.0 或更高版本。

## 线程 {#threads}

默认情况下，你的方法只在服务器线程上运行，因此可以使用 Bukkit API。许多聊天、Tab 列表和计分板插件会在其他线程上请求占位符。它们得到的是上一次请求时算出的文字，而不是新算的：

- 其他线程第一次请求某个占位符和某个玩家时，得到空文字，随后在下一个 tick 计算。
- 之后每次请求都返回上一次的文字，并开始下一次计算。因此每秒显示一次的文字会晚一秒；聊天前缀显示的是该玩家上一次发言时算出的值。
- 服务器线程上的请求会当场计算，同时更新保存的文字。
- 框架为每个模块或插件最多保存 10,000 条这样的文字，超出时先丢弃最久未使用的。

如果方法只以线程安全的方式读取内存（例如 `ConcurrentHashMap`），请设置 `anyThread = true`。此时它直接在请求的线程上计算，结果总是最新的。称号和聊天前缀应当使用它。这样的方法里不要调用 Bukkit API。模块或插件卸载期间，它可能仍在运行。

::: warning 不要访问存储或网络
计分板可能每秒多次请求同一个占位符。无论是否设置 `anyThread`，都不要在方法中读取数据库或访问网络。请返回你的代码保存在内存中的值。
:::

## 前缀 {#prefix}

第一个 `_` 之前的部分是前缀。框架从模块名或插件名得出前缀：转为小写，只保留 `a-z` 和 `0-9`。`MyMine` 变成 `mymine`，`My_Shop` 变成 `myshop`。

要使用别的前缀，请写 `@Placeholder(value = "coins", prefix = "mine")`。它可以包含 ASCII 字母、数字、`-` 和 `.`，不能包含 `_`，不区分大小写。如果名称中没有任何可用字符（例如中文名），必须设置 `prefix`。

以下前缀属于常用扩展和框架自身，会被拒绝：`player`、`server`、`math`、`vault`、`localtime`、`rel` 和 `ultitools`。

如果别的扩展已经使用这个前缀，那个扩展继续工作，你的占位符不会注册。日志中的警告会写明前缀和对方的扩展。

## 名称与参数 {#parameters}

名称可以包含字母、数字、`_`、`-`、`.`、`:` 和花括号中的参数。两个参数之间必须有固定文字。

- 方法为每个 `{参数}` 接收一个 `String`、`int` 或 `long`，顺序相同。
- 第一个参数可以是玩家。使用 `OfflinePlayer` 时，也会为不在线的玩家计算；使用 `Player` 时，不在线的玩家得到空文字。
- 不符合要求的请求不会得到回答，占位符保持原样。例如参数是 `int` 时的 `%mymine_top_x%`，以及超出范围的数字。
- 名称的固定部分不区分大小写，参数值保留大小写。不要给参数值中的 `??` 赋予含义，它是保留的写法。
- 靠前的参数取尽可能短的文字。`between_{a}:{b}` 把 `between_x:y:z` 解析为 `x` 和 `y:z`。`{name}_{page}` 的页码为 `int` 时，`a_b_3` 解析为 `a_b` 和 `3`。
- 多个名称同时匹配时，优先选择没有参数的，其次选择固定文字更多的。同一个模块或插件中两个结构相同的名称会被拒绝。

## 返回值 {#results}

方法返回 `String`、`int`、`long`、`double`、`boolean` 或它们的包装类型。

| 返回值 | 文字 |
| --- | --- |
| `int`、`long` | 数字，不分组 |
| `double` | 最多两位小数，四舍五入，不分组，不带末尾的零。需要其他格式时请返回 `String` |
| `boolean` | PlaceholderAPI 的 `config.yml` 中设置的词，默认为 `yes` 和 `no` |
| `null`、`NaN`、无穷大 | 空文字 |
| 抛出异常 | 空文字，并记录带堆栈的警告，每个方法每分钟最多一次 |

服务器上的任何插件和任何文字都可以读取任意玩家的任意占位符。不要把私密数据做成占位符。由玩家自己填写的文字（例如称号）无论在哪里显示都不可信。

## 注册 {#registration}

占位符在加载或连接的最后阶段注册，晚于命令和监听器。执行 `/papi reload` 后它们仍然有效，模块卸载或插件断开连接时移除。

- 框架只读取启动时创建的单例 Bean 及其父类中的注解。写在其他类、原型 Bean 或延迟创建的 Bean 中不起作用，也没有任何提示。方法可以是任意可见性，但不能是静态方法。
- 声明有误时，模块不会加载，外部插件的 `connect` 会抛出异常，信息中写明是哪个方法。没有安装 PlaceholderAPI 的服务器上也是如此。
- 模块主类和插件主类不能声明占位符，请把方法移到组件中。
- 没有安装 PlaceholderAPI 时不会注册任何内容，其他功能照常工作。
- 如果服主在服务器运行时安装、替换或重新启用 PlaceholderAPI，占位符要在重启后才会恢复。

`/papi info mymine` 会列出所有名称，作者一栏显示模块名或插件名。

## 已有的扩展 {#existing-expansions}

你自己编写并注册的 `PlaceholderExpansion` 类继续有效，不需要替换。它仍然要覆盖 `persist()` 并返回 `true`，否则服主执行 `/papi reload` 时会被移除。

如果要用注解替换它，请在同一个版本中移除旧的注册代码；前缀与默认值不同时，用 `prefix` 保留原来的前缀。如果旧扩展是 PlaceholderAPI 的 `expansions` 目录中的 JAR，请提醒服主删除该文件，因为一个前缀只能由一个扩展使用。
