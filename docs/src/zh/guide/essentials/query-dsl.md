# 流式查询 DSL

本页介绍自 v7.0.0 起适用的查询 API，概览见 [7.0.0 发布说明](../release-notes/7.0.0)。

`DataOperator#query()` 创建一个可链式调用的查询构建器。

## 基本用法

在模块中，通过 `plugin.getDataOperator(HomeEntity.class)` 获取操作器。实体必须注册在当前模块的数据作用域中。普通 Paper 插件调用 `UltiToolsAPI.connect(this)` 成功后，使用 `UltiToolsAPI.getDataOperator(this, HomeEntity.class)`。实体发现、额外注册和所有权错误见[实体注册](./data-storage#entity-registration)。

```java
DataOperator<HomeEntity> dataOperator = plugin.getDataOperator(HomeEntity.class);

// 查找某个玩家的所有家
List<HomeEntity> homes = dataOperator.query()
    .where("player_id").eq(playerUuid)
    .list();
```

各代码片段独立使用，操作器须与实体类型对应。[完整示例](#完整示例)中的 `HomeEntity` 映射 `player_id` 和 `name`；使用 `world` 的片段假定你已添加该映射。`playerOperator` 是 `DataOperator<PlayerEntity>`，这些片段假定实体映射 `balance_cents` 和 `level`。请使用 `@Column` 中的列名而不是 Java 字段名。自 v7.7.2 起，MySQL、SQLite 和 JSON 遇到未知列都会在调用 `where` 或 `and` 时立即抛出 `DataAccessException`（`ULTI-3007`）。读取和删除都会拒绝 `where("name").list()` 这样的不完整调用链。每次比较都要指定自己的列和非空操作数。

## 条件

### where / and

用 `where(column)` 指定第一个条件的列，用 `and(column)` 指定后续列。两者都只选择下一次比较使用的列；比较调用才添加条件。所有条件必须同时满足，`where` 不会清除已有条件。

```java
// 根据玩家和名称查找特定的家
HomeEntity home = dataOperator.query()
    .where("player_id").eq(playerUuid)
    .and("name").eq("base")
    .first();
```

### 比较运算符

在调用 `where()` 或 `and()` 之后，链接以下运算符之一：

| 运算符 | 说明 | 示例 |
|--------|------|------|
| `eq(value)` | 交给后端的 `WhereCondition`，比较方式为 `EQUAL` | `.where("name").eq("base")` |
| `ne(value)` | 字段值非空，按 Java 相等规则与操作数不相等 | `.where("name").ne("base")` |
| `gt(value)` | 大于 | `.where("level").gt(10)` |
| `lt(value)` | 小于 | `.where("balance_cents").lt(100_000)` |
| `gte(value)` | 大于等于 | `.where("level").gte(5)` |
| `lte(value)` | 小于等于 | `.where("balance_cents").lte(50_000)` |
| `like(pattern)` | 匹配整个非空值的字符串表示（见下文） | `.where("name").like("%base%")` |
| `in(collection)` | 字段值非空，且与集合中的某项匹配（见下文） | `.where("world").in(worlds)` |

操作数应与字段的 Java 类型一致。示例中的 `playerUuid` 是由 `uuid.toString()` 得到的 `String`。自 v7.8.0 起，对 `String` 字段使用 `ne(uuid)` 会排除该 UUID 的文本，`in(List.of(uuid))` 会匹配该文本。此前，前者会保留所有非空字符串，后者一行也匹配不到。用这两个条件删除数据前，请先用 `list()` 核对结果。两者在内存中比较，普通字符串相等判断区分大小写。SQL 中的 `eq` 仍使用数据库的排序规则。

```java
// 查找余额在 100 到 1000 之间的玩家
List<PlayerEntity> players = playerOperator.query()
    .where("balance_cents").gte(10_000)
    .and("balance_cents").lte(100_000)
    .list();

// 查找特定世界中的家
List<String> worlds = Arrays.asList("world", "world_nether");
List<HomeEntity> homes = dataOperator.query()
    .where("world").in(worlds)
    .list();
```

自 v7.7.2 起，`like` 在读取和删除时匹配完整的非空值。`%` 匹配零个或多个字符，`_` 匹配一个字符，两者都可以匹配换行。其他字符（包括反斜杠）都按字面匹配。JSON、SQLite 和 MySQL 只忽略 ASCII 字母的大小写，不受数据库排序规则影响。

自 v7.7.2 起，JSON 文本等值比较会区分 `"007"` 和 `"7"`。需要按数值比较时请使用数值字段。所有条件必须匹配同一存储行，不受实体的相等规则或条件顺序影响。`id` 与 `getById` 使用同一个键，即使实体 ID 是从其他字段计算的。请确保序列化及生命周期回调不会改变派生 ID。

自 v7.8.0 起，ID 参数统一用 `toString()`，声明为 `JSON` 的列沿用原来的绑定方式。对映射为 Java `String` 的非主键文本列使用 `eq`、`ne`、`in` 和范围条件时，有限数值采用 [`Number.toString()` 的文本形式](./data-storage#string-operands)（浮点数的正零和负零都对应 `"0.0"`），枚举采用 Gson 序列化名称。例如，`where("label").in(List.of(7, Mode.OPEN))` 可以匹配 `"7"` 和 `"OPEN"`（假设 Gson 把 `Mode.OPEN` 写为 `"OPEN"`），不会匹配 `"007"`。MySQL 的 `eq` 遵循列的排序规则，内存中的比较区分大小写。调用 `delete()` 前请先用 `list()` 核对结果。

字段为 `null` 时不满足任何范围条件。对数值字段使用范围条件时，标准的有限数值按精确值比较（浮点值按其实际二进制值），而不是统一转成 `double`。内置后端拒绝 `eq(null)` 及以 `NaN`、无穷大为条件值的 `eq`。`eq(null)` 并不表示 `IS NULL`。

## 排序

使用 `orderBy(column)` 升序或 `orderByDesc(column)` 降序。只保留最后一次指定的排序列和方向。升序时 `null` 排在最前，降序时排在最后。

```java
// 按余额降序获取玩家
List<PlayerEntity> richest = playerOperator.query()
    .orderByDesc("balance_cents")
    .list();

// 按等级升序排序
List<PlayerEntity> sorted = playerOperator.query()
    .orderBy("level")
    .list();
```

## 分页

对排序后的结果先应用 `offset(start)`（跳过的行数，默认 `0`），再应用 `limit(count)`（最多返回的行数，默认不限）。负偏移不跳过任何行，负上限表示不限，`limit(0)` 返回空结果。

```java
// 获取第 2 页，每页 10 条
int pageSize = 10;
int page = 2;
List<PlayerEntity> pageResults = playerOperator.query()
    .orderBy("id")
    .limit(pageSize)
    .offset((page - 1) * pageSize)
    .list();
```

内置后端使用默认查询实现。`list()` 把 `eq` 转成 `WhereCondition` 交给 `getAll(...)`；没有 `eq` 就调用无条件的 `getAll()`。MySQL 和 SQLite 在 SQL 中应用这些等值条件，JSON 后端自行匹配。其他条件、排序和截取在取回候选结果后由 DSL 在内存中执行。即使只取一页，也会先读取全部候选行。大表在 MySQL 或 SQLite 上可改用[数据存储](./data-storage)中的 `DataOperator.page(...)`，不要假定 JSON 的无条件分页与 SQL 相同。

## 终端操作

每个查询链必须以终端操作结束：

| 方法 | 返回类型 | 说明 |
|------|----------|------|
| `list()` | `List<T>` | 返回筛选、排序和分页后的结果 |
| `first()` | `T` | 将构建器的上限收窄为最多一行并返回该行，无结果时返回 `null` |
| `exists()` | `boolean` | 无条件时检查 `getAll()` 是否非空；仅有 `eq` 时调用 `exist(...)`。这两条路径忽略分页；含其他条件时使用 `first()` |
| `count()` | `long` | 统计应用偏移量和条数上限后的匹配行数 |
| `delete()` | `int` | 按 ID 逐条删除 `list()` 选出的行；内置后端返回实际删除数 |

```java
// 检查玩家是否有家
boolean hasHomes = dataOperator.query()
    .where("player_id").eq(playerUuid)
    .exists();

// 统计玩家的家数量
long homeCount = dataOperator.query()
    .where("player_id").eq(playerUuid)
    .count();

// 删除特定世界的所有家
int deleted = dataOperator.transaction(() -> dataOperator.query()
        .where("world").eq("old_world")
        .delete());
```

如果需要整次删除一起提交或回滚，请像上例一样显式开启事务。带返回值的 `transaction` 重载声明了 `throws Exception`。

自 v7.8.0 起，没有活动事务时，SQLite 和 MySQL 先在事务外选取并检查全部 ID 一次，此时会调用 `onLoad()`。随后每批最多处理 100 个 ID，v7.7.4 则逐行提交。每批先取得 SQLite 写锁或按 ID 顺序锁定 MySQL 行，再按原查询顺序读取当前值。已被删除的行不会触发 `onDelete()`。

`onDelete()` 在批事务内运行。回调或语句失败时，当前批次及回调通过同一事务管理器写入的数据一起回滚，之前的提交和外部操作仍可能生效。即使回调捕获了加入当前事务的嵌套操作的异常，事务已标记为仅回滚时仍会整批回滚。重试前逐个核对原 ID 是否仍在，提交失败时尤其如此。

请通过同一个存储获取操作器。直接构造的多个操作器若不共享 JDBC 事务管理器，即使用同一个连接池也可能等待连接或锁而超时。显式指定非 JDBC 事务管理器时不会自动分批。JSON 的事务行为保持不变。

构建器有状态，独立查询请重新调用 `query()`。`delete()` 先检查所选行的 ID；若任一 ID 为 `null`，会在删除任何行之前抛出 `DataAccessException`（`ULTI-3007`）。异常原文为 `Query#delete() matched a <entity class> row with a null id, which no delete can address; nothing was deleted.`

自 v7.7.2 起，缺少过滤条件或条件不完整时，`delete()` 会在删除前拒绝调用。每次比较要有各自的 `where(column)` 或 `and(column)`，并使用映射列和非空操作数。排序、限制条数和偏移量不算过滤条件。缺少可选条件时请跳过删除。没有条件的 `list()` 仍返回所有行。如确实需要清空表，先用 `getAll()` 读取一次所有行；任一 ID 为空就停止，否则对检查过的 ID 逐个调用 `delById`。在内置后端上，如果需要原子性，将读取、检查和删除放在同一个 `DataOperator.transaction(...)` 中。

内置后端对按 ID 找到的每个实体调用 `onDelete()`，只统计实际删除的行，写入时不重新检查原查询条件。第三方操作器的默认计数以删除前后的存在性检查估算。

自 v7.8.0 起，在 SQLite 或 MySQL 上，未指定排序且无过滤条件或只有 `eq` 条件时，`count()` 使用 SQL `COUNT(*)`，`first()` 通过 `LIMIT 1` 最多读取一行（设置 `limit(0)` 时为零行）。此前这两个操作都会加载所有候选行。现在 `count()` 不调用 `onLoad()`，`first()` 只对返回的实体调用一次。需要特定的一行时，请显式指定排序。

指定了排序、使用其他过滤条件或使用 JSON 时，`count()` 和 `first()` 仍通过 `list()` 读取。通过 `getAll(...)` 读取时，内置后端会在内存处理前对每个候选实体调用 `onLoad()`。如果需要这些回调，请显式调用 `list()`。仅含 `eq` 条件的 `exists()` 不走这条读取路径。

## 完整示例

下面的模块服务通过查询 DSL 查找、列出、检查和删除家。请将带 `@Table` 的 `HomeEntity` 随所属模块打包。

编译 `HomeServiceImpl` 示例前，请先[配置 Lombok](../quick-start#lombok)。

<<< @/../examples/src/main/java/com/ultikits/docs/query/HomeEntity.java

<<< @/../examples/src/main/java/com/ultikits/docs/query/HomeServiceImpl.java

::: tip 直接使用条件
你也可以直接把 `WhereCondition` 传给 `DataOperator`。注意，后端的比较语义不一定与 DSL 的内存比较相同。
:::
