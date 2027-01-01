# 冷却、锁与确认

命令方法运行之前，UltiTools 可以先替你检查几件事。在方法上加一个注解，或抛出一个 `Refusal`，就能拒绝这次调用并告诉发送者原因。模块和外部插件都能用。

## 选择方法 {#choosing}

| 要做的事 | 用什么 |
|---|---|
| 两次使用之间要等一段时间 | [`@CmdCD`](#cooldown) |
| 上一次还没做完，不准再来一次 | [`@UsageLimit`](#lock) |
| 删除、覆盖之前先问一句 | [`@CmdConfirm`](#confirmation) |
| 条件不满足，告诉发送者原因 | [`Refusal`](#refusals) |
| 很多命令都要先检查同一件事 | [校验器](#validators) |
| 检查权限，或只让玩家使用 | [权限与发送者](../cmd-executor#permissions) |
| 每天只能领一次奖励 | [存进数据库](../data/operations#modify)，不要用冷却 |

## 一次调用的过程 {#order}

![一次命令调用的过程。先读取参数，再检查发送者和权限，然后取得锁、检查冷却，最后运行方法。锁从取得起一直占用到方法结束。同步方法的冷却在方法结束时开始。异步方法的冷却在检查通过时就开始，方法结束时重新计时。](./command-call.svg)

任何一步不通过，方法都不会运行，也不会留下锁和冷却。方法抛出异常时，锁照样释放，冷却照样开始。

## 冷却 {#cooldown}

玩家发一条消息给管理组，然后要等一会儿才能再发：

<<< @/../examples/src/main/java/com/ultikits/docs/town/CallStaffCommand.java#cooldown

等待时间写在[配置](#cooldown-from-config)里。不需要服主修改时，直接写秒数：`@CmdCD(60)`。

- 每名玩家、每个方法分开计时。写在类上时，它是类里每个方法的默认值。
- 只限制玩家。控制台、命令方块和面板不受限制。
- 提示里的秒数是剩余的整秒数加一，所以 `@CmdCD(5)` 可能显示 6 秒。

::: warning 玩家退出后冷却就没了
冷却只保存在内存里。玩家退出再进来，或者服务器重启，就可以马上再用一次。领奖励、开礼包这类命令，要把上次领取的时间存进[数据库](../data/operations#conditional-update)。
:::

异步方法从检查通过时就开始冷却，方法结束时重新计时。方法比冷却还慢时，两次调用仍可能同时运行，要再加上 [`@UsageLimit`](#lock)。

### 从配置读取冷却时间 {#cooldown-from-config}

`config` 填配置类，`key` 填 `@ConfigEntry` 的路径，不要再写 `value`。默认值写在配置类里：

<<< @/../examples/src/main/java/com/ultikits/docs/town/TownConfig.java#cooldown

- 类型可以是 [`Duration`](../config/types#durations) <Badge type="info" text="7.13+" />，也可以是以秒为单位的 `int` 或 `long`。`Duration` 必须是整秒，`1500ms` 会被拒绝。
- 配置类要为你的模块或插件恰好注册一次，不能是[目录配置](../config-file#directory)。
- 设为 `0` 就是没有冷却。
- 键不存在、类型不对或时长超出范围时，模块不会加载，外部插件的连接会失败。

重载配置之后，新的时间用于以后的冷却，已经开始的不变。新值无效时继续用原来的时间，并在重载结果里说明。不要给这个字段加 `@Range`，它会让整个文件重载失败。

### 查询和清除冷却 {#cooldown-api}

在命令类里调用 `getCooldownValidator()`：

- `getRemainingCooldown(playerId, this, method.toString())` 返回剩余时间。
- `clearCooldown(playerId, this, method.toString())` 清除这条命令的冷却。

`method` 是带 `@CmdMapping` 的那个 `java.lang.reflect.Method`。命令以外的代码也要限制频率时，用 [`Cooldowns`](../../advanced/player-cache#cooldowns-outside-commands)。

## 执行锁 {#lock}

`@UsageLimit` 保证同一条命令不会同时运行两次。它主要用在异步方法上：

<<< @/../examples/src/main/java/com/ultikits/docs/town/ReportCommand.java#async

| 写法 | 效果 |
|---|---|
| `LimitType.SENDER` | 同一名玩家要等自己的上一次做完 |
| `LimitType.ALL` | 全服要等上一次做完 |
| `LimitType.NONE` | 不限制，用来取消类上的默认值 |

- 锁到方法返回或抛出异常时才释放。玩家退出、`@AsyncCommand` 超时都不会释放它。
- 方法一直不返回，锁就一直占着，直到模块卸载。用 `ALL` 时，所有人都用不了这条命令。请给方法里的每个网络请求设超时。
- 控制台、命令方块和面板从不占用锁。`ALL` 默认会让它们等玩家做完，加上 `ContainConsole = false` 就不等。
- 锁不排队。没拿到锁的调用直接被拒绝。

## 执行前确认 <Badge type="info" text="7.10+" /> {#confirmation}

会删除或覆盖东西的命令，加上 `@CmdConfirm`：

<<< @/../examples/src/main/java/com/ultikits/docs/town/WarpCommand.java#confirm

| 发送者 | 怎样确认 |
|---|---|
| 玩家 | 在弹出的对话框里选「是」 |
| 控制台、远程控制台、面板 | 在限定时间内再输入一次完全相同的命令 |
| 命令方块和其他发送者 | 不能确认，命令被拒绝 |

- `seconds` 是等待时间，默认 30 秒，范围是 1 到 43200。
- `message` 是[语言文件](../messages)里的键，写成 `<命名空间>:<路径>`。文字里可以用 `<command>` 表示玩家输入的命令。不写时，框架问「要执行 `<命令>` 吗？」。
- 所有检查在提问前做一次，确认后再做一次。等待回答时不占用锁，也不开始冷却。
- 用同一个控制台的人共用一条待确认的命令。程序以控制台身份再次执行同一条命令，也算确认。
- 手写的 [`BrigadierCommand`](./registration#brigadier) 不能用这个注解。

::: warning 方法里要再检查一次
玩家回答之前，别人可能已经改了数据，目标玩家也可能已经退出。请在方法里重新读取当前状态，像上面的例子那样。
:::

::: danger 旧版本不提问，直接执行
7.10.0 之前的 UltiTools 不认识这个注解。模块要写 `api-version: 71000` 或更高。外部插件要检查服务器上的 UltiTools 版本，低于 7.10.0 时不要注册这条命令。
:::

## 拒绝并说明原因 <Badge type="info" text="7.13+" /> {#refusals}

`Refusal` 表示「不行，原因是这个」。命令方法和它调用的服务都可以抛出：

<<< @/../examples/src/main/java/com/ultikits/docs/town/HomeService.java#refuse

发送者看到自己语言的这句话，前面没有「命令执行出错」。框架不写错误日志，不开始冷却，并释放锁。带 [`@Transactional`](../../advanced/transactions) 的方法抛出它时，事务会回滚。

只有固定的一句话时，写 `Refusal.of(Text.plain("…"))`。真的出了故障时不要用它，让原来的异常继续抛出，见[拒绝与故障](../../advanced/exception-handling#refusals)。

`Refusal` 只在这些地方能回复发送者：`@CmdMapping` 方法、手写的 `BrigadierCommand`、界面的点击动作。在定时任务和监听器里抛出，就是普通的异常。

### 在异步代码里拒绝 {#refusals-async}

`CompletableFuture` 的回调里抛出的 `Refusal`，要在命令方法里 `join()` 才会送到发送者：

```java
@RunAsync
@CmdMapping(format = "visit <name>")
public void visit(@CmdSender Player player,
                  @CmdParam("name") String name) {
    Location home = homes.load(player.getUniqueId(), name)
            .thenApply(found -> found.orElseThrow(() -> Refusal.of(
                    messages.text("home.not_found",
                            Arg.string("home", name)))))
            .join();
    scheduler.entity(player).run(() -> player.teleportAsync(home));
}
```

::: warning 没有 join() 的拒绝会丢失
发送者看不到消息，日志里也没有。把 `CompletableFuture` 作为方法的返回值也不行。不想等待时，在回调里自己发送这句话。
:::

### 使用 `Refusal` 的注意事项 {#refusal-limits}

- 被拒绝的命令可以马上再发一次。要先查数据库或访问网络才知道行不行时，改为自己发消息后 `return`，这样冷却仍然生效。
- 不要把它包进别的异常。框架只认得 `join()`、`get()` 和反射造成的包装。
- 参数读不出来时，用 [`TypeParseException.localized`](./arguments#custom-type-parsers)。
- 一条手写命令重定向到另一条手写命令时，那里抛出的拒绝没有回复。
- 模块卸载完之后，异步方法才拒绝，发送者可能只看到消息的键。

## 自己写校验器 {#validators}

很多命令要做同一个检查时，写一个 `CommandValidator`。下面的校验器禁止在某些世界使用命令：

<<< @/../examples/src/main/java/com/ultikits/docs/town/WorldRestriction.java

在命令类的构造函数里加上它，这个类的所有命令都会先经过它：

```java
public WarpCommand(WarpService warps) {
    this.warps = warps;
    addValidator(new WorldRestriction("world_nether", "world_the_end"));
}
```

`getOrder()` 小的先运行，默认是 `0`：

| 顺序 | 检查 |
|---|---|
| 100 | 发送者类型 |
| 200 | 权限 |
| 250 | 执行锁 |
| 300 | 冷却 |

`context` 里有发送者、命令名和参数。用 `getParam("名称")` 取已经读好的参数，不要自己再解析 `getRawArgs()`。有 [`OfflinePlayer` 参数](./arguments#offline-players)时，你的校验器在查到玩家之后才运行。

### 在校验器里占用资源 {#validator-resources}

`validate` 里占用了名额或锁时，要同时重写下面两个方法，在两处都归还。每次通过检查的调用，只会执行其中一个：

| 方法 | 什么时候执行 |
|---|---|
| `onComplete` | 方法运行完，或抛出了普通异常 |
| `onRefused` | 后面的检查没通过，调用被取消，或方法抛出了 `Refusal` |

抛出 `Refusal` 时，方法可能已经运行了一部分。`onRefused` 不要假定它什么都没做。

替换内置的校验器或重写 `executeCommand`，见[改变执行过程](./registration#execute-command)。

## 方法抛出异常 {#failures}

命令方法抛出 `Refusal` 以外的异常时，发送者看到「命令执行出错」，控制台记录一条 `SEVERE` 日志，锁会释放，冷却照常开始。服主开启了错误上报时，这个错误会上报一次。
