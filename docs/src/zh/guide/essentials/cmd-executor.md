# 命令执行器

本页介绍自 v7.0.0 起的命令行为。旧版 Bukkit 命令封装见 [6.5.0 归档指南](/zh/v6.5.0/guide/essentials/cmd-executor.html)。

## 基本用法

继承 `BaseCommandExecutor`，用 `@CmdExecutor` 声明命令，并实现 `handleHelp(CommandSender)`。自 v7.10.0 起可以不写 `handleHelp`，由框架[生成帮助](#generated-help)。`@CmdMapping` 方法接收已转换为声明类型的参数，不需要实现 Bukkit 的 `onCommand`。

自 v7.5.0 起，扫描到标有 `@CmdExecutor` 的类时，如果它既不继承 `BaseCommandExecutor` 也不实现 `BrigadierCommand`，框架会记录一条 `WARNING`，标明类名和所属模块或已连接的外部插件。该类仍注册为 Bean，不会注册为命令。要使用注解声明命令，请继承 `BaseCommandExecutor`。

自 v7.6.0 起，如果类上的注解带有 `@CmdExecutor`，该类也会接受这项检查。注解声明本身不产生告警。

<<< @/../examples/src/main/java/com/ultikits/docs/command/ExampleCommand.java

例如，在标注 `@CmdExecutor(alias = {"point"})` 的类中，下面的映射实现 `/point add <name>`。即使类允许非玩家调用，方法级的发送者限制也能保证这里取得 `Player`：

```java
@CmdTarget(CmdTarget.CmdTargetType.PLAYER)
@CmdMapping(format = "add <name>", permission = "point.add")
public void addPoint(@CmdSender Player player, @CmdParam("name") String name) {
    player.sendMessage("Point: " + name);
}
```

### 注解参考

| 注解 | 属性与默认值 |
|---|---|
| `@CmdExecutor`（类） | 必填 `alias`，至少含一个标签。首个是主标签，其余是别名。`permission` 和 `description` 默认为 `""`，`requireOp` 和 `manualRegister` 默认为 `false`。 |
| `@CmdMapping`（方法） | 必填 `format`；`""` 映射只有根标签的调用。`permission` 默认为 `""`，`requireOp` 默认为 `false`。`description`（v7.10.0+）默认为 `""`，见[自动生成的帮助](#generated-help)。 |
| `@CmdParam`（参数） | 必填 `value`，对应 `format` 中的参数名。`suggest` 默认为 `""`。 |
| `@CmdSender`（参数） | 无属性。类型匹配时注入发送者，否则注入 `null`。未标注的 `CommandSender` 子类型参数也可接收发送者；参数类型本身不限制谁能调用。 |
| `@CmdTarget`（类或方法） | 必填 `value`：`PLAYER`、`CONSOLE`（所有非玩家发送者）或 `BOTH`。类未标注时默认 `BOTH`；方法未另设限制时使用类级目标。 |
| `@CmdSuggest` | 必填 `value`，即提供者类的数组。写在执行器类上：补全查找读取类上的标注，不读取映射方法上的标注。 |
| `@CmdCD`（类或方法） | `value` 默认为 `0` 秒，`key` 默认为 `""`，`config` 默认为 `AbstractConfigEntity.class`。 |
| `@UsageLimit`（类或方法） | 必填 `value`：`SENDER`、`ALL` 或 `NONE`。`ContainConsole` 默认为 `true`。 |
| `@CmdConfirm`（方法，v7.10.0+） | `seconds` 默认为 `30`（1 到 43200），`message` 默认为 `""`。见[执行前确认](#confirmation)。 |
| `@RunAsync`（方法） | 无属性。 |
| `@AsyncCommand`（方法） | 默认 `showProcessing = true`、`processingMessageKey = ""`、`timeout = 30` 秒。 |

## 命令引擎

### 注册与归属

框架把注解编译成字面量节点和类型化参数节点，在 `LifecycleEvents.COMMANDS` 事件中把命令树交给 Paper。框架不再通过反射构造 `PluginCommand`，也不修改 Bukkit 的私有命令表。

- 模块扫描得到的执行器 Bean 会自动注册，除非模块通过 `@UltiToolsModule(cmdExecutor = false)` 关闭[自动注册](/zh/guide/advanced/auto-register)，或执行器设置 `manualRegister = true`。手动注册时，将执行器保留在模块容器中并设 `manualRegister = true`，在模块的 `registerSelf()` 中调用 `getCommandManager().register(this, ExampleCommand.class)`。管理器从容器中取 Bean；未标注 `@CmdExecutor` 的执行器不会注册。
- [外部 Paper 插件](/zh/guide/advanced/external-plugin-api)应声明依赖，让 UltiTools 先启用，再在 `JavaPlugin.onEnable()` 中调用 `UltiToolsAPI.connect(this)`。连接时的注册会将合格的 Bean 交给同一个 Paper 事件处理，正常启动时可赶上首次事件。这些注解命令无需在外部插件的 `plugin.yml` 中声明 `commands:`。同时声明同名 Bukkit 命令时的实测调用结果见[命令注册](/zh/guide/advanced/external-plugin-api#命令注册)。手动注册方法仅适用于模块。
- 两种所有者都可以提供实现 `com.ultikits.ultitools.command.BrigadierCommand` 的容器 Bean。`node()` 返回 `LiteralCommandNode<CommandSourceStack>`，每次注册调用一次；`aliases()` 和可返回 `null` 的 `description()` 可选。Bean 按实例去重。手写树需要自行检查权限和提供补全，不使用注解校验器、冷却或 `@CmdParam` 补全。自 v7.13.0 起，手写树中也可以[拒绝并说明原因](#refusals)。指向所提供命令树以外的重定向目标不受卸载控制，也不会随实例替换而重新绑定；请通过下次命令事件或重启刷新。

模块的 `@CmdExecutor` 的 `description` 可以写成消息路径，注册时从该模块的消息目录解析。解析不到时使用原文。外部执行器的 `@CmdExecutor` 描述始终使用原文。[外部插件消息 API](/zh/guide/advanced/external-plugin-api)不会让这个描述或自动补全提示从外部插件的消息目录解析。`@CmdMapping` 的 `description`（自 v7.10.0 起）则不同：对模块和外部插件，它都是消息键，见[自动生成的帮助](#generated-help)。

### 启动后注册的命令

首次命令事件后，Paper 已收到命令树结构。注销所有者会隐藏其命令树并阻止执行。实际注册签名相同的替换实例时，可重新绑定到已有结构。新根命令或签名不同的替换命令要等到 `/minecraft:reload` 或重启才可用。

自 v7.7.2 起，模块或插件重新连接后，如果手写命令的参数设置或自定义解析器发生变化，要等到下一次 Paper 命令事件才会启用。即使复用同一个解析器实例，也要在重新连接时再次注册。可用 `/minecraft:reload` 或重启启用新命令树；`/ul reload` 不注册命令树。

自 v7.1.0 起，本页所列的命令声明诊断分三行：`What happened:` 描述具体情况，`How to fix:` 给出该错误码的修复建议，`Where to read:` 指向 UltiTools-API JAR 内的错误码文档。以下是启动后注册命令的完整警告；后续示例只列首行。

```text
[ULTI-4020] What happened: Command /<label> from <owner> (<executor class>) was registered after start-up and will stay inactive until the next Paper command lifecycle.
How to fix: Register the command during module startup or, for an external plugin, call UltiToolsAPI.connect(this) during onEnable(), before Paper builds its initial command tree. To activate a late binding, run /minecraft:reload or restart the server.
Where to read: META-INF/ultitools-docs/errors/ULTI-4020.md in the UltiTools-API JAR
```

自 v7.10.0 起，UltiTools 命令之间的标签冲突按以下规则处理：

- **根标签已被占用。** 框架记录一条 `SEVERE` 日志，只拒绝这个命令，不影响该所有者的其他命令。同一模块或插件中两个命令类使用同一根标签时也是如此；v7.10.0 之前，后注册的类会替换先注册的类，且没有任何日志。先注册的命令保留根标签：模块在 `registerSelf()` 中注册的类在前，随后是扫描到的注解执行器，最后是 `BrigadierCommand` Bean，两组各按 Bean 名称顺序注册。要在一个根标签下放多个子命令，请把 `@CmdMapping` 方法写在同一个执行器类中。
- **只有别名被占用。** 框架去掉该别名，记录一条 `WARNING` 日志，并注册命令的其余部分。v7.10.0 之前，别名被其他所有者占用时会拒绝整个命令。先注册的命令保留别名，因此结果可能取决于加载顺序。如果占用别名的所有者在服务器运行中被卸载，需要重启，另一个命令才能用上该别名，`/minecraft:reload` 不起作用。在同一模块或插件内，根标签优先于别名。

如果 Paper 注册器未注册请求的标签，框架也会记录一条 `WARNING` 日志：

```text
[ULTI-4017] What happened: Command /<label> from <owner> (<executor class>) conflicts with <previous owner> (<previous class>); rejected.
[ULTI-4017] What happened: Alias /<alias> of /<label> from <owner> (<executor class>) is already used by <holding owner> (<holding class>); the alias was dropped and /<label> still works.
[ULTI-4019] What happened: Command label /<label> from <owner> (<executor class>) was not registered by Paper (label occupied).
```

自 v7.10.0 起，框架用两种 `INFO` 日志说明命令缺失或行为改变的原因：

- 启动完成后，用一行列出设置了 `manualRegister = true` 但始终没有注册的执行器。
- 根标签或别名与原版命令同名时，用一行说明是哪个命令替换了它。原版命令仍可加 `minecraft:` 前缀使用，例如 `/minecraft:clear`。

`/minecraft:reload` 重载数据包并重新触发命令事件。`/ul reload` 不重建执行器、不重新绑定命令树，也不应用条件注册配置的变动；这类变动需要重启。框架不会自行重载数据包。安装或更新模块 JAR 仍需重启：Paper 会保留参数类型实例，包括其中持有的自定义解析器。Bukkit 的插件 `/reload` 与热重载不受支持。

### 命令名来自配置文件 {#runtime-labels}

假设服主在文件里列出菜单，每个菜单都要能用命令打开。推荐用一条固定命令加参数，例如 `/menu open <名称>`，并用这份列表补全参数。重载配置后新条目马上能用，玩家在补全里能看到它，名为 `stop` 的条目也不会替换服务器命令。模块和已连接的外部插件都可以使用这个执行器：

<<< @/../examples/src/main/java/com/ultikits/docs/menus/MenuCommand.java

`MenuService#names()` 每次调用都从配置对象读取列表。

#### 独立的命令标签

如果每个条目必须有自己的标签，例如 `/shop`，上次命令事件之后新增的标签需要执行 `/minecraft:reload` 或重启才可用。`/minecraft:reload` 会重载服务器的全部数据包，所以框架不会自动执行它。下面的示例为每个标签保留一个 Bean。标签使用小写，不含空格。注意，标签可能替换同名的服务器命令。

跳过你自己的命令已使用的标签和别名，示例对 `menu` 就是这样处理的。在 v7.9.0 及更早版本中，标签为 `menu` 的 Bean 会替换 `/menu` 命令，没有消息指出冲突，删除条目后也要重启才能恢复该命令。自 v7.10.0 起，先注册的命令保留主标签。这里先注册的是 `/menu`，这个 Bean 会被拒绝，并记录一条写明两个类的 `ULTI-4017` 错误。别名不受保护：在所有版本中 Bean 都会占用它，自 v7.10.0 起会记录一条警告。

<<< @/../examples/src/main/java/com/ultikits/docs/menus/MenuLabel.java

<<< @/../examples/src/main/java/com/ultikits/docs/menus/MenuModule.java

| 修改文件后执行 `/ul reload <模块名>` | 结果 |
|---|---|
| 新增条目 | `/menu open <名称>` 马上可用。`/<名称>` 在 `/minecraft:reload` 或重启之前仍是未知命令。 |
| 删除条目 | `/<名称>` 马上被拒绝，因为 `requires` 读取当前列表。标签本身仍被占用：被它替换的服务器命令要重启后才恢复。 |
| 在重启之前加回已删除的条目 | `/<名称>` 马上恢复可用。 |

`ReloadReport#partial` 把提醒写进 `/ul reload <模块名>` 的回复，执行命令的人能直接看到。只有首次加入标签的那次重载会显示提醒。每次重载时，控制台都会为每个等待中的标签记录一条 `ULTI-4020` 警告。

`getCommandManager()` 的其他公开方法用于这一场景时有以下限制：

- `unregisterAll(this)` 隐藏该模块的全部命令。没有移除单个标签的方法。随后调用 `registerAll(this)` 会恢复形式未变的命令。
- `register(this, type, permission, description, aliases...)` 可以接受运行时才知道的标签。别名属于命令形式的一部分：给运行中的命令增加别名，会使整条命令（包括原有标签）停用，直到下一次命令事件。

外部插件不能在已有连接上继续注册命令。需要独立标签时，可以直接使用 Paper 的 API。Paper 在启动时和每次 `/minecraft:reload` 时都会运行这个处理器，所以它总是读取当前列表。这里同样要跳过你自己的命令标签：

```java
// 在 onEnable() 中
getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
    for (String label : menuNames()) {
        event.registrar().register(Commands.literal(label)
                .requires(source -> source.getSender() instanceof Player && menuNames().contains(label))
                .executes(context -> {
                    openMenu((Player) context.getSource().getSender(), label);
                    return Command.SINGLE_SUCCESS;
                })
                .build());
    }
});
```

### 被拒绝的格式 {#被拒绝的格式}

以下格式会在编译时被拒绝：规范化后路径相同（包括同一类中的重复格式）、同一父节点下有不同名称或类型的参数、字面量与参数的节点名相同、`@CmdParam` 与占位符不匹配、类型不受支持，以及 `<name...>` 不在末尾或类型不合法。不同节点名的字面量和参数可以共用一个父节点，但[可选参数](#可选的末尾参数)所在的位置除外。子类可以替换继承的映射。另一个映射不能与省略贪婪参数后得到的执行路径重合。

如果格式多次使用同一个必需参数名，例如 `swap <key> <count> <key>`，命令不会被拒绝，但方法只收到最后一个值。因此 `transfer <player> <amount> <player>` 只对第二个玩家生效。自 v7.13.1 起，注册时会为每个重复的名称记录一条警告，写明模块或外部插件、方法和格式。请为每个占位符使用各自的名称和各自的 `@CmdParam`。同样自 v7.13.1 起，在发给玩家的命令树中，后一个参数的名称带有下划线，例如 `<key_>`，输入这样的命令也不再使玩家的游戏关闭。`minecraft:help` 和客户端显示参数名时都使用这个名称。

编译失败只回滚出错的模块或外部插件连接，不影响其他所有者的命令。框架以 `SEVERE` 级别记录注册失败。错误码取决于具体原因，`How to fix:` 行给出该错误码的修复建议。自 v7.1.0 起，首行会说明已注销该所有者的全部命令：

```text
[ULTI-<code>] What happened: Cannot register command for <owner>; every command of <owner> was unregistered: <detail>
```

格式被拒绝时，`<detail>` 为 `<class>#<method> [<format>]: <reason>`。对于 `ULTI-4016`，若参数异名，原因为 `competing parameter '<name>' with '<sibling>' in <sibling method>`。自 v7.1.0 起，若同名参数的类型或是否为 `<name...>` 形式不同，原因会列出双方的类型，例如 `competing parameter 'n' (java.lang.String) with 'n' (int) in count`；若某个参数是 `<name...>` 形式的贪婪参数，其类型后会加上 `, greedy`。其他格式错误的原因包括 `duplicate path with <other method>` 和 `greedy parameter must be last: <part>`。

自 v7.1.0 起，不带具体诊断码的编译失败使用 `ULTI-4022`（`Command registration failed`）。框架自身的编译检查都会给出具体的错误码，所以普通的命令声明不会走到这个回退。唯一的例外是自 v7.10.0 起，无效的 [`@CmdConfirm`](#confirmation) 使用 `ULTI-4022`，`<detail>` 为 `<class>#<method> [<format>]: <reason>`。构建手写命令树时抛出的其他异常不按这种方式报告。对于手写命令树，`<detail>` 为 `executor <class>: <cause message>`，抛出的注册异常以原异常作为 cause。修复建议为：

`How to fix: Fix the command tree that the named executor declares, using the cause below; every command of this owner has been unregistered.`

## 参数

格式中各部分用空白分隔。字面量不区分大小写，包括参数后面的字面量，并且优先于同位置的参数。框架可把字面量规范化后重派发一次，不会把参数值改成小写。例如 `accept` 与 `<name>` 同级时，`/trade ACCEPT` 匹配 `accept`，而 `/trade "Accept"` 将 `Accept` 传给 `String` 参数。

| Java 类型 | 输入与取值 |
|---|---|
| `String` | 用空白分隔的一段文字，支持非 ASCII 字符；双引号可将 `"a b"` 合为一个参数。未闭合的引号无法解析。 |
| `int`、`long`、`float`、`double`、`boolean` 及其装箱类型 | Brigadier 对应的参数类型。布尔值只接受 `true` 和 `false`。 |
| `short`、`byte` 及其装箱类型 | 限定在 Java 类型取值范围内的整数。 |
| `Player` | Paper 玩家选择器，按命令来源解析。找不到玩家时拒绝。 |
| `OfflinePlayer` | 同步命令只匹配在线或已缓存的玩家名，异步命令可查询档案。 |
| `World`、`GameMode`、`UUID`、`Enchantment` | Paper 的世界、游戏模式、UUID 与附魔注册表参数。要用名称代替资源键，见[按名称指定世界](#按名称指定世界)。 |
| `Material` | 小写资源键，例如 `minecraft:diamond`。 |
| `Location` | 命令来源所在世界的 Paper 精确坐标 `x y z`，支持相对坐标。 |
| `Duration` | 自 v7.10.0 起，`1d12h30m` 这样的时长，见[时长](#时长)。 |
| 其他有 `TypeParser` 的类型 | 一段文字，可用双引号括起，由该解析器解析。 |
| 其他枚举类型（自 v7.10.0 起） | 一个常量名，不区分大小写。见[枚举参数](#枚举参数)。 |

只在末尾使用 `<name...>`，对应 `String`（余下文字）或数组（`String[]` 按空白拆分，其他数组按元素类型逐个解析）。省略时收到 `""` 或空数组。普通 `<name>` 不能表示数组。

如果自由文字后面还有字面量或其他参数，请使用普通的 `String` 参数，例如 `/ban` 命令中的 `<reason> silent`。理由包含空格时由发送者加双引号：`/ban "too many alts" silent`。

### 可选的末尾参数

自 v7.10.0 起，在模块和已连接的外部插件中，格式末尾的 `[name]` 表示可选参数。同一个方法处理两种输入，省略时收到 `null`：

```java
@CmdMapping(format = "deposit <amount> [currency]")
public void deposit(@CmdSender Player player, @CmdParam("amount") double amount,
                    @CmdParam("currency") String currency) {
    String name = currency == null ? "coins" : currency;
    player.sendMessage(amount + " " + name);
}
```

两种输入属于同一个映射，共用校验器、冷却、使用限制和权限。用法提示显示声明的格式，即 `/<label> deposit <amount> [currency]`。

以下情况会在注册时被拒绝：

- 可选参数不在末尾（因此每个格式最多一个），或类型是基本类型。请用 `Integer` 代替 `int`。两者都报告 `ULTI-4012`。
- 名称在格式前面已经出现过，例如 `<amount> [amount]`（`ULTI-4012`）。
- 写成 `[name...]`，同样报告 `ULTI-4012`。`<name...>` 本来就接受空的结尾。
- 另一个映射占用了较短的路径，例如 `deposit <amount>`（`ULTI-4011`）。
- 另一个映射在同一位置有字面量，例如 `deposit <amount> all`（`ULTI-4016`），此时输入有歧义。

可选参数可以直接跟在标签后面，例如 `/balance [player]`。此处帮助字面量（默认为 `help`）仍然优先，所以 `/balance help` 显示帮助。方括号中的词没有对应的 `@CmdParam` 时，仍是字面量。7.10.0 之前的 UltiTools 会以 `ULTI-4012` 拒绝这种格式。

### 按名称指定世界

`World` 参数读取 Paper 的资源键，例如 `minecraft:the_nether`。自 v7.10.0 起，设置 `byName = true` 可以接受玩家熟悉的世界名：

```java
@CmdMapping(format = "visit <world>")
public void visit(@CmdSender Player player,
                  @CmdParam(value = "world", byName = true) World world) {
    player.teleportAsync(world.getSpawnLocation());
}
```

该参数接受已加载世界的名称（不区分大小写）或资源键，名称优先于资源键。含空白的名称要加引号。默认 Tab 补全列出已加载世界的名称。输入其他内容时，发送者会收到以其语言显示的「没找到这个世界」和该名称，方法不会执行。

只匹配已加载的世界，所以处理未加载世界的命令仍需使用 `String`。`byName = true` 只能用于单个 `World` 参数；用在其他类型（包括 `World[]`）上会在注册时以 `ULTI-4015` 拒绝。7.10.0 之前的 UltiTools 会忽略该选项，仍读取资源键。

### 离线玩家名

自 v7.8.0 起，模块和已连接外部插件的同步命令只按玩家名精确匹配在线玩家，再查 Paper 的档案缓存。`OfflinePlayer` 或 `OfflinePlayer[]` 中有一个名字未命中，发送者就会收到「没找到这个玩家」和该名字，整个方法都不会执行。默认 Tab 补全只列出在线玩家名，补全数组的后续元素时也不会查询档案。

在 v7.7.4 中，未缓存的名字可能在冷却检查前阻塞主线程，即使方法带有异步注解。如果命令需要解析未缓存的名字，可在 v7.8.0 起使用 `@RunAsync` 或 `@AsyncCommand`。框架在异步线程调用 `Bukkit.getOfflinePlayer(name)`，解析成功后回到主线程完成校验，再异步执行方法体。只有提交方法体时才开始处理提示和超时计时。若方法体需要操作世界或实体，请将相应操作交给调度器。

即使开启在线验证，名字不存在或网络请求失败时，Paper 也可能返回带离线 UUID 的玩家对象。此时方法体照常执行，冷却照常生效。转账或封禁前，请用 `hasPlayedBefore()` 检查玩家是否来过本服，或在自己的数据中核实 UUID。Bukkit 返回空值或抛出异常时，框架会跳过方法体、释放使用锁，且不留下冷却。查询期间玩家下线、插件停用或命令被替换时，框架会丢弃结果。已提交的方法体沿用原有的卸载规则。

在线玩家和缓存都按完整名字匹配，忽略大小写。Paper 默认最多保存 1,000 条缓存到磁盘（`spigot.yml` 中的 `settings.user-cache-size`），重启后曾登录的玩家也可能不在缓存中。离线模式（`online-mode=false` 且不使用代理转发）下，异步查询不在线的玩家时按输入的原始大小写计算 UUID。输入 `alex`，同步查询可能命中缓存中的 `Alex`，异步查询却得到另一个 UUID。

### 在自己的代码里按名字查找玩家 {#在自己的代码里按名字查找玩家}

`Bukkit.getOfflinePlayer(name)` 可能让主线程等待网络。自 v7.10.0 起，服务、监听器等代码可以改用 `PlayerLookup`（包 `com.ultikits.ultitools.services`）。模块通过[构造器注入](../advanced/ioc-container)取得它；已连接的外部插件也可以调用 `UltiToolsAPI.getBeanRegistry(this).getBean(PlayerLookup.class)`。

```java
public void open(CommandSender sender, String name) {
    players.find(name).thenAcceptAsync(found -> {
        if (found.isEmpty()) {
            sender.sendMessage("没有玩家叫这个名字。");
            return;
        }
        showProfile(sender, found.get());
    }, scheduler.global());
}
```

- **速度。** 在线玩家和缓存中的名字立即返回。其他名字在后台逐个查询，因此请限制单个玩家触发查询的频率，例如使用 `@CmdCD`。
- **线程。** 像示例那样传入你自己的 `scheduler.global()`，后续操作就会在主线程执行，并且在你的模块或插件卸载后不再执行。直接用 `thenAccept` 时，后续操作可能在其他线程执行。
- **查不到的名字。** 服务器或代理开启正版验证时，没有账号使用该名字，或档案服务连接失败，这两种情况的结果都为空，服务器不会区分。离线模式下，任何非空白名字都会得到一个玩家。
- **查询失败。** 服务器抛出错误或 UltiTools 正在关闭时，查询会失败。此时 `thenAcceptAsync` 不会执行后续操作，也没有日志。如果需要回复玩家，请加上 `whenComplete` 或 `exceptionally`。以后的版本可能把档案服务连接失败也改为查询失败，而不是返回空结果。
- **从未加入。** 查到的玩家可能从未来过你的服务器。如有需要，请用 `hasPlayedBefore()` 检查。

有了 UUID 就可以发送游戏邮件。自 v7.10.0 起，[`GameMailService`](../advanced/sharing-services) 提供 `sendMailTo` 和 `sendSystemMailTo`，它们接受收件人的 UUID 并返回 `MailResult`。只有 `SENT` 表示邮件已保存，其他结果都应退还附件物品。如果邮件服务只认名字，只有在服务器的档案缓存把收件人的名字对应到这个 UUID 时，框架才会把邮件交给它，否则返回 `UNKNOWN_RECEIVER`。缓存可能过时：收件人上次进服后改了名，邮件仍会寄往旧名字。如果你在编写邮件服务，请重写这两个方法，返回具体原因，例如 `MAILBOX_FULL`。

### 时长

自 v7.10.0 起，模块和已连接外部插件的命令可以声明 `java.time.Duration` 参数。使用它的模块必须声明 `api-version: 71000`；外部插件要求服务器安装 UltiTools 7.10.0 或更高版本。

```java
@CmdMapping(format = "tempban <player> <time>")
public void tempban(@CmdSender CommandSender sender, @CmdParam("player") String player,
        @CmdParam("time") Duration time) {
    messages.send(sender, messages.key("ban.remaining"), Arg.duration("left", time));
}
```

单位为小写的 `w`（周）、`d`（天）、`h`（小时）、`m`（分钟）和 `s`（秒），从大到小排列，每个单位最多用一次。以下输入会被拒绝，发送者会收到按其语言显示的说明，方法不会执行：

- 数字后没有单位，例如 `30` 或 `1d12`；
- 其他写法，例如 `1m1h`、`1.5h`、`-1h` 或 `1M`；
- 超过 `Long.MAX_VALUE` 毫秒一半的时长。因此 `System.currentTimeMillis() + time.toMillis()` 不会溢出。

命令参数不接受 `ms`。自 v7.13.0 起，[配置项](./config-file#durations)使用相同的单位，并且接受 `ms`。

`0s` 可以通过，如果命令要求时长大于零，请自行检查。框架没有表示「永久」的写法，请另外声明映射，例如 `tempban <player> permanent`。用于 `Duration` 的 `TypeParser` 会代替上述语法：你自己的[解析器组件](#自定义类型解析器)只影响你的命令，`TypeParserRegistry` 中的解析器影响所有模块和已连接插件。在消息中显示时长，请使用 [`Arg.duration`](./messages.md#参数)。

### 原样参数

自 v7.4.0 起，`@CmdParam(value = "name", raw = true) String name` 原样读取由空白分隔的一个参数。例如，`"abc` 保留开头的引号，`a\b` 保留反斜杠。引号不能再把空格包进此参数，其他参数仍按各自的规则解析。

对于没有后续命令节点的 `raw` 参数，客户端按贪婪参数显示，避免把特殊字符标红；服务器仍只读一个词元，多余文本会报错。有后续节点时，客户端按单词处理，并能在可解析的单词后提供后续补全。引号、`@`、`!` 或反斜杠可能标红，但原版客户端仍会发送命令，服务器也仍按原样解析。

模块和外部插件的命令都可以使用此选项。参数使用 `TypeParser` 时，解析器会收到原样文字，并按自己的规则转换。共用一个参数节点的映射必须使用相同的解析模式。此选项不影响其他类型或末尾的 `<name...>`，也不改变日志记录或脱敏规则。

自 v7.5.0 起，命令注册时如果 `raw = true` 不生效，框架会记录一条 `WARNING`，标明所有者、映射方法和参数。这包括数值和布尔参数、`Player` 和 `GameMode` 等平台类型，以及贪婪参数 `<name...>`。请移除这些参数上的 `raw = true`，解析规则不变。

已知限制：玩家发送的原样词元可包含不换行空格（`U+00A0`）。Paper 控制台分派（`normalizeSpace`）和面板远程命令（`canonicalCommandLine`）会在解析前将它换成普通分隔符，因此从控制台或面板发送同一段输入时，可能被拆成两个词元。

### 枚举参数

自 v7.10.0 起，模块和已连接的外部插件可以直接用任意枚举类型声明参数：

```java
@CmdMapping(format = "difficulty <level>")
public void difficulty(@CmdSender Player player, @CmdParam("level") Difficulty level) {
    player.getWorld().setDifficulty(level);
}
```

`/world difficulty HARD` 和 `/world difficulty hard` 传入的都是 `Difficulty.HARD`。Tab 补全列出小写的常量名。输入其他值会被拒绝，回复会列出可用的值，最多 20 个。用 `<levels...>` 搭配 `Difficulty[]` 时，每个值按同样的方式读取。

常量名会成为命令的一部分，改常量名就改变了玩家要输入的内容。如果要排除某些常量（例如 `World.Environment.CUSTOM`）或改用别的名称，请为该枚举添加[类型解析器](#自定义类型解析器)。`GameMode` 和 `Material` 仍按上表解析。在 v7.9 及更早版本中，没有解析器的枚举参数会使命令无法注册（`ULTI-4015`）。

### 自定义类型解析器

自 v7.10.0 起，可以把解析器声明为模块或外部插件的组件。框架会自动发现它并注入依赖，而且只用于你自己的注解命令：

```java
@Component
public class CurrencyParser implements TypeParser<Currency> {
    private final CurrencyService currencies;
    private final Messages messages;

    public CurrencyParser(CurrencyService currencies, Messages messages) {
        this.currencies = currencies;
        this.messages = messages;
    }

    @Override
    public Class<Currency> getPrimaryType() {
        return Currency.class;
    }

    @Override
    public List<Class<?>> getSupportedTypes() {
        return List.of(Currency.class);
    }

    @Override
    public Currency parse(String value) {
        Currency currency = currencies.find(value);
        if (currency == null) {
            throw TypeParseException.localized(
                    messages.text("currency.not_found", Arg.string("name", value)));
        }
        return currency;
    }

    @Override
    public Collection<String> suggestions(CommandSender sender) {
        return currencies.ids();
    }
}
```

- `TypeParseException.localized` 按发送者的语言显示文本。用普通字符串构造的异常，对所有人都显示同一段文字。
- 自 v7.10.1 起，如果 `parse` 返回 `null`，发送者会收到 `'<value>' 不是有效的值。`（按其语言显示），方法不会运行。对应 `<name...>` 的数组中只要有一个元素被拒绝，整条命令都会被拒绝。在更早的版本中，单个值会导致内部错误，数组中则会出现 `null` 元素。
- `suggestions` 为所有该类型的参数提供 Tab 补全。`@CmdParam(suggest = ...)` 和执行器的 `suggest` 钩子优先于它。直接返回原值即可：含空格或以双引号开头的值，补全时会自动加上引号，作为一个参数。单个 `String`、枚举、按名称读取的 `World`，以及由 `TypeParser`（组件或已注册的）解析的参数，其补全提供者和 `suggest` 钩子返回的值也按此处理。
- 两个模块可以各自为同一个 Java 类型提供解析器，互不影响。同一个模块有多个时，`getPriority()` 最高的生效，请设为不同的值。
- 外部插件的解析器和其他组件一样，需要位于扫描包内才能被发现。

::: warning 只查内存中的数据
`parse` 和 `suggestions` 在服务器主线程运行，早于冷却、使用限制和自定义校验器，同一次输入可能调用多次。不要在其中查询数据库、读取文件或访问网络服务。
:::

自 v7.11.0 起，[面板控制台](../advanced/panel-integration#command-completion)也可以请求候选值。这时的发送者拥有控制台权限，但不是 `Player`，转换类型之前请先检查。

如果要让所有模块和插件的命令共用一个解析器，或者使用 v7.9 及更早版本，请在编译使用它的命令前调用 `TypeParserRegistry.getInstance().register(new ColorParser())`（模块自动注册前会先执行 `registerSelf()`），并在模块或插件停止时注销它。对同一个声明类型，你自己的解析器组件优先于注册表。注册表中与参数类型完全相同的解析器，优先于你为其父类型提供的组件。

两种方式都用 `<color>` 占位符和 `@CmdParam("color") Color color` 声明参数。用 `<colors...>` 搭配 `Color[]` 可逐个解析剩余参数；命令树不会调用你重写的 `parseArray`。

<<< @/../examples/src/main/java/com/ultikits/docs/command/ColorParser.java

下面的解析器接受 `1-100` 这样的范围。用 `<range>` 占位符与 `IntRange` 参数前，以同样的方式注册它：

<<< @/../examples/src/main/java/com/ultikits/docs/command/RangeParser.java

## Tab 补全

字面量由 Brigadier 补全。框架合并使用该参数节点的可用映射所指定的补全提供者（`@CmdParam(suggest = ...)`）。只有这些映射都未指定提供者时，`protected List<String> suggest(CommandSender sender, String label, String[] args)` 接收实际输入的标签和参数（包括当前未输完的部分）。返回 `null` 使用参数类型自带的补全，返回列表则替换它，空列表表示没有候选。

自 v7.7.3 起，如果 Brigadier 别名直接重定向到模块或已连接的外部插件的命令，玩家补全时的标签不含命令开头的斜杠。输入 `/short info ch` 时，`suggest` 收到的 `label` 为 `short`，命名补全提供者通过 `TabCompletionContext.getCommandName()` 也会得到 `short`。选中 `choice` 后，只有 `ch` 被替换，输入框中显示 `/short info choice`。对于用 `@CmdExecutor(alias = …)` 声明的别名，Paper 会复制命令树，补全行为保持不变。

如果直接重定向的别名本身以 `/` 开头，且补全从第一个字符开始解析（例如在控制台或通过 `Command#tabComplete` 补全），钩子收到的标签会少一个斜杠。例如，别名为 `/short` 时，钩子收到 `short`。补全的替换范围保持不变。建议在这些入口使用不以斜杠开头的别名。

- `@players` 补全在线玩家名，`@worlds` 补全已加载的世界名。
- `@materials` 补全非旧版材质枚举名，`@blocks` 只选方块，`@items` 只选物品。三者都返回 `STONE` 这样的大写名称。`Material` 参数请使用原生补全提供的小写资源键。
- `boolean` 参数请用 `@boolean` 补全 `true` 和 `false`。`@toggle` 提供 `on`、`off`、`enable` 和 `disable`，布尔参数会拒绝这些值，请用字符串接收。
- 在被扫描的 Bean 的 `@PostConstruct` 中调用 `TabCompletionManager.getInstance().register(key, completer)` 注册自定义键。框架在容器刷新后校验命令，此时尚未调用模块的 `registerSelf()`，外部插件的 `connect(this)` 也尚未返回。未知键会导致加载或连接失败（`ULTI-4007`）。`TabCompletionContext.getSender()` 返回请求者；对非玩家，`getPlayer()` 返回 `null`。
- 使用方法提供者时，将方法名填入 `suggest`。返回 `List<String>`，参数列表只能为 `()`、`(String)`、`(Player)`、`(Player, String)`、`(Player, Command, String[])`、`(CommandSender)`、`(CommandSender, String)` 或 `(CommandSender, Command, String[])`。`String` 是未输完的参数，`Command` 按标签从公开命令表查找，`String[]` 包含命令参数。非玩家请求会跳过只接受玩家的方法。不支持的参数签名会在加载时被拒绝。
- 方法优先在执行器中查找。模块可以用类级 `@CmdSuggest({PointSuggest.class})` 指定容器中的 Bean 来共享提供者。外部执行器应把方法写在执行器本身；共享提供者的 Bean 查找只支持模块。
- 自 v7.13.1 起，输入中含有控制字符时不返回补全，也不调用你的补全代码。手写的 Brigadier 命令同样如此，但重定向到另一棵命令树时不适用。
- 如果没有匹配的方法，模块可用[模块消息路径](/zh/guide/essentials/messages#module-annotation-text)作为补全提示；路径无效或键不存在时使用原文。外部执行器在此分支不提供提示，即使外部插件有自己的消息目录。

### 含空格的候选值

自 v7.10.0 起，补全提供者和 `suggest` 钩子直接返回原值即可，例如 `my shop`。参数是单个 `String`、枚举、按名称读取的 `World`，或有 `TypeParser` 的类型时，框架会自动加引号：玩家选中后输入框中是 `"my shop"`，方法收到的是一个参数 `my shop`。以双引号开头的值也会加引号，引号内的双引号和反斜杠会自动转义。模块和已连接的外部插件都适用。在更早的版本中，选中的值会被拆成两个参数。

- 玩家输入 `my` 或 `"my` 都能找到这个值。在未闭合的引号内补全时，提供者收到的是去掉引号的一个参数，例如 `my sh`。如果没有匹配的候选，框架会再调用一次提供者，这次的输入与以前的版本相同：保留引号并按空白拆分。例如输入 `"my sh` 时，当前参数是 `sh`，只有 `TabCompletionContext.getPartialArg()` 是完整的原文。
- 你已经加好引号的值（如 `"my shop"`）会原样提供。如果你还自行过滤这些值，玩家输入空格后就不再匹配，建议改为返回原值。
- 设置了 `raw = true` 的参数、`<name...>` 参数、其他参数类型和固定的提示文字都不加引号。如果候选要填满余下的整行，请用 `String` 类型的 `<name...>`。
- 自 v7.10.1 起，在提供者或钩子收到的 `String[]` 数组中，前面已输完的带引号参数占一个元素，不带引号。输入 `/warp share "my home" ` 后，数组为 `share`、`my home` 和一个空字符串。在更早的版本中，数组为 `share`、`"my`、`home"` 和一个空字符串，因此请删除拼接这些片段或修正下标的代码。`raw = true` 的参数保留引号，`<name...>` 的文本仍按空白拆分。上文所说的在未闭合引号内的第二次调用，仍按空白拆分全部参数。
- 从控制台或面板发送命令时，引号内的连续空白会在解析前合并为一个空格。

## 权限与回复

类和映射分别声明权限时，两者都须满足；任一层设置 `requireOp = true`，发送者还必须是 OP。方法的 `@CmdTarget` 可以重复或收窄类级目标，但不能放宽，也不能在 `PLAYER` 与 `CONSOLE` 之间切换。这同样适用于继承来的映射。扫描到违反此规则的执行器时，UltiTools 拒绝该类，不为它注册 Bean，并为每处违规记录一条 `SEVERE` 日志，自 v7.1.0 起首行为 `[ULTI-4018] What happened: Refused to register command class due to ambiguous @CmdTarget composition: <violation>`。

自 v7.7.0 起，启动检查和默认执行校验也识别从父类继承的类级 `@CmdExecutor` 和 `@CmdTarget`，以及通过运行时保留的自定义注解声明的这两种注解。该规则同时适用于模块和已连接的外部插件的命令。映射方法上的 `@CmdTarget` 必须直接声明，方法上的自定义注解不会设置发送者类型。

<<< @/../examples/src/main/java/com/ultikits/docs/command/PlayerOnlyCommand.java

### 权限中的数字 {#permission-numbers}

自 v7.10.0 起，模块和外部插件可以读取服主写在权限末段的上限，例如 `home.max.5`：

```java
int homes = PermissionLimits.highest(player, "home.max").orElse(3);
```

`com.ultikits.ultitools.utils.PermissionLimits.highest` 返回已授予的最大数字；没有授予任何数字时返回空的 `OptionalInt`。被否定的数字会跳过。仅有 OP 身份或 `home.max.*` 都不代表数字，因此「无上限」需要检查另一个权限。请在服务器线程上调用。

请让服主把带数字的权限直接授予玩家或权限组，不要在 `plugin.yml` 中声明这类权限。使用服务器自带的权限系统时，已声明的 `home.max.1` 对其 `default` 覆盖的所有玩家生效，不写 `default` 时即 OP，因此 OP 得到的是 1，而不是你的默认值。已授予权限的子权限也会计入。权限插件可能不列出这两种权限：LuckPerms 就不列出，但 `hasPermission` 对它们返回 `true`。

### 可见性

根节点的条件隐藏不可用的命令，映射的条件隐藏专属路径，共用的前缀仍然可见。框架会过滤用法和参数补全提供者，补全时不运行会改变状态的校验器。如果真实的补全参数与隐藏字面量同级，服务器分派器仍可能把同级字面量合并进补全结果。需要保密命令名时请避免这种结构。看到名称不代表能执行。

截至 v7.2，在可用的根节点下输入不可用的子命令，与输入未知子命令走同一回复路径。自 v7.3.0 起，如果完整输入匹配的分支仅因缺少 `@CmdMapping` 权限而被拒绝，回复会指出缺少的权限。分支不会执行，输入也不会转而执行同级任意文字参数的映射。未匹配的输入仍收到原有的未知指令或用法提示。如果根命令本身不可用，不应期待框架的权限或发送者类型提示。

::: warning 受限分支的名称（自 v7.3.0 起）
能使用根命令的发送者可以从此回复确认猜测的子命令存在，并得知它需要的权限。不要依赖映射权限来隐藏名称。
:::

自 v7.4.0 起，缺权限诊断只检查 `TypeParser` 参数的输入格式，不调用解析器，也不检查值的含义。收到缺权限提示不代表该值在执行时会通过解析。

在线修改权限不会自动刷新客户端命令树，可重新登录或执行 `/minecraft:reload`；执行时始终检查当前权限。

自 v7.7.2 起，Paper 不再仅因为普通命令要求由玩家执行，就弹出管理员（OP）操作确认。如果根路径或中间路径本身可执行仅管理员能用的操作，客户端在到达普通子命令前仍可能弹出确认。请把管理员操作放到独立的字面量路径下，使普通路径不受影响。

### 权限默认值

没有被任何一方注册的权限节点只授予 OP。如果希望所有玩家无需服主配置就能使用某个命令，需要声明该节点及其默认值。

自 v7.10.0 起，模块可以在自己的 `plugin.yml` 中使用标准的 `permissions:` 段。它适用于模块检查的任何节点，不限于命令上的节点：

```yaml
permissions:
  hello.use:
    description: Use /hello
    default: true
  hello.admin:
    description: Manage greetings
    default: op
    children:
      hello.use: true
```

UltiTools 在模块的 `registerSelf()` 返回 `true` 之后注册这些节点。`default` 的取值与服务器插件相同：`true`、`false`、`op` 和 `not op`。未写 `default` 的节点只授予 OP。顶层的 `default-permission` 键不会被读取。

如果节点已经注册（例如写在服务器的 `permissions.yml` 中，或由模块自己的代码注册），原有定义继续生效，控制台会显示一条指出该节点的 `ULTI-6000` 警告。模块停止时，UltiTools 只移除该模块注册的节点。新版本替换已加载的旧版本时，以新版本的声明为准。

在 v7.10.0 之前，这一段在模块中不起作用。升级前请检查已有声明的默认值：`default: true` 现在会向所有人开放节点，`default: false` 现在会使 OP 也没有该权限。

外部插件照常在自己的 `plugin.yml` 或 `paper-plugin.yml` 中声明 `permissions:`。这些节点由服务器注册，`UltiToolsAPI.connect(this)` 不会改变它们。

### 框架回复

框架在非贪婪节点下增加贪婪兜底参数 `args`（重名时用 `args_`，需要时继续追加下划线），该参数不向服务器请求补全。这可能让错误输入在客户端看起来有效，但不代表它会匹配到业务方法。输入到达框架恢复逻辑时：

- 首段无法匹配时发送 `command.reply.unknown` 并调用受限帮助。更深位置匹配失败时，可能用 `command.reply.usage` 列出已匹配的最深节点下可用的映射。例如子命令之后应输入 `int` 却输入 `abc`，会收到用法而非自定义解析器错误；找不到玩家的选择器也可能走用法路径。
- 自定义参数解析器抛出 `TypeParseException` 时，自定义解析错误路径通过 `command.reply.argument_error` 显示其详情。详情不会翻译，除非异常由 `TypeParseException.localized` 创建（自 v7.10.0 起）。自 v7.10.1 起，解析器返回 `null` 时也使用这条回复，并显示翻译后的文本。回复收到原生可翻译组件时会保留该组件。这不保证所有原生语法错误都能恢复：Paper 可能在框架回调前拒绝输入。
- 恢复逻辑可规范化连续或末尾空白，并保留引号内容与贪婪参数的内容。原生字面量末尾恰好有一个空格（例如 `ul reload `）时，可能在回调前失败。控制台或面板分派前应去除末尾空白。

框架回复中的 `<label>` 是主标签。帮助字面量默认为 `help`（`getHelpCommand()`）。默认帮助路径（包括没有对应映射时只输入根命令）受根节点条件约束，在调用 `handleHelp` 前运行链中适用的发送者类型与权限校验器，不运行冷却或执行锁校验器。

### 自动生成的帮助 {#generated-help}

自 v7.10.0 起，模块或已连接的外部插件里的执行器如果没有重写 `handleHelp`，框架会根据它的映射生成帮助：

```java
@CmdExecutor(alias = {"mail"})
public class MailCommand extends BaseCommandExecutor {
    @CmdMapping(format = "send <player>", description = "my-module:help.send")
    public void send(@CmdSender CommandSender sender, @CmdParam("player") Player player) { /* ... */ }

    @CmdMapping(format = "clear", permission = "mail.clear", description = "my-module:help.clear")
    public void clear(@CmdSender CommandSender sender) { /* ... */ }
}
```

没有 `mail.clear` 权限的发送者执行 `/mail help` 会看到：

```text
/mail 的命令：
/mail send <player> - 发送一封邮件
```

- `description` 填你的消息目录里的 `<命名空间>:<路径>` 键，每位玩家看到自己语言的说明。不接受普通文字：键的格式不对时，注册时会记录一条警告，帮助里仍列出该命令，但不带说明。
- 发送者缺少映射的 `permission`、不是要求的管理员，或被 `@CmdTarget` 排除时，不列出该映射。不检查自定义校验器、冷却和执行锁。
- 各行按格式排序，不分页。需要分组或分页时请重写 `handleHelp`。已有的重写照旧生效，框架不会往里面加说明。

::: warning 需要 7.10.0
在更早的版本上，对没有 `handleHelp` 的执行器请求帮助会抛出 `AbstractMethodError`。模块必须声明 `api-version: 71000`。外部插件必须要求 UltiTools 7.10.0，或保留自己的重写。
:::

这些文字使用框架的 `command.help.title`、`command.help.entry`、`command.help.entry_described` 和 `command.help.empty` 键，覆盖方法与下文的键相同。

### 回复语言与消息键

`language: auto` 时，框架提示使用玩家的客户端语言；控制台、命令方块和面板发送者等非玩家使用 `fallback-language`。下表列出随框架发布的大部分 `ultitools:` 命令键的文字。可在 `plugins/UltiTools/messages/<语言>.yml` 用点分或嵌套 YAML 键和 MiniMessage 值覆盖。完整的 `/ul reload` 会重读框架消息覆盖。插入的文本（如格式中的 `<words...>`）不会被当作 MiniMessage 解析；冷却秒数是不分组的整数。你重写 `handleHelp` 写的帮助和处理器自行发送的回复仍由你负责。

| 键 | 英文 | 中文 |
|---|---|---|
| `command.reply.unknown` | `Unknown command, please enter /<label> <help> for help` | `未知指令，请使用/<label> <help>获取帮助` |
| `command.reply.usage` | `Correct Usage: /<label> <format>` | `正确用法: /<label> <format>` |
| `command.reply.argument_error` | `<error>` | `<error>` |
| `command.error.op_required` | `You don't have permission to run this command!` | `你没有权限执行这个指令！` |
| `command.error.no_permission` | `Executing this command requires <permission> permission` | `执行此命令需要 <permission> 权限` |
| `command.error.player_only` | `This command can only be performed in GAME!` | `只有游戏内可以执行这个指令！` |
| `command.error.console_only` | `This command can only be performed in CONSOLE!` | `只可以在后台执行这个指令！` |
| `command.error.sender_locked` | `Please wait for last Command Processing!` | `请先等待上一条命令执行完毕！` |
| `command.error.server_locked` | `Please wait for last Command Processing which sent by other players!` | `请先等待其他玩家发送的命令执行完毕！` |
| `command.error.cooldown` | `Frequent operations, please try again in <seconds> seconds` | `操作频繁，请 <seconds> 秒后再试` |
| `command.error.player_lookup_busy` (v7.8.0+) | `Too many player lookups. Try again shortly.` | `玩家查询繁忙，请稍后重试。` |
| `command.error.player_lookup_failed` (v7.8.0+) | `Player lookup failed. Try again later.` | `玩家查询出错，请稍后重试。` |
| `command.error.player_not_found` (v7.8.0+) | `Player not found: <name>` | `没找到这个玩家：<name>` |
| `command.error.world_not_found` (v7.10.0+) | `World not found: <name>` | `没找到这个世界：<name>` |
| `command.error.execution_failed` | `Command execution failed: <error>` | `命令执行出错: <error>` |
| `command.error.invalid_choice` (v7.10.0+) | `<value> is not an accepted value. Accepted values: <accepted>` | `<value> 不是可用的值。可用的值：<accepted>` |
| `command.async.processing` | `Processing...` | `处理中...` |
| `command.async.timeout` | `Command execution timed out; no longer waiting. The command continues running in the background.` | `命令执行超时，已停止等待，命令仍在后台继续执行` |
| `command.confirm.title` (v7.10.0+) | `Confirm command` | `确认命令` |
| `command.confirm.question` (v7.10.0+) | `Run <command>?` | `要执行 <command> 吗？` |
| `command.confirm.repeat` (v7.10.0+) | `Not run yet. Repeat the same command within <seconds> seconds to confirm.` | `尚未执行。请在 <seconds> 秒内再次输入同一条命令来确认。` |
| `command.confirm.not_run` (v7.10.0+) | `<command> was not run.` | `<command> 没有执行。` |
| `command.confirm.unsupported` (v7.10.0+) | `This command needs confirmation. Only players, the console and the panel can run it.` | `这条命令需要确认，只能由玩家、控制台或面板执行。` |

默认的未知指令与参数错误回复是红色。用法前缀是黄色，命令格式是灰色。命令树可能先于校验器拒绝分派，此时不会发出校验器的拒绝提示。

## 校验、冷却与执行锁

`CommandContext` 提供发送者、主命令名（`getCommandName()`）、实际输入的标签（`getAlias()`）、原始参数（`getRawArgs()`）以及匹配的方法与格式。`getArgCount()` 返回原始参数的数量；`getArg(index)` 从下标 0 开始读取原始参数，越界时返回 `null`。用 `getParsedParams()` 或 `getParam(name)` 读取类型化参数；参数为数组时，`getParamValue(name)` 返回首个元素。读取解析结果，不要重新解析 `getRawArgs()`。

通常，框架在解析参数后按 `getOrder()` 从小到大执行校验器。默认有 `SenderTypeValidator`（100）、`PermissionValidator`（200）、`UsageLockValidator`（250）和 `CooldownValidator`（300）。自定义校验器的默认顺序值为 `0`。用 `addValidator(...)` 可保留默认链；`super(chain)` 会替换默认链，但不会绕过命令树的条件。声明了 `@CmdCD` 或启用了 `@UsageLimit` 而没有相应校验器时，加载会被拒绝。

自 v7.8.0 起，带有 `OfflinePlayer` 或 `OfflinePlayer[]` 的映射先运行链中上述四类内置校验器及其子类，此时玩家参数尚未赋值。需要玩家对象时请直接实现 `CommandValidator`。这类校验器以前默认以顺序值 `0` 排在内置校验器之前，现在等查询完成后才运行。每组内部顺序不变。异步查询每个发送者最多同时一个，全服最多四个，控制台和面板分别按一个发送者计。超额时立即提示重试。框架在提交方法体前再次检查冷却。自 v7.12.2 起，带有 `@CmdCD` 的映射在查询期间已经开始[冷却](#冷却与执行锁)，因此映射没有 `@UsageLimit` 且冷却还在计时时，玩家重复调用会收到冷却提示。有 `@UsageLimit` 时先检查锁，提示不变。查询和方法体合计比冷却更长时，若要防止方法体重叠执行，请使用 `@UsageLimit`。

<<< @/../examples/src/main/java/com/ultikits/docs/command/WorldRestrictionValidator.java

在标注 `@CmdExecutor(alias = {"worldcheck"})` 的类中，可在构造器中注册校验器：

```java
public WorldCheckCommand() {
    addValidator(new WorldRestrictionValidator("world", "world_nether"));
}
```

这里的类名是 `WorldCheckCommand`。要使用自定义链，可用 `ValidatorChain.builder().add(...).build()` 构造后传给 `super(...)`。如果依赖权限和发送者注解在执行时生效，请保留 `PermissionValidator` 和 `SenderTypeValidator`；命令树上的共用节点不能替代对实际映射的校验。若校验器取得了资源，方法体结束时在 `onComplete` 中释放；校验通过后分派仍失败时，在 `onRefused` 中释放。自 v7.10.1 起，排队中的方法体在开始前被取消时，也会执行 `onRefused`。自 v7.12.1 起，覆盖的 `executeCommand` [在调用 `super.executeCommand` 之前抛出异常](#冷却与执行锁)时，也会执行 `onRefused`。

自 v7.13.0 起，`onRefused` 也可能在方法运行之后执行：方法或它调用的代码抛出 [`Refusal`](#refusals) 时，校验器收到 `onRefused`，不再收到 `onComplete`。在命令抛出它之前，行为没有变化。开始使用之前，请检查你的校验器：

- 如果 `onRefused` 假定方法没有运行过，例如它会退还方法可能已经用掉的物品，请修改它。
- 如果 `validate` 占用了某样东西，请同时重写 `onComplete` 和 `onRefused`，并在两处都归还。否则被拒绝的命令会一直占用它。

`ValidationResult.failure(Text, String)` 接收延迟渲染的文本和诊断码。先读取 `getErrorText()`；由 `Text` 构造的失败，其 `getErrorMessage()` 为 `null`。现有的 `failure(String)` 与 `failure(String, String)` 通过 `getErrorMessage()` 读取。校验链返回首个失败。自定义字符串失败原样发送，不做消息目录翻译。

### 冷却与执行锁

`@CmdCD(60)` 对玩家启用 60 秒冷却，按执行器实例与映射区分。方法注解优先于类级默认值（包括声明该映射的基类默认值）。方法体结束时开始冷却，抛出异常也一样。方法体运行之前被拒绝或取消的调用不留下冷却。自 v7.13.0 起，抛出 [`Refusal`](#refusals) 的方法体也不留下冷却。显示的剩余时间是剩余整秒数加一，因此 `@CmdCD(5)` 可能显示 6 秒。要查询默认校验器上某个映射的冷却，用 `getCooldownValidator().getRemainingCooldown(playerId, this, method.toString())`；若替换了校验链，查询链中实际使用的校验器。在该校验器上调用 `clearCooldown(playerId, this, method.toString())` 可清除当前执行器的冷却。双参数重载 `clearCooldown(playerId, method.toString())` 会清除该校验器所服务的所有执行器上此方法的冷却。

自 v7.12.2 起，带有 `@RunAsync` 或 `@AsyncCommand` 的映射从调用通过检查时就开始冷却，方法体结束时重新计时。更早的版本在方法体结束时才开始冷却。没有这两个注解的映射不变。如果方法体加上 `OfflinePlayer` 参数的名字查询比冷却更长，下一次调用仍可能与它重叠，请加上 `@UsageLimit` 来防止。第一段冷却期间，即使方法体还没有结束，`getRemainingCooldown` 也返回大于 0 的值。模块和已连接的外部插件都适用。

`@UsageLimit(UsageLimit.LimitType.SENDER)` 按玩家锁定映射。`ALL` 为每个映射在所有玩家之间共用一把锁；`ContainConsole = true` 时，非玩家发送者会被玩家持有的锁拦截，但不能取锁。非玩家也不会取得 `SENDER` 锁。`NONE` 不限；`ContainConsole = false` 排除非玩家发送者。方法级注解优先于类级默认值。取锁不等待；方法体结束（包括抛出异常）或后续校验拒绝调用时释放锁。因此外层调用持锁时，嵌套分派同一映射可能被拒绝。卸载时，共用的内置校验器状态保留至最后一个执行器释放它。

自 v7.9.0 起，在模块和已连接的外部插件中，锁属于取得它的那次命令调用，也只由那次调用释放。自 v7.10.1 起，玩家退出时锁会继续保留，直到方法体返回或抛出异常、在开始前被拒绝或取消，或所属模块、插件卸载。在 v7.9.0 至 v7.10.0 中，玩家退出会释放锁，而方法体仍在运行。永远不返回的方法体会一直占用锁，直到卸载或你的代码调用 `UsageLockValidator#clearPlayerLocks`；使用 `ALL` 时，所有玩家都无法执行该命令，因此请为方法体中的每个外部调用设置时限。直接调用 `UsageLockValidator` 时，请把取得锁的 `CommandContext`（或由它派生的上下文）传给 `releaseLock`，并为每次调用用 `CommandContext.builder()` 新建上下文。由同一个模板派生的上下文算作同一次调用。

如果覆盖 `executeCommand`，请把收到的校验结果传给 `super.executeCommand`，锁属于这个结果。如果从不调用 `super.executeCommand`、把该结果传为 `null`，或在玩家退出之后才调用，玩家退出时仍会释放锁。如果继承 `UsageLockValidator`，请在 `onComplete`、`onRefused` 和 `releaseLock` 中调用 `super`。

自 v7.12.1 起，如果覆盖的方法在调用 `super.executeCommand` 之前抛出异常，锁会释放，不记录冷却，异常照常抛出。模块和已连接的外部插件都适用。更早的版本会一直占用锁，直到玩家退出、模块或插件卸载，或你的代码清除它。在调用 `super.executeCommand` 之后抛出异常时没有变化：锁在方法体结束时释放。

要在覆盖的方法中放弃一次调用，请抛出异常。正常返回但没有调用 `super.executeCommand` 时，锁仍会保留。自 v7.12.2 起，在带有 `@RunAsync` 或 `@AsyncCommand` 的映射上，这样做还会让玩家等待一次冷却，以前不会。要拒绝调用而不留下锁或冷却，请使用 `CommandValidator` 或抛出异常。自 v7.13.0 起，抛出 [`Refusal`](#refusals) 可以告诉发送者原因。如果把校验结果传为 `null`，这类映射的冷却从通过检查时开始，到期后自行结束。

如果覆盖的方法把这次调用留给其他线程或之后的任务，并在调用发生之前抛出异常，方法体仍会执行，但不持有锁。这时校验器先收到 `onRefused`，方法体结束后再收到 `onComplete`，冷却也会记录。

自 v7.12.2 起，`CooldownValidator#validate` 通过时就会开始异步映射的冷却，用同一个上下文调用 `onRefused` 会移除它。如果继承、包装或直接调用这个校验器，凡是不应留下冷却的调用，都要调用 `onRefused`（在子类中为 `super.onRefused(context)`）：

- `onComplete` 只在命令成功时调用 `super.onComplete`：命令失败时调用。
- `validate` 自己拒绝调用：在 `super.validate` 通过之后调用。
- 自己直接调用 `validate`：命令没有运行时调用。如果调用的是 `getValidatorChain().validate(context)`，则对结果的 `getPassedValidators()` 中每个校验器调用 `onRefused(context)`。

包装该校验器的类除了 `validate` 和 `onComplete`，还必须转发 `onRefused`。覆盖 `onRefused` 时应调用 `super.onRefused`。

### 执行前确认 {#confirmation}

自 v7.10.0 起，映射标注 `@CmdConfirm` 后，发送者确认了才会执行。适合会删除或覆盖内容的命令。模块和已连接的外部插件都能用，`BrigadierCommand` 不能用。

```java
@CmdConfirm(seconds = 30, message = "my-module:world.delete.confirm")
@CmdMapping(format = "delete <world>")
public void delete(@CmdSender CommandSender sender, @CmdParam("world") String name) {
    World world = Bukkit.getWorld(name);
    if (world == null) {
        sender.sendMessage("No such world: " + name);
        return;
    }
    // Delete it.
}
```

| 发送者 | 怎样确认 |
|---|---|
| 玩家 | 在对话框里选「是」 |
| 服务器控制台、远程控制台、面板 | 在 `seconds` 秒内用相同的参数再次输入同一条命令 |
| 命令方块和其他发送者 | 不能确认，命令被拒绝 |

`message` 是你的消息目录中的 `<namespace>:<path>` 键，文案里可以用 `<command>` 表示输入的命令。留空时框架询问「要执行 `<command>` 吗？」。键的格式不对或 `seconds` 超出范围时，注册失败，错误码为 `ULTI-4022`。

::: warning 仍要自己再检查一次
确认只说明发送者想执行这条命令。方法运行时，世界可能已经不在，玩家可能已经离线，所以请在方法里重新读取当前状态。
:::

::: warning 必须要求 7.10.0
更早的版本会忽略 `@CmdConfirm`，不询问就直接执行命令。模块必须声明 `api-version: 71000`；外部插件不能在更早的 UltiTools 上注册这条命令。
:::

所有校验器在提问前运行一次，确认后执行前再运行一次。等待回答期间不占用 `@UsageLimit` 锁，也不开始冷却。控制台、远程控制台和面板各自为每个执行器保留一条待确认的命令，使用同一个入口的人共用这一条。同一服务器刻内的重复不算确认，所以一次 `execute as` 选中多个目标，或数据包函数执行一次，都只会提问。程序在之后的刻里再次以控制台身份执行同一条命令，则算确认。

### 拒绝并说明原因 {#refusals}

自 v7.13.0 起，命令可以抛出 `com.ultikits.ultitools.exceptions` 中的 `Refusal.of(text)` 来拒绝执行。发送者看到自己语言的这句话，前面没有报错前缀。框架不记录或上报错误，这次调用不留下 `@CmdCD` 冷却，`@UsageLimit` 的锁也会释放。命令方法可以抛出它，方法调用的服务也可以：

```java
@Service
public class HomeService {
    private static final int MAX_HOMES = 3;

    private final Messages messages;
    private final Map<UUID, Set<String>> homes = new ConcurrentHashMap<>();

    public HomeService(Messages messages) {
        this.messages = messages;
    }

    public void create(Player player, String name) {
        Set<String> names = homes.computeIfAbsent(player.getUniqueId(), id -> ConcurrentHashMap.newKeySet());
        if (!names.contains(name) && names.size() >= MAX_HOMES) {
            throw Refusal.of(messages.text("home.limit_reached", Arg.number("max", MAX_HOMES)));
        }
        names.add(name);
    }
}
```

```java
@CmdCD(60)
@CmdMapping(format = "set <name>")
public void set(@CmdSender Player player, @CmdParam("name") String name) {
    homes.create(player, name); // A refusal ends the method here.
    messages.send(player, messages.key("home.set.success"), Arg.string("home", name));
}
```

手写的 [`BrigadierCommand`](#注册与归属) 中也能抛出，模块和已连接的外部插件都适用。使用它的模块必须声明 `api-version: 71300`；外部插件要求服务器安装 UltiTools 7.13.0 或更高版本。`Refusal.of(Text.plain("..."))` 发送固定的一句话。

只在答案是「不行」时使用 `Refusal`。如果是出了故障，请让原来的异常继续抛出，见[拒绝与故障](../advanced/exception-handling#refusals)。

在 `future` 的回调里抛出的拒绝，只有命令调用 `join()` 或 `get()` 时才会到达发送者，而这类等待应放在异步命令中。下例中 `load` 返回 `CompletableFuture<Optional<Location>>`：

```java
@RunAsync
@CmdMapping(format = "visit <name>")
public void visit(@CmdSender Player player, @CmdParam("name") String name) {
    Location home = homes.load(player.getUniqueId(), name).thenApply(found -> found.orElseThrow(
            () -> Refusal.of(messages.text("home.not_found", Arg.string("home", name))))).join();
    scheduler.entity(player).run(() -> player.teleportAsync(home));
}
```

不调用 `join()` 时，这次拒绝会丢失，既没有消息也没有日志。只从命令方法返回 `future` 不起作用。如果不想等待，请改为在回调中发送这句话。

限制：

- 重写 `executeCommand` 时，请在调用 `super.executeCommand` 之前拒绝。在那之后拒绝，发送者仍会看到这句话，但方法会运行，冷却也会保留。
- 被拒绝的命令可以立即再次发送。如果命令要先查询数据库或访问网络才能拒绝，请自行限流，例如使用 [`Cooldowns`](../advanced/player-cache#cooldowns-outside-commands)。
- 用其他异常包装的 `Refusal` 是普通的故障。框架只识别 `join()`、`get()` 和反射产生的包装。
- [类型解析器](#自定义类型解析器)应抛出 `TypeParseException.localized`。
- 一条手写命令重定向到另一条手写命令的命令树时，那里抛出的拒绝不会得到回复。
- 如果异步方法在所属模块或插件卸载完成之后才拒绝，发送者看到的可能是这句话的键，而不是句子本身。

### 命令失败处理 {#command-failure-handling}

自 v7.4.0 起，模块和已连接的外部插件的命令在校验、参数绑定、调度或其他钩子抛出 `Error` 时，仍会为所有已通过的校验器执行相应的拒绝或完成钩子，使 `@UsageLimit` 得以释放锁。自 v7.10.1 起，校验器抛出未声明的受检异常时也是如此。如果已有异常正在传播，后续钩子的异常会作为被抑制的异常保留，不会取代原异常。

与 v7.3.0 一样，命令体抛出的异常（包括 `Error`）仍在分派内部处理。自 v7.4.0 起，启用错误上报时，框架只上报一次，并在能识别执行器所属模块时标明归属。外部插件的命令失败不归属于任何模块。`SEVERE` 日志仍显示在控制台，开启转发时也会进入[面板日志流](../advanced/panel-integration#实时日志流)，但该日志不会重复生成错误报告。

自 v7.13.0 起，[`Refusal`](#refusals) 不算失败。发送者看到它的文字，框架不记录或上报错误。

### 配置项绑定的冷却时间 {#配置项绑定的冷却时间}

模块可以绑定冷却时间，自 v7.2.0 起[已连接的外部插件](/zh/guide/advanced/external-plugin-api#config-bound-timing)也可以。用 `config` 指定配置实体类，用 `key` 指定 `@ConfigEntry` 路径（路径为空时用字段名）。不设置 `value`，将默认值写在配置字段上：

编译 `BoundCooldownConfig` 示例前，请先[配置 Lombok](../quick-start#lombok)。

<<< @/../examples/src/main/java/com/ultikits/docs/command/BoundCooldownConfig.java

<<< @/../examples/src/main/java/com/ultikits/docs/command/BoundCooldownCommand.java

文件型配置必须为命令所属的模块或插件恰好注册一次。字段类型为以秒计数的 `int` 或 `long`（可用装箱类型）；自 v7.13.0 起，也可以是整秒的 [`Duration`](./config-file#durations)，例如 `30s` 或 `5m`。缺失键、同时指定冲突的字面量、使用其他类型的字段，或取值不在 `0..Integer.MAX_VALUE` 秒内（包括 `null`），都会使绑定在模块加载或插件连接时被拒绝。`1500ms` 这样的时长同样会被拒绝，不会取整。目录实体不能使用该绑定。绑定值为 `0` 时不再开始新的冷却；字面量小于或等于零也关闭冷却。

`/ul reload` 后，合法的新值用于后续冷却，不改变已开始的冷却。方法体结束时使用当时的值。自 v7.12.2 起，如果这个值是 `0`，异步映射在通过检查时开始的冷却会被移除。绑定更新无效时保留运行中的值，记录警告并报告为部分重载。面板拒绝写入超范围值。避免对同一字段加 `@Range`，它的校验可能使配置重载本身失败。相同的绑定方式也适用于[配置绑定的定时任务](/zh/guide/advanced/scheduled-tasks#绑定到配置项的时间)。

## 执行线程与卸载

没有异步注解时，方法体在全局 tick 线程上立即执行；由其他线程调用时则提交给 `global().run(...)`。立即执行可能阻塞服务器，嵌套的同步命令可以在外层调用返回前运行。如果 GUI 点击回调要分派会打开或关闭物品栏的命令，应把分派推迟到点击事件之后。使用面板的捕获式发送者时，分派返回前发送的回复可随命令结果返回；之后的回复进入控制台日志流。见[面板集成](/zh/guide/advanced/panel-integration#远程命令的结果)。

`@RunAsync` 和 `@AsyncCommand` 的方法体由框架的 `Scheduler.async()` 执行，不使用模块调度器，也不是玩家实体任务。CPU 或 I/O 工作可以在异步方法体运行；世界、实体、方块、区块和物品栏的访问应提交到适当的[调度上下文](/zh/guide/advanced/scheduled-tasks#调度器-api)，例如用模块注入的 `Scheduler` 调用 `scheduler.entity(player).run(...)`。玩家离线不会跳过已经接受的方法体或其完成钩子。方法体的失败提示可能由工作线程发送。

在下面的模块执行器方法中，`scheduler` 是注入的 `Scheduler`，`buildReport` 是你自己实现的计算或 I/O 操作，不访问 Bukkit 状态。结果由调度后的回调发送给玩家。

```java
@CmdTarget(CmdTarget.CmdTargetType.PLAYER)
@CmdMapping(format = "report <name>")
@RunAsync
public void report(Player player, @CmdParam("name") String name) {
    String result = buildReport(name);
    scheduler.entity(player).run(() -> player.sendMessage(result));
}
```

`@AsyncCommand` 可显示处理中提示。`processingMessageKey` 使用 `<namespace>:<path>`（例如 `my-module:backup.processing`），颜色由相应的消息目录定义。值为空或无效时使用 `ultitools:command.async.processing`。自 v7.1.0 起，每个执行器对每个方法和无效值的组合只记录一次 `ULTI-4021` 警告，在该命令首次执行时记录。自 v7.7.0 起，警告包含参数类型以区分同名重载：

```text
[ULTI-4021] What happened: Invalid @AsyncCommand processingMessageKey '<value>' on <executor class>#<method>(<parameter types>); using the default processing message.
```

`timeout` 小于或等于零时不启动监视器。否则监视器只报告一次：玩家通过 `entity(player)` 接收，其他发送者通过 `global()` 接收；若方法体先结束，监视器会被取消。超时不取消或中断方法体，也不释放它的 `@UsageLimit` 锁。卸载中的执行器拒绝新异步提交；已接受的方法体及其完成钩子共用约十秒的等待时间。单个模块卸载有各自的额度；停服时，所有执行器共用一份，先在关闭服务前等待框架命令。自 v7.10.0 起，[串行队列](/zh/guide/advanced/scheduled-tasks#有序后台任务)也使用这份额度：停服时等待某个模块的队列任务，会减少后卸载模块的命令可用的等待时间。只计实际等待时间。额度用完后继续卸载，仍有任务的执行器记录：

```text
Async command unload wait expired for <executor class>: <n> invocation(s); work continues in the background
```

模块卸载后，超时监视器仍可能持有命令上下文，直到方法体结束、触发超时或调度器使任务退役。这可能延迟回收模块的类加载器，但不会让模块继续处于启用状态。

卸载在 tick 线程上等待时，不要让异步方法体阻塞等待全局或实体回调。卸载后仍在运行的工作不得依赖已释放的资源；调度器退役后提交工作可能被拒绝。命令等待与界面存储等待的额度相互独立。详见[运行中卸载等待与 Paper 看门狗警告](https://github.com/UltiKits/UltiTools-Reborn/blob/main/COMPATIBILITY.md#live-unload-waits-and-paper-watchdog-warnings)。

## 执行配置中的命令

自 v7.10.0 起，`ConfiguredCommands` 执行配置文件里的命令行，并报告哪些行没有执行。模块作者和外部插件开发者都传入自己注入的 `Scheduler`：

```java
ConfiguredCommands.of(config.getRewardCommands())
        .with("player", player.getName())
        .runAsConsole(scheduler)
        .thenAccept(report -> report.notRun().forEach(entry ->
                logger.warning("'" + entry.command() + "' did not run: " + entry.message())));
```

设置 `player` 后，服主可以写 `give {player} diamond 3` 这样的命令行。开头的一个 `/` 可写可不写，空白条目会被跳过。各行在下一 tick 于服务器线程上按顺序执行，因此可以在点击事件或命令方法体内调用。某一行没有执行，不影响后面的行。`runAsPlayer(scheduler, player)` 以该玩家为发送者，使用该玩家的权限。

| `Reason` | 原因 |
|---|---|
| `NOT_ACCEPTED` | 命令不存在，或发送者没有权限 |
| `FAILED` | 命令抛出异常，例如无法解析某个参数。`cause()` 返回该异常 |
| `UNKNOWN_PLACEHOLDER` | 命令行中的某个 `{name}` 没有设置值 |
| `UNSAFE_PLACEHOLDER` | 值不符合要求，或占位符是命令名的一部分 |
| `PLAYER_LEFT` | 应执行该行的玩家已离开服务器 |

`report.accepted()` 中的条目只表示服务器接受了该命令。命令只打印用法、没有找到匹配的玩家，或稍后才完成工作时，同样算作已接受。

服务器未开启正版验证时，玩家名可以是 `@a`；其他值可能含有空格，从而增加参数。因此值必须是数字，或者由字母（包括汉字）、数字、`_`、`.` 和 `-` 组成且不以 `-` 开头的单词。使用其他值的命令行不会执行。这项检查不包括在某些命令中有特殊含义的单词，例如 `all`。如果命令接受唯一 ID，请用它代替玩家名。不要把占位符直接放在 `@` 之后，也不要放在嵌套命令名的位置，例如 `execute run {name}`。

其他形式的占位符（例如 `%name%`）会原样传递。请先解析，再通过 `with(...)` 传入结果。

如果模块在下一 tick 之前被卸载，或插件在此之前断开连接，所有命令行都不会执行，返回的 future 以 `CancellationException` 失败。

## 命令测试

自 v7.1.0 起，模块作者可以添加实验性测试依赖 [`com.ultikits:ultitools-testkit`](../advanced/testing)，用 `@UltiToolsTest(MyModule.class)` 加载模块，通过 MockBukkit 分派已注册的注解命令并检查回复，无需启动 Paper。

不使用测试包，或只测试单个处理方法时，可以直接调用映射的处理方法和补全提供方法，检查其结果或副作用；也可以通过反射检查注解是否声明了预期的别名、映射和权限。直接调用会绕过框架分派，因此这些测试不能证明框架会绑定参数或执行权限检查。

在 Paper 服务器上验证模块命令是否注册、有权限和无权限的玩家是否看到预期的命令和补全建议，以及实际命令树能否正确分派命令并给出语法错误提示。
