# Cooldowns <Badge type="info" text="7.10+" />

Inject `Cooldowns` to limit how often a player can do something, such as mentioning others in the chat or clicking a button. Modules and external plugins can use it. For commands, [`@CmdCD`](../essentials/cmd-executor#cooldown-and-execution-lock) is simpler.

<<< @/../examples/src/main/java/com/ultikits/docs/cooldown/MentionLimiter.java

| Method | What it does |
|---|---|
| `tryStart(player, key, duration)` | Starts the cooldown and returns `true` if none is running. Otherwise returns `false`, and the end time stays the same |
| `remaining(player, key)` | The time left, or `Duration.ZERO` if no cooldown is running |

- Tell the player yourself. UltiTools sends no message.
- In the example, every attempt starts the cooldown. To start it only after a success, check `remaining` first and call `tryStart` afterwards.
- A `key` is valid only within your module or plugin. It does not matter if others use the same name.
- You can call both methods on any thread. If several threads call `tryStart` at the same time, only one gets `true`.

## Lifetime {#lifetime}

Cooldowns are kept in memory only. They are gone when the player quits and joins again. Unloading the module, disconnecting the plugin and restarting the server clear them too, but reloading the configuration does not.

Players could therefore get around a daily reward or a paid feature by joining again. In such cases [store the end time in the database](./player-data).
