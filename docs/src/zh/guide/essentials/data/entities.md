# 实体与列

一个实体类对应一张表，一个字段对应一列。本页说明怎么写实体类，以及每种数据该用什么列类型。

<<< @/../examples/src/main/java/com/ultikits/docs/storage/Account.java

这个示例用 [Lombok](../../quick-start#lombok) 生成 `get` 和 `set` 方法。不用 Lombok 就自己写，见[第一个实体](../data-storage#first-entity)。

## 表名 {#table}

`@Table` 的值是表名，在 JSON 存储里是目录名。用小写字母、数字和下划线，开头写模块名或插件名，例如 `my_module_accounts`。不要用 SQL 的保留字，例如 `order`。

发布后不要改表名。UltiTools 会把新名字当成一张新的空表。

## 列 {#column}

`@Column` 的值是列名，可以和字段名不同。查询和 `update(列名, 值, id)` 都要写列名。

没有 `@Column` 的字段，JSON 会保存，SQLite 和 MySQL 不会。要保存的字段都加上 `@Column`，不保存的字段写成 `transient`。

### 列类型 {#column-types}

`type` 是建表时用的 SQL 类型，不写就是 `VARCHAR(255)`。JSON 存储不看它。数字不写 `type` 也能存，但会按文本保存：MySQL 按数值查询时用不到索引，很大的整数还会比较错。

| 要保存的内容 | 字段类型 | `type` |
|---|---|---|
| 短文本、玩家 UUID | `String` | 不写，最多 255 个字符 |
| 长文本 | `String` | `TEXT`，MySQL 上更长时用 `MEDIUMTEXT` |
| 整数 | `int`、`long` | `INT`、`BIGINT` |
| 小数 | `double` | `DOUBLE` |
| 是或否 | `boolean` | `BOOLEAN` |
| 金额 | `long`，单位是分 | `BIGINT` |
| 时间 | `long`，`System.currentTimeMillis()` 的值 | `BIGINT` |
| 列表、集合、嵌套对象 | `List`、`Map`、自己的类 | `TEXT` 或 `MEDIUMTEXT` |
| 物品 | `String`，见[存储物品](../items#存储物品) | `TEXT` 或 `MEDIUMTEXT` |

- 列表和嵌套对象会变成一段 JSON 文本，不能按里面的内容查询。要查询的内容请单独放一列。
- 不要用 `java.util.Date`。它存成文本后会丢掉毫秒和时区。
- 不要用 `FLOAT`。MySQL 上它会丢掉数字，[`modify`](./operations#modify) 也会拒绝这样的表。
- SQLite 上没有写 `type` 的 `double` 只保留 15 位有效数字。

`String` 和 `Integer` 这类字段存入 `null`，读回来就是 `null`，不会变成你在字段上写的初始值。

## 金额 {#money}

金额用 `long` 保存，单位用分，列类型写 `BIGINT`。这样加减都没有误差。`double` 算不准小数：`0.1 + 0.7` 的结果是 `0.7999999999999999`，玩家看到 `0.80`，却付不出 `0.80`。

只在显示和读入时换算：

```java
// 1234 变成 "12.34"
String shown = BigDecimal.valueOf(cents, 2).toPlainString();

// "12.34" 变成 1234，不足一分的金额会抛出异常
long parsed = new BigDecimal("12.34").movePointRight(2).longValueExact();
```

乘法和除法要先想好怎么取整。`cents * 3 / 100` 是 3% 的利息，不足一分的部分舍去。[经济系统](../../advanced/economy)的接口使用 `double`，请在调用它的地方换算。

已经用了 `BigDecimal` 的实体可以保留默认的文本列，值不会变。不过不要用它做查询条件：SQLite 和 MySQL 会按文本比较，查 `10` 找不到 `10.00`。请读出来再用 `compareTo` 比较。

## ID {#id}

`id` 是每行的主键，类型是 `String`，由 `BaseDataEntity` 提供。不要在子类里再声明一个 `id` 字段。

插入时 ID 为空，UltiTools 会填一个随机 UUID。一名玩家只有一行时，把玩家的 UUID 设成 ID，见[选择 ID](./operations#business-key-id)。

ID 不能修改。要把一行复制成另一行，用新对象，或者用 `copyWithoutId()`。后者要求你的实体类实现 `Cloneable`。

## 创建时间和操作人 {#audit}

继承 `AuditableDataEntity<String>`，表里会多出四列：

<<< @/../examples/src/main/java/com/ultikits/docs/data/AuditEntry.java

| 列 | 内容 |
|---|---|
| `created_at`、`created_by` | 插入的时间和操作人 |
| `updated_at`、`updated_by` | 最后一次修改的时间和操作人 |

时间会自动填写。玩家执行你的注解命令时，操作人也会自动填写。在事件监听器和定时任务里，要自己设置操作人：

<<< @/../examples/src/main/java/com/ultikits/docs/storage/AuditLog.java#record

::: warning 一定要在 finally 里清除操作人
操作人记在当前线程上。忘了清除，这个线程后面的写入都会算到这个人头上。
:::

`getAge()` 和 `getTimeSinceUpdate()` 返回距离创建和修改有多久，还没存过的实体返回 `null`。`wasModified()` 表示创建之后有没有改过。

## 读写时运行的方法 {#hooks}

覆写这些方法，可以在读写前后运行自己的代码：

| 方法 | 什么时候运行 | 哪些操作会运行它 |
|---|---|---|
| `onCreate()` | 写入之前 | `insert`、`insertAll`、`insertIfAbsent` |
| `onUpdate()` | 写入之前 | `update(实体)`、`updateAll`、`updateCounted(实体)`、`updateIf`、`modify` |
| `onDelete()` | 删除之前 | `delById`、`deleteById`、`query()...delete()` |
| `onLoad()` | 读出之后 | 所有返回实体的读取，以及 `modify` 每次读取 |

- 最后没有写成，`onCreate()` 和 `onUpdate()` 也可能已经运行过。不要在里面发消息或给物品。
- 只改一列的 `update`、`updateCounted` 和按条件删除的 `del` 不运行这些方法。因此只改一列时，`updated_at` 和 `updated_by` 也不会变。
- `validate()` 不会自动运行。需要检查时，在写入前自己调用。

## 常见的列错误 {#common-mistakes}

UltiTools 打开表时会在日志里提示下面前三种问题，但不会改表。

| 现象 | 原因和改法 |
|---|---|
| 改了实体后，插入报错 | 旧列是 `NOT NULL`，又没有默认值，而新实体已经没有这一列。让服主停服、备份，再按日志里的提示修改旧列 |
| 时间少了毫秒，先后顺序不对 | 字段用了 `Date`。改用 `long` |
| JSON 上有值，SQLite 和 MySQL 上没有 | 字段漏了 `@Column` |
| MySQL 报告值过长或超出范围 | 列太窄。错误会写明表名和列名，见[加宽一列](./upgrades#widen-column) |
