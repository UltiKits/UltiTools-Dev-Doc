# 单元测试

单元测试不启动 UltiTools，由你自己创建要测的对象，所以最快。测试包提供了几个替身，代替数据库、经济插件、语言文件和调度器。模块和外部插件用法相同，都从 7.10 起可用。依赖见[测试](./testing#项目依赖)。

服务用构造函数接收它需要的东西，就能这样测：

<<< @/../examples/src/test/java/com/example/units/NoteStoreTest.java#database{java}

| 替身 <Badge type="info" text="7.10+" /> | 它是什么 | 测不出什么 |
|---|---|---|
| `TestDatabase` | 框架自己的 SQLite 存储，用临时文件，`close()` 时删除 | JSON 和 MySQL 的行为 |
| `TestEconomy` | 余额存在内存里的 Vault 经济 | 某个经济插件怎样取整 |
| `TestMessages` | 你的工程里真正的语言文件 | 服主改过的文字，UltiTools 自己的消息 |
| `TestScheduler` | 框架自己的调度器，时间由测试推进 | 多个异步任务同时运行的问题 |

注入、`@Transactional`、`@Scheduled`、命令和事件都要 UltiTools 运行着才有，请用[进程内测试](./testing-in-process)。

## 付款 {#payments}

代码接收 Vault 的 `Economy` 时，直接传入 `TestEconomy`。代码用的是 `EconomyUtils` 时，先安装到模拟服务器：

```java
@Test
void buysAHome() {
    var server = MockBukkit.mock();
    try (var database = new TestDatabase(); var texts = TestMessages.of(MyModule.class)) {
        var economy = new TestEconomy().install(server);
        var player = server.addPlayer();
        economy.setBalance(player, 100);
        var homes = new HomeService(database.operator(Home.class), texts.messages());

        assertTrue(homes.buy(player, "base"));

        assertEquals(75, economy.balanceOf(player));
        assertEquals(1, database.operator(Home.class).getAll().size());
    } finally {
        MockBukkit.unmock();
    }
}
```

`TestEconomy` 需要 Vault API，测试包不带它。自己加上仓库 `https://jitpack.io` 和依赖 `com.github.MilkBowl:VaultAPI:1.7.1`，作用域用 `provided` 或 `test`。

`rule` 让某些付款被拒绝。下面让卖家收不了款，再看买家的钱有没有退回：

```java
economy.rule((operation, player, amount) ->
        operation == Operation.DEPOSIT && player.equals(seller.getUniqueId()) ? "Account frozen" : null);
```

有的经济插件格式化金额时返回 `null`，用 `economy.format(amount -> null)` 模拟。

## 定时任务 {#scheduled-tasks}

`Reminder` 在 `start()` 里用注入的 `Scheduler` 安排五分钟后的提醒：

<<< @/../examples/src/test/java/com/example/units/ReminderTest.java#reminder{java}

- 时间不推进，就什么都不运行，异步任务也一样。没有延迟的异步任务用 `advanceTicks(0)` 运行。
- `removeEntity(player)` 结束这名玩家的任务，相当于他退出。`unload()` 结束全部任务，相当于模块卸载。
- 异步任务不能等待之后才运行的任务，例如 `global().supply(…).join()`。这样写会在十秒后失败。
- 反复重新提交自己的异步任务必须带延迟，否则 `advance` 不会返回。

## 语言文件 {#message-files}

这个测试检查各语言文件是否对得上，不需要服务器：

<<< @/../examples/src/test/java/com/example/units/LanguageFilesTest.java#catalogue{java}

外部插件传入自己的 `JavaPlugin` 主类。

| 检查 | 什么时候失败 |
|---|---|
| `requireLocales` | 缺少指定的语言文件。一定要写它：只有一个文件时，后面两项总会通过 |
| `sameKeysInEveryLocale` | 某种语言少了一个键。`zh_TW` 可以省略 `zh` 里已有的键 |
| `sameArgumentsInEveryLocale` | 同一条消息的参数名不一样 |
| `everyValueParses` | 有 `§a` 这样的旧颜色代码、无效的标签值，或无效的参数格式 |

- 要在消息里显示尖括号，写 `\<name>`，否则会被当成参数。`click` 标签里的命令例外，直接写 `/msg <player>`，不加反斜杠。
- 代码用到、但所有语言文件都没有的键，这里查不出来。
