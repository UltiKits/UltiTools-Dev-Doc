# 数据存储

本页描述自 v7.0.0 起的行为，参见[发布说明](../release-notes/7.0.0)。使用 6.x 时请查阅 [v6.5.0 数据存储归档](/zh/v6.5.0/guide/essentials/data-storage.html)。

UltiTools 为 MySQL、SQLite 和 JSON 提供统一的实体读写接口。模块或外部插件定义并注册实体，再用 `DataOperator<T>` 显式读写；服主选择全服后端。

## 后端选择

在 UltiTools 的 `config.yml` 中将 `datasource.type` 设为 `sqlite`、`json` 或 `mysql`（区分大小写，不去除空格）。从服务器上的文件删除该键后，Bukkit 配置会使用随包默认值 `sqlite`。选用 MySQL 时还需将 `mysql.enable` 设为 `true`，填写 `mysql.host`、`mysql.port`、`mysql.username`、`mysql.password` 和 `mysql.database`，并事先创建数据库。修改后重启服务器；切换后端不迁移既有数据。模块自身的配置与服务器的存储选择不同，参见[配置文件](./config-file)。

MySQL 连接池可选项也在 `mysql` 下：`connectionTimeout`（`3000`）、`failFastMillis`（`5000`）、`keepaliveTime`（`60000`）、`maxLifetime`（`1800000`）以毫秒为单位，`maximumPoolSize` 为 `8`，`connectionTestQuery` 为 `select 1`。预处理语句缓存选项是 `cachePrepStmts`（`true`）、`prepStmtCacheSize`（`250`）与 `prepStmtCacheSqlLimit`（`2048`）；括号内为随包配置值。7.7.2 以前生成的文件会保留已配置的 `30000` 毫秒超时。

| 后端 | 模块 | 外部插件 |
|---|---|---|
| SQLite | `plugins/UltiTools/sqliteDB/<模块名>.db` | 插件数据目录下的 `data.db` |
| JSON | `plugins/UltiTools/data/<模块名>/<表名>/<id>.json` | 插件数据目录下的 `data/<表名>/<id>.json` |
| MySQL | 共用 `mysql.database` 指定的数据库 | 同左，表名不自动添加插件前缀 |

启动日志用 `数据存储方式：<store>` 显示实际使用的后端，按控制台语言输出。自 v7.10.0 起，如果配置的后端无法使用，UltiTools 不会启动，见[后端不可用](#unavailable-backend)。

SQLite 默认等待写入锁最多 3000 毫秒，按单调时钟计时；读锁升级可能立即以 `SQLITE_BUSY` 失败。自 v7.10.0 起，可用 [`writeTransaction(...)`](../advanced/transactions#先读后写) 在第一次读取之前取得写锁。自 v7.12.1 起，写锁被别处占用时，[`PlayerData#change`](../advanced/player-cache#player-data-change) 会重做修改，最多约 30 秒；上述等待时间仍为 3000 毫秒，直接的 `DataOperator` 调用不会重做。请缩短事务，不要由多个服务器共用或从外部修改运行中的 SQLite 文件。

自 v7.7.2 起，`mysql.connectionTimeout` 默认是 3,000 毫秒；已有配置值继续生效。连续两次获取连接失败后，新请求会在 `mysql.failFastMillis` 指定的时段内立即失败（默认 5,000 毫秒，设为 `0` 可关闭）。时段结束后允许一个调用方尝试重连。修改这两个设置中的任意一个都需要重启服务器，因为 `/ul reload` 不会重建连接池。验证超时为获取超时的一半，最短 250 毫秒，最长 5,000 毫秒。获取连接和验证都可能耗时，因此获取超时并不是整个调用的硬性时限。此机制覆盖框架的数据操作器、事务及 `MysqlDataStore.getDataSource(DataScope)`，不覆盖直接使用无参 `getDataSource()` 返回的原始连接池。

自 v7.8.0 起，模块和外部插件仅接入框架时，SQLite 不创建连接池或数据库文件。首次获取数据操作器、启动数据库事务或直接请求数据源时才会打开数据库。每个数据库文件共用一个连接池，最少保留 1 个空闲连接，上限仍为 10 个。若目录不可写，首次建池时会抛出保留原始原因的 `DataAccessException`。自 v7.10.0 起，声明了 [`@Unique`](#unique-constraints) 的实体，其数据表会在模块加载或插件接入时打开。如果数据库无法打开，模块不会加载，外部插件的 `connect` 会抛出异常。`sqlite.synchronous` 的值无效时，每个库首次打开会警告一次，并采用 `FULL`。框架会在当前注册周期内复用解析后的数据路径。请在停服后再移动目录或更改符号链接。

SQLite 启用预写日志（WAL）时，`sqlite.synchronous` 默认改为 `NORMAL`。进程崩溃不会丢失已提交的写入。断电或操作系统崩溃时，数据库仍保持一致，但可能丢失最后几笔已提交的写入。若需要保留原来的逐次提交同步，请将 `sqlite.synchronous` 设为 `FULL` 并重启。无法启用 WAL 或配置值无法识别时，仍使用 `FULL`。

自 v7.14.0 起，框架会[自动保存 SQLite 和 JSON 数据的副本](#data-snapshots)。它们不能代替服务器的完整备份。

自己备份时，请在停服后复制 SQLite 文件，或使用文件系统快照，在同一瞬间记录整个数据目录。如果存在 `<名称>.db-wal` 或 `<名称>.db-journal` 文件，请与 `<名称>.db` 一起保留：最近的提交可能只在 `-wal` 文件中，只复制 `.db` 文件仍能正常打开，但会缺少这些提交。恢复时先停服，把现有的 `<名称>.db` 连同它的 `-wal`、`-shm` 和 `-journal` 文件一起移走。这些文件留在恢复的数据库旁边，可能会改动或损坏它。

自 v7.8.0 起，MySQL 驱动另有两项超时设置，单位为毫秒。升级时缺少的新键按默认值生效，已有值保留。修改后请重启服务器。

| 设置 | 默认值 | 限制的操作 |
|---|---|---|
| `mysql.connectTimeout` | `3000` | 单次 TCP 建连。连接池用 `mysql.connectionTimeout` 限制取连接的等待时间，并将它四舍五入到整秒作为 JDBC 登录时限。驱动取剩余登录时间与正数建连时限中的较小值。设为 `0` 时仍受登录时限约束。 |
| `mysql.socketTimeout` | `30000` | 驱动等待下一次网络读取。正常查询若超过 30 秒没有返回数据，也可能被中断。 |

要把建连等待延长到 3 秒以上，请同时调高 `mysql.connectTimeout` 和 `mysql.connectionTimeout`。对于长时间没有响应的查询，可调高 `mysql.socketTimeout` 或设为 `0` 关闭读取超时。它只限制单次读取，整条查询可能运行更久。使用 TLS 时，驱动关闭连接会再等一次读取，调用线程最长约等设定值的两倍，默认约 60 秒。只要服务器支持 TLS，驱动就会使用它。框架建表、给大表加列或等待元数据锁时也可能超时。MySQL 仍可能完成操作，请等执行结束后核实表结构，再重试获取操作器或重启。其他写入超时后也应先核实结果。

SQLite 和 MySQL 在事务外的每次写入都会在调用线程同步提交。请将多次相关写入放进同一事务，或使用 `insertAll`、`updateAll`。仅按非主键列查询可能会扫描全表。自 v7.8.0 起，你可以为常用查询[声明索引](#declared-indexes)。

### 后端不可用 {#unavailable-backend}

自 v7.10.0 起，如果 `datasource.type` 指定的后端无法使用，UltiTools 不会启动。更早的版本会改用 JSON 启动，而 JSON 中没有所配置后端的数据。以下情况都会拒绝启动：

- MySQL 无法连接，或拒绝登录。
- `datasource.type` 是 `mysql`，但 `mysql.enable` 是 `false`。
- 类型未知，或者大小写不同，例如写成 `MySQL`。

类型是 `mysql` 时，UltiTools 会尝试连接三次，每次间隔约 1 秒。每次失败都会记录 `Mysql数据库连接失败：<error>`。每次尝试最长为 `mysql.connectionTimeout` 加 2 秒，因此使用默认设置时，约 17 秒内就会放弃。调高 `mysql.connectionTimeout` 会延长每次尝试：7.7.2 以前生成的文件中可能是 `30000`，这时一次尝试最长约 32 秒。设为 `0` 则不限时。

自 v7.10.0 起，`mysql.*` 中有连接池不接受的值（例如 `connectionTimeout` 为 `100`）时，按连接失败处理。如果 `mysql.enable` 为 `true`，但选用的是其他后端，连接失败只会记录日志，UltiTools 照常启动。SQLite 文件在首次使用时才打开，因此文件无法打开不会阻止 UltiTools 启动。

后端无法使用时，UltiTools 会停用自身。服务器继续运行，但模块不会加载，依赖 UltiTools 的插件也没有启用，它们提供的功能（例如登录保护）不生效。控制台会用三条 `SEVERE` 消息说明（尖括号为实际值的占位符）：

```text
UltiTools 没有启动。config.yml 里 datasource.type 配置为 '<configured>'，但这个数据存储用不了。原因：<reason>
服务器会继续运行，但依赖 UltiTools 的模块和插件没有启用，它们提供的保护（例如登录保护）现在不生效。它们随后报出的找不到 com.ultikits.ultitools 类的错误，也是这个原因。
请修好 config.yml 或数据库，然后重启服务器。datasource.type 只能逐字写成 json、sqlite 或 mysql。确实要改用 json 存储启动时，把 datasource.allow-json-fallback 设为 true：json 里没有原来那个存储的数据，写进 json 的内容以后也不会合并回去。
```

请修正 `config.yml` 或数据库，再重启服务器。如果这次启动时应用了模块的更新或新安装，下次启动会将其回滚，请重新执行 `/upm update` 或 `/upm install`。对外部插件的影响见[连接与断开](/zh/guide/advanced/external-plugin-api#_3-连接与断开)。

如果要像更早的版本那样改用 JSON 启动，请在 UltiTools 的 `config.yml` 中将 `datasource.allow-json-fallback` 设为 `true`：

```yaml
datasource:
  type: mysql
  allow-json-fallback: true
```

默认值为 `false`，已有的 `config.yml` 中没有这一项时也按 `false` 处理。不同后端的数据互不相通，写入 JSON 的记录以后不会复制到所配置的后端。每次回退到 JSON 时，UltiTools 都会记录以下两条 `SEVERE` 消息（尖括号为实际值的占位符），更早的版本也是如此：

```text
数据存储降级：config.yml 里 datasource.type 配置为 '<configured>'，实际使用的是 '<actual>'。原因：<reason>
玩家数据将读写 '<store>' 存储；不同后端之间的数据并不互通，如果这不是你要的，请停服修正 config.yml 后重启
```

### config.yml 无法读取 {#unreadable-config}

自 v7.10.1 起，如果 `plugins/UltiTools/config.yml` 存在，但无法读出其中的设置，UltiTools 不会启动。更早的版本会按默认设置启动，因此配置了 MySQL 的服务器会改用空的 SQLite 存储启动，并把新数据写入其中。以下情况都会拒绝启动：

- 文件不是有效的 YAML。
- 内容不是以 UTF-8 保存的 `键: 值` 设置，例如文件被保存为 UTF-16。
- 文件是空的（0 字节），磁盘写满或断电可能造成这种情况。
- 文件无法打开，例如服务器没有读取权限。
- 它是一个目录，或者是指向不存在目标的链接。

UltiTools 会在加载模块之前停用自身，服务器继续运行，与[后端不可用](#unavailable-backend)时相同。控制台会用英文和中文列出文件和原因。YAML 无效时还会给出行号和列号，错误就在该处或更前面。UltiTools 不会改动这个文件。

请修正文件或从备份恢复，再重启服务器。要使用默认设置，请删除该文件再重启。文件不存在时，UltiTools 会按默认设置创建；只有注释或空行的文件仍按默认设置启动。

如果文件不存在又无法创建（例如目录是只读的），UltiTools 仍按默认设置启动。自 v7.12.1 起，它会记录一条警告，列出文件、原因和正在使用的数据存储类型。请让运行服务器的用户可以写入该目录，或从备份恢复文件，再重启服务器。

执行 `/ul reload` 时如果无法读取该文件，UltiTools 会保留运行中的设置并报告原因，模块和外部插件仍会重载。请修正文件，再重新执行 `/ul reload`。

## 创建实体类

### BaseDataEntity

创建一个继承 `BaseDataEntity<String>` 的类，并使用 `@Table` 和 `@Column` 注解来标记你的实体类。

<<< @/../examples/src/main/java/com/ultikits/docs/data/UserData.java

::: warning 用本示例旧版本创建的表
旧版本以小数存储 `balance`。改用上面的实体后，这些行的余额读作 `0`，直到你[填充新列](#mysql-balance)。
:::

`UserData` 示例用 [Lombok](../quick-start#lombok) 生成访问器、构造器、构建器以及 `equals` 和 `hashCode` 方法。下面是不依赖 Lombok 的完整实体，保存为 `PlayerNote.java`：

```java
package com.example.mymodule.data;

import com.ultikits.ultitools.abstracts.data.BaseDataEntity;
import com.ultikits.ultitools.annotations.Column;
import com.ultikits.ultitools.annotations.Table;

@Table("my_module_player_notes")
public class PlayerNote extends BaseDataEntity<String> {
    @Column("note_text")
    private String text;

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }
}
```

将 `PlayerNote` 随所属模块打包。模块启用时，UltiTools 扫描整个 JAR 中带 `@Table` 的类，将实体[注册到模块的数据作用域](#entity-registration)；这不是 IoC Bean 注册，也不受 `scanBasePackages` 限制。自 v7.1.0 起，从类目录加载模块时，只在组件扫描包内发现实体，默认是主类所在包及其子包。自 v7.2.0 起，[扫描会检查类的代码来源](../advanced/ioc-container#自动扫描)，不会注册从其他位置解析出的同名类。

`BaseDataEntity<String>` 自带 `@Column("id")` 字段。`insert` 遇到空 ID 时，在 `onCreate()` 之前用 `setId` 填入 UUID 字符串；SQL 的 `id` 是主键，写入时从 `getId()` 取值，JSON 用 `getId()` 定位记录并命名文件。不要重新声明 `id` 字段；如果覆写其访问器，确保写入和读取使用同一个 ID。

| 方法 | 说明 |
|------|------|
| `onCreate()` | 在实体首次持久化之前调用 |
| `onUpdate()` | 在实体更新之前调用 |
| `onDelete()` | 在实体删除之前调用 |
| `onLoad()` | 在从数据存储加载实体后调用 |
| `validate()` | 默认返回 `true`；内置操作器不会自动调用这个实体校验钩子。 |
| `isNew()` | 实体无 ID 时返回 `true` |
| `copyWithoutId()` | 浅复制实体并清空副本的 ID；具体实体类须实现 `Cloneable`。 |

内置操作器在以下路径调用钩子：

| 钩子 | 调用方 |
|------|--------|
| `onCreate()` | `insert` 与 `insertAll`，对每个实体，在写入其字段之前。自 v7.10.0 起也包括 `insertIfAbsent`，无论随后是否写入了行 |
| `onUpdate()` | `update(entity)`、`updateAll`、`updateCounted(entity)` 与 `updateIf`，对传入的实体，在写入其字段之前，无论随后是否写入了行；自 v7.10.0 起还有 `modify`，对函数修改过的行，在每次尝试写入之前 |
| `onDelete()` | `delById`、`deleteById` 与查询 DSL 的 `delete()`，对已存储的实体，在删除之前；没有任何行具有该 id 时不调用 |
| `onLoad()` | `getById`、`getAll`、`page`、`getLike`；对这些读取返回的每个实体调用。`insertIfAbsent` 对已存在的行也会调用。自 v7.10.0 起还有 `modify`，在每次运行你的函数之前调用；以及 `forEachBatch`，对读出的每一行调用一次。查询 DSL 可在加载后继续过滤或截取。 自 v7.8.0 起，SQLite 和 MySQL 的无排序查询在没有条件或仅含 `eq` 时，`first()` 只对返回的实体调用一次，`count()` 不调用。 |

`update(column, value, id)`、`updateCounted(column, value, id)`、`del(conditions)` 与 `exist(...)` 不调用实体生命周期钩子。

### AuditableDataEntity

对于需要跟踪创建和修改的实体，可以使用 `AuditableDataEntity`：

<<< @/../examples/src/main/java/com/ultikits/docs/data/AuditEntry.java

在 SQLite 和 MySQL 中，`AuditEntry` 使用 `audit_entry` 表，事务示例中的 `AuditLogEntity` 使用 `audit_log` 表。两个实体所需的列不同。

如果你沿用了旧示例中的表名 `audit_log`，请在启动新版模块前停止写入并备份数据库。即使是空表，也要检查列结构。在这两组列中，如果只有 `AuditEntry` 的 `action` 和 `details`，请执行 `ALTER TABLE audit_log RENAME TO audit_entry`。如果只有 `AuditLogEntity` 的 `message` 和 `timestamp`，请保留原表名。

如果表中同时有这两组列，请找出属于 `AuditEntry` 的记录，将其复制到列与该实体对应的独立表 `audit_entry` 中。核对复制后的数据，再按 ID 从 `audit_log` 中移除已核实的这些记录。确认两张表的记录数分别与迁移前对应实体的记录数一致。

如果使用 JSON 存储，请在更新模块前正常关闭服务器并备份数据。只将 `audit_log/` 中属于 `AuditEntry` 的文件移到同级目录 `audit_entry/`，将 `AuditLogEntity` 的文件留在 `audit_log/` 中。重启后，确认两个实体都能按 ID 读取各自的记录。

`AuditableDataEntity<String>` 继承了 `BaseDataEntity<String>`，自动管理以下字段：

| 字段 | 类型 | 说明 |
|------|------|------|
| `createdAt` | `LocalDateTime` | 实体创建时间（在 `onCreate()` 中自动设置） |
| `updatedAt` | `LocalDateTime` | 上次修改时间（在 `onUpdate()` 中自动更新） |
| `createdBy` | `UUID` | 创建实体的用户 ID（从线程本地上下文获取） |
| `updatedBy` | `UUID` | 上次修改实体的用户 ID（从线程本地上下文获取） |

所有这四个字段都已预配置 `@Column` 注解，子类中无需声明。

插入设置 `created_at` 与 `updated_at`；若当前线程设置了用户，还会写入 `created_by` 与 `updated_by`。按实体更新时，更新 `updated_at`，有当前用户时也更新 `updated_by`，不改动创建时间和创建者。UltiTools 的注解命令会在执行玩家命令的线程上设置其 UUID，并在结束后恢复先前的值。其他入口（如监听器或调度任务）可按下文自行设置。

#### 用户上下文管理

要跟踪执行操作的用户，需要在数据库操作前设置当前用户：

```java
import com.ultikits.ultitools.abstracts.data.AuditableDataEntity;

UUID currentUserId = player.getUniqueId();
AuditableDataEntity.setCurrentUser(currentUserId);

try {
    DataOperator<AuditEntry> op = plugin.getDataOperator(AuditEntry.class);
    AuditEntry entry = AuditEntry.builder()
        .action("login")
        .details("Player signed in")
        .build();
    op.insert(entry);  // createdBy 和 updatedBy 自动设置
} finally {
    AuditableDataEntity.clearCurrentUser();
}
```

::: warning 必须清除上下文
使用 try-finally 块确保调用 `clearCurrentUser()`，否则 ThreadLocal 上下文会持续存在于后续请求中，可能导致用户身份泄露。
:::

#### 工具方法

`AuditableDataEntity` 提供了便利的时间相关查询方法：

| 方法 | 返回值 | 说明 |
|------|-------|------|
| `getAge()` | `Duration` 或 `null` | 实体自创建以来经过的时间 |
| `getTimeSinceUpdate()` | `Duration` 或 `null` | 实体自上次修改以来经过的时间 |
| `wasModified()` | `boolean` | 实体是否在创建后被修改过 |

使用示例：

```java
AuditEntry entry = op.getById("some-id");
if (entry != null && entry.wasModified()) {
    System.out.println("修改于 " + entry.getTimeSinceUpdate().getSeconds() + " 秒前");
}
```

::: info 空值安全
如果实体尚未持久化（缺少 `createdAt` 或 `updatedAt`），`getAge()` 和 `getTimeSinceUpdate()` 会返回 `null`。在调用返回的 `Duration` 上的方法前，务必检查 null。
:::

### @Table 注解

`@Table.value` 是 MySQL 或 SQLite 表名，也是 JSON 中实体所在的目录名。使用稳定、简单的名字（例如 `my_module_user_data`），不要使用 SQL 保留字或路径分隔符。MySQL 的表在同一个数据库里，因此不同插件不要使用同一个表名。

### @Column 注解

`@Column.value` 指定列名，可与 Java 字段名不同；查询时请使用映射列名。`@Column.type` 默认是 `VARCHAR(255)`，用于 SQL 建表，在 JSON 后端不控制字段类型。SQL 后端映射标注过的字段（包括继承字段），把非简单值写成 JSON 文本，不支持按内部字段查询。JSON 文件则由 Gson 序列化，以 Java 字段名为键；操作器把映射列名转回字段名，普通条件也能查询嵌套路径。为了跨后端可用，查询字段应使用简单类型与映射列名。

自 v7.14.1 起，开表时框架会向模块作者和外部插件开发者提示以下三类问题。检查不会修改表结构或数据。请服主将警告转给作者。手动改表前，请先停服并备份数据库。

- SQL 表中未映射到实体、没有默认值的 `NOT NULL` 列可能阻止插入。SQLite 将 `DEFAULT NULL` 视为没有可用的默认值。修改或删除旧列前，请先确认没有其他实体类使用该列，并迁移旧值。
- `java.util.Date` 及其子类保存为文本时可能丢失毫秒和时区信息。新时间戳请用 `long` 保存自 Unix 纪元起的毫秒数，已有数据需另行迁移。
- 未加 `@Column` 的字段可能被 JSON 保存，SQL 会忽略它们。需要保存的字段加 `@Column`，临时字段用 `transient`。

日期类型和缺少 `@Column` 的检查也涵盖从模块或外部插件的父类（包括抽象类）继承的字段。警告会指出声明字段的类。框架自带的基类不在检查范围内。

在 UltiTools-API 7.7.1 中，SQLite 和 MySQL 可以把已赋值的集合、映射和嵌套对象写成 JSON 文本。读取实体时，SQL 读取器将这段文本作为字符串交给 Gson，未将其解码为数组或对象，因此读取失败。

自 v7.7.2 起，SQLite 和 MySQL 能将 JSON 文本还原为集合、映射、嵌套对象和 Gson 树字段。在 7.7.1 上，请使用映射的 `String` 字段自行序列化和反序列化。对于 `JsonElement` 或 `JsonPrimitive`，重新保存前请核实 `true` 等旧的裸值是否是预期类型，因为这段文本既可能是字符串，也可能是 JSON 字面量。新写入会为原本会改变类型或值的字符串添加引号。请为引号和转义预留空间，必要时单独加宽现有的 MySQL 列。在 MySQL 上，如果 `TEXT` 容量不足，可以使用 `MEDIUMTEXT`。

自 v7.7.2 起，JSON、SQLite 和 MySQL 会保留引用字段显式存储的空值，即使该字段有初始值。旧 JSON 文件中缺失的属性以及基本类型字段的空值，会保留 Gson 构造对象时的值。若依赖字段初始值，请提供无参构造器。如果新增的 SQL 列在旧行中是 `NULL`，请显式补填所需的值，不要依赖 Java 字段初始值。

在 SQLite 中，默认的 `VARCHAR(255)` 列具有 TEXT 亲和性，因此 `int`、`long` 等数值字段会按文本存储，除非显式声明数值列类型。如果需要在 UltiTools 之外查询数据，请为新列声明数值类型。对已有的默认类型列手写 SQL 时，按数值比较或排序须用 `CAST` 转成数值，否则可能按文本顺序处理。SQLite 操作器仅在受支持的数值字段使用 `WhereCondition` 的 `GREATER` 或 `LESS` 时，才按 Java 字段类型添加数值 `CAST`；`EQUAL` 不做这项转换。查询 DSL 则在内存中对 Java 值执行 `gt`、`lt`、`gte`、`lte` 和 `orderBy`，`count()` 返回结果列表的大小。

### 金额列 {#money-columns}

用 `long` 以最小单位（例如分）存储金额，并把列声明为 `BIGINT`，上面的 `UserData` 就是这样做的。在 MySQL、SQLite 和 JSON 上，读回的值都与写入时一致，加减运算也是精确的。

不要用 `double` 存储金额。大多数小数没有精确的 `double` 值：`0.1 + 0.7` 得到 `0.7999999999999999`。玩家看到的余额是 `0.80`，却无法花费 `0.80`。

只在显示或解析金额时转换：

```java
String shown = BigDecimal.valueOf(cents, 2).toPlainString();                // 1234 -> "12.34"
long parsed = new BigDecimal("12.34").movePointRight(2).longValueExact();   // 金额小于一分的部分不为零时抛出异常
```

凡是乘法或除法，都要确定舍入规则。例如 `cents / 100` 表示 1%，不足一分的部分舍去。Vault 和 [`EconomyUtils`](/zh/guide/advanced/economy) 使用 `double` 金额，请在调用处转换，自己存储的值仍以分为单位。

`BigDecimal` 字段也可以使用，但各后端的行为不同。以下结果使用 UltiTools-API 7.9.0、MySQL 9.1.0 和 SQLite 3.49.1 实测：

| 后端与列 | 读回的值 | 对该列使用 `eq` 和 `gt` |
|---|---|---|
| MySQL 或 SQLite，默认 `VARCHAR(255)` | 不变，保留末尾的零 | `WhereCondition` 和 `Query` 的 `eq` 按文本比较：`gt` `9.75` 查不到 `10.00`，`eq` `10` 也查不到 `10.00` |
| MySQL，`DECIMAL(38,2)` | 舍入到两位小数；`100` 读回为 `100.00` | 按数值比较 |
| SQLite，`DECIMAL(38,2)` | 以浮点数存储：`99999999999999.99` 读回为 `99999999999999.98`，`12.30` 读回为 `12.3` | 按数值比较，精度损失相同 |
| JSON，任意声明类型 | 不变，保留末尾的零 | 转换为 `double` 后按数值比较 |

如果需要 `BigDecimal`，请保留默认文本列，并在 Java 中用 `compareTo` 比较。

### @Index 注解（实验性） {#declared-indexes}

自 v7.8.0 起，模块作者和已连接框架的 Paper 插件开发者可以在实体类上为 SQLite 和 MySQL 声明非唯一索引。JSON 存储忽略这些声明。依赖该功能的模块应设置 `api-version: 780`。

<<< @/../examples/src/main/java/com/ultikits/docs/data/Home.java

按索引中的列顺序填写映射后的列名。示例中的第一个索引适用于按 `owner_id` 查询，第二个适用于同时按 `world` 和 `owner_id` 查询。每个索引都会增加存储开销和写入成本。需要唯一约束时，请看 [`@Unique`](#unique-constraints)。

MySQL 上要按数值查找，请先声明数值列，例如 `@Column(value = "lvl", type = "INT") int level`。默认的 `VARCHAR(255)` 列与数字比较时需要逐行转换，`WhereCondition.eq("lvl", 77)` 无法通过该索引定位记录。框架会在建索引时警告并继续创建，不会更改已有列的类型。SQLite 的数值 `GREATER` 和 `LESS` 对列做了转换，也无法用普通列索引定位范围。查询 DSL 的 `gt`、`lt`、`like`、`in`、`orderBy` 在内存中执行，这些步骤用不到数据库索引。

把每个 `@Index` 直接写在带 `@Table` 的实体类上，父类的索引声明不会继承。表名、列名和列顺序相同时，框架生成的索引名保持不变。自定义名称最多包含 64 个英文字母、数字或下划线，首字符须为字母或下划线。SQLite 要求索引名在整个数据库中唯一。若已有相同列和顺序的手工索引，请用 `name` 指定它的名称。名称不同时框架会再建一个。

首次获取操作器时，框架补齐列后会同步创建缺失的索引，阻塞调用线程。在主线程上执行会使服务器暂停，其他写入也可能等待锁。仅作量级参考，在一台机器上，SQLite 为 600 万行建索引用了 1.8 秒，MySQL 为 100 万行用了 4.5 秒。请在启动时（如 `onEnable`）打开操作器，大表升级安排在维护窗口。避免在命令、事件处理器或事务里首次打开。

SQLite 建索引没有固定的耗时上限。MySQL 需要容纳完整的索引键，在 `utf8mb4` 下每个默认的 `VARCHAR(255)` 列最多占 1,020 字节。设计表时，若联合索引过长，可缩短列宽。需要按 `TEXT` 或 `JSON` 中的值查询时，请用单独的定长或限长标量列存储查询值。

一般的创建失败会记录包含表名和列名的警告，操作器仍可使用。若 SQLite 无法回滚到保存点，框架会抛出异常，请中止整个事务。`mysql.socketTimeout` 限制每次套接字读取（默认 30 秒），整个调用可能更久。连接超时后框架会跳过本次剩余索引，MySQL 仍可能完成当前索引。正在创建的索引可能还没有出现在 `SHOW INDEX` 的结果中。手动重试前，请先确认原语句已执行结束，再用 `SHOW INDEX FROM travel_homes` 核实结果。下次启动时，操作器会读取现有索引，跳过名称和列顺序都一致的索引。同名索引的列或顺序不同时，框架会记录警告并保留原索引。移除注解也会保留原索引。

### @Unique 注解（实验性） {#unique-constraints}

自 v7.10.0 起，`@Unique` 让所列各列的每种取值组合最多只有一行。它支持 SQLite、MySQL 和 JSON，模块和已连接的外部插件都可以使用：

```java
@Table("blocked_players")
@Unique({"player_uuid", "blocked_uuid"})
public class BlockedPlayer extends BaseDataEntity<String> {
    @Column("player_uuid")
    private String player;

    @Column("blocked_uuid")
    private String blocked;
}
```

如果插入或更新会产生第二个这样的行，则不会写入任何内容，并抛出 `UniqueConstraintException`。你不需要先查询该行是否存在：

```java
try {
    blocks.insert(block);
} catch (UniqueConstraintException e) {
    player.sendMessage("已经屏蔽过了。");
}
```

`e.columns()` 返回该约束的列。这个异常继承自 `DataAccessException`。需要多个约束时，重复使用该注解。

SQLite 和 MySQL 使用唯一索引，因此在 MySQL 上，共用数据库的多台服务器之间也遵守这条规则。JSON 在表锁内检查每次写入，并与每一行比较，因此大的 JSON 表写入会更慢。

#### 已有的行 {#unique-existing-rows}

给实体加上 `@Unique` 时，表里可能已经有重复的组合。这时框架不会打开这张表，也绝不修改或删除任何行。声明该实体的模块不会加载；对于外部插件，`UltiToolsAPI.connect(this)` 会抛出异常。其他模块不受影响。

报错会列出重复的值和对应的行 ID（最多 20 行），以及总行数。请在你的更新说明里告诉用户怎么处理：停服，备份数据，删除或修改不想保留的行，再启动服务器。

如果数据库因为其他原因无法创建索引，例如索引过长，这张表同样不会打开。这一点与 `@Index` 不同，后者只记录警告。索引在模块加载或插件连接时创建，因此大表会延长这次启动。

#### 哪些值算相同 {#unique-comparison}

| 值 | SQLite、JSON | MySQL |
|----|--------------|-------|
| 其中一列为 `null` | 从不比较，行数不限 | 从不比较，行数不限 |
| `Bob` 与 `BOB` | 不同，但声明了 `COLLATE NOCASE` 的 SQLite 列除外 | 在默认的 `utf8mb4_unicode_520_ci` 下相同 |
| `Bob` 与末尾带空格的 `Bob` | 不同 | 在默认排序规则下相同 |

在 MySQL 和 SQLite 上由列的排序规则决定。要让所有存储后端结果一致，请存储 UUID，或在存储前自行统一文本格式。

`@Unique` 中的 `double` 字段请声明 `type = "DOUBLE"`。默认类型的 SQLite 列只保留 15 位有效数字，非常接近的数可能算作相同。

#### 限制 {#unique-limits}

MySQL 索引最多 3,072 字节，可以容纳三个默认类型 `VARCHAR(255)` 的列，四个则放不下。需要更多列时，请声明更短的类型，例如 `@Column(value = "player_uuid", type = "VARCHAR(36)")`。MySQL 不能在 `@Unique` 中使用 `TEXT`、`BLOB` 或 `JSON` 列。

把 `@Unique` 直接写在带 `@Table` 的类上，子类不会继承。移除注解后，索引仍留在数据库中。不再需要这条规则时，请自行删除索引。

只有一列时，也可以继续使用 `@Column(value = "code", type = "VARCHAR(64) UNIQUE")`。它只在建表或 MySQL 添加该列时生效，JSON 会忽略它。`@Unique("code")` 还能保护已有的表和 JSON。如果该列已有唯一索引，`@Unique` 会直接使用它。

### SQL 架构升级

在 UltiTools-API 7.7.1 中，SQLite 和 MySQL 只在表不存在时根据实体创建表。增加 `@Column("world") String world` 不会为现有表添加列。旧行仍可读取。缺失的列不会为对应字段提供值，字段的值取决于 Gson 如何构造实体。插入、整实体更新以及引用缺失列的查询会失败。

自 v7.7.2 起，打开数据操作器时会检查并添加缺失的映射列。数据库账号需要有修改表结构的权限。添加失败时，操作器不会打开，并报告表名和列名。自 v7.9.0 起，添加失败后会重新读取表结构，如果共用数据库的另一台服务器已经添加了该列，操作器会照常打开。现有列不会被重命名、修改或删除。新增列应允许空值，或通过 `@Column(type = ...)` 为旧行指定 SQL `DEFAULT`；Java 字段初始值不是数据库默认值。SQLite 会在同一存储的活动事务中初始化表结构，并随该事务回滚。

自 v7.10.0 起，在 MySQL 上打开数据操作器时还会比较已有列与实体的声明。如果某列比 `@Column` 声明的类型窄，例如列是 `TEXT` 而实体现在声明 `LONGTEXT`，日志中会出现一条警告，并给出准确的 `ALTER TABLE` 语句。框架不会执行这条语句，因为修改大表可能长时间锁表，而且无法撤销。请服主停服、备份该表后自行执行。这条语句会重设该列自己的字符集、排序规则、默认值和空值约束，执行前请用 `SHOW CREATE TABLE` 核对，把需要保留的设置补进语句。语句中不含 `UNIQUE`，因为已有索引会保留。如果你在模块或插件的更新中加宽了列，请在发布说明中写明。比较仅限同类的类型：文本、二进制、整数、定点数和浮点数。只有声明的类型能容纳该列的全部取值并且更宽时才会告警。`INT` 改为 `VARCHAR`、`INT` 改为 `INT UNSIGNED`、`VARBINARY` 改为 `BINARY` 这类改动不会告警。把 `FLOAT` 加宽为 `DOUBLE` 之前，请先阅读 [MySQL 现有余额列](#mysql-balance)。SQLite 不强制声明的长度，因此不会告警。

自 v7.10.0 起，MySQL 因值过长或超出范围而拒绝写入时，`DataAccessException` 的消息会写明表名和列名。用同一个值重试不会成功。

如果需要手工加列，例如服务器账号没有权限，请先停止写入并备份。使用数据库工具或 JDBC 在副本上添加缺失列、按需补填旧行，并验证旧数据和新写入后再对正式数据库执行。没有活动事务时，通过 `JdbcTransactionManager.getConnection()` 获取的连接用完后须关闭；事务中的连接由事务管理器负责。MySQL 的 `ALTER TABLE` 会隐式提交。

自 v7.7.2 起，MySQL 新表使用 `utf8mb4_unicode_520_ci`，现有表保留原有排序规则。选择列宽时请检查索引大小限制（默认 `VARCHAR(255)` 主键最多需要 1,020 字节）及 65,535 字节的行大小上限。若要存储 20,000 个四字节字符，可使用 `MEDIUMTEXT` 等类型。转换已有表前，请先备份、检查新排序规则下的唯一键冲突，并安排可能需要重建表的停机时间。如要执行转换，请在 `ALTER TABLE table_name ROW_FORMAT=DYNAMIC, CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_520_ci;` 中换上实际表名。

#### 现有余额列 {#mysql-balance}

`UserData` 示例最初将 `balance` 映射为 `FLOAT`，后来改为 `DOUBLE`，现在改为映射到 `BIGINT` 的 `balance_cents`。UltiTools 打开表时会添加新列，但不会填充数据。此时已有的行读作 `0`。在 MySQL 和 SQLite 上，以这个 `0` 为预期值的 `updateIf` 不会匹配这些行；在 JSON 上则会匹配。

要保留余额，请停服、备份数据库，并在安装新版本之前先在副本上执行以下语句。MySQL 和 SQLite 都适用：

```sql
ALTER TABLE user_data ADD COLUMN balance_cents BIGINT;
UPDATE user_data SET balance_cents = ROUND(balance * 100) WHERE balance_cents IS NULL;
```

将结果与可信记录核对，再对正式数据库重复这些步骤。请在新版本运行之前完成，否则新版本先保存的行会以 `0` 为起点计算余额。旧的 `balance` 列可以保留，实体会忽略它。JSON 没有对应的 SQL 步骤：请同时映射旧的 `balance` 字段和新字段，直到模块转换完所有记录。如果实体不再映射 `balance`，首次写入某条记录时，文件中的旧值会被永久删除。

MySQL 的 `FLOAT` 列已经丢失了部分数字，转换无法恢复。在 MySQL 9.1.0 上的测试中，存入的 `1234567.89` 转换后是 `123456788` 分。

该示例的最初版本将 Java 的 `double` 字段映射到单精度的 `FLOAT` 列。在 MySQL 9.1.0 和 Connector/J 9.2.0 的测试中，读回的值约有六位有效数字。写入 `99999.99`，读回的是 `100000.0`。修改注解不会改变已有列的类型。

如果保留小数列而不改用分，请将 `FLOAT` 改为 `DOUBLE`。改列后，原先存入 `FLOAT` 时产生的误差可能会显现出来。在同一次测试中，修改前读作 `12.34` 的余额，修改后读作 `12.34000015258789`。改列无法恢复已经丢失的数字。

如果发布过采用旧映射的模块或外部插件，模块作者和外部插件开发者应在发布说明中写明受影响的表名和余额精度规则。表由各服主管理，位于各自服务器使用的 MySQL 数据库中。迁移前，服主应暂停写入、备份数据库，并在副本上测试迁移步骤。对于原示例的 `user_data` 表，请先在副本上修改列类型。如果余额保留两位小数，可用查询预览舍入结果。

```sql
ALTER TABLE user_data MODIFY balance DOUBLE;
SELECT id, balance, ROUND(balance, 2) AS proposed FROM user_data;
```

`SELECT` 只预览舍入结果，不会更新任何行。更正余额前，请先与可信记录核对。测试中，`12.34000015258789` 舍入后为 `12.34`，但写入的 `1234567.89` 在改列后变成了 `1234567.875`，舍入后为 `1234567.88`。请在副本上处理差异并验证新写入的值，再在正式数据库上重复已验证的迁移步骤。

## CRUD 操作

UltiTools 封装了一套语义化的 CRUD 操作 API，你只需要调用相应的方法，即可完成对数据的增删改查。

### DataOperator

模块调用已加载的 `UltiToolsPlugin` 实例的 `getDataOperator(Class<T>)`。以下示例使用随模块打包的 `UserData`：

<<< @/../examples/src/main/java/com/ultikits/docs/data/UserDataService.java

下面是 `PlayerNote` 的完整调用端，保存为同一包下的 `PlayerNoteStore.java`：

```java
package com.example.mymodule.data;

import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.interfaces.DataOperator;

public class PlayerNoteStore {
    private final DataOperator<PlayerNote> notes;

    public PlayerNoteStore(UltiToolsPlugin plugin) {
        this.notes = plugin.getDataOperator(PlayerNote.class);
    }

    public String addNote(String text) {
        PlayerNote note = new PlayerNote();
        note.setText(text);
        notes.insert(note);
        return note.getId();
    }

    public PlayerNote findNote(String id) {
        return notes.getById(id);
    }
}
```

请在框架为所属模块分配数据作用域后，从模块中调用 `new PlayerNoteStore(this)`，不要在模块构造函数中调用。把 `addNote` 返回的 ID 传给 `findNote`；找不到该 ID 的记录时返回 `null`。请在所属插件的生命周期内使用操作器，不要把旧模块实例的操作器交给替换后的实例。参见 [`UltiToolsPlugin#getDataOperator` 源码](https://github.com/UltiKits/UltiTools-Reborn/blob/v7.2.0/src/main/java/com/ultikits/ultitools/abstracts/UltiToolsPlugin.java#L729)。

自 v7.7.2 起，在同一个模块或外部插件中并发获取同一个 SQLite 或 MySQL 数据操作器时，如果另一个调用方正在初始化操作器，本次获取可能抛出 `DataAccessException`。如果存储仍处于打开状态，请待初始化完成后重试；初始化失败时，下次获取会重新尝试。

### 实体注册 {#entity-registration}

自 v7.8.0 起，实体发现仍检查模块或已连接外部插件的整个 JAR。如果字节码能排除 `@Table`，框架会跳过该类的加载。实体发现时，这些类不再计入 `ULTI-6017` 或候选类超过 1,000 个时的警告。无法检查字节码时，框架仍会尝试加载该类。组件扫描仍可单独报告加载失败。

- 模块启用时，框架会自动注册模块自身 JAR 中能加载且标有 `@Table` 的类。如果本模块的实体放在另一个库 JAR 中，可通过模块主类的 `@UltiToolsModule(additionalEntities = {UserData.class})` 补充注册；内置扫描仍然执行。
- 普通 Paper 插件在 `JavaPlugin.onEnable()` 中调用 `UltiToolsAPI.connect(this)`。框架自动扫描该插件自己的 JAR；若有放在库 JAR 中的自有实体，改用 `UltiToolsAPI.connect(this, UserData.class)`。连接后调用静态方法 `UltiToolsAPI.getDataOperator(this, UserData.class)`，不需要构造 `UltiToolsPlugin`。插件禁用时调用 `UltiToolsAPI.disconnect(this)`。详见[外部插件 API](../advanced/external-plugin-api)。
- 如果任一种补充注册方式指定了属于另一个已知插件的实体，注册会抛出带有 `ENTITY_NOT_OWNED`（`ULTI-3010`）的 `PluginModuleException`。模块因此加载失败；`UltiToolsAPI.connect` 则抛出以该异常为原因的 `IllegalStateException`。这是查询操作器之前的注册错误。跨插件访问请使用对方公开的服务或 `EventBus`，不要直接取其操作器。

自 v7.2.0 起，UltiTools 在创建组件前预留实体归属。初始化方法中的 `connect` 调用不能认领正在加载的插件已经预留的实体。加载失败、卸载或断开连接时，会释放对应数据作用域的归属；原所有者不再有任何作用域后，另一个插件才可以认领共享库中的实体。卸载旧版模块不会释放替代版本的归属。另一个插件自身 JAR 中定义的实体仍不能通过 `additionalEntities` 认领。

当请求方已有作用域，但请求的实体类不在该作用域内，操作器入口抛出带 `ENTITY_NOT_OWNED`（`ULTI-3010`）的 `DataAccessException`。`getMessage()` 会根据实体归属和加载方式给出以下消息（占位符替换为实际值）：

- 已知归属模块：`Entity <fully-qualified class name> belongs to module '<owner>', not '<requesting plugin>' -- use <owner>'s exposed service or the EventBus instead.`
- 未知归属模块，且不符合下列类目录条件：`Entity <fully-qualified class name> is not registered to '<requesting plugin>' -- use the owning module's exposed service or the EventBus instead.`

自 v7.1.0 起，如果未注册的 `@Table` 实体没有已知归属模块，与入口类位于同一编译输出目录，但不在任何扫描包或其子包内，则会收到与加载方式对应的提示：

- 模块：`Entity <fully-qualified class name> is not registered to '<requesting plugin>'. In a class directory, automatic discovery covers only these scan packages and their subpackages: <scan packages>. A module JAR is scanned in full. Add the class to @UltiToolsModule(additionalEntities = {<simple class name>.class}), keeping existing entries, or move the entity under one of the listed scan packages.`
- 外部插件：`Entity <fully-qualified class name> is not registered to '<requesting plugin>'. In a class directory, automatic discovery covers only <entry package> and its subpackages; this entity is outside that package. Use UltiToolsAPI.connect(plugin, <simple class name>.class) or move the entity under <entry package>.`

模块提示以逗号分隔列出全部扫描包。这些消息不影响哪些实体被发现或注册。显式注册和移动实体只适用于自己的实体，不能用来认领其他插件的实体。模块从 JAR 加载时不给扫描包建议；实体在单独的输出目录（如 `target/test-classes`）时也不给。

先确认实体类能加载、带 `@Table`，并随调用方打包或已补充注册。未加载模块的实例缺少作用域时也会用 `ULTI-3010` 拒绝，但消息与上述情况不同；从未连接的外部插件则收到 `IllegalStateException`：`Plugin <plugin name> is not connected to UltiTools`。错误码与格式化消息见[异常处理](../advanced/exception-handling)。

### 插入

```java
UserData entity = UserData.builder()
    .playerName("test")
    .balanceCents(4200) // 42.00
    .build();
dataOperator.insert(entity);
```

`insert` 不是按 ID 覆盖：已有相同 ID 时，SQL 插入失败，JSON 保留已有记录。请用 `update` 修改既有记录。

#### 选择 ID 以保证行唯一 {#business-key-id}

自 v7.10.0 起，[`@Unique`](#unique-constraints) 可以在所有后端上保证其他列不重复，已经使用随机 ID 的行也可以保留原 ID。没有 `@Unique` 时，只有 ID 在所有后端上都保证不重复。这时如果代码按其他列查找，查不到时再用自动生成的 ID 插入，两个同时进行的调用可能各插入一行。不使用 `@Unique` 时，请用决定记录唯一性的内容组成 ID：

| 每行对应 | ID |
|---|---|
| 玩家 | `playerId.toString()` |
| 玩家与目标玩家 | `playerId + "_" + targetId` |
| 玩家与家的名称 | `playerId + "_" + homeName.toLowerCase(Locale.ROOT)` |

在 `insert` 之前用 `setId` 设置。用相同 ID 再次插入不会产生第二行，但各后端的反馈不同：

| 后端 | ID 已存在时的 `insert` |
|---|---|
| MySQL、SQLite | 抛出 `DataAccessException`（`ULTI-3008`）；已存储的行不变 |
| JSON | 正常返回；已存储的行不变，你的值没有保存 |

插入之后，不要假定存储的就是你的值。[`PlayerSettingsService`](/zh/guide/advanced/player-cache#缓存已存储的数据) 处理了这两种情况：遇到 `DataAccessException` 时重新查找该行，再按 ID 写入发生变化的列。

请选择在各后端上行为一致的 ID：

- 用 `_` 连接各部分，不要用 `:`。JSON 以 ID 作为文件名，而 Windows 不允许文件名包含 `:`。JSON 在所有系统上都拒绝 `/` 和 `\`。见 [JSON 实体 id](/zh/guide/advanced/transactions#json-实体-id)。
- 将 ID 中的名称转为小写，并在使用前检查；ASCII 字母、数字、`-` 和 `_` 在所有后端上都安全。在 MySQL 默认排序规则下，`Base`、`base` 和 `báse` 是同一个 ID；SQLite 以及 Linux 上的 JSON 则将它们区分开。
- 不要包含可能变化的内容，例如玩家名。ID 不能更新。

#### 将已有行迁移到选定的 ID {#moving-to-chosen-ids}

自行选择 ID 只能保护以这种方式插入的行。已经使用随机 ID 的行保持原 ID，用新 ID 调用 `getById` 查不到它们，已有的重复行也会保留。UltiTools 不会合并这些行，也不会更改它们的 ID。

迁移一张表时，先停止所有写入该表的服务器并备份。复制数据需要模块处于运行状态，因此请在一台没有玩家的服务器上执行一次。读取和插入都使用旧实体类，它仍然映射用来识别玩家的列，例如 `player_id`。对每名玩家（或其他键），确定保留哪一条重复记录，把它的值复制到使用选定 ID 的新实体实例，再插入新实例。核对新行之后才能删除旧行，然后再切换到新实体类。请使用新实例，因为 SQLite 和 MySQL [拒绝以另一个 ID 插入已加载的实例](#更新)。

自 v7.7.2 起，SQLite 和 MySQL 原样写入字符串 ID。带类型的条件和按列更新使用与实体写入相同的值表示，也可以直接传入存储的文本。旧版已转义的 ID 不会改变。确需修复时，请停止写入并备份，根据可信原始值核实存储的 ID，并检查数据库排序规则下的键冲突。在事务中只重命名已确认的键及其引用，并在提交前验证查找结果。

自 v7.7.3 起，对映射为 `String` 的字段使用 `update(column, value, id)` 或 `WhereCondition` 时，SQLite 和 MySQL 会将传入的 `java.util.UUID` 绑定为 `uuid.toString()` 返回的文本。使用旧版本时，请显式传入 `uuid.toString()`，以免 MySQL 写入或查询失败。升级不会重试失败的写入，也不会修复已损坏的行。

自 v7.9.0 起，SQLite 和 MySQL 将 `Character` 绑定为文本，适用于映射的 `char`、`Character` 字段，以及传给 `update(column, value, id)` 和 `WhereCondition` 的参数。在旧版本中，MySQL 会拒绝向 UTF-8 编码的表（包括框架创建的表）写入这类值，请将字段映射为 `String`。`latin1` 表会接受写入，但存入的是 Java 序列化字节，无法读回为字符。请先备份这样的表，再用 SQL 修正这些值。

MySQL 会去掉 `CHAR` 列的尾部空格。自 v7.9.0 起，框架将由此得到的空文本读入字符字段时，会还原为一个空格。如果列使用 `utf8mb4_0900_ai_ci` 这类 NO PAD 排序规则，`eq`、`exist`、`del` 和 `updateIf` 匹配不到这个空格。需要比较空格时，请使用 `VARCHAR(1)` 或框架默认的排序规则。MySQL 上的条件遵循列的排序规则，因此 `'a'` 也可能匹配 `A`。

### 不存在时插入 {#insert-if-absent}

自 v7.10.0 起，`insertIfAbsent(entity)` 只在 ID 尚未存储时写入，并返回实际结果。它支持 JSON、SQLite 和 MySQL。多个调用方同时插入同一个新 ID 时，只有一个得到 `CREATED`，共用 MySQL 数据库的多台服务器之间也是如此。

```java
InsertResult<Account> result = accounts.insertIfAbsent(account);
switch (result.outcome()) {
    case CREATED -> giveStarterBalance(result.row());
    case EXISTED -> useAccount(result.row());
    case UNKNOWN -> logger.warning("Read the account again: " + result.failure());
}
```

| 结果 | 含义 | `row()` |
|------|------|---------|
| `CREATED` | 本次调用写入了该行。只有这时 `created()` 为 `true`。 | 传入的实体 |
| `EXISTED` | 已存储相同 ID 的行，没有写入任何内容。 | 从存储中读取的副本 |
| `UNKNOWN` | 收到答复之前 MySQL 连接已断开。该行可能已经写入，也可能稍后才写入。 | 抛出 `DataAccessException` |

得到 `UNKNOWN` 后，请重新读取该行再决定下一步。此时读到的行无法说明是哪个调用方写入的。其他失败都会抛出 `DataAccessException`，并且本次调用没有写入任何内容。

是否存在只由 ID 决定，与 [`@Unique`](#unique-constraints) 列冲突时会抛出 `UniqueConstraintException`。如果每名玩家只应有一行，请用玩家的 UUID 作为 ID。

在 MySQL 上，ID 按 ID 列的排序规则比较。默认不区分大小写和重音，因此 `steve` 与 `Steve` 是同一个 ID。返回的行保留已存储的 ID，可能与你传入的不同。

在事务中，连接断开会抛出异常而不返回 `UNKNOWN`，使事务回滚。`CREATED` 在事务提交后才最终生效。

在 MySQL 上，得到 `EXISTED` 的事务会锁住这一行，直到事务结束。如果两个事务都这样做，随后又都写入这一行，其中一个会因死锁失败并抛出 `DataAccessException`。请让异常离开事务，再把整个事务重新执行。

框架之外的 `DataOperator` 实现如果没有实现此方法，会抛出 `UnsupportedOperationException`。

使用 `@Unique`，或调用 `insertIfAbsent`、`modify`、`deleteById` 或 `updateCounted(column, value, id)` 的模块必须声明 `api-version` 至少为 `71000`。连接的外部插件需要服务器安装 UltiTools 7.10.0 或更高版本。

### 查询

使用 `WhereCondition`：

```java
List<UserData> list = dataOperator.getAll(
    WhereCondition.builder()
        .column("player_name")
        .value("test")
        .build()
);
```

或按 ID 获取单个实体：

```java
UserData entity = dataOperator.getById("some-id");
```

自 v7.3.0 起，`DataOperator.findById(id)` 返回 `Optional.ofNullable(getById(id))`：查到时返回包含同一记录的 `Optional`，没有匹配记录时返回 `Optional.empty()`。查询抛出的异常仍会传播。模块和通过 `UltiToolsAPI.connect(this)` 连接的外部插件都可以在各自的数据操作器上调用此方法。

使用 `findById` 或 `WhereCondition` 工厂方法的模块必须在模块描述文件中声明 `api-version` 至少为 `730`。连接的外部插件需要服务器安装 UltiTools 7.3.0 或更高版本，其描述文件仍填写 Paper API 版本。

获取所有实体：

```java
List<UserData> all = dataOperator.getAll();
```

分页查询：

```java
List<UserData> page = dataOperator.page(1, 10); // 第 1 页，每页 10 条
```

::: warning JSON 无条件分页
JSON 的 `page(int, int)` 返回空列表，而 MySQL 和 SQLite 会用 `LIMIT ? OFFSET ?` 查询。需要跨后端分页时，请提供实际条件，或使用 `getAll()` 再切片；不要用 `WhereCondition.empty()` 代替无条件分页，因为 SQL 后端的 `page` 会拒绝它。
:::

### 分批遍历整张表 {#table-batches}

`page` 不保证行的顺序，遍历期间表有变化时可能漏掉或重复某些行。`getAll()` 会一次加载整张表。自 v7.10.0 起，计算利息、生成排行榜、清理过期行等任务可以使用 `forEachBatch(size, action)`：

```java
accounts.forEachBatch(128, batch -> {
    for (Account account : batch) {
        if (account.isExpired()) {
            accounts.delById(account.getId());
        }
    }
    return true; // 返回 false 可提前结束
});
```

每批最多 `size` 行，按主键排序。所有操作都在调用线程上执行，请在异步任务中调用。执行你的代码时，SQLite 和 MySQL 不占用数据库连接。如果在事务中调用 `forEachBatch`，事务会一直持续到整张表处理完，因此请改为在回调内开启短事务。

遍历结果不是一致的快照。整个调用期间一直存在的行恰好访问一次。期间插入或删除的行可能访问到，也可能访问不到。读出一批之后，其他写入方仍可能修改其中的行，因此回写时请使用 `updateIf` 或只更新单个列，不要直接保存拿到的实体。

在 SQLite 上，如果表中有缺少 ID 的行，`forEachBatch` 会在第一批之前抛出 `DataAccessException`。打开这样的表时，日志中会有一条警告说明这类行的数量。未覆盖此方法的自定义数据操作器会先用 `getAll()` 加载全部数据。

模块和通过 `UltiToolsAPI.connect(this)` 连接的外部插件都可以在各自的数据操作器上调用此方法。模块必须声明 `api-version` 至少为 `71000`。连接的外部插件需要服务器安装 UltiTools 7.10.0 或更高版本。

::: tip 查询 DSL
使用[流式查询 DSL](./query-dsl)可串接查询条件：

```java
UserData entity = dataOperator.query()
    .where("player_name").eq("test")
    .first();
```
:::

自 v7.7.2 起，SQLite 或 MySQL 的 `exist(conditions)`、`exist(entity)` 或只含等值条件的 `Query.exists()` 遇到 SQL 查询错误时，会抛出保留 SQL 原因的 `DataAccessException`。实体的 ID 为空时仍返回 `false`，不发起查询。如果操作依赖某行不存在，请等到重试成功并确认没有匹配后再执行。

### 更新

更新单个字段：

```java
dataOperator.update("player_name", "newName", entityId);
```

使用实体对象更新：

```java
try {
    entity.setPlayerName("newName");
    dataOperator.update(entity);
} catch (IllegalAccessException e) {
    // 处理异常或继续向上抛出
}
```

该重载声明了受检异常 `IllegalAccessException`，调用方需要声明或捕获它。

自 v7.7.2 起，`update(column, value, id)` 只接受非主键字段；在 SQL 后端请传入已映射的列名。如需改用新 ID，请先以未使用的 ID 插入，确认成功后再删除旧行。如果 JSON 文件的非空 ID 与文件名不一致，请先备份并修正，再打开表。

自 v7.14.1 起，单列更新及其返回计数的形式发现值无法读回时（如未知枚举名），会抛出 `DataAccessException`（`ULTI-3007`），不写入数据。请传入字段本身的类型。SQL 检查无法预测所有驱动或数据库转换。JSON 更新识别 `@SerializedName`。

自 v7.14.1 起，从 SQLite 或 MySQL 读取数据时，框架会把列中存储的值读入用 `@SerializedName` 指定了别名的 `@Column` 字段。你可以保留已有的 `alternate`，但读取该列时已不再要求其中包含 Java 字段名。请检查依赖字段默认值的代码，升级后它会读到数据库中的值。与未改名的字段一样，SQL `NULL` 会将引用类型字段设为 `null`。如果存储的值无法转换为字段类型，整次读取（包括 `getAll`）会失败并抛出 `DataAccessException`。

实体类上标有 `@JsonAdapter` 时，框架仍向适配器传入 Java 字段名。如果该适配器将读取操作交给 Gson 的默认适配器，仍须在每个改名字段的 `alternate` 中写上 Java 字段名。

在 v7.14.0 及更早版本中，如果 `alternate` 不包含 Java 字段名，读取时可能得到该字段的默认值或其他字段的值，下次保存整行时可能覆盖原值。升级无法恢复已被覆盖的值。

未知枚举名读作 `null`。字段仍为空时保存整行会保留原名。SQL 上须使用原数据库和读到的同一实例，副本可能覆盖原名。要清空该值，调用 `update(column, null, id)` 后重新读取。写入因回滚或条件不满足而未生效时，请重新读取实体再保存。在 JSON 中清空该字段后，如需删除并重新插入该行，也要先重新读取实体。复用旧实例可能在 SQL 中丢失原名，或在 JSON 中恢复原名。枚举常量改名时，可在该常量上加 `@SerializedName(value = "NEW", alternate = "OLD")` 保留旧名。

该保护不适用于嵌套值，以及字段、枚举或实体使用 `@JsonAdapter` 的情况。JSON 对包含该空字段的 `@Unique` 约束跳过这一行。若因此产生重复值，能识别该名称的版本在消除重复前无法开表。

自 v7.7.2 起，SQLite 和 MySQL 在更新实体或检查其是否存在时，对在同一数据源、同一张表中加载或插入的实例使用存储键。查询删除使用 `onLoad()` 前读取到的键。复制为其他键时请用新实例；对已加载实例按另一个键插入会被拒绝。插入使用 `getId()`，回滚会恢复原有绑定。未绑定的实例使用 `getId()`；显式传入 ID 的方法使用该 ID。请先修复缺少存储键的旧行，再更新或删除它们。

读取返回的实体与已存储的数据彼此独立，插入后继续修改原对象也不会改变存储内容。修改字段后必须显式写回。

`update(entity)` 和 `updateAll` 写入全部映射列，旧对象可能覆盖别处刚写入的值。请用 [`modify`](#modify) 修改最新的行，或用 `update(column, value, id)` 只写一列。

`update(T)`、`update(column, value, id)`、`delById` 与 `updateAll` 拒绝 `null` ID，抛出 `DataAccessException`；`updateAll` 在写入之前检查全部实体。

按不存在的 ID 更新不会插入新记录。SQL 记录 `Update of table '<table>' matched no row with id '<id>'; nothing was written.`，JSON 将 `row` 换为 `entry`。调用 `updateCounted(entity)` 获取更新数：

```java
if (dataOperator.updateCounted(entity) == 0) {
    // 这一行已被其他写入方删除：没有写入任何内容。
}
```

框架之外的 `DataOperator` 实现如果没有覆写 `updateCounted`，按更新之前是否存在具有该 id 的行计数。

`updateCounted(entity)` 会写入全部映射列，因此可能把其他写入方刚修改的列改回旧值。自 v7.10.0 起，`updateCounted(column, value, id)` 只写入一列并返回更新数。已经是该值的行也计为已写入。

```java
int changed = friends.updateCounted("favorite", true, friendId);
```

自 v7.7.2 起，如果启动时报告某条旧 SQLite 数据行没有可用的存储键，且其派生 ID 已由另一行占用，请先备份数据库。先在备份上验证某个直接条件只匹配目标行，再将该条件传给 `del(WhereCondition...)`，不要按冲突的派生 ID 删除。

### 安全地修改一行 {#modify}

自 v7.10.0 起，`modify(id, change)` 读取一行，交给你的函数修改，并且只在期间没有其他写入方改过这一行时才写入。如果有人改过，它会重新读取，再运行一次你的函数。模块作者和外部插件开发者都在同一个 `DataOperator` 上调用它。

```java
ModifyResult result = accounts.modify(accountId, account -> {
    if (account.getBalanceCents() < priceCents) {
        return false; // 不需要写入
    }
    account.setBalanceCents(account.getBalanceCents() - priceCents);
    return true;
});
if (result == ModifyResult.WRITTEN) {
    // 钱已扣除：在这里发放物品
}
```

与 [`updateIf`](#条件更新) 不同，你不需要列出条件。每个用 `@Column` 映射的列都会与读到的值比较，文本按字符精确比较。在 SQLite 和 MySQL 上，比较与写入是同一条语句，因此在共用 MySQL 数据库的多台服务器之间同样有效。

:::warning 函数可能运行多次
在函数里只读取和修改这一行。发送消息、发放物品、写入其他行，都放到 `modify` 返回之后。
:::

| 结果 | 含义 |
|------|------|
| `WRITTEN` | 修改后的行已写入。 |
| `UNCHANGED` | 你的函数返回了 `false`，没有写入任何内容。 |
| `MISSING` | 没有这个 ID 的行，没有写入任何内容。 |
| `CONTENDED` | 其他写入方一直在修改这一行，没有写入任何内容。提示玩家重试。 |

- **尝试次数。** 在事务之外，`modify` 最多尝试 10 次，中间不等待。在事务之内只尝试一次，因为再次读取可能仍返回同样的旧值。在 SQLite 上，事务中的 `CONTENDED` 也可能表示：事务第一次读取之后，另一个连接写入了别的行，或正在写入。此后该事务中的写入也可能失败。[`writeTransaction(...)`](../advanced/transactions#先读后写) 从一开始就持有写锁，因此不会出现这种情况。
- **MySQL 的 `FLOAT` 列。** `FLOAT` 的存储值不一定等于从中读到的值。因此，如果实体映射了 `FLOAT` 列，`modify` 会在运行你的函数之前抛出 `DataAccessException`。请改用 `DOUBLE` 或 `DECIMAL`。
- **其他无法比较的值。** 如果某个存储值不等于从中读到的值，`modify` 会抛出 `DataAccessException` 并指出列名，不会重试，也没有写入任何内容。
- **钩子。** 每次读取后调用 `onLoad()`，每次写入前调用 `onUpdate()`。
- 框架之外的 `DataOperator` 实现如果没有实现它，会抛出 `UnsupportedOperationException`。

#### 在事务中使用 {#modify-in-transaction}

`CONTENDED` 是返回值，不是异常。如果事务随后正常返回，它之前写入的内容都会提交。需要重来时，抛出异常让事务回滚，再把整个事务重新执行：

```java
for (int attempt = 0; attempt < 3; attempt++) {
    try {
        accounts.transaction(() -> {
            requireWritten(accounts.modify(buyerId, account -> {
                account.setBalanceCents(account.getBalanceCents() - priceCents);
                return true;
            }));
            requireWritten(accounts.modify(sellerId, account -> {
                account.setBalanceCents(account.getBalanceCents() + priceCents);
                return true;
            }));
        });
        return true;
    } catch (StartOverException again) {
        // 没有写入任何内容，可以安全地整个重来
    }
}
return false;

private static void requireWritten(ModifyResult result) {
    if (result != ModifyResult.WRITTEN) {
        throw new StartOverException(); // 你自己的非受检异常：第一处修改也会回滚
    }
}
```

### 条件更新

`updateIf(entity, expected...)` 只在已存储的记录满足全部预期条件时写入，并返回是否写入。它会写回整份映射实体，不只写入条件中的字段。下面示例假定账户除了 ID 只映射 `balance_cents`；若还映射其他可变列，也应检查这些列的旧值，避免用旧快照覆盖并发修改。

```java
Account read = dataOperator.getById(accountId);
long seen = read.getBalanceCents();
read.setBalanceCents(seen + amountCents);
boolean written = dataOperator.updateIf(read,
    WhereCondition.builder().column("balance_cents").value(seen).build());
if (!written) {
    // 其他写入方先修改了这一行：重新读取，再做决定。
}
```

在 MySQL 与 SQLite 上，检查与写入是同一条 `UPDATE ... WHERE id = ? AND <conditions>` 语句。共用 MySQL 数据库的服务器也能使用这个原子检查；不要共用运行中的 SQLite 文件。在 JSON 后端上，检查与写入在表锁下一起完成；JSON 存储只属于一台服务器。条件的含义与 `getAll(WhereCondition...)` 中相同。

没有任何一行同时具有该实体的 id 并满足全部条件时，`updateIf` 返回 `false`，不写入任何内容；id 为 `null`、条件为 `null`、条件使用了实体没有用 `@Column` 映射的列，或在默认 `EQUAL` 以外的比较下条件的值为 `null` 时，各个后端都抛出 `DataAccessException`。默认比较下的 `null` 期望值表示 `IS NULL`（JSON：字段不存在或为 JSON null），因此对读取时仍未设置的列做比较后写入时，若其间另一个写入方已写入该列，本次写入不生效；这一含义只属于 `updateIf`（[#640](https://github.com/UltiKits/UltiTools-Reborn/issues/640)）。框架之外的 `DataOperator` 实现如果没有实现它，会抛出 `UnsupportedOperationException`。

MySQL 默认文本列和 JSON 的数值 `EQUAL` 可能同时匹配超出 ±9,007,199,254,740,992（2^53）的相邻整数，因此 `updateIf` 的前提也可能匹配不同于先前读到的值。不要把这类数字用作要求精确匹配的比较后写入（CAS）标记。MySQL 需要精确整数相等时声明 `type = "BIGINT"`；JSON 的条件求值映射已把数字转换为 `double`，声明数值列类型不能恢复精确匹配。

### 不能存储的数值 {#non-finite-numbers}

自 v7.14.1 起，SQLite 或 MySQL 转换失败（包括直接映射的 `byte` 或 `short` 字段越界）会使整次读取失败，抛出 `DataAccessException`（`ULTI-3007`），指出表、行及能定位到的字段。请检查原始异常，直接在数据库中修正值，或用无需读取该行的 `update(column, value, id)` 修复。如需删除该行，请用 `del` 并指定 `id` 条件。`deleteById` 会先读取该行，因而失败。

自 v7.10.1 起，SQLite、MySQL 和 JSON 上的所有写入都拒绝 NaN 和无穷大：在存储任何内容之前抛出带 `DATA_ENTITY_INVALID`（`ULTI-3007`）的 `DataAccessException`，消息会列出表、行和字段。`insertAll` 或 `updateAll` 中只要有一个实体含有这样的数，就不会写入任何行。请先用 `Double.isFinite` 检查计算得到的数。

有限但读回时会变成无穷大的数也适用这条规则，例如 `float` 字段中的 `1e39`，或 `Map<String, Object>`、`List<Object>` 中的 `new BigDecimal("1e400")`。`BigDecimal`、`BigInteger`、`Number` 和 `JsonElement` 类型的字段可以保存这样的数。

如果某一行已经含有无穷大（例如由更早的版本写入），读取时会抛出同样的错误。请用 `update(column, value, id)` 替换该值。如果一个 JSON 行有两个字段含有无穷大，请用 `update(entity)` 写入完整的实体。

### 删除

按 ID 删除：

```java
dataOperator.delById(entityId);
```

自 v7.10.0 起，`deleteById(id)` 还会返回本次调用是否删除了行。多个调用方删除同一行时，只有一个得到 `true`：

```java
if (!homes.deleteById(homeId)) {
    // 没有该 ID 的行，或已被其他调用方删除。
}
```

按条件删除：

```java
dataOperator.del(
    WhereCondition.builder()
        .column("player_name")
        .value("test")
        .build()
);
```

### WhereCondition

`WhereCondition` 用于指定查询条件。

```java
WhereCondition.builder().column("somecol").value(someval).build();
```

`column` 是映射列名，`value` 是用于比较的值。`comparison` 的默认值是 `Comparison.EQUAL`；多个条件之间取逻辑与。

自 v7.3.0 起，模块和已连接的外部插件可以用下列工厂方法代替 `builder()`。这些方法沿用相同的比较与参数检查规则：

| 工厂方法 | 比较方式 |
| --- | --- |
| `WhereCondition.eq(column, value)` | `EQUAL` |
| `WhereCondition.gt(column, value)` | `GREATER` |
| `WhereCondition.lt(column, value)` | `LESS` |
| `WhereCondition.contains(column, value)` | `INCLUDE` |
| `WhereCondition.startsWith(column, value)` | `STARTSWITH` |
| `WhereCondition.endsWith(column, value)` | `ENDSWITH` |

对数值字段使用 `gt` 和 `lt` 时，请传入该字段类型的数字，不要传入数字形式的字符串。例如，在 MySQL 的默认文本列中，`"10"` 按文本比较，排在 `"2"` 前面。三个文本工厂方法按字面匹配，不使用 `getLike` 的匹配模式。

#### String 字段的数值与枚举参数 {#string-operands}

以下规则适用于非主键文本列。ID 参数用 `toString()`，声明为 `JSON` 的列沿用原来的绑定方式。

自 v7.8.0 起，模块和已连接的外部插件对映射为 Java `String` 的文本列调用 `update(column, value, id)` 或使用 `WhereCondition` 时，MySQL、SQLite 和 JSON 都用 `Number.toString()` 将有限数值转成文本。整数 `7` 对应 `"7"`，`7.0` 对应 `"7.0"`，浮点数的正零和负零都对应 `"0.0"`。`BigDecimal.toString()` 保留小数位数，例如 `"7.00"` 末尾的两个零。对于 `1E+7` 这样的负标度值，它保留指数写法。需要保留前导零时请直接传入 `"007"`。

**升级前请检查 MySQL 和 SQLite 的旧数据。** 如果旧版用 `update("label", 数字, id)` 等方式把数字直接写进映射为 `String` 的文本列，升级后用同一个数字做条件，`eq` 和 `del` 可能找不到旧行，`updateIf` 也可能返回 `false`。尤其要检查绝对值大于等于 `1e7` 或介于 `0` 和 `1e-3` 之间（不含两端）的 `double` 和 `float`。例如，旧版两种数据库都把 `0.0005` 写成 `"0.0005"`，现在参数是 `"5.0E-4"`。对于下文的 `1e-5` 和 `1e15`，旧版 MySQL 分别写入 `"0.00001"` 和 `"1e15"`。升级后先用旧文本查找，例如在 MySQL 上用 `getAll(WhereCondition.eq("label", "12345678"))`，核对每行后再用 `update("label", 12345678.0, row.getId())` 按 ID 重写。

| 参数 | 旧版 MySQL | 旧版 SQLite | 自 v7.8.0 起 |
| --- | --- | --- | --- |
| `12345678.0` | `"12345678"` | `"12345678.0"` | `"1.2345678E7"` |
| `new BigDecimal("1E+7")` | `"10000000"` | `"1E+7"` | `"1E+7"` |

SQLite 以前会把 `float` 扩展为 `double`，只保留 15 位有效数字，并使用自己的科学计数格式。下表列出升级前后的写入结果。已有行保持原样，查询时可直接传旧文本，例如 `WhereCondition.eq("label", "0.100000001490116")`。

| 参数 | 旧版 SQLite | 自 v7.8.0 起的三个后端 |
| --- | --- | --- |
| `0.1f` | `"0.100000001490116"` | `"0.1"` |
| `0.1 + 0.2` | `"0.3"` | `"0.30000000000000004"` |
| `1e-5` | `"1.0e-05"` | `"1.0E-5"` |
| `1e15` | `"1.0e+15"` | `"1.0E15"` |

如果 `label` 的值为 `7`、`007`、`7.0`、`10`、`9`、`1`、`true` 和 `abc`，`del(WhereCondition.lt("label", 10))` 现在只删除 `007` 和 `1`。以前 MySQL 在严格模式下转换非数字文本时会报错，整条语句不删除任何行。请先用同一条件调用 `getAll` 核对结果，再执行 `del` 或 `updateIf`。需要按数值比较时，请改用数值类型的 Java 字段和对应的数值列，并另行转换已有数据。

枚举参数使用 Gson 序列化名称，包含 `@SerializedName` 指定的名称。假如 `Mode.OPEN.toString()` 返回 `"Mode OPEN"`，而 Gson 写入 `"OPEN"`，升级后旧的 SQLite 文本仍为 `"Mode OPEN"`。请用 `WhereCondition.eq("label", "Mode OPEN")` 查找旧行，核对后逐行调用 `update("label", Mode.OPEN, row.getId())` 改写。MySQL 仍按列的排序规则处理大小写和重音。

#### 比较方式

`EQUAL` 匹配相等的值，`GREATER` 和 `LESS` 为严格大于和小于。

- `INCLUDE`、`STARTSWITH` 和 `ENDSWITH` 在所有后端都把值作为文本字面匹配：`%`、`_`、`!` 和 `\` 都是普通字符，不是通配符或转义符。`Query#like` 见[查询 DSL](./query-dsl)。
- [`getLike`](#getlike) 是独立的方法，匹配模式和参数检查与上述比较不同。
- 上述三种 `WhereCondition` 字面比较对字母大小写和重音的处理取决于后端：SQLite 只忽略 ASCII 字母的大小写；MySQL 按各列的排序规则比较。7.7.2 起新表使用的 `utf8mb4_unicode_520_ci` 和旧表的 `utf8mb3_general_ci` 都忽略大小写和重音（`é` 能匹配 `e`）；JSON 精确比较。
- `GREATER` 和 `LESS` 用于 `byte`、`short`、`int`、`long`、`float` 或 `double` 字段（或其包装类型）时，在 SQLite 和 JSON 上按该字段类型的数值比较。请以该类型的数字传值（`10`，而不是 `"10"`）：在 MySQL 上字符串值按文本比较，于是 `"10"` 排在 `"2"` 之前。在 SQLite 上，列保持默认 `VARCHAR(255)` 类型时同样按类型比较，整数保持 64 位精度，所存的值按读回时的值比较：`0.1f` 这样的 `float` 既不大于也不小于 `0.1f`。这种按读回值的比较只适用于有限数字的值；超出 `double` 范围的数字以及任何文本都按绑定时的值比较。无穷大或 NaN 值会被拒绝（见下文“null 与非有限条件值”）。
- 在 MySQL 上，留在默认文本列中的数值字段按双精度比较，在 ±9,007,199,254,740,992（2^53）以内精确，超出则只是近似。需要精确结果时，请为该列声明数值 `type`，例如 `BIGINT`。在 JSON 上按 `double` 比较，超出 2^53 时同样是近似的。
- 已知限制：在 SQLite 上，默认列中的 `double` 只保存 15 位有效数字，因此 `1/3.0` 读回和比较都按 `0.333333333333333`；要保留全部数字，请声明 `type = "DOUBLE"`。手工写入数值字段列的非数字文本，在 SQLite 上按其开头的数字比较（`'abc'` 为 0，`'12abc'` 为 12），JSON 则按文本比较。在 SQLite 上，与所存 `float` 前 15 位有效数字相同、之后才不同的任何数值（例如 10^15 及以上的整数如 `(1L << 53) + 1`，或有 16 位及以上有效数字的小数）会被视为与它相等，默认列和 `REAL` 列都如此；对 `float` 字段请传 `float` 值。

#### null 与非有限条件值

`getAll`、`exist`、`page`、`del` 与 `updateIf` 在 SQLite、MySQL 和 JSON 上一致地拒绝值为 `null`（任何比较方式）或为无穷大、NaN 的 `Double`/`Float` 的条件：在读取、删除或写入之前抛出带 `DATA_ENTITY_INVALID`（`ULTI-3007`） 的 `DataAccessException`。唯一例外是 `updateIf` 中 `EQUAL` 下的 `null` 值，它表示 `IS NULL`。`del(WhereCondition.empty())` 在所有后端同样被拒绝（[#815](https://github.com/UltiKits/UltiTools-Reborn/issues/815)、[#696](https://github.com/UltiKits/UltiTools-Reborn/issues/696)）。构造条件前请判空或用 `Double.isFinite` 检查。

#### getLike {#getlike}

`getLike(column, value, likeType)` 使用 `DataOperator.LikeType.START` 匹配前缀、`END` 匹配后缀、`CONTAINS` 匹配子串。内置后端对同一组参数的处理不同：

| 后端 | 匹配模式与规则 |
|---|---|
| MySQL | SQL `LIKE` 分别使用 `value%`、`%value`、`%value%`。`value` 中的 `%` 匹配零个或多个字符，`_` 匹配一个字符。框架不添加 `ESCAPE` 子句，也不转义传入的值；MySQL 按其转义规则（默认用反斜杠转义）和排序规则匹配。 |
| SQLite | SQL 模式和通配符与 MySQL 相同。没有 `ESCAPE` 子句时，反斜杠是普通字符。SQLite 默认的 `LIKE` 只忽略 ASCII 字母的大小写，区分非 ASCII 字母的大小写。 |
| JSON | 分别使用 Java 的 `startsWith`、`endsWith`、`contains`，区分大小写；`%`、`_` 和反斜杠都是普通字符。操作器会解析映射列名，或读取传入的 Java 字段路径（嵌套路径以点分隔），用 `toString()` 将非空值转为文本，跳过缺失或值为 `null` 的字段。数值按转为文本后的形式匹配。例如，整数 `15` 在 JSON 后端以 `15.0` 参与匹配，后缀 `5` 不匹配；SQL 后端若按 `15` 匹配则会命中。 |

在 MySQL 和 SQLite 上，匹配模式通过 JDBC 参数绑定，但 `column` 原样进入 SQL，不像 `WhereCondition` 那样检查它是否在实体的 `@Column` 映射中。只传入代码中固定的列名，或从固定的允许列表中选择列名；不要把用户输入直接作为 `column`。若数据库拒绝未知列名，会抛出带 `DATA_OPERATION_FAILED`（`ULTI-3008`）的 `DataAccessException`，其 `getMessage()` 原文为 `Failed to query with LIKE`。`column` 为 `null` 不会被拒绝，而是成了 SQL 的 `NULL` 操作数，不匹配任何记录。JSON 同样不检查列名是否在映射中，找不到路径或路径为 `null`、空字符串时无匹配结果。

不要给 `value` 或 `likeType` 传入 `null`。SQL 后端会把 `null` 值拼成文本 `null`（例如 `CONTAINS` 得到 `%null%`），而不是查找 SQL `NULL`；若 `likeType` 为 `null`，则在执行 SQL 前抛出 `NullPointerException`。在 JSON 上，只有遇到指定路径上有非 `null` 值的记录时，`value` 或 `likeType` 为 `null` 才会抛出 `NullPointerException`；否则返回空列表。空字符串不会被拒绝：在 SQL 上会生成匹配任意非 `NULL` 值的模式，在 JSON 上匹配指定路径下所有非 `null` 的值。

需要在各后端按字面匹配前缀、后缀或子串时，请改用 `WhereCondition` 的 `STARTSWITH`、`ENDSWITH` 或 `INCLUDE`；大小写与重音处理仍取决于后端。参见 [SQL 共用实现](https://github.com/UltiKits/UltiTools-Reborn/blob/v7.2.0/src/main/java/com/ultikits/ultitools/interfaces/impl/data/AbstractRelationalDataOperator.java#L635-L655)和 [JSON 实现](https://github.com/UltiKits/UltiTools-Reborn/blob/v7.2.0/src/main/java/com/ultikits/ultitools/interfaces/impl/data/json/SimpleJsonDataOperator.java#L1320-L1325)。

### 事务

对于需要同时成功或同时失败的操作，请参阅[事务](/zh/guide/advanced/transactions)指南。

::: tip MySQL 与 SQLite 在一个 JDBC 事务中执行这段代码
MySQL 与 SQLite 在一个 JDBC 事务中执行回调。
JSON 暂存回调中的写入，并作为一次事务提交。
:::

```java
dataOperator.transaction(() -> {
    dataOperator.insert(entity1);
    dataOperator.insert(entity2);
    // 全部插入或全部不插入
});
```

在 JSON 后端上，由 `transaction(...)` 开启的事务在第一次读取或写入某张表时就锁住它，所以其中的“先读后写”不会丢失更新；其中的读取可能为等待持有该表的另一个事务而停顿，最多 5 秒。在默认隔离级别的 `@Transactional` 方法中，“先读后写”则改用 `updateIf` 或 `isolation = REPEATABLE_READ`，见[JSON 事务行为](/zh/guide/advanced/transactions#json-事务行为)。

事务自身的失败路径再失败时不会隐式提交（[#634](https://github.com/UltiKits/UltiTools-Reborn/issues/634)）：回滚或提交失败时，连接被丢弃（HikariCP 连接池会将其剔除），而不是重新打开自动提交（那样会提交该事务），框架也不会重试提交。之后保存了什么，取决于失败发生在哪里：

- 操作失败且回滚成功时，未保存任何写入。
- SQLite 或 MySQL 的回滚失败时（包括外层提交为仅回滚的事务执行的真正回滚），框架不发出提交。
- 提交因事务已被标记为仅回滚而抛出 `UnexpectedRollbackException` 时，事务已回滚，其写入均未保存，所有后端都是如此。
- SQLite 或 MySQL 的提交本身失败（`TRANSACTION_FAILED`，自 v7.10.0 起抛出 `CommitOutcomeUnknownException`）时，结果未知：数据库可能在确认丢失之前已经应用了该提交（例如 MySQL 连接断开），丢弃连接无法撤销它。不能重复写入的代码（例如支付、奖励）在重试前应先重新读取数据，或使用 `updateIf`。参见[提交失败时](/zh/guide/advanced/transactions#commit-outcome-unknown)。
- 在 JSON 上，失败的提交不会提交任何内容。

调用方收到原来的异常；事务被标记为仅回滚时收到 `UnexpectedRollbackException`。`transaction(...)` 中抛出的 `Error` 会使事务回滚（JSON 引擎丢弃暂存的写入），并原样抛出同一个实例。

## 多台服务器共用一个数据库 {#several-servers}

多台服务器可以使用同一个 MySQL 数据库。SQLite 文件和 JSON 数据目录只能属于一台服务器。

### 服务器编号

`com.ultikits.ultitools.utils` 中的 `CommonUtils.getUltiToolsUUID()` 返回一个编号，你可以保存它来记录某一行由哪台服务器写入。它是 32 位十六进制数字组成的字符串，不含连字符。

- UltiTools 在首次启动时生成它，如果更早有代码调用这个方法，则在首次调用时生成。重启和更新后保持不变。它是服务器根目录下 `.ultikits/credentials.json` 的 `uuid` 字段。该文件还保存 UltiCloud 凭据，不要复制它的内容或写进日志。
- 文件无法读写，或者存在但不是有效的 JSON 文档时，方法抛出 `IOException`。它不会用新编号替换损坏的文件。拿不到编号时，不要开始依赖它的工作。
- 每次调用都会读取文件。在启动时调用一次并保留结果。
- 它不是 `/ulticloud status` 显示的服务器 ID。那个 ID 由 UltiCloud 在绑定服务器时分配。未绑定的服务器只有这里所说的编号。

#### 复制的服务器目录

如果复制整个服务器目录，两台服务器的编号相同，各自会把对方的行当成自己的。下面的类可以发现这种情况，并且不比较时钟。每次启动都向本服务器编号对应的行写入一个随机值。如果这个值在运行期间改变，说明有另一台编号相同的服务器启动了：

<<< @/../examples/src/main/java/com/ultikits/docs/shared/ServerMark.java

<<< @/../examples/src/main/java/com/ultikits/docs/shared/DuplicateServerCheck.java

只有先启动的服务器能看到变化。`replaced()` 返回 `true` 时，停止依赖编号的工作，并记录一条包含该编号的错误日志。

修复方法：停止副本，只删除副本中的 `.ultikits` 目录，然后重新启动。它会得到新编号，并且不再绑定 UltiCloud。需要绑定时，在副本上执行 `/ulticloud login`。副本中待生效的 `/upm` 安装、更新和卸载会随目录一起丢失，需要重新执行。副本已经写入的行保留旧编号，无法与原服务器的行区分。

### 只能由一台服务器执行的工作

由数据库决定哪台服务器得到某一行，得到之后才执行工作。先读取再写入是不够的：两台服务器可能都在对方写入之前读到「空闲」。[`updateIf`](#条件更新) 在一条语句中完成检查和写入：

<<< @/../examples/src/main/java/com/ultikits/docs/shared/PendingReward.java

<<< @/../examples/src/main/java/com/ultikits/docs/shared/RewardClaims.java

模块传入 `getDataOperator(PendingReward.class)`，外部插件传入 `UltiToolsAPI.getDataOperator(this, PendingReward.class)`。如果多台服务器可能创建同一行，为它使用固定的 ID。这样第二次 `insert` 会失败，不会多出一行。

#### 执行期间崩溃

如果服务器在领取之后、写入 `delivered = true` 之前停止，这一行保持已领取状态，其他服务器不会再处理它。仅凭这一行无法判断发放是否已经执行。按工作的性质选择：

- 不能重复执行，例如发放物品：保留这一行，由人检查。`unfinished()` 列出本服务器的这类行。
- 可以重复执行，例如发送通知：启动时先重做 `unfinished()` 中的行，再领取新行。复制出来的服务器会重做原服务器正在处理的行。`replaced()` 无法防止这种情况，因为最后启动的服务器总是得到 `false`。只把这种做法用于确实可以重复执行、也可以同时执行的工作。
- 只修改同一个数据库：把领取和修改放进同一个[事务](#事务)。崩溃会同时撤销两者，任何服务器都可以重新领取这一行。

永久停用的服务器会留下已领取的行，需要手动释放。

#### 领取没有时间限制

UltiTools 不提供租约（lease），即过一段时间自动失效的领取。示例也没有使用租约，因为领取过期不能证明持有者已经停止：

- 两台服务器的时钟可能不同，一台认为领取已经过期时，另一台可能仍在依赖它。
- 服务器可能暂停，例如遇到很长的 tick 或虚拟机快照，并在领取过期、另一台服务器接手之后继续执行。

两种情况都会使工作执行两次。如果你自行实现租约，只把它用于可以重复执行的工作。

## JSON 存储的取舍

自 v7.7.2 起，JSON 只加载扩展名正好是 `.json` 的普通文件。备份请使用不同扩展名，数据表、行和事务日志（journal）请使用实际的目录和普通文件，不要用符号链接。表目录可以不存在；如果现有目录无法列出内容，请恢复访问权限再打开。即使直接调用 `gc()`，也只有已记录的删除会移除行文件。如果写入将替换无法读取的行，请停服，修复或移走该文件，然后重启并重试。

- Windows 和 macOS 上的持久性覆盖服务器进程崩溃，不保证断电或操作系统崩溃后最后几次完整提交不丢失。请按需要的保证选择存储与备份，不要把 Linux 行为推广为跨平台断电保证。
- 有改动的提交在提交线程上同步强制将事务日志落盘，该线程常是主线程。世界保存等磁盘争用可能增加 tick 延迟；频繁事务选择 JSON 时应计入这一成本。
- Windows 的移动重试不包括删除：文件被占用会使本次落盘失败，下次落盘再尝试。应查看失败并解除外部占用，不要认为 150 毫秒移动重试覆盖所有文件操作。
- 直接构造的操作器各有独立的存储身份及相邻的 `<表目录>.ultitools-journal`；共同的父目录不会把分别构造的操作器组成一个事务。需要协调同一插件的多张表时，使用框架管理的操作器。
- 同线程的 `REQUIRES_NEW` 和 `NOT_SUPPORTED` 工作不会等待被挂起调用方持有的线程级表锁。两者写同一键时，外层提交可能替换内层结果；不要把挂起理解为对该键独立加锁。
- JDBC 与 JSON 的超时不同：JDBC 预算耗尽后仍允许语句以一秒查询超时执行；JSON 拒绝期限后的操作，并标记仅回滚。等待锁的 JSON 读取也使用 `JSON write failed ...` 错误前缀。应处理失败和回滚状态，不要根据 “write” 一词认定调用就是写入。见[超时配置](/zh/guide/advanced/transactions#超时配置)。
- JSON 保留原始 `<id>.json` 名称，没有版本化的可移植编码或自动迁移。Windows 禁用的字符在 Linux 上可能有效。迁移前请检查已有 ID，而不是删除记录来绕过限制。
- 只有大小写不同的 id 在不区分大小写的文件系统上会冲突。设备名检查不在所有平台上一律禁止 `COM0` 或 `LPT0`，也不保证所有 Windows 工具或提供者均支持它们。优先使用 UUID id；不要以为字符检查能让任意名称跨平台可用。

### 无法读取的行（实验性） {#unreadable-rows}

如果某个 JSON 行文件无法读取，UltiTools 会在日志中记录其路径并跳过它。此后 `getById` 返回 `null`，查询结果也不包含该行，与该行不存在时完全相同。自 v7.9.0 起，`DataOperator.unreadableIds()` 以不可变集合返回这些行的 ID。

自 v7.14.1 起，数值超出 `byte`、`short`、`int` 或 `long` 字段范围时，该行也无法读取，包括集合与嵌套对象中的值。框架先将小数向零截断，再检查范围。请保留原文件。更新不写入，插入相同 ID 会抛出 `DataAccessException`。请停服修正数值或恢复写入该值的版本。缩小字段类型前请检查已有数据范围。

如果查询返回 `null`，请先检查 `unreadableIds()`，再决定是否用该 ID 新建记录。

```java
// id 的类型为 String
Account account = accounts.getById(id);
if (account == null) {
    if (accounts.unreadableIds().contains(id)) {
        throw new IllegalStateException("Account " + id + " exists but could not be read");
    }
    accounts.insert(new Account(id, startingBalance));
}
```

按 ID 查找时可以使用上面的检查。集合中是字符串 ID，如果你的 ID 是 `UUID` 等其他类型，请用 `id.toString()` 比较；`contains(uuid)` 可以编译，但始终返回 `false`。如果按其他列查找，例如单独保存在一个字段中的玩家 UUID，仅凭 ID 无法判断文件属于哪个玩家。此时只要 `unreadableIds()` 不为空，就不要新建记录。

UltiTools 只在首次获取数据操作器时读取一次数据表。服主停服、修复或移走文件并重启之前，该 ID 会一直保留在集合中。自 v7.12.1 起，[同一张表的另一个实体类](#json-shared-tables)修复或删除该行后，该 ID 也会从集合中移除。在此期间，以该 ID 插入会抛出 `DataAccessException`，删除该 ID 也不会移除文件。SQLite、MySQL 以及未覆盖此方法的自定义数据操作器始终返回空集合，这不表示所有行都能读取。

模块和通过 `UltiToolsAPI.connect(this)` 连接的外部插件都可以在各自的数据操作器上调用此方法。模块必须声明 `api-version` 至少为 `790`。连接的外部插件需要服务器安装 UltiTools 7.9.0 或更高版本。

### 多个实体类共用一张表 {#json-shared-tables}

一个 `@Table` 值应只映射到一个实体类。用模块的副本[替换运行中的模块](/zh/guide/advanced/player-cache#player-data-replacement)时，每个副本都有自己的类，因此会有两个类使用同一张表。自 v7.12.1 起，无论有多少个实体类使用，模块或已连接外部插件的一张 JSON 表都只有一份行数据。在更早的版本中，每个类各有一份。

- 保存整行时，写入的是执行保存的类所拥有的字段。只有另一个类拥有的字段保持不变。两个类存储同一个字段时，以最后存储的值为准。
- `update(column, value, id)` 只修改该字段。如果路径更深，例如 `settings.color`，整个顶层字段 `settings` 会换成执行保存的类所看到的内容，其中只有另一个类认识的内层成员会丢失。
- 删除后重新插入的行，不包含另一个类的字段。
- 重启后只有一个类使用这张表。它首次保存某一行时，会去掉自己没有的字段。

JSON 按 Java 字段名存储，不按列名存储。如果新版本改了 Java 字段名而列名不变，两个类就不共用这个值。请让新字段同时声明两个名称：

```java
@Column("trades")
@SerializedName(value = "tradeCount", alternate = "trades")
private int tradeCount;
```

这样，新类读到的是两个类中最后存储的值，旧类读到的是最后以它自己的字段名存储的值。如果新版本保留 Java 字段名而改了列名，两个类仍共用同一个值。

两个类共用一张表时的其他限制，见[兼容性说明](https://github.com/UltiKits/UltiTools-Reborn/blob/v7.12.1/COMPATIBILITY.md#data-and-storage-7121)。

## JSON 存储的运维

每个插件的 JSON 表旁边都有一个隐藏的 `.ultitools-journal` 目录。已提交的事务在 `commit` 返回前写入事务日志并强制落盘；恢复时重放到表文件。模块的事务日志位于 `plugins/UltiTools/data/<模块名>/.ultitools-journal`；外部插件的事务日志位于其数据目录下的 `data/.ultitools-journal`。详见[JSON 事务行为](../advanced/transactions#json-事务行为)。

自 v7.0.0 起，JSON 使用异步调度按实际时间周期落盘。`datasource.flushRate` 的单位为秒：正数设置周期，缺省或 `0` 时使用 `10` 秒，负数禁用周期落盘。此时 UltiTools 会在启动时记录一条警告，列出配置的数值和恢复办法：在 `config.yml` 中将周期设为正数，然后重启服务器。正常停服仍尝试最后一次检查点写入；修改该值后需重启。

- 一个数据目录只运行一个服务器进程：两个服务器绝不能同时使用同一个 `plugins` 数据目录。
- 自 v7.14.0 起，框架会[自动保存数据的副本](#data-snapshots)。下面三条适用于你自己做的备份。
- 请在停服后备份，或使用文件系统快照，在同一瞬间记录整个数据目录（例如 ZFS、Btrfs 或 LVM 的快照）。不要在服务器运行时逐个复制文件，连同事务日志一起复制也不行：备份中可能只有半个事务，启动时也不会报告。
- 每份备份都要同时包含 `.ultitools-journal` 目录和各表目录。`cp dir/*` 这类复制会跳过以点开头的目录。
- 恢复时先停服，再用备份替换存放该插件 JSON 数据的整个目录，包括 `.ultitools-journal`。模块是 `plugins/UltiTools/data/<模块名>`，外部插件是 `<插件数据目录>/data`。不要把备份直接覆盖到现有文件上：留下的事务日志会在下次启动时重放，把较新的改动写进恢复的数据。
- 永远不要删除 `.ultitools-journal`，崩溃之后也不要：里面保存着尚未写入表文件的提交。
- 崩溃之后，手工编辑任何 JSON 数据文件之前先启动一次服务器：启动会重放事务日志，并会覆盖你的编辑。
- 断电后发现最新的事务日志记录损坏，通常说明磁盘或其控制器没有遵守落盘请求。该插件的 JSON 数据会保持关闭，直到你把指明的文件移出事务日志目录并重启服务器。在加载时就获取数据操作器的模块会在那次启动时被拒绝加载；只有在加载完成之后才首次请求数据的插件，会在下一次请求时恢复，无需重启。自 v7.10.0 起，含有 `@Unique` 实体的模块或插件会在加载或接入时打开数据，因此会在那次启动时被拒绝。
- 某个实体文件持续无法移动（例如被其他程序一直锁着）会使该插件的每次落盘都无法清空事务日志：记录不断累积，启动恢复变慢，每次失败的落盘都会出现在服务器日志里。
- 在 Windows 上，被其他程序（杀毒软件、索引器、备份工具）短暂占用的事务日志文件移动，最多重试 150 毫秒，之后提交失败。
- id 中含 `<`、`>`、`:`、`"`、`|`、`?` 或 `*` 的 JSON 数据目录无法从 Linux 复制到 Windows：Windows 无法创建这些文件。id 只有大小写不同的数据也无法迁移到 Windows 或默认设置的 macOS 卷：文件会互相冲突。若含这类 id 的事务日志记录到了 Windows 服务器上，启动时该插件的 JSON 数据会保持关闭，错误信息指明该记录：请在写下它的 Linux 服务器上应用它，或把它移出事务日志目录并放弃其中的改动。
- 新 id 在创建时检查，已有文件绝不会被改名，见 [JSON 实体 id](/zh/guide/advanced/transactions#json-实体-id)。普通 UUID 字符串是可移植的 id；小写字母、数字、`-` 和 `_` 仅在该 id 不是 Windows 设备名（`con`、`nul`、`aux`、`prn`、`com1`–`com9`、`lpt1`–`lpt9`）时才安全。不要用玩家名作为实体 id（`Con` 和 `Nul` 都是合法的玩家名）。这些规则会拒绝的已有 id 仍可读取、`update` 和删除，但删除后再插入会被拒绝：请用 `update` 替换。

## 数据快照 {#data-snapshots}

自 v7.14.0 起，UltiTools 会为它存储的数据保存经过核对的副本，服主在文件损坏或更新出错后可以退回。模块和已连接的外部插件都适用，你不需要调用任何方法。

| 种类 | 保存时机 | 保留份数 |
| --- | --- | --- |
| 每日 | 服务器运行期间，距上一份至少 24 小时。启动 5 分钟后进行第一次检查 | 3 |
| 换版本前 | 模块、插件或框架自身的版本改变后，框架打开其数据之前 | 每个模块或插件 2 份 |

副本位于 `plugins/UltiTools/snapshots/`，每份一个目录。`-daily` 目录包含服务器启动以来打开过的全部数据，`-upgrade` 目录只包含一个模块或插件的数据；框架版本改变后，每个模块和插件各有一份。要一起恢复多个模块时，请使用同一份 `-daily`；如果这些模块在同一次启动中都有 `-upgrade`，也可以使用那几份。目录中的 `snapshot.json` 记录时间、版本和每张表的行数，`RESTORE.txt` 写明恢复步骤。如果某个数据文件后来损坏、变空或消失，它最后一份完好的副本会保留得比上表更久。修改 `datasource.type` 后，旧存储中数据的最后一份完好副本会一直保留，直到服主删除它。

### 限制 {#data-snapshots-limits}

- 只保存由 UltiTools 存储的数据，即通过 `DataOperator` 和框架自身服务写入的 SQLite 与 JSON 数据。模块或插件自己写的文件不包含在内，世界、背包和其他插件的数据也不包含。使用 JSON 存储时，插件放在数据表旁边、含有 `.json` 文件的目录也会一起保存。
- 不保存 MySQL 中的数据。版本改变后，日志会给出一条 `mysqldump` 命令，供下次更新前使用。
- 快照约占数据大小的 5 倍，正在保存时为 6 倍。保留得更久的完好副本和改过名的目录另外占用空间。数据超过 1 GB（每日快照按全部数据合计，换版本前按该模块或插件自己的数据计算），或磁盘剩余空间不足数据的两倍时，不保存。
- 恢复需要在停服后按照 `RESTORE.txt` 手动进行。`UltiTools.db` 中是框架自身的数据，例如[欠玩家的物品](./items#owed-items)和[玩家开关](../advanced/player-toggles)的选择，恢复它会使这些内容一起退回。
- 快照与数据在同一块磁盘上，不能代替存放在别处的服务器完整备份。
- 面板的文件管理器无法打开 `plugins/UltiTools/snapshots`，也没有配置可以放开。需要快照时，请直接到服务器上复制。
- 框架退回 7.13.1 再升到 7.14.0，而模块或插件的版本没有变时，打开其数据之前不会再保存一份。每日快照照常保存。

服主可以在框架的 `config.yml` 中设置 `snapshots.enabled: false` 并执行 `/ul reload` 来关闭快照，日志中的 `mysqldump` 命令提示也随之关闭。已有的快照保留。要长期保留某一份，请给它的目录改名。

### 开发者须知 {#data-snapshots-developers}

- 每次发布都要使用不同的版本号。版本号相同而内容不同的 JAR（例如 `-SNAPSHOT` 构建）不会被识别为更新，在服务器运行时替换模块或插件也不会。模块在服务器停止过程中才第一次打开数据时，同样不会保存换版本前的副本。
- 每日快照包含服务器启动以来打开过的数据。当天稍后才首次使用的数据会进入下一份快照。
- 版本改变时，打开数据要等待副本保存完成。数据较大时，更新后的第一次启动可能更慢。使用 JSON 存储时，正在保存你的模块或插件的数据期间，`flush()` 也会等待。
- 不要用自己的连接打开由框架管理的 SQLite 文件。没有使用预写日志的文件不会进入每日快照。
- 快照只在真实服务器上保存，测试包的[进程内测试](../advanced/testing)不会保存。

## 物品存档

自 v7.0.0 起，`ItemStackUtils` 将 Paper 物品字节编码为 Base64 后写入；读取仍接受旧版 Bukkit 对象流，也接受换行的 Base64。保留五个公开方法：`serializeItems`、`deserializeItems`、`serializeItem`、`deserializeItem` 和 `isValidSerialized`。数组读取保留空槽为 `null`；单物品读取返回 `null` 可能是空槽，也可能是读取失败。只读取可信的服务器数据。转换失败时以 `SEVERE` 记录 `Failed to serialize ItemStack array` 或 `Failed to deserialize ItemStack array` 并返回 `null`。自 v7.10.0 起，替换背包之前可用 [`OrThrow` 方法](./items#or-throw)区分数据损坏和没有存过物品。
