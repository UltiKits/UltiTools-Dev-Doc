# 冷却 <Badge type="info" text="7.10+" />

注入 `Cooldowns`，就能限制玩家多久可以做一次某件事，例如在聊天里提到别人、点击按钮。模块和外部插件都可以用。命令的冷却用 [`@CmdCD`](../essentials/command/guards#cooldown) 更简单。

<<< @/../examples/src/main/java/com/ultikits/docs/cooldown/MentionLimiter.java

| 方法 | 作用 |
|---|---|
| `tryStart(player, key, duration)` | 没有在冷却就开始冷却，返回 `true`。正在冷却就返回 `false`，结束时间不变 |
| `remaining(player, key)` | 还剩多久。没有在冷却时是 `Duration.ZERO` |

- 你要自己给玩家发提示，UltiTools 不会发。
- 例子里，尝试一次就开始冷却。想在成功以后才开始，先检查 `remaining`，成功了再调用 `tryStart`。
- `key` 只在你的模块或插件里有效，和别人用了同样的名字也没关系。
- 两个方法都可以在任何线程上调用。几个线程同时调用 `tryStart`，只有一个得到 `true`。

## 什么时候会清除 {#lifetime}

冷却只在内存里。玩家退出再进来，冷却就没有了。卸载模块、断开插件和重启服务器也会清除，重载配置不会。

每天一次的奖励、付费功能这类限制，玩家可以靠重新进服绕过。这种情况要把结束时间[存进数据库](./player-data)。
