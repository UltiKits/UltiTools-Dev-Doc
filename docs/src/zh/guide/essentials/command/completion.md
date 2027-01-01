# Tab 补全

固定的词、在线玩家、物品、世界和枚举，UltiTools 都会自动补全。本页说明怎样给出你自己的候选值。

## 选择方法 {#choosing}

| 候选值从哪里来 | 用什么 |
|---|---|
| 你的数据，例如玩家自己的家 | [写一个补全方法](#method) |
| 在线玩家、世界、物品的名称，但参数是 `String` | [内置的 `@` 键](#built-in) |
| 你自己的类型，很多命令都用 | [解析器的 `suggestions`](./arguments#custom-type-parsers) |
| 几个命令类共用一个方法 | [`@CmdSuggest`](#shared) |
| 一个类里所有没写 `suggest` 的参数 | [重写 `suggest`](#override) |

::: danger 补全时只查内存里的数据
玩家每按一个键，都可能在主线程上调用你的代码。不要在里面查数据库、读文件或访问网络。
:::

## 补全方法 {#method}

把方法名写进 `suggest`：

```java
@CmdMapping(format = "go <name>")
public void go(@CmdSender Player player,
               @CmdParam(value = "name", suggest = "names")
               String name) { /* … */ }

public List<String> names(Player player) {
    return homes.names(player);
}
```

直接返回全部候选值就行。框架会留下和已输入内容开头相同的，也会给带空格的值加上引号。

方法的参数只能是下面几种。`String` 是正在输入的那一段，`String[]` 是命令后面的全部参数：

| 所有发送者都能用 | 只有玩家能用 |
|---|---|
| `()`、`(String)` | `(Player)` |
| `(CommandSender)` | `(Player, String)` |
| `(CommandSender, String)` | `(Player, Command, String[])` |
| `(CommandSender, Command, String[])` | |

返回 `List<String>`。写成别的参数时，模块不会加载。[面板](../../advanced/panel-integration#command-completion)也会请求补全 <Badge type="info" text="7.11+" />，那时的发送者不是 `Player`。

## 内置的候选值 {#built-in}

| `suggest` 写 | 候选值 |
|---|---|
| `@players` | 在线玩家的名字 |
| `@worlds` | 已加载世界的名称 |
| `@materials`、`@blocks`、`@items` | 全部材质、只有方块、只有物品，都是 `STONE` 这样的大写名称 |
| `@boolean` | `true`、`false` |
| `@toggle` | `on`、`off`、`enable`、`disable` |

`@materials` 这三个和 `@toggle` 要配 `String` 参数。`Material` 和 `boolean` 参数自带的补全已经够用，它们读不了这些写法。

可以增加自己的键：在一个 Bean 的 `@PostConstruct` 方法里调用 `TabCompletionManager.getInstance().register("@warps", completer)`。在 `registerSelf()` 里注册就太晚了。键写错或没有注册时，模块不会加载，错误码是 `ULTI-4007`。

## 几个类共用补全方法 {#shared}

框架先在命令类里找方法，找不到时再去 `@CmdSuggest` 写的类里找：

```java
@CmdSuggest({WarpSuggestions.class})
@CmdExecutor(alias = {"warpadmin"})
public class WarpAdminCommand extends BaseCommandExecutor { /* … */ }
```

`WarpSuggestions` 要是一个 Bean，例如带 `@Component`。`@CmdSuggest` 只能写在类上，写在方法上没有效果。这个办法只适用于模块。外部插件请把方法写在命令类里，或用[解析器](./arguments#custom-type-parsers)。

两处都找不到时，模块会把 `suggest` 的文字当作提示显示，它也可以是[语言文件](../messages#module-annotation-text)里的键。外部插件不显示。方法名写错时，你看到的就是这段文字。

## 用一个方法处理全部参数 {#override}

没写 `suggest` 的参数，会调用命令类的 `suggest` 方法：

```java
@Override
protected List<String> suggest(
        CommandSender sender, String label, String[] args) {
    return args.length == 2 ? warps.names() : null;
}
```

- `args` 里包括正在输入的那一段，它在最后。
- 返回 `null`，用这个类型自带的补全。
- 返回空列表，就是没有候选值。

## 带空格的值 <Badge type="info" text="7.10+" /> {#values-that-contain-spaces}

返回 `my home` 这样的原文。玩家选中后，输入框里是 `"my home"`，方法收到 `my home`。不要自己加引号。

- 前面已经输完的带引号参数，在 `args` 里是一个元素，没有引号。
- 在没闭合的引号里补全时，先用去掉引号的内容调用你的方法，例如 `my ho`。没有匹配的值时，再按空格拆开调用一次。
- `raw = true` 的参数、`<text...>` 和 `String`、枚举、`World`、自定义类型以外的参数，不会自动加引号。

## 看不到候选值的时候 {#troubleshooting}

- 发送者没有权限时，这个子命令和它的参数都不补全。权限刚改过时，让玩家重新登录。
- 两个格式在同一位置用同一个参数，而且都写了 `suggest` 时，候选值合在一起显示。
- 输入里有控制字符时，不返回任何候选值。
- 补全方法抛出异常时，没有候选值，错误写在控制台。
