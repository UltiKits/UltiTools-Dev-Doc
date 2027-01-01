# 存储物品

`ItemStackUtils` 把物品变成一段文本，可以存进数据库的文本列，也能再读回来。模块和外部插件都可以用。

## 保存和读取 {#save-and-load}

<<< @/../examples/src/main/java/com/ultikits/docs/items/SavedInventory.java#save

<<< @/../examples/src/main/java/com/ultikits/docs/items/SavedInventory.java#restore

先读取，再清空或替换背包。顺序反过来时，文本一旦损坏，玩家的物品就没了。

要把物品从背包移进数据库时，确认已经存好再清空背包。取回时先放进背包，再删掉记录。服务器在两步之间崩溃，物品会多出一份；顺序反过来就会丢失。只是在小游戏期间收走背包时，用[背包保管](../../advanced/player-holds) <Badge type="info" text="7.14+" />，它会处理崩溃和退出。

这几个方法都是 <Badge type="info" text="7.10+" />：

| 方法 | 作用 |
|---|---|
| `serializeItemsOrThrow(数组)` | 一组物品变成文本 |
| `deserializeItemsOrThrow(文本)` | 读回一组物品，空格子是 `null` |
| `serializeItemOrThrow(物品)`、`deserializeItemOrThrow(文本)` | 只存一件 |
| `toSlots(数组, 大小)` | 变成固定长度的列表，给[容器](../../advanced/ui/containers)用。装不下时抛出 `IllegalArgumentException`，不会丢掉多出来的物品 |

实体的列用 `TEXT`，物品多时在 MySQL 上用 `MEDIUMTEXT`，见[实体与列](../data/entities)。

## 读取失败 {#damaged}

文本损坏，或者由更高版本的 Minecraft 写入时，`…OrThrow` 方法抛出 `ItemSerializationException`。能确定是哪一格时，`getSlot()` 给出它的位置。这时要做三件事：

1. 不要改玩家的背包。
2. 不要把原来的文本盖掉，以后也许还能救回来。
3. 告诉玩家暂时打不开，并写进日志。

返回 `null` 只表示没有存过东西，不是失败。

### 不抛异常的旧方法 {#older-methods}

`serializeItems`、`deserializeItems`、`serializeItem` 和 `deserializeItem` 失败时记一条日志并返回 `null`。没有数据时它们也返回 `null`，所以分不清「没有物品」和「读不出来」。新代码不要用。

`isValidSerialized(文本)` 检查能不能读出来。没有数据或读不出来时，它返回 `false`。

## 限制 {#limits}

- 只读取服务器自己存下的文本。玩家上传或聊天输入的文本可能造出任何物品，也可能耗尽内存。
- 能读取 6.x 保存的旧数据。旧格式没有校验，被改动过也可能发现不了。
- 保存以后不能在更低版本的 Minecraft 上读取。
- 文本很长，不适合放进[配置文件](../config-file)让服主修改。
