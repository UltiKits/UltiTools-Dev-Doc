---
description: "用 DataOperator 新增、查找、修改和删除数据，并在事务里安全地改一个值。以账户余额为例。"
---

# 增删改查

本页的例子用[实体与列](./entities)里的 `Account`：每名玩家一行，ID 是玩家的 UUID，余额以分为单位。`accounts` 是它的 `DataOperator<Account>`。

## 选择方法 {#choosing-a-method}

| 要做的事 | 方法 |
|---|---|
| 加一行 | [`insert`](#insert) |
| 没有这一行才加 | [`insertIfAbsent`](#insert-if-absent) |
| 按 ID 读一行 | [`getById`、`findById`](#read) |
| 按条件读 | [`getAll(条件)`、`query()`](../query-dsl) |
| 处理整张表 | [`forEachBatch`](#table-batches) |
| 改一列，新值和旧值无关，例如改名 | [`update(列名, 值, id)`](#update) |
| 新值要用旧值算，例如加钱、扣钱、计数 | [`modify`](#modify) |
| 某一列还是某个值时才写，例如领取 | [`updateIf`](#conditional-update) |
| 几行一起改，例如转账 | [`writeTransaction` 加 `modify`](#modify-in-transaction) |
| 删除 | [`delById`、`deleteById`、`del`](#delete) |

::: warning 不要读出一行、算好新值，再用 update 写回
读和写之间，别的代码可能已经改过这一行，你的写入会把它的修改盖掉。余额和数量请用 [`modify`](#modify)。
:::

## 写入的保存时间 {#when-saved}

用 SQLite 或 MySQL 时，方法正常返回就已经提交。

用 JSON 时，事务之外的写入先留在内存里，默认最多 10 秒后才写进文件。这段时间里服务器崩溃，这些修改就没了。不能丢的写入，例如扣钱和发货记录，请放进 `transaction(...)`，它返回时已经写进磁盘。图和细节见 [JSON 存储](./backends#json)。

所有方法都在调用它的线程上读写。在主线程上做大量读写会卡服，请放到[异步任务](../../advanced/scheduled-tasks)里。连续写很多行时，用 `insertAll`，或者放进一个[事务](../../advanced/transactions)，这样只提交一次。

## 插入 {#insert}

```java
Account account = new Account();
account.setId(playerId.toString());
account.setPlayerName("Steve");
accounts.insert(account);
```

`insert` 只加新行，不会覆盖旧行。ID 已经存在时，SQLite 和 MySQL 抛出 `DataAccessException`，旧行不变。JSON 正常返回，旧行也不变，但你的值没有保存，而且没有任何提示。不确定有没有这一行时，用下面的 `insertIfAbsent`。

### 选择 ID {#business-key-id}

先查有没有，没有再插入，这样做不能防止重复：两个线程可能同时查到「没有」，然后各插入一行。让 ID 本身表示这一行是谁的，数据库就会挡住第二行：

| 每行对应 | ID |
|---|---|
| 一名玩家 | `playerId.toString()` |
| 两名玩家，例如好友 | `playerId + "_" + friendId` |
| 一名玩家的一个家 | `playerId + "_" + homeName.toLowerCase(Locale.ROOT)` |

- 各部分用 `_` 连接。不要用 `:` 和 `/`，JSON 用 ID 作文件名，有些系统不允许这些字符。
- 名字先转成小写。MySQL 默认把 `Base` 和 `base` 当成同一个 ID，SQLite 不会。
- 只用英文字母、数字、`-` 和 `_`。全部规则见 [JSON 的 ID](./backends#json-ids)。
- 不要放会变的内容，例如玩家名。ID 以后不能改。

也可以保留随机 ID，用 [`@Unique`](./unique-and-indexes#unique) 规定哪几列不能重复。

### 不存在时插入 <Badge type="info" text="7.10+" /> {#insert-if-absent}

`insertIfAbsent` 在 ID 不存在时插入，已经存在就返回原来的行。几个线程或几台服务器同时调用，也只会插入一行。

<<< @/../examples/src/main/java/com/ultikits/docs/storage/AccountService.java#open

需要知道是不是新建的，例如只给新玩家发初始资金，就看 `outcome()`：

| `outcome()` | 含义 | `row()` |
|---|---|---|
| `CREATED` | 这一次插入了新行 | 你传入的实体 |
| `EXISTED` | 原来就有，什么也没写 | 已保存的行 |
| `UNKNOWN` | MySQL 连接断了，不知道有没有写进去 | 抛出 `DataAccessException` |

得到 `UNKNOWN` 时重新读取这一行，再决定怎么做。即使读到了，也不能说明它是这次插入的。

- 只看 ID。别的列违反 `@Unique` 时抛出 `UniqueConstraintException`。
- 在事务里，连接断开会直接抛出异常，不返回 `UNKNOWN`。事务提交之后，`CREATED` 才算数。
- 在 MySQL 的事务里，两边都得到 `EXISTED` 又都去改这一行时，其中一边会因死锁抛出异常。让异常离开事务，再把整个事务重做一遍。

## 查询 {#read}

```java
String id = playerId.toString();
Account account = accounts.getById(id);              // 没有时返回 null
Optional<Account> found = accounts.findById(id);     // 没有时为空
List<Account> named = accounts.getAll(
        WhereCondition.eq("player_name", "Steve"));
```

更多条件、排序和分页见[条件与查询](../query-dsl)。

- 查询出错时抛出异常，不会返回空结果。不要捕获异常后当成「没有这一行」。
- 读出来的对象是一份副本。改了字段要再写回去，才会保存。
- `page(页码, 条数)` 不保证顺序，翻页时可能漏掉或重复。要按顺序翻页请用[查询的分页](../query-dsl#分页)。

::: warning 条件是动态拼出来的，先检查它是不是空的
不传条件时，几种存储的结果不同。`getAll(空数组)` 在 SQLite 和 MySQL 上返回全部行，在 JSON 上返回空列表。`exist()` 和 `page(页码, 条数)` 也有这种差别。
:::

JSON 文件损坏时，`getById` 也返回 `null`。用「没有这一行」来决定新建账户之前，先排除这种情况 <Badge type="info" text="7.9+" />：

<<< @/../examples/src/main/java/com/ultikits/docs/storage/AccountService.java#find

详见[无法读取的行](./backends#unreadable-rows)。

### 处理整张表 <Badge type="info" text="7.10+" /> {#table-batches}

`getAll()` 会把整张表读进内存。表很大时用 `forEachBatch`，它每次只读一批。下面给所有账户加利息：

<<< @/../examples/src/main/java/com/ultikits/docs/storage/AccountService.java#interest

- 一批读出来之后，别的代码仍然可以改这些行。写回时用 `modify`，不要用 `updateAll` 保存手里的旧对象，那会盖掉期间的存款和扣款。
- 开始之后才插入或删除的行，可能处理到，也可能处理不到。其他行正好处理一次。
- 中途停服，前面的行已经改完，后面的还没改。利息这类工作要记下做到了哪里，或者每行记下上次计息的日期，重做时才不会多算。
- 请在异步任务里调用，不要在外面再套一个事务，那样事务会一直开到整张表处理完。
- 抛出「has a row without an id」时，表里有[没有 ID 的旧行](./upgrades#rows-without-id)。

## 更新 {#update}

只改一列，用列名、新值和 ID：

<<< @/../examples/src/main/java/com/ultikits/docs/storage/AccountService.java#rename

其他列不受影响，所以新值和旧值无关时优先用它。值要用字段本身的类型，读不回来的值会被拒绝。ID 不能更新。

`update(实体)` 和 `updateAll(实体列表)` 会写回所有列，包括你没改过的列。对象如果是早先读出来的，别人后来改的值就会被盖掉。只有确定没有别的代码会改这一行时才用它们。`update(实体)` 还要求处理受检异常 `IllegalAccessException`。

没有这个 ID 时，更新不会新建一行，只在日志里留一条记录。想知道有没有改到，用 `updateCounted`，它返回改到的行数：

```java
if (accounts.updateCounted("player_name", "Steve", id) == 0) {
    // 没有这一行。
}
```

只改一列的 `updateCounted` 从 7.10 开始提供。

### 安全地修改一行 <Badge type="info" text="7.10+" /> {#modify}

新值要用旧值算的时候，用 `modify`。它读出最新的一行，交给你的函数去改。写入之前如果发现别人改过这一行，它会重新读取，再运行一次你的函数。

![两次扣款同时修改余额 100 的一行。用 getById 和 update 时，后写的 70 盖掉先写的 60，只扣了一次。用 modify 时，后写的一方发现余额变了，重新读取 60，再写入 30。](./lost-update.svg)

<<< @/../examples/src/main/java/com/ultikits/docs/storage/AccountService.java#pay

函数返回 `true` 表示写入，返回 `false` 表示不写。返回 `WRITTEN` 之后再给物品。

| 结果 | 含义 | 扣钱时该怎么做 |
|---|---|---|
| `WRITTEN` | 已经写入 | 发放物品 |
| `UNCHANGED` | 你的函数返回了 `false` | 提示余额不足 |
| `MISSING` | 没有这个 ID 的行 | 先开户 |
| `CONTENDED` | 别人一直在改这一行，没有写入 | 请玩家再试一次 |

::: warning 你的函数可能运行好几次
在函数里只读取和修改这一行。发消息、给物品、写别的行，都放到 `modify` 返回之后。
:::

::: danger 抛出异常不代表没有扣钱
写入时 MySQL 连接断开，`modify` 会抛出 `DataAccessException`，但这一行可能已经写进去了。先重新读取并核对，不要直接退款或重试。
:::

- 用 JSON 时，返回 `WRITTEN` 也只是改了内存，崩溃后钱会回来，玩家却可能已经拿到物品。要立刻存好，就把 `modify` 放进[事务](#when-saved)。
- `modify` 在事务之外最多试 10 次，在事务里只试一次。
- 它会比较这一行的所有列，不用你列条件。几台服务器共用一个 MySQL 数据库时同样有效。
- MySQL 表里有 `FLOAT` 列时，它会直接抛出异常。请改用 `DOUBLE`。

### 一起修改几行 {#modify-in-transaction}

转账要同时改两行，任何一行失败，两行都不能变。把两次 `modify` 放进一个 `writeTransaction` <Badge type="info" text="7.10+" />：

<<< @/../examples/src/main/java/com/ultikits/docs/storage/TransferService.java#transfer

- 每次 `modify` 都要看结果。`UNCHANGED` 和 `CONTENDED` 是返回值，不是异常，不处理的话，前面那次修改照样会提交。
- 要撤销整个事务，就抛出异常。只有对方正忙时才值得重做，余额不足重做也没有用。
- 提交时连接断开，同样不知道有没有写进去，见[提交失败时](../../advanced/transactions#commit-outcome-unknown)。

事务的其他用法见[事务](../../advanced/transactions)。

### 条件更新 {#conditional-update}

`updateIf` 只在已保存的行还满足条件时写入，并返回有没有写。它适合只能成功一次的操作，例如领取礼包码：

<<< @/../examples/src/main/java/com/ultikits/docs/storage/GiftCodes.java#claim

在 `updateIf` 里，条件的值写 `null` 表示「这一列还是空的」。其他查询方法不接受 `null`。

::: danger 至少写一个条件
不传条件，或者只传 `WhereCondition.empty()`，`updateIf` 会直接覆盖整行，不做任何检查，也不报错。
:::

- 条件成立时，它写回所有列。手里的对象如果是旧的，没写进条件的列可能被改回旧值。有这种列时改用 `modify`。
- 条件里的整数不要超过 2^53（约 9,007 万亿）。MySQL 的默认文本列和 JSON 会把相邻的大整数当成相等。MySQL 上把列声明成 `BIGINT` 就没有这个问题。

## 删除 {#delete}

```java
accounts.delById(id);
boolean deleted = accounts.deleteById(id); // 7.10+
accounts.del(WhereCondition.eq("player_name", "Steve"));
```

`deleteById` 返回有没有删到。几处代码同时用它删同一行，只有一处得到 `true`。需要「删掉才给奖励」时，看这个返回值。

`del` 没有条件会抛出异常，不会清空整张表。它也不会运行实体的 `onDelete()`。按更复杂的条件删除，见[删除查到的行](../query-dsl#delete-matches)。

## 不能存储的数值 {#non-finite-numbers}

`NaN` 和无穷大不能写入，会抛出 `DataAccessException`，同一次调用里的其他实体也不会写入。除法算出来的数，先用 `Double.isFinite` 检查。读回来会变成无穷大的数也一样，例如 `float` 字段里的 `1e39`。

表里已经有这种坏值，或者数字超出字段的范围时，读到这一行的查询会整个失败，错误里写明是哪张表、哪一行和哪个字段。修复时不要先读取：

- 用 `update(列名, 值, id)` 写入正确的值。
- 要删掉这一行，用 `del(WhereCondition.eq("id", id))`。`deleteById` 会先读取，所以也会失败。

JSON 上数字超出范围时不会让查询失败，而是跳过这一行，见[无法读取的行](./backends#unreadable-rows)。
