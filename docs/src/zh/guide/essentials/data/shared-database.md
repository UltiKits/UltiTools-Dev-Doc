# 多台服务器共用数据库

几台服务器可以连接同一个 MySQL 数据库。SQLite 文件和 JSON 目录只能给一台服务器用。

本页说明共用数据库时，代码要多注意什么。只有一台服务器时可以不看。

## 缓存会过时 {#stale-cache}

别的服务器改了数据，你的服务器不会收到通知，内存里的那一份还是旧的。

- 不要把缓存里的余额改完再整行写回，那会盖掉别的服务器的修改。用 [`modify`](./operations#modify)，它会按数据库里最新的值来改。
- 只改一列时，用 `update(列名, 值, id)`。
- 只在玩家还在这台服务器上时保留他的缓存，退出就删掉。
- 玩家换服时，等旧的服务器保存完，再在新的服务器上读取。

每名玩家只有一行时，用[玩家数据](../../advanced/player-data)，它已经按这些规则处理。有好几行时，见[缓存数据库里的多行](../../advanced/player-cache#缓存已存储的数据)。

## 只由一台服务器执行的工作 {#claim}

例如发放一份奖励。先读一下「还没人发」，再去发，这样不行：两台服务器可能同时读到「还没人发」。要让数据库决定谁拿到，拿到了再做。

奖励的实体里有一列记录是谁拿走的：

<<< @/../examples/src/main/java/com/ultikits/docs/shared/PendingReward.java

[`updateIf`](./operations#conditional-update) 只在这一列还空着时写入，所有服务器里只有一台得到 `true`：

<<< @/../examples/src/main/java/com/ultikits/docs/shared/RewardClaims.java

几台服务器都可能创建同一份奖励时，给它一个固定的 ID，并用 [`insertIfAbsent`](./operations#insert-if-absent) 插入，这样就不会多出一份。

### 执行期间崩溃 {#crash}

服务器拿到奖励之后、记下「已发放」之前崩溃，这一行会一直停在「已拿走」，别的服务器不会再处理。只看这一行，不知道东西到底发了没有。按工作的性质选一种处理方式：

| 工作 | 处理方式 |
|---|---|
| 不能做两次，例如给物品 | 留着这一行，让管理员检查。`unfinished()` 会列出来 |
| 做两次也没关系，例如发通知 | 启动时先重做 `unfinished()` 里的行 |
| 只改同一个数据库 | 把领取和修改放进一个[事务](../../advanced/transactions)，崩溃时一起撤销 |

给玩家物品时，也可以用[欠玩家的物品](../items#owed-items)，它已经处理了掉线和崩溃。

服务器永久停用后，它拿走的行要手工放回去。

### 领取的过期时间 {#no-lease}

UltiTools 没有「超过几分钟就算过期」的领取。时间到了，不代表原来的服务器已经停下：它可能只是卡住了，过一会儿又接着做，两台服务器的时钟也可能不一样。自己做过期功能时，只用在做两次也没关系的工作上。

## 服务器编号 {#server-id}

上面的 `serverId` 可以用 `CommonUtils.getUltiToolsUUID()`。它是 32 位的文本，重启和更新后不会变。

- 在启动时取一次，保存下来。它每次调用都要读文件。
- 读不出来时抛出 `IOException`。这时不要开始需要编号的工作。
- 它保存在 `.ultikits/credentials.json`，这个文件里还有 UltiCloud 的凭据。不要把文件内容写进日志或发给别人。
- 它和 `/ulticloud status` 显示的服务器 ID 不是同一个。

### 复制出来的服务器 {#copied-server}

服主复制了整个服务器目录，两台服务器的编号就一样，会把对方的行当成自己的。下面的类能发现这种情况，它给每次启动写一个随机值：

<<< @/../examples/src/main/java/com/ultikits/docs/shared/ServerMark.java

<<< @/../examples/src/main/java/com/ultikits/docs/shared/DuplicateServerCheck.java

启动时调用 `start()`，之后每隔几分钟调用 `replaced()`。返回 `true` 表示后来又有一台编号相同的服务器启动了。这时停掉需要编号的工作，并在日志里写一条错误。

只有先启动的那台能发现，后启动的那台总是得到 `false`。所以启动时重做 `unfinished()` 的做法，只能用在做两次也没关系的工作上。

服主怎么修复，见[复制服务器目录之后](../../server/data-storage#copied-server)。
