# 执行配置里的命令 <Badge type="info" text="7.10+" />

很多功能让服主在配置里写几行命令，例如投票后执行 `give {player} diamond 3`。`ConfiguredCommands` 负责替换占位符、执行这些命令，并告诉你哪几行没有执行。模块和外部插件都能用。

## 执行一组命令 {#run}

<<< @/../examples/src/main/java/com/ultikits/docs/town/VoteRewards.java#run

`config.getVoteCommands()` 返回配置里的列表，`scheduler` 是注入的 [`Scheduler`](../../advanced/scheduled-tasks)。

- `runAsConsole(scheduler)` 以控制台的身份执行。`runAsPlayer(scheduler, player)` 以这名玩家的身份执行，只能做他有权限做的事。
- 命令在下一 tick 按顺序执行，所以可以在点击事件和命令方法里调用。
- 每行开头的 `/` 可写可不写，空行跳过。一行没有执行，后面的照常执行。

## 占位符 {#placeholders}

`with("player", …)` 设置 `{player}` 的值。值必须是数字，或者由字母、汉字、数字、`_`、`.` 和 `-` 组成的一个词，而且不能以 `-` 开头。其他的值会让这一行不执行。

::: danger 不要自己拼接玩家输入的文字
玩家名在没有正版验证的服务器上可以是 `@a`，文字里的空格会变成多余的参数。以控制台身份执行时，这等于让玩家改写命令。请一律用 `with(...)`。
:::

这项检查不能排除在某些命令里有特殊含义的词，例如 `all`。请告诉服主：

- 命令支持 UUID 时，用 UUID 代替玩家名。
- 不要把占位符写在 `@` 后面，也不要写在命令名的位置，例如 `execute run {name}`。

`%name%` 这种占位符会原样传给命令。需要时先自己换成值，再用 `with(...)` 传入。

## 查看结果 {#report}

`report.notRun()` 是没有执行的行，每行有 `command()`、`reason()`、`message()` 和 `cause()`：

| `reason()` | 原因 |
|---|---|
| `NOT_ACCEPTED` | 命令不存在，或发送者没有权限 |
| `FAILED` | 命令抛出了异常，可以从 `cause()` 取得 |
| `UNKNOWN_PLACEHOLDER` | 这一行里的 `{名称}` 没有用 `with` 设置 |
| `UNSAFE_PLACEHOLDER` | 值不符合上面的要求，或占位符写在命令名的位置 |
| `PLAYER_LEFT` | 要执行命令的玩家已经退出 |

以后的版本可能增加新的原因，所以 `switch` 要写 `default`。

::: warning accepted 不等于成功
`report.accepted()` 只说明服务器接受了命令。命令可能只显示了用法、没找到玩家，或者还在后台运行。带 [`@CmdConfirm`](./guards#confirmation) 的命令也算接受，但它只是提了一个问题，并没有执行。
:::

模块在下一 tick 之前卸载时，所有命令都不执行，`CompletableFuture` 以 `CancellationException` 失败。所以例子里用的是 `whenComplete`，它在失败时也会运行。
