# 命令注册

命令类一般会自动注册。本页说明命令没有出现时怎么查，命令名来自配置时怎么做，以及怎样不用注解写命令。

## 错误信息怎么读 {#errors}

注册出错时，控制台写三行：发生了什么、怎么改、在哪里看详细说明。

```text
[ULTI-4013] What happened: Cannot register command for <模块>; …
  <类>#<方法> [<格式>]: greedy parameter must be last: <x...>
How to fix: …
Where to read: META-INF/ultitools-docs/errors/ULTI-4013.md …
```

| 错误码 | 含义 | 结果 |
|---|---|---|
| `ULTI-4006` | 用了 `@CmdCD` 或 `@UsageLimit`，却[去掉了对应的校验器](#execute-command) | 模块不加载 |
| `ULTI-4007` | `suggest` 里的 `@` 键没有注册 | 模块不加载 |
| `ULTI-4008` | `suggest` 指向的方法[参数不对](./completion#method) | 模块不加载 |
| `ULTI-4011` 到 `ULTI-4016` | [格式被拒绝](#rejected-formats) | 模块不加载 |
| `ULTI-4017` | [命令重名](#conflicts) | 少一条命令或一个别名 |
| `ULTI-4018` | `@CmdTarget` [前后矛盾](../cmd-executor#permissions) | 这个类不注册 |
| `ULTI-4019` | Paper 没有接受这个命令名 | 少一条命令或一个别名 |
| `ULTI-4020` | [启动之后才注册](#late) | 执行 `/minecraft:reload` 后可用 |
| `ULTI-4022` | 手写命令出错，或 `@CmdConfirm` 写错 | 模块不加载 |

外部插件出现「模块不加载」的错误时，是 `UltiToolsAPI.connect(this)` 失败。

## 被拒绝的格式 {#rejected-formats}

下面每一行的两个格式不能写在同一个命令类里：

| 例子 | 原因 |
|---|---|
| `set <name>` 和 `set <home>` | 同一位置的参数，名称或类型不同 |
| `go <name>` 和 `go <name>` | 格式重复 |
| `go <name>` 和 `go [name]` | 省略参数后和另一个格式一样 |
| `go name` 和 `go <name>` | 固定的词和参数用了同一个名称 |
| `heal all` 和 `heal [player]` | 可以省略的参数旁边不能有固定的词 |

下面的写法单独出现也会被拒绝：

- `<text...>` 或 `[name]` 不在最后，或写成 `[name...]`。
- `[name]` 的类型是 `int` 这样的基本类型。
- `<text...>` 的参数不是 `String` 或数组。普通的 `<name>` 配了数组。
- `@CmdParam` 的名称在格式里找不到，或格式里的名称没有对应的 `@CmdParam`。
- 参数类型没有[解析器](./arguments#custom-type-parsers)，也不是枚举。

方括号里的词没有对应的 `@CmdParam` 时，只是一个固定的词，不会报错。

## 命令重名 {#conflicts}

两个 UltiTools 命令用了同一个名字时，先注册的留下：

| 重名的是 | 结果 |
|---|---|
| 命令名 | 后来的整条命令不注册，日志级别是 `SEVERE` |
| 别名 | 只去掉这个别名，命令照常可用，日志级别是 `WARNING` |

- 模块的加载顺序可能变，所以不要依赖「谁先注册」。给命令起一个不常见的名字。
- 同一个模块里两个命令类也不能用同一个命令名。要把子命令写在同一个类里。
- 卸载占用别名的模块后，要重启服务器，另一个命令才能用上这个别名。

和原版命令重名时，你的命令会替换它，控制台有一行 `INFO`。原版命令仍可以加前缀使用，例如 `/minecraft:clear`。

## 命令名来自配置 {#runtime-labels}

服主在配置里增加一个菜单，就要能用命令打开它。推荐用一条固定的命令加参数，例如 `/menu open <名称>`：

<<< @/../examples/src/main/java/com/ultikits/docs/menus/MenuCommand.java

`names()` 每次都从配置读取，所以重载配置后马上能用，补全里也能看到。

### 每个名称一条命令 {#own-labels}

一定要用 `/shop` 这样的独立命令时，为每个名称注册一个[手写命令](#brigadier)：

::: details 展开完整代码
<<< @/../examples/src/main/java/com/ultikits/docs/menus/MenuLabel.java

<<< @/../examples/src/main/java/com/ultikits/docs/menus/MenuModule.java
:::

| 服主修改配置并执行 `/ul reload <模块名>` | 结果 |
|---|---|
| 增加名称 | 执行 `/minecraft:reload` 或重启后才能用。例子会在重载结果里提醒 |
| 删除名称 | 马上不能用，但名字仍被占用，直到重启 |
| 重启前又加回来 | 马上可以用 |

::: danger 独立命令会替换同名的服务器命令
服主把菜单叫作 `stop`，`/stop` 就不再停止服务器，要改回来并重启才恢复。请检查名称，或只用 `/menu open <名称>`。
:::

这段代码只适用于模块。外部插件连接之后不能再增加命令，请用 Paper 自己的 `LifecycleEvents.COMMANDS` 注册，它在启动和每次 `/minecraft:reload` 时运行。

## 启动之后才注册 {#late}

Paper 在启动时收集一次命令。之后新增的命令，或格式有变化的命令，要等 `/minecraft:reload` 或重启才能用，控制台有 `ULTI-4020` 警告。

- `/ul reload` 只重载配置，不增加也不更换命令。
- `/minecraft:reload` 会重载全服的数据包，框架不会自动执行它。
- 更新模块的 JAR 后要重启服务器。不支持 Bukkit 的 `/reload` 和热重载插件。
- 卸载模块后，它的命令马上隐藏，不能再执行。

## 手动注册 {#manual}

想自己决定要不要注册某条命令时，写 `@CmdExecutor(alias = {"debug"}, manualRegister = true)`，再在模块的 `registerSelf()` 里注册：

```java
getCommandManager().register(this, DebugCommand.class);
```

忘了注册时，启动完成后控制台会有一行 `INFO` 列出它。自 v7.19.0 起，你的模块已经用别的办法注册了同名的命令时，例如用 Brigadier，就不再列出它。这里的名称指第一个 `alias`。只有模块能手动注册，外部插件不能。

## 手写 Brigadier 命令 {#brigadier}

注解写不出来的命令，例如需要重定向或 Paper 特有的参数，可以自己构造命令树。写一个实现 `BrigadierCommand` 的 Bean，模块和外部插件都可以：

<<< @/../examples/src/main/java/com/ultikits/docs/menus/MenuLabel.java

上面的例子由模块创建，所以没有注解。由框架创建时，加上 `@Component`。

- 权限、补全、冷却和锁都要自己写，命令注解对它不起作用。
- 可以重写 `aliases()` 和 `description()`。
- 可以抛出 [`Refusal`](./guards#refusals)。
- 重定向到别的命令时，那条命令不随你的模块卸载。

## 改变执行过程 {#execute-command}

多数需求用[校验器](./guards#validators)就够了。下面两种做法要小心处理锁和冷却。

**重写 `executeCommand`。** 一定要把收到的校验结果传给 `super.executeCommand`，锁属于它。

- 想取消这次调用时，在调用 `super` 之前抛出异常或 [`Refusal`](./guards#refusals)，锁会释放，也没有冷却。
- 直接 `return` 而不调用 `super` 时，锁一直占着，异步方法的冷却也已经开始。
- 在调用 `super` 之后拒绝已经晚了：发送者看到这句话，但方法照样运行。
- 把调用交给别的线程后又抛出异常时，方法会在没有锁的情况下运行。

**替换内置校验器。** `super(chain)` 用你的校验链代替默认的。要保留发送者、权限、锁和冷却检查时，把对应的校验器都放进去。用了 `@CmdCD` 或 `@UsageLimit` 却没有对应的校验器时，模块不加载，错误码是 `ULTI-4006`。

- 继承 `UsageLockValidator` 时，在 `onComplete`、`onRefused` 和 `releaseLock` 里都要调用 `super`。
- 继承或包装 `CooldownValidator` 时，凡是不该留下冷却的调用，都要调用它的 `onRefused`。
- 直接调用它们时，每次都用 `CommandContext.builder()` 新建上下文，并用同一个上下文释放。
