# 存储后端的差异

同样的代码，在 SQLite、MySQL 和 JSON 上大多得到同样的结果。本页列出不同的地方。服主可能选用任何一种，发布前至少在 SQLite 和 JSON 上各测一遍。

## 差异一览 {#overview}

| 情况 | SQLite | MySQL | JSON |
|---|---|---|---|
| 能不能几台服务器共用 | 不能 | 能 | 不能 |
| 事务外的写入何时保存好 | 方法返回时 | 方法返回时 | [最多 10 秒后](#json) |
| `insert` 遇到已有的 ID | 抛出异常 | 抛出异常 | 不报错，也不保存 |
| `Base` 和 `base` 作 ID | 两行 | 默认同一行 | Linux 上两行，Windows 上冲突 |
| `getAll(空数组)`、不带条件的 `page` | 返回行 | 返回行 | 空列表 |
| 不带条件的 `exist()` | 表里有行就是 `true` | 同左 | `false` |
| 没写 `@Column` 的字段 | 不保存 | 不保存 | 保存 |
| 保存时用的名字 | 列名 | 列名 | Java 字段名 |
| `@Index` | 有效 | 有效 | 忽略 |
| 某一行读不出来 | 查询失败 | 查询失败 | [跳过这一行](#unreadable-rows) |

文本和数字的比较也有不同，见[大小写和数字的比较](../query-dsl#comparison)。

在 SQLite 和 MySQL 上第一次取得操作器时，如果另一个线程也在取同一个，可能抛出 `DataAccessException`，消息里有 `Retry later`。稍后再取一次就行。

## SQLite {#sqlite}

- 同一时间只能有一处在写。别处正在写时，最多等 3 秒，再不行就抛出异常。事务要短，不要在事务里等待网络或玩家。
- 事务里先读后写时，用 [`writeTransaction`](../../advanced/transactions#先读后写) <Badge type="info" text="7.10+" />。普通的 `transaction` 可能在写的时候马上失败。
- 默认设置下，服务器进程崩溃不会丢掉已提交的数据。断电或系统崩溃可能丢掉最后几次提交，服主可以[改成更稳妥的设置](../../server/data-storage#sqlite)。
- 不要让两台服务器用同一个文件，也不要在运行时用别的程序修改它，数据会损坏。

## MySQL {#mysql}

- 30 秒没有收到数据库的答复，调用会抛出异常，但数据库可能已经做完了。扣钱、发货这类写入，先读取核对，再决定要不要重做。
- 连接断开时也是这样。事务提交时断开，见[提交失败时](../../advanced/transactions#commit-outcome-unknown)。
- 文本默认不区分大小写和重音，末尾的空格也会忽略。
- 每次读写都要经过网络，不要在主线程上做。
- 几台服务器共用时，缓存会过时，见[多台服务器共用数据库](./shared-database)。

## JSON {#json}

每行是一个文件，全部行都在内存里。

![JSON 写入的时间线。事务外的写入先留在内存里，最多 10 秒后写进文件，中间崩溃就会丢失。放进 transaction 的写入在方法返回前已经写进磁盘，崩溃后重启会恢复。](./json-write.svg)

### 事务外写入的保存时间 {#json-plain-writes}

`insert`、`update`、`modify` 等方法返回时，修改只在内存里。默认每 10 秒写一次文件，正常停服时也会写。服务器崩溃或被强制结束，还没写进文件的修改就没了。服主可以改这个间隔，也可以关掉，关掉后只在停服时写。

不能丢的写入放进事务：

```java
accounts.transaction(() -> accounts.insert(account));
```

事务返回前，UltiTools 先把修改写进事务日志（journal）并落盘，崩溃后启动时会恢复。这要等磁盘，在主线程上频繁使用会卡服。

Linux 上，只要磁盘可靠，断电也不会丢掉已提交的事务。Windows 和 macOS 只保证进程崩溃时不丢，断电可能丢掉最后几次提交。

### 无法读取的行 <Badge type="info" text="7.9+" /> {#unreadable-rows}

某个行文件损坏了，或者里面的整数超出字段的范围，UltiTools 会在日志里记录它，并跳过这一行。`getById` 返回 `null`，看起来就像没有这一行。

这时不要新建一行，否则玩家会从零开始，原来的数据也更难找回。查不到时先看 `unreadableIds()`：

<<< @/../examples/src/main/java/com/ultikits/docs/storage/AccountService.java#find

- 它返回的是文本 ID。用 `contains(uuid)` 永远得到 `false`，要写 `contains(uuid.toString())`。
- 按别的列查找时，没法知道坏掉的是谁的行。只要 `unreadableIds()` 不是空的，就不要新建。
- 用坏掉的 ID 插入会抛出异常，更新不会写入，删除也不会移除文件。服主停服并修好文件，再启动，才能恢复。
- 在 SQLite 和 MySQL 上它总是空的。

把 `long` 字段改成 `int` 之前，先确认已有的数都放得下。

### JSON 的 ID {#json-ids}

插入新的一行时，框架会检查 ID 能不能作文件名，不能就抛出 `DataAccessException`（`ULTI-3007`）。普通的 UUID 在哪里都没有问题。自己组合 ID 时，只用小写英文字母、数字、`-` 和 `_`。下面这些会被拒绝：

| ID | 哪些系统 |
|---|---|
| 空文本，含有 `/`、`\` 或控制字符 | 全部 |
| 末尾是点或空格 | 全部 |
| `con`、`nul`、`aux`、`prn`、`com1`、`lpt1` 等 Windows 设备名，`con.txt` 也算 | 全部 |
| 加上 `.json` 后超过 255 字节，一个汉字占 3 字节 | 全部 |
| 含有 `<`、`>`、`:`、`"`、`\|`、`?` 或 `*` | Windows |

玩家可以叫 `Con`，所以不要直接用玩家名作 ID。也不要只靠大小写区分两个 ID，Windows 和 macOS 上它们是同一个文件。
