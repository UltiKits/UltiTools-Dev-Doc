# 条件与查询

读数据时有两种写条件的方式。`query()` 可以一步步加条件，还能排序和分页。`WhereCondition` 直接传给 `getAll`、`exist`、`del` 等方法，全部在数据库里比较。

本页的例子用这个实体，`homes` 是它的 `DataOperator<PlayerHome>`：

<<< @/../examples/src/main/java/com/ultikits/docs/storage/PlayerHome.java

## 基本用法 {#基本用法}

<a id="完整示例"></a>

查找一名玩家的某个家：

<<< @/../examples/src/main/java/com/ultikits/docs/storage/PlayerHomes.java#find

`where` 和 `and` 写的是 `@Column` 里的列名，不是 Java 字段名。写错列名，或者漏写比较（例如 `where("name").list()`），会马上抛出 `DataAccessException`。

每次查询都重新调用 `query()`。同一个查询对象会保留之前加过的条件。

## 查询的执行位置 {#where-it-runs}

`query()` 只把 `eq` 交给数据库，其他条件、排序和分页都在内存里做。

![一次查询的执行过程。数据库只用 eq 条件筛选，5 万行剩下 300 行，全部读进内存。内存里再做其他条件、排序和分页，最后返回 10 行。](./data/query-steps.svg)

所以 `limit(10)` 不等于只读 10 行。没有 `eq` 条件时，整张表都会读出来。JSON 没有数据库，所有行本来就在内存里。表很大时这样做：

- 至少写一个 `eq` 条件，把范围缩小，并给那一列[加索引](./data/unique-and-indexes#index)。
- 大于、小于和包含，可以改用 [`WhereCondition`](#where-condition)，它们在数据库里执行。
- 处理整张表用 [`forEachBatch`](./data/operations#table-batches)。
- 排行榜这类结果，在异步任务里定时算好，再放进缓存。

## 条件 {#条件}

<a id="where-and"></a><a id="比较运算符"></a>

第一个条件用 `where`，后面的用 `and`。所有条件都要满足，没有「或者」。

| 写法 | 含义 | 在哪里比较 |
|---|---|---|
| `eq(值)` | 等于 | 数据库 |
| `ne(值)` | 不等于 | 内存 |
| `gt(值)`、`gte(值)` | 大于、大于等于 | 内存 |
| `lt(值)`、`lte(值)` | 小于、小于等于 | 内存 |
| `in(集合)` | 等于集合里的某一个 | 内存 |
| `like(模式)` | 整个值符合模式，`%` 代表任意多个字符，`_` 代表一个字符 | 内存 |

值的类型要和字段一致，例如 `int` 字段传整数。玩家 UUID 存成 `String` 时，可以传 `UUID`，也可以传它的文本。

## 空值 {#null-values}

列里是 `null` 的行，不满足上面任何一个条件，`ne` 也不例外。

条件的值不能是 `null`、`NaN` 或无穷大，会抛出异常。要找还没填的行，先 `list()`，再在 Java 里筛选。只有 [`updateIf`](./data/operations#conditional-update) 可以用 `null` 表示空列。

## 排序 {#排序}

`orderBy(列名)` 从小到大，`orderByDesc(列名)` 从大到小。空值算最小。

- 只能按一列排序。写了几次，只有最后一次有效。
- 排序的列名写错时，结果不到两行就不会报错，行数多了才抛出异常。测试时至少准备两行数据。

## 分页 {#分页}

`offset` 是跳过几行，`limit` 是最多取几行：

<<< @/../examples/src/main/java/com/ultikits/docs/storage/PlayerHomes.java#page

分页时一定要排序，否则每次的顺序可能不同，翻页会漏掉或重复。排序的列里有相同的值时，这些行之间也会这样。

## 终端操作 {#终端操作}

最后要调用下面的一个方法，查询才会执行：

| 方法 | 返回 |
|---|---|
| `list()` | 所有结果 |
| `first()` | 第一行，没有时返回 `null` |
| `exists()` | 有没有结果 |
| `count()` | 行数 |
| `delete()` | 删掉查到的行，返回实际删除的行数 |

- 没有排序时，`first()` 返回哪一行是不确定的。
- 只有 `eq` 条件，又没有排序时，SQLite 和 MySQL 上的 `first()` 只读一行，`count()` 只让数据库计数，不会运行 `onLoad()`。
- 条件全是 `eq` 或者没有条件时，`exists()` 不看 `offset` 和 `limit`。有别的条件时会看。

### 删除查到的行 {#delete-matches}

<<< @/../examples/src/main/java/com/ultikits/docs/storage/PlayerHomes.java#delete

- SQLite 和 MySQL 每删 100 行提交一次。中途失败，前面删掉的不会回来。要么全删、要么不删时，像上面这样放进事务。
- 它先查出行，再按 ID 删除，删除前不再检查条件。查到之后才被改过的行也会删掉。
- 没有条件会抛出异常。要清空整张表，在事务里用 `getAll()` 读出全部行，再逐行调用 `delById`。
- 删除每一行之前会运行实体的 `onDelete()`。

第一次写删除条件时，先用同样的条件调用 `list()`，看看查到的是不是你想删的行。

## WhereCondition {#where-condition}

`WhereCondition` 在数据库里比较。下面在一个世界里按名字搜索：

<<< @/../examples/src/main/java/com/ultikits/docs/storage/PlayerHomes.java#search

| 写法 | 含义 |
|---|---|
| `WhereCondition.eq(列名, 值)` | 等于 |
| `WhereCondition.gt(列名, 值)` | 大于 |
| `WhereCondition.lt(列名, 值)` | 小于 |
| `WhereCondition.contains(列名, 文本)` | 包含这段文本 |
| `WhereCondition.startsWith(列名, 文本)` | 以这段文本开头 |
| `WhereCondition.endsWith(列名, 文本)` | 以这段文本结尾 |

传入多个条件时，全部都要满足。后三个把 `%` 和 `_` 当成普通字符，所以可以直接放玩家输入的文本。

`WhereCondition` 不能排序。条件是动态拼出来的，先检查它是不是空的，见[查询](./data/operations#read)里的说明。

## 大小写和数字的比较 {#comparison}

同一个条件在不同存储上，结果可能不同：

| 写法 | SQLite | MySQL | JSON |
|---|---|---|---|
| 两种 `eq` 比较文本 | 区分大小写 | 默认不区分大小写和重音 | 区分大小写 |
| `contains`、`startsWith`、`endsWith` | 不区分英文字母的大小写 | 默认不区分大小写和重音 | 区分大小写 |
| `query()` 的 `ne`、`in` | 区分大小写 | 区分大小写 | 区分大小写 |
| `query()` 的 `like` | 不区分英文字母的大小写 | 不区分英文字母的大小写 | 不区分英文字母的大小写 |

要在哪里都一样，就在保存前把文本统一成小写，查询时也传小写。需要显示原来的写法时，另存一列。

比较数字时：

- 字段用数字类型，条件也传数字，不要传 `"10"` 这样的文本。在 MySQL 上，文本 `"10"` 排在 `"2"` 前面。
- 列写上数字的 `type`，例如 `BIGINT`。否则 MySQL 会把它当小数比较，超过 2^53 的整数就不准了。JSON 上的 `WhereCondition` 总是这样。
- SQLite 上比较 `float` 字段，条件也要传 `float`。

### 文本列里的数字和枚举 {#string-operands}

字段是 `String`，条件传数字时，UltiTools 先用 `toString()` 把数字变成文本再比较。`7` 找 `"7"`，`7.0` 找 `"7.0"`，都找不到 `"007"`。很大和很小的小数会变成 `"1.0E15"` 这样的写法。最好直接传文本。

条件传枚举时，比较的是保存用的名字，也就是常量名，或者 `@SerializedName` 里写的名字。

7.8.0 以前写入的行可能用了别的写法，见 [7.8.0 发布说明](../release-notes/7.8.0)。

## getLike {#getlike}

`getLike(列名, 值, LikeType)` 是较早的方法。新代码请用 `contains`、`startsWith` 和 `endsWith`。

::: danger getLike 的列名会直接拼进 SQL
列名只能是写死在代码里的文本。把玩家输入或命令参数当成列名，别人就能改写你的 SQL。
:::

在 SQLite 和 MySQL 上，值里的 `%` 和 `_` 是通配符，传入 `%` 会查出所有非空的行。在 JSON 上它们是普通字符，而且区分大小写，整数会按 `15.0` 这样的文本比较。值和 `LikeType` 都不能传 `null`。
