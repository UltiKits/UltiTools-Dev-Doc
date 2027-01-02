# 改表结构与升级

新版本改了实体类，服主那里的表还是旧的。本页说明 UltiTools 会自动做什么，哪些要你自己处理。

| 改动 | 自动处理吗 | 你要做什么 |
|---|---|---|
| [加一列](#add-column) | 会加列，但旧行没有值 | 决定旧行的值 |
| [加宽一列](#widen-column) | 不会，只在日志里给出语句 | 在更新说明里告诉服主 |
| [换列的类型](#change-type) | 不会 | 加一个新列，再搬数据 |
| [改字段名或枚举名](#rename) | 不会 | 写上旧名字 |
| [改 ID 的写法](#moving-to-chosen-ids) | 不会 | 搬数据 |
| [很老的 SQLite 表里有没有 ID 的行](#rows-without-id) | 大部分会补上 | 看启动日志，处理剩下的行 |
| 删掉一个字段 | SQLite 和 MySQL 保留旧列，JSON 在下次保存这一行时丢掉旧值 | 确认旧值真的不要了 |

改表名等于换成一张新的空表。在 SQLite 和 MySQL 上，改列名等于加一个新列。旧数据都不会跟过来。

## 加一列 {#add-column}

给实体加一个带 `@Column` 的字段，UltiTools 打开旧表时会自动加上这一列。已有的列不会改名、改类型或删除。

旧行在新列里没有值，读出来是：

| 字段 | SQLite、MySQL | JSON |
|---|---|---|
| `int`、`long`、`boolean` 等 | 字段的初始值，没写就是 `0` 或 `false` | 同左 |
| `String`、`Integer` 等 | `null`，不管有没有写初始值 | 字段的初始值，没写就是 `null` |

想让旧行有一个固定的值，在列类型里写默认值，例如 `@Column(value = "level", type = "INT DEFAULT 1")`。再给字段写上同样的初始值，JSON 的结果就一致了。实体类要有无参构造器，初始值才有效。

::: danger 新列不能写 NOT NULL，除非同时写 DEFAULT
旧行没有值可填，加列会失败，表打不开，你的模块也就用不了。
:::

数据库账号要有改表的权限。没有权限时，让服主手工加上这一列。

## 加宽一列 {#widen-column}

例如把 `TEXT` 改成 `LONGTEXT`。UltiTools 不会自己改，因为大表可能锁很久，而且撤不回来。MySQL 上，它打开表时会在日志里给出一条 `ALTER TABLE` 语句。

请在更新说明里写明这件事，让服主停服、备份，再执行日志里的语句。执行前先运行 `SHOW CREATE TABLE`，看看这一列有没有自己的字符集或默认值，有就补进语句里。

SQLite 不检查长度，不用处理。

## 换列的类型 {#change-type}

UltiTools 不会改已有列的类型，只改注解没有效果。加一个新列，把旧值搬过去。下面把以元为单位的 `balance` 换成以分为单位的 `balance_cents`，SQLite 和 MySQL 都能用：

```sql
ALTER TABLE user_data ADD COLUMN balance_cents BIGINT;
UPDATE user_data SET balance_cents = ROUND(balance * 100)
  WHERE balance_cents IS NULL;
```

1. 停服并备份。
2. 在一份副本上执行，抽几名玩家核对余额。
3. 在正式的数据库上执行，然后再换上新版本。

顺序不能反。新版本先运行，玩家的余额会从 `0` 开始算，之后再搬就分不清哪个是对的。

- 旧列是 MySQL 的 `FLOAT` 时，已经丢掉的数字找不回来，要用别的记录核对。
- JSON 没有 SQL 可用。让实体同时保留新旧两个字段，由代码把每一行转换完，下一个版本再删掉旧字段。太早删掉，旧值会在第一次保存时永远消失。

## 改字段名或枚举名 {#rename}

SQLite 和 MySQL 按列名保存，只改 Java 字段名没有影响。JSON 按 Java 字段名保存，所以要写上旧名字：

<<< @/../examples/src/main/java/com/ultikits/docs/storage/Shop.java#renamed

枚举常量改名时，三种存储都要写旧名字。

遇到不认识的枚举名，字段读出来是 `null`。用读到的那个对象保存，原来的名字还会保留。复制成新对象再保存，原来的名字就没了。确实想清空时，调用 `update(列名, null, id)`。

字段、枚举或实体上有 `@JsonAdapter` 时，不认识的枚举名不会保留，请先备份再升级。

## 改 ID 的写法 {#moving-to-chosen-ids}

以前用随机 ID，现在想用玩家的 UUID 作 ID，旧行不会自动改。用新 ID 查不到它们，玩家看起来就像丢了数据。

1. 停掉所有会写这张表的服务器，备份。
2. 在一台没有玩家的服务器上，用旧实体读出所有行。一名玩家有好几行时，决定留哪一行。
3. 新建对象，设好新 ID，复制其他字段，再插入。不要改了已读出对象的 ID 再插入，SQLite 和 MySQL 会拒绝。
4. 核对新行，再删掉旧行，然后换上新版本。

只是想防止重复，可以不改 ID，用 [`@Unique`](./unique-and-indexes#unique)。

## 数据升级步骤 {#upgrade-steps}

自 v7.17.0 起，你可以把搬数据的代码写进新版本，UltiTools 会在启动时运行一次。SQLite、MySQL 和 JSON 都可以用，服主不用执行 SQL。这个接口还在试验阶段。

先留下旧的实体类，只写转换要用的列，并标上 `@DataSteps.Previous`：

```java
@DataSteps.Previous
@Table("my_module_accounts")
public class OldAccount extends BaseDataEntity<String> {
    @Column(value = "balance", type = "DOUBLE")
    private double balance;
    // get 和 set 方法
}
```

再让模块的主类实现 `DataSteps`。外部插件写在调用 `UltiToolsAPI.connect(this)` 的 `JavaPlugin` 上，写法相同：

```java
@UltiToolsModule
public class ShopModule extends UltiToolsPlugin implements DataSteps {
    @Override
    public void declare(Steps steps) {
        steps.convert("balance-to-cents", OldAccount.class, Account.class,
                (old, account) -> {
                    long cents = Math.round(old.getBalance() * 100);
                    account.setBalanceCents(cents);
                    return true; // false 表示这一行不用改。
                });
    }
}
```

UltiTools 对每一行调用一次你的函数。第二个参数是同一行按新实体读出来的样子，只需设置新列。

- 步骤在数据表打开之前运行。你的其他代码看到的都是转换后的数据。
- 每一步是一个事务。中途出错或崩溃，这一步全部撤销，模块不会加载。修好后重启，从这一步继续。
- 每个步骤只成功运行一次，UltiTools 会记住它的名字。新安装没有旧表，直接记为完成。
- 已经发布的步骤、名字和旧实体类要一直保留，只能在后面加新的。玩家可能从很旧的版本直接升级。
- 函数里只改这一行。不要读写别的表，不要发消息，那些不会撤销。ID 也不能改。

### 步骤的规则 {#upgrade-step-rules}

| 情况 | 怎么写 |
|---|---|
| 换列的类型 | 用新的列名，不要沿用旧列名 |
| 同一张表要转换第二次 | 上一步的目标类也标上 `@DataSteps.Previous`，再作为下一步的来源 |
| 某一列是中间的版本才有的 | 在旧实体里用 `Integer` 这类可以为空的类型，并标上 `@DataSteps.OptionalColumn`。没有这一列时读到 `null`。不标的话，缺列会停止加载 |
| 新实体要加 `@Unique` | 步骤的目标类不能有 `@Unique`。把它写在子类上，子类用同一个表名，平时用子类 |
| 表里有数据，但可能一行都不用改 | 在 `convert(...)` 后面加 `.mayChangeNothing()`，否则算失败 |

每个步骤都要遵守这几条：

- JSON 按 Java 字段名或 `@SerializedName` 保存，不按 `@Column` 的名字。所有旧实体类和当前的类都要用同一个保存名，也不要把这个名字给别的列用。
- 目标类确实换了保存名时，要在函数里把值抄过去。自 v7.18.0 起，JSON 里的值等于新字段的初始值（例如 0）时，这一行也能通过。某一行有别的值，新字段却还是初始值时，这一步会停下，什么都不改。按 JSON 比较，所以集合和数组里元素的顺序也算。
- 自 v7.19.0 起，JSON 的字段可以改回以前的名字，例如 `balance` 改成 `money`，再改回 `balance`，两个字段也可以互换名字。这些值都要在函数里抄过去，因为同名的旧值不再算数。来源的类里没有这一列时，用它的保存名加上。有不同的值没有抄时，这一步会停下，什么都不改，并写出列名和两个 JSON 名字。以前旧值可能重新出现，也不报错。
- 想用 `@SerializedName` 保留旧的保存名，要在发布这个步骤之前做。步骤发布以后，已经转换完的服务器把值存在新名字下，再去读旧名字只会得到初始值，也不报错。这时应该改函数，它只在还没转换完的服务器上运行。
- 每一步会给所有行补上目标类里缺少的字段，返回 `false` 的行也一样。这样的行，在 JSON 上填 Java 字段的初始值，在 SQLite 和 MySQL 上是空的；列类型写了 `DEFAULT` 时，是那个默认值。
- 发布过步骤以后，不要改 `plugin.yml` 里的 `name`，也不要把模块改成外部插件，或者反过来。SQLite 和 JSON 的数据按名字分开存放，换了名字就找不到旧数据。MySQL 会拒绝用另一个名字对同一张表重跑同一个步骤，模块或插件不加载。

发布前告诉服主这几件事：

- SQLite 和 JSON 在转换前会自动保存[一份副本](../../server/data-storage#step-backups)。MySQL 不会，要自己先备份。
- 几台服务器共用 MySQL 时，先全部停下，再启动其中一台完成升级。表要用 InnoDB。
- 有步骤要运行的更新必须重启，不能在运行中替换模块。
- JSON 里有读不出来的行时，升级会停下，先修好那个文件。
- SQLite 的表里有[没有 ID 的旧行](#rows-without-id)时，升级也会停下。步骤先检查，轮不到自动补 ID。先用旧版本的模块启动一次，处理好补不上的行，再更新。
- 升级以后不能只换回旧的 JAR，要连同升级前的数据一起恢复，用与旧版本相符的副本里最新的一份。告诉服主旧版本声明了[几个步骤](../../server/data-storage#step-backups)。7.16 和更早的 UltiTools 不会检查这一点。

## 没有 ID 的旧行 {#rows-without-id}

UltiTools 6.2.0 在 SQLite 上插入没有 ID 的对象时，会存下一行没有 ID 的数据。现在启动时会自动补上 ID。补不上的行留着不动，每次启动都会警告：

```text
3 row(s) of table 'wallets' still have no id and were left as they are: ...
```

只有实体重写了 `getId()`，由别的列算出 ID 时，才容易遇到。例如 ID 就是玩家的 UUID，而这名玩家已经有了另一行。没有 ID 的那一行读出来以后，`getId()` 返回的 ID 其实属于另一行。

::: danger 不要用它的 getId() 去改或删
`delById(id)`、`update(列名, 值, id)`、`modify(id, ...)`，还有用新对象调用 `update`，改的都是真正拥有这个 ID 的那一行，而且不会报错。
:::

直接用读出来的对象调用 `update`、`updateIf` 或 `updateAll`，或者用查询删除它，会抛出 `DataAccessException`，什么都不改。表里只要还有这样的行，`forEachBatch` 就会抛出异常，整张表都处理不了。

处理办法：

1. 停服，备份数据库文件。
2. 用 SQLite 工具打开，列出这些行，再和同一名玩家的另一行比较：

   ```sql
   SELECT rowid, * FROM wallets WHERE id IS NULL;
   ```

3. 决定留哪些数据。多余的行按 `rowid` 删掉，条件里保留 `id IS NULL`，这样不会删错：

   ```sql
   DELETE FROM wallets WHERE rowid = 4 AND id IS NULL;
   ```

4. 要把两行合成一行，先改有 ID 的那一行，再删掉没有 ID 的。
5. 启动，确认警告没有了。

也可以在代码里用 `del(WhereCondition...)` 删除，条件要只符合那一行。先在备份上查一遍，确认只查到一行。

MySQL 不接受没有 ID 的行，所以没有这个问题。

## 从旧示例的 audit_log 表升级 {#audit-log-table}

以前的文档里，两个示例实体用了同一个表名 `audit_log`。现在 `AuditEntry`（`action`、`details` 两列）用 `audit_entry`。你照抄过它，并且想用新的表名时，先停服并备份，再看旧表有哪些列：

| 旧表里的列 | 做法 |
|---|---|
| 只有 `action` 和 `details` | `ALTER TABLE audit_log RENAME TO audit_entry` |
| 只有 `message` 和 `timestamp` | 不用改，它属于另一个示例 |
| 两组都有 | 把 `AuditEntry` 的行复制到新的 `audit_entry` 表，核对以后，再按 ID 从旧表删掉 |

JSON 上，把属于 `AuditEntry` 的文件从 `audit_log/` 移到旁边的 `audit_entry/`。

## 一张表只用一个实体类 {#shared-tables}

不要让两个实体类写同一个 `@Table` 名字。只有一种情况避不开：服务器运行时[替换你的模块](#replacing-running-module)，新旧两份代码会同时使用这张表。在 JSON 上：

- 保存一行时，只写自己有的字段，对方独有的字段不变。两边都有的字段，以后写的为准。
- 删掉再插入的行，不会带上对方独有的字段。
- 重启后只剩新的实体类。它第一次保存某一行时，会去掉自己没有的字段。

其他限制见[兼容性说明](https://github.com/UltiKits/UltiTools-Reborn/blob/main/COMPATIBILITY.md)。

### 运行中替换模块 {#replacing-running-module}

`PluginManager#register` 可以在服务器运行时换上模块的新版本。新版本启动以后，旧版本才保存最后的数据，所以它可能盖掉新版本写进相同字段的值。

::: danger 运行中替换模块时不要转换数据
转换好的值可能变回旧值，或者少掉旧版本最后保存的内容。需要转换数据的更新，要停服以后再装。
:::

- 在 JSON 上，一方的事务没有结束时，另一方读写同一张表最多等 5 秒。超过就抛出 `DataAccessException`，数据没有保存。新版本启动时，不要让事务开很久。
- 新版本启动失败时，它已经保存的数据会留下来，旧版本马上就能看到。

用 `/upm` 安装的更新重启后才生效，外部插件要先断开旧的连接，都没有这个问题。

## 发布前检查 {#before-release}

- 换一个新的版本号。UltiTools 看到版本号变了，才会在打开数据前保存一份副本。版本号不变的 `-SNAPSHOT` 构建没有这份副本，运行中替换模块也没有。
- 用一份旧版本留下的真实数据，在 SQLite 和 JSON 上各启动一次，看日志有没有警告。有 MySQL 用户时也要测 MySQL。
- 加了 `@Unique`、加宽了列或换了类型，在更新说明里写明服主要做什么，并提醒先备份。
- 不要用自己的连接打开 UltiTools 管理的 SQLite 文件。
