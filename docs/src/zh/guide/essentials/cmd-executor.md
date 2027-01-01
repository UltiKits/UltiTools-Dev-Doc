# 命令

写一个类，给方法加上注解，就有了一条命令。参数读取、Tab 补全、权限检查和错误提示都由 UltiTools 完成。模块和外部插件的写法一样。

## 第一条命令 {#first-command}

下面的类提供 `/home set <name>` 和 `/home go <name>`，`/h` 是它的别名：

<<< @/../examples/src/main/java/com/ultikits/docs/town/HomeCommand.java

- 类要继承 `BaseCommandExecutor`，并写上 `@CmdExecutor`。`alias` 的第一个是命令名，其余是别名。
- 每个 `@CmdMapping` 方法对应一种输入。`<name>` 的值会传给带 `@CmdParam("name")` 的参数。
- 构造函数里可以直接要你的服务，框架会[注入](../advanced/ioc-container)。
- 上面没有写权限，所以所有玩家都能用。

模块里不用再注册，框架会自动找到这个类。外部插件在 `onEnable()` 里调用 [`UltiToolsAPI.connect(this)`](../advanced/external-plugin-api) 就会注册，`plugin.yml` 里不用写 `commands:`。

命令没有出现时，先查这几处：

- 模块主类有没有写 [`@UltiToolsModule`](../advanced/auto-register)。
- 命令类有没有继承 `BaseCommandExecutor`。没有继承时，控制台有一条 `WARNING`。
- 控制台有没有 `[ULTI-4…]` 开头的错误，处理办法见[命令注册](./command/registration)。

## 命令格式 {#format}

| 写法 | 含义 |
|---|---|
| `set` | 固定的词，不区分大小写 |
| `<name>` | 必填参数 |
| `[name]` <Badge type="info" text="7.10+" /> | [可以省略的参数](./command/arguments#optional-last-parameter)，只能放在最后 |
| `<text...>` | 余下的全部内容，只能放在最后 |
| `""` | 只输入命令名，后面什么都没有 |

固定的词优先于参数。有 `accept` 和 `<name>` 两种格式时，`/trade accept` 一定匹配前一种。

::: warning 一个格式里不要重复用同一个参数名
写成 `transfer <player> <amount> <player>` 时，方法只收到最后一个玩家，控制台只有一条警告。请用 `<from>` 和 `<to>` 这样不同的名字。
:::

::: danger 一个格式写错，整个模块都不会加载
外部插件则是连接失败。哪些格式会被拒绝，见[被拒绝的格式](./command/registration#rejected-formats)。
:::

## 注解一览 {#annotations}

| 注解 | 写在哪里 | 属性 |
|---|---|---|
| `@CmdExecutor` | 类 | `alias` 必填；`permission`、`description`、`requireOp`、`manualRegister` |
| `@CmdMapping` | 方法 | `format` 必填；`permission`、`requireOp`、`description` |
| `@CmdParam` | 参数 | `value` 必填，是格式里的参数名；`suggest` 是[补全](./command/completion)；[`raw`](./command/arguments#raw)、[`byName`](./command/arguments#worlds) |
| `@CmdSender` | 参数 | 无。传入发送者，类型对不上时传入 `null` |
| `@CmdTarget` | 类、方法 | `PLAYER`、`CONSOLE`（所有不是玩家的发送者）或 `BOTH`（默认） |
| `@CmdSuggest` | 类 | 提供[补全方法](./command/completion#shared)的类 |
| `@CmdCD` | 类、方法 | 秒数，或 `config` 加 `key`，见[冷却](./command/guards#cooldown) |
| `@UsageLimit` | 类、方法 | `SENDER`、`ALL`、`NONE`；`ContainConsole`，见[执行锁](./command/guards#lock) |
| `@CmdConfirm` | 方法 | `seconds`、`message`，见[执行前确认](./command/guards#confirmation) |
| `@RunAsync`、`@AsyncCommand` | 方法 | 见[异步命令](./command/async) |

参数写 `@CmdSender Player` 并不能挡住控制台，那时你收到的是 `null`。只给玩家用的命令要写 `@CmdTarget(CmdTarget.CmdTargetType.PLAYER)`。

## 权限与发送者 {#permissions}

```java
@CmdExecutor(alias = {"home"}, permission = "town.home")
public class HomeCommand extends BaseCommandExecutor {
    @CmdMapping(format = "clear", permission = "town.home.clear")
    public void clear(@CmdSender Player player) { /* … */ }
}
```

- 类和方法都写了权限时，两个都要有。
- `requireOp = true` 要求发送者是管理员（OP）。
- 方法上的 `@CmdTarget` 只能比类上的更严。放宽它，或在玩家和控制台之间切换时，这个类不会注册，错误码是 `ULTI-4018`。

### 权限的默认值 {#permission-defaults}

没有声明过的权限只有管理员（OP）才有。要让普通玩家不经服主设置就能用，请声明它的默认值。模块写在自己的 `plugin.yml` 里 <Badge type="info" text="7.10+" />：

```yaml
permissions:
  town.home:
    description: Use /home
    default: true
  town.home.clear:
    description: Delete all homes
    default: op
```

`default` 可以是 `true`、`false`、`op` 和 `not op`，不写就是 `op`。服主在 `permissions.yml` 里写过的权限以服主的为准，控制台会有一条 `ULTI-6000` 警告。

外部插件照常在 `plugin.yml` 或 `paper-plugin.yml` 里写 `permissions:`，由服务器注册。

::: warning 从旧版本升级前检查这一段
7.10.0 之前，模块的 `permissions:` 不起作用。升级后它会生效：`default: true` 会让所有人都能用，`default: false` 会让管理员也不能用。
:::

### 权限里的数字 <Badge type="info" text="7.10+" /> {#permission-numbers}

让服主用 `home.max.5` 这样的权限设置上限：

```java
int homes = PermissionLimits.highest(player, "home.max").orElse(3);
```

它返回玩家拥有的最大数字，没有时用你的默认值。只是管理员，或只有 `home.max.*`，都不算有数字。「不限数量」要用另一个权限检查。请在服务器线程上调用。

::: warning 不要在 plugin.yml 里声明带数字的权限
声明了 `home.max.1`，管理员就会自动拥有它，得到的上限是 1，而不是你的默认值。
:::

### 玩家看得见哪些命令 {#visibility}

没有类上的权限时，整条命令从补全里消失，输入后提示命令不存在。没有方法上的权限时，这个子命令不出现在补全里；但是输入完整的命令后，回复会写出缺少哪个权限。

::: warning 方法上的权限不能隐藏子命令
玩家猜中名字后，能从回复知道这个子命令存在。名字也要保密时，把它放进另一个命令类，在类上写权限。
:::

在线玩家的权限变了以后，补全要等他重新登录或执行 `/minecraft:reload` 才更新。运行命令时总是检查当前的权限。

## 帮助 <Badge type="info" text="7.10+" /> {#generated-help}

没有重写 `handleHelp` 时，`/home help` 由框架生成。给方法写上说明：

```java
@CmdMapping(format = "clear", permission = "town.home.clear",
        description = "town:help.clear")
```

```text
/home 的命令：
/home set <name>
/home clear - 删除全部的家
```

- 方法的 `description` 是[语言文件](./messages)里的键，写成 `<命名空间>:<路径>`，不能直接写文字。类上的 `description` 可以直接写文字。
- 发送者用不了的命令不列出。
- 按格式排序，不分页。想自己排版时重写 `handleHelp(CommandSender)`。
- `help` 这个词留给帮助使用。要换一个词，重写 `getHelpCommand()`。

模块要写 `api-version: 71000` 或更高。在更早的 UltiTools 上，没有 `handleHelp` 的类在请求帮助时会出错。

## 测试命令 {#tests}

[测试包](../advanced/testing)可以不启动服务器就运行命令：

```java
@UltiToolsTest(TownModule.class)
class HomeCommandTest {
    @Test
    void savesAHome(ServerMock server) {
        PlayerMock player = server.addPlayer();
        player.performCommand("home set base");
        assertEquals("Saved home base", player.nextMessage());
    }
}
```

外部插件写 `@UltiToolsTest(externalPlugins = TownPlugin.class)`。直接调用命令方法也能测试，但那样不经过参数读取和权限检查。补全在玩家屏幕上的样子，要在真正的服务器上看。

## 各页内容 {#pages}

| 页面 | 回答的问题 |
|---|---|
| [命令参数](./command/arguments) | 玩家、物品、时长等参数怎么写，怎样支持自己的类型 |
| [Tab 补全](./command/completion) | 怎样给出自己的候选值 |
| [冷却、锁与确认](./command/guards) | 怎样限制使用、先问一句、拒绝并说明原因 |
| [异步命令](./command/async) | 查数据库、访问网络时怎样不卡服 |
| [执行配置里的命令](./command/configured) | 怎样执行服主写在配置里的命令 |
| [命令的回复](./command/replies) | 框架会回复什么，怎样修改文字 |
| [命令注册](./command/registration) | 命令重名、名字来自配置、格式被拒绝怎么办 |

标题旁的小标记表示这个功能从哪个版本开始有。模块的 `api-version` 要写到对应的级别：`7.10+` 写 `71000`，`7.13+` 写 `71300`。外部插件要求服务器安装那个版本或更高的 UltiTools。

## 旧链接去哪了 {#moved}

本页原来的内容分到了上面几页。打开旧链接会自动转到新位置；没有转过去时，在这里查找。

| 现在的页面 | 原来的标题 |
|---|---|
| 本页 | [基本用法](#first-command){#基本用法 .moved-anchor}、[注解参考](#annotations){#注解参考 .moved-anchor}、[权限与回复](#permissions){#权限与回复 .moved-anchor}、[可见性](#visibility){#可见性 .moved-anchor}、[权限默认值](#permission-defaults){#权限默认值 .moved-anchor}、[命令测试](#tests){#命令测试 .moved-anchor} |
| 命令注册 | [命令引擎](./command/registration){#命令引擎 .moved-anchor}、[注册与归属](./command/registration){#注册与归属 .moved-anchor}、[启动后注册的命令](./command/registration#late){#启动后注册的命令 .moved-anchor}、[命令名来自配置文件](./command/registration#runtime-labels){#runtime-labels .moved-anchor}、[独立的命令标签](./command/registration#own-labels){#独立的命令标签 .moved-anchor}、[被拒绝的格式](./command/registration#rejected-formats){#被拒绝的格式 .moved-anchor} |
| 命令参数 | [参数](./command/arguments){#参数 .moved-anchor}、[可选的末尾参数](./command/arguments#optional-last-parameter){#可选的末尾参数 .moved-anchor}、[按名称指定世界](./command/arguments#worlds){#按名称指定世界 .moved-anchor}、[离线玩家名](./command/arguments#offline-players){#离线玩家名 .moved-anchor}、[在自己的代码里按名字查找玩家](./command/arguments#finding-players){#在自己的代码里按名字查找玩家 .moved-anchor}、[时长](./command/arguments#durations){#时长 .moved-anchor}、[原样参数](./command/arguments#raw){#原样参数 .moved-anchor}、[枚举参数](./command/arguments#enums){#枚举参数 .moved-anchor}、[自定义类型解析器](./command/arguments#custom-type-parsers){#自定义类型解析器 .moved-anchor} |
| Tab 补全 | [Tab 补全](./command/completion){#tab-补全 .moved-anchor}、[含空格的候选值](./command/completion#values-that-contain-spaces){#含空格的候选值 .moved-anchor} |
| 命令的回复 | [框架回复](./command/replies){#框架回复 .moved-anchor}、[回复语言与消息键](./command/replies#message-keys){#回复语言与消息键 .moved-anchor} |
| 冷却、锁与确认 | [校验、冷却与执行锁](./command/guards){#校验、冷却与执行锁 .moved-anchor}、[冷却与执行锁](./command/guards#cooldown){#冷却与执行锁 .moved-anchor}、[执行前确认](./command/guards#confirmation){#confirmation .moved-anchor}、[拒绝并说明原因](./command/guards#refusals){#refusals .moved-anchor}、[命令失败处理](./command/guards#failures){#command-failure-handling .moved-anchor}、[配置项绑定的冷却时间](./command/guards#cooldown-from-config){#配置项绑定的冷却时间 .moved-anchor} |
| 异步命令 | [执行线程与卸载](./command/async){#执行线程与卸载 .moved-anchor} |
| 执行配置里的命令 | [执行配置中的命令](./command/configured){#执行配置中的命令 .moved-anchor} |
