# 数据存储运维

本页写给服主，说明模块和插件的数据存在哪里，怎样配置、备份和恢复。设置都在 `plugins/UltiTools/config.yml` 里，改完要重启服务器。

## 选择存储 {#choosing}

`datasource.type` 决定数据存在哪里，只能写下面三个小写的值：

| 值 | 适合的情况 | 数据的位置 |
|---|---|---|
| `sqlite`（默认） | 一台服务器 | `plugins/UltiTools/sqliteDB/<模块名>.db`，插件是 `plugins/<插件名>/data.db` |
| `mysql` | 几台服务器共用数据 | 你设置的 MySQL 数据库 |
| `json` | 一台服务器，数据不多，想直接打开文件看 | `plugins/UltiTools/data/<模块名>/`，插件是 `plugins/<插件名>/data/` |

::: danger 换一种存储不会搬运数据
改了 `datasource.type`，服务器会从空的存储开始。原来的数据还在老地方，改回来就能看到。
:::

启动日志里的 `数据存储方式` 会写明正在用哪一种。

SQLite 文件和 JSON 目录只能给一台服务器用。两台服务器同时使用，数据会损坏。

## SQLite 设置 {#sqlite}

默认设置下，服务器崩溃不会丢掉已保存的数据，断电可能丢掉最后几次写入。想连断电也不丢，写成 `FULL`，写入会慢一些：

```yaml
sqlite:
  synchronous: FULL
```

## MySQL 设置 {#mysql}

先在 MySQL 里建好数据库，再填写：

```yaml
datasource:
  type: mysql
mysql:
  enable: true
  host: localhost
  port: 3306
  username: ultitools
  password: "你的密码"
  database: ultitools
```

账号要能建表、改表和建索引。下面的设置一般不用改，时间的单位都是毫秒：

| 设置 | 默认值 | 作用 |
|---|---|---|
| `connectionTimeout` | `3000` | 等待一个可用连接的最长时间 |
| `connectTimeout` | `3000` | 建立一次网络连接的最长时间 |
| `socketTimeout` | `30000` | 等待数据库答复的最长时间，`0` 表示不限 |
| `failFastMillis` | `5000` | 连续两次拿不到连接后，这段时间里直接报错，不再等待。`0` 表示关闭 |
| `maximumPoolSize` | `8` | 最多同时开几个连接 |
| `keepaliveTime` | `60000` | 空闲连接多久检查一次 |
| `maxLifetime` | `1800000` | 一个连接最多用多久 |
| `connectionTestQuery` | `select 1` | 检查连接用的语句 |
| `cachePrepStmts`、`prepStmtCacheSize`、`prepStmtCacheSqlLimit` | `true`、`250`、`2048` | 缓存常用的语句 |

- 数据库很远、连接很慢时，`connectionTimeout` 和 `connectTimeout` 要一起调大。
- 日志里有查询超时，可以调大 `socketTimeout`。超时的写入可能已经成功，先检查再重做。使用加密连接时，最长可能要等两倍的时间。
- 给大表加列或建索引时也可能超时。等 MySQL 做完，再重启服务器。

### 手工修改表 {#manual-changes}

模块的更新说明或日志要求你改表时，先停掉所有使用这个数据库的服务器，备份，在一份副本上试过，再改正式的表。MySQL 的 `ALTER TABLE` 撤不回来。

很老的表可能不支持表情符号等四字节字符，日志会有警告。停服、备份并确认没有重复的键之后，可以这样转换：

```sql
ALTER TABLE table_name ROW_FORMAT=DYNAMIC,
  CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_520_ci;
```

## UltiTools 没有启动 {#unavailable-backend}

设置的存储用不了，UltiTools 就不会启动。服务器继续运行，但所有模块和依赖 UltiTools 的插件都没有启用，登录保护这类功能也不生效。控制台会写明原因：

```text
UltiTools 没有启动。config.yml 里 datasource.type 配置为 '<configured>'，
但这个数据存储用不了。原因：<reason>
```

常见原因：

- 连不上 MySQL，或者用户名、密码不对。UltiTools 会试三次，默认约 17 秒后放弃。
- `type` 写了 `mysql`，但 `mysql.enable` 还是 `false`。
- `type` 写错了，例如 `MySQL`。大小写也要一样。
- `mysql` 下面有不能用的值，例如 `connectionTimeout: 100`。

改好后重启。如果这次启动正好在安装或更新模块，那次操作会撤销，请重新执行 `/upm install` 或 `/upm update`。

### 临时改用 JSON {#json-fallback}

数据库一时修不好，又必须开服时，可以允许 UltiTools 改用 JSON 启动：

```yaml
datasource:
  type: mysql
  allow-json-fallback: true
```

::: danger 玩家会看到空的数据
JSON 里没有 MySQL 的数据。这段时间写进 JSON 的内容，以后也不会合并回 MySQL。
:::

数据库修好后，记得改回 `false`。

## config.yml 读不出来 {#unreadable-config}

`config.yml` 存在但读不出来时，UltiTools 也不会启动，以免用默认设置打开一个空的存储。控制台会写明文件和原因，格式错误还会写出行号，错误就在那一行或更前面。常见原因：

- 缩进或冒号写错了。
- 文件不是用 UTF-8 保存的。
- 文件是空的，例如磁盘写满或断电之后。
- 服务器没有读取权限，或者它是一个目录。

修好文件或从备份恢复，再重启。想用默认设置，就删掉这个文件再重启。UltiTools 不会改动读不出来的文件。

运行中执行 `/ul reload` 时读不出来，原来的设置继续有效。

如果没有这个文件，又没有权限创建，UltiTools 会用默认设置启动，并在日志里警告。

## 备份 {#backup}

停服以后再备份。服务器运行时逐个复制文件，可能只复制到半次写入，而且启动时不一定会报错。不能停服时，用 ZFS、Btrfs 或 LVM 的快照，一次记录整个目录。

| 存储 | 要备份的内容 |
|---|---|
| SQLite | `<名称>.db`，还有旁边的 `<名称>.db-wal` 和 `<名称>.db-journal`。只复制 `.db` 也能打开，但会少掉最近的数据 |
| JSON | 整个数据目录，包括隐藏的 `.ultitools-journal`。`cp dir/*` 会漏掉它 |
| MySQL | 用 `mysqldump` 导出 |

备份要放到另一块磁盘或另一台机器上。

## 恢复 {#restore}

先停服，把现有的数据移到别处，再放入备份。不要把备份直接盖在现有文件上。

- SQLite：把 `<名称>.db`、`-wal`、`-shm` 和 `-journal` 一起移走。留下旧的 `-wal`，可能会损坏恢复的数据库。
- JSON：替换整个目录。模块是 `plugins/UltiTools/data/<模块名>`，插件是 `plugins/<插件名>/data`。留下旧的 `.ultitools-journal`，启动时会把里面的修改写进恢复的数据。

世界和背包不会跟着退回。备份之后玩家花钱买的物品还在，花掉的钱也会回来。经济和商店这类互相有关的模块，要用同一时间的备份一起恢复。

## JSON 的日常维护 {#json}

`datasource.flushRate` 是多久把修改写进文件一次，单位是秒，默认 `10`。服务器崩溃时，最多丢掉这段时间里的修改。负数表示只在正常停服时写，崩溃会丢掉启动以来的修改，不建议使用。

- 修改数据文件之前先停服。崩溃之后，先启动一次再停服，然后才能改，否则启动时的恢复会盖掉你的修改。
- 永远不要删除 `.ultitools-journal`。里面有已经保存、但还没写进数据文件的修改。
- 只有扩展名正好是 `.json` 的文件会读取。备份文件请用别的扩展名。不要用符号链接。
- 日志里说某一行读不出来时，停服，修好那个文件或从备份恢复，再启动。在那之前，这名玩家的数据会像不存在一样。
- 日志里说写不进文件时，检查是不是杀毒软件或备份软件占用了它。一直写不进，修改会越积越多，启动也会变慢。
- 日志里说事务日志（journal）的某条记录损坏时，那个模块的数据会保持关闭。这通常是断电加上磁盘不可靠造成的。把日志指出的文件移到别处，再重启，那条记录里的修改会丢掉。

从 Linux 搬到 Windows 之前，检查文件名里有没有 `<`、`>`、`:`、`"`、`|`、`?`、`*`，以及只有大小写不同的名字。Windows 存不下这些文件。

## 数据快照 {#data-snapshots}

UltiTools 会自动保存 SQLite 和 JSON 数据的副本，放在 `plugins/UltiTools/snapshots/`，每份一个目录。

| 种类 | 什么时候保存 | 保留几份 |
|---|---|---|
| `-daily` | 每 24 小时一次，启动 5 分钟后第一次检查 | 3 份 |
| `-upgrade` | 模块、插件或 UltiTools 换了版本，打开数据之前 | 每个模块或插件 2 份 |

恢复时，按照副本里的 `RESTORE.txt` 一步步做。几个模块要一起恢复时，用同一份 `-daily`。数据后来损坏或丢失时，最后一份完好的副本会保留得更久。

想长期留下某一份，给它的目录改个名字。不想要快照，设置 `snapshots.enabled: false`，再执行 `/ul reload`。已有的副本会留着。

### 改表前的副本 {#step-backups}

自 v7.17.0 起，更新要转换旧数据时，UltiTools 会先把 SQLite 或 JSON 的数据另存一份，放在 `plugins/UltiTools/step-backups/`。之后新版本正常加载，就说明转换成功了。

副本的目录写在日志里 `Saved data step backup` 那一行。后面还有 `Final data step backup` 时，目录已经改名，以这一行为准。自己更换 JAR 或更新外部插件时，转换成功后会有这一行。用 `/upm` 更新模块时，即使一切正常也没有这一行。

磁盘剩余空间至少要有数据的两倍，否则不会转换，新版本也不加载。接下来怎么做，要看你是怎样更新的：

- 自己更换 JAR，或者更新外部插件：腾出空间，然后重启。
- 用 `/upm` 更新：旧版本会换回来。腾出空间后先重启，让旧版本加载，再重新执行更新，然后再重启一次。

数据快照的 1 GB 上限对这份副本不适用，设置了 `snapshots.enabled: false` 也照样保存。

这里没有 `RESTORE.txt`。要退回时，停服，装回旧版本，再按[恢复](#restore)换掉数据。SQLite 用 `data.db`，JSON 用 `data.zip` 里的内容。`manifest.json` 的 `source` 是数据原来的位置。

每次尝试转换都会新存一份，所以可能有好几份。按 `manifest.json` 里的内容选：

1. 找出这个模块或插件的几份。`owner` 是 `module:<名称>` 或 `plugin:<名称>`，`source` 是数据的位置。
2. 其中只看 `done` 等于旧版本步骤数的。这个数字问模块或插件的作者。
3. 取 `created` 数字最大的那一份。更早的副本里没有在它之后保存的数据。

要整个替换数据目录或文件，不要只换其中几行。

### 快照的限制 {#snapshot-limits}

- 它和数据在同一块磁盘上，不能代替你自己的备份。
- 不包括 MySQL 的数据。更新模块后，日志会给出一条 `mysqldump` 命令，下次更新前可以用。
- 不包括世界、背包，以及模块自己写的文件。
- 大约占数据大小的 5 倍，保存时为 6 倍。数据超过 1 GB，或者磁盘剩余空间不到数据的两倍时，不会保存。
- 恢复 `UltiTools.db` 会把[欠玩家的物品](../essentials/items#owed-items)和[玩家开关](../advanced/player-toggles)也退回到那时。
- 面板的文件管理器打不开快照目录，要到服务器上复制。

数据很大时，更新后的第一次启动会慢一些，因为要先保存副本。

## 复制服务器目录之后 {#copied-server}

复制整个服务器目录来开第二台服务器，两台的编号会一样。共用一个 MySQL 数据库时，奖励等内容可能重复发放。

1. 停掉副本。
2. 只删除副本里的 `.ultikits` 目录，原来的服务器不要动。
3. 启动副本，它会得到新的编号。
4. 需要连接 UltiCloud 时，在副本上执行 `/ulticloud login`。

副本里还没生效的 `/upm` 操作会一起丢失，要重新执行。副本已经写进数据库的行，分不出是哪一台写的。
