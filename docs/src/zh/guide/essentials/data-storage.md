---
description: "用同一份代码把插件数据存进 SQLite、MySQL 或 JSON：写一个实体类，再用 DataOperator 增删改查。"
---

# 数据存储

模块和外部插件都可以把数据交给 UltiTools 保存。写一个实体类，它的每个对象就是表里的一行，再用 `DataOperator` 增删改查。数据存进 SQLite、MySQL 还是 JSON 由服主决定，你的代码不用改。

## 第一个实体 {#first-entity}

下面的实体保存玩家写的笔记：

<<< @/../examples/src/main/java/com/ultikits/docs/storage/PlayerNote.java

- `@Table` 是表名。开头写上你的模块名或插件名，别人就不容易和你重名。
- `@Column` 是列名。SQLite 和 MySQL 只保存带这个注解的字段。
- 每行都有一个文本 `id`，它来自 `BaseDataEntity`。插入时没有 ID，UltiTools 会填一个随机的 UUID。

这个类负责存取笔记：

<<< @/../examples/src/main/java/com/ultikits/docs/storage/PlayerNoteStore.java

实体怎么写得更完整，见[实体与列](./data/entities)。其他读写方法见[增删改查](./data/operations)。

## 在模块中使用 {#in-a-module}

在 `registerSelf()` 里取得操作器：

<<< @/../examples/src/main/java/com/ultikits/docs/storage/NotesModule.java

第一次取得操作器时，UltiTools 会建好表。不要在模块的构造函数里取，那时模块还没有登记完，会抛出异常。模块重新加载后，也不要继续用旧实例的操作器。

## 在外部插件中使用 {#in-an-external-plugin}

普通的 Paper 插件先连接 UltiTools，再取得操作器：

<<< @/../examples/src/main/java/com/ultikits/docs/storage/NotesPlugin.java

`plugin.yml` 里要写 `depend: [UltiTools]`。连接的细节见[外部插件 API](../advanced/external-plugin-api)。

## 实体注册 {#entity-registration}

你不用手工注册实体。UltiTools 会找出你的 JAR 里所有带 `@Table` 的类，放在哪个包都可以。

有两种情况要多做一步：

- 实体放在另一个库 JAR 里。模块在主类上写 `@UltiToolsModule(additionalEntities = {PlayerNote.class})`，外部插件调用 `UltiToolsAPI.connect(this, PlayerNote.class)`。
- 开发时直接从类目录加载，没有打成 JAR。这时只查找主类所在的包和它的子包，其他包里的实体要用上面的写法补上。

每个实体只属于一个模块或插件。注册或读写别人的实体会得到错误 `ULTI-3010`。需要别人的数据时，请调用对方公开的服务，或使用[模块事件总线](../advanced/module-eventbus)。

## 选择存储 {#choosing-a-backend}

服主在 UltiTools 的 `config.yml` 里设置 `datasource.type`，默认是 `sqlite`。改完要重启，原来的数据不会搬到新的存储里。

![选择存储的判断图。多台服务器要共用数据时选 MySQL。只有一台服务器时，想直接打开文件查看数据选 JSON，否则用默认的 SQLite。](./data/choose-backend.svg)

调试时可以在这些位置找到数据：

| 存储 | 模块的数据 | 外部插件的数据 |
|---|---|---|
| SQLite | `plugins/UltiTools/sqliteDB/<模块名>.db` | `plugins/<插件名>/data.db` |
| JSON | `plugins/UltiTools/data/<模块名>/<表名>/<id>.json` | `plugins/<插件名>/data/<表名>/<id>.json` |
| MySQL | 服主设置的数据库 | 同一个数据库 |

MySQL 里所有模块和插件用同一个数据库，UltiTools 不给表名加前缀。两个插件用了同一个表名，就会读写同一张表，而且不会报错。

设置的存储用不了时，例如连不上 MySQL，UltiTools 不会启动，你的模块也不会加载。服主该怎么处理，见[数据存储运维](../server/data-storage#unavailable-backend)。

你的代码在三种存储上的结果有几处不同，发布前请读[存储后端的差异](./data/backends)。

## 数据快照 {#data-snapshots}

UltiTools 每天保存一份 SQLite 和 JSON 数据的副本，更新模块或插件之前也会保存一份。你不用写代码，但[每次发布都要换版本号](./data/upgrades#before-release)，否则更新前的那一份不会保存。副本放在哪里、怎么恢复，见[数据存储运维](../server/data-storage#data-snapshots)。

## 各页内容 {#pages}

| 页面 | 回答的问题 |
|---|---|
| [实体与列](./data/entities) | 实体类怎么写，金额和时间用什么类型 |
| [增删改查](./data/operations) | 每种读写用哪个方法，怎样不盖掉别人的修改 |
| [条件与查询](./query-dsl) | 怎样筛选、排序、分页 |
| [唯一与索引](./data/unique-and-indexes) | 怎样防止重复的行，怎样让查询变快 |
| [改表结构与升级](./data/upgrades) | 新版本改了字段，旧数据怎么办 |
| [存储后端的差异](./data/backends) | 换一种存储，代码的结果有什么不同 |
| [多台服务器共用数据库](./data/shared-database) | 两台服务器怎样不重复做同一件事 |
| [事务](../advanced/transactions) | 怎样让几次写入一起成功或一起失败 |
| [数据存储运维](../server/data-storage) | 服主怎样配置、备份和恢复 |

## 版本标记 {#version-marks}

标题旁的小标记表示这个功能从哪个版本开始有。模块要在描述文件里写对应的 `api-version`，外部插件要求服务器安装那个版本或更高的 UltiTools。

| 标记 | 模块的 `api-version` 至少写 |
|---|---|
| <Badge type="info" text="7.8+" /> | `780` |
| <Badge type="info" text="7.9+" /> | `790` |
| <Badge type="info" text="7.10+" /> | `71000` |

更高的版本按同样的规律写，例如 7.14 写 `71400`，7.14.1 写 `71401`。

## 旧链接去哪了 {#moved}

本页原来的内容分到了上面几页。打开旧链接会自动转到新位置；没有转过去时，在这里查找。

| 现在的页面 | 原来的标题 |
|---|---|
| 本页 | [后端选择](#choosing-a-backend){#后端选择 .moved-anchor} |
| 实体与列 | [创建实体类](./data/entities){#创建实体类 .moved-anchor}、[BaseDataEntity](./data/entities){#basedataentity .moved-anchor}、[@Table](./data/entities#table){#table .moved-anchor}、[@Table 注解](./data/entities#table){#table-注解 .moved-anchor}、[@Column](./data/entities#column){#column .moved-anchor}、[@Column 注解](./data/entities#column){#column-注解 .moved-anchor}、[金额列](./data/entities#money){#money-columns .moved-anchor}、[AuditableDataEntity](./data/entities#audit){#auditabledataentity .moved-anchor}、[用户上下文管理](./data/entities#audit){#用户上下文管理 .moved-anchor}、[工具方法](./data/entities#audit){#工具方法 .moved-anchor}、[物品存档](./data/entities#column-types){#物品存档 .moved-anchor} |
| 增删改查 | [CRUD 操作](./data/operations){#crud-操作 .moved-anchor}、[DataOperator](./data/operations){#dataoperator .moved-anchor}、[插入](./data/operations#insert){#插入 .moved-anchor}、[选择 ID](./data/operations#business-key-id){#business-key-id .moved-anchor}、[不存在时插入](./data/operations#insert-if-absent){#insert-if-absent .moved-anchor}、[查询](./data/operations#read){#查询 .moved-anchor}、[分批遍历整张表](./data/operations#table-batches){#table-batches .moved-anchor}、[更新](./data/operations#update){#更新 .moved-anchor}、[安全地修改一行](./data/operations#modify){#modify .moved-anchor}、[在事务中使用](./data/operations#modify-in-transaction){#modify-in-transaction .moved-anchor}、[条件更新](./data/operations#conditional-update){#条件更新 .moved-anchor}、[不能存储的数值](./data/operations#non-finite-numbers){#non-finite-numbers .moved-anchor}、[删除](./data/operations#delete){#删除 .moved-anchor}、[事务](./data/operations#modify-in-transaction){#事务 .moved-anchor} |
| 条件与查询 | [WhereCondition](./query-dsl#where-condition){#wherecondition .moved-anchor}、[String 字段的数值与枚举参数](./query-dsl#string-operands){#string-operands .moved-anchor}、[比较方式](./query-dsl#comparison){#比较方式 .moved-anchor}、[null 与非有限条件值](./query-dsl#null-values){#null-与非有限条件值 .moved-anchor}、[getLike](./query-dsl#getlike){#getlike .moved-anchor} |
| 唯一与索引 | [@Index](./data/unique-and-indexes#index){#declared-indexes .moved-anchor}、[@Unique](./data/unique-and-indexes#unique){#unique-constraints .moved-anchor}、[已有的行](./data/unique-and-indexes#existing-rows){#unique-existing-rows .moved-anchor}、[哪些值算相同](./data/unique-and-indexes#same-values){#unique-comparison .moved-anchor}、[限制](./data/unique-and-indexes#unique-limits){#unique-limits .moved-anchor} |
| 改表结构与升级 | [SQL 架构升级](./data/upgrades){#sql-架构升级 .moved-anchor}、[现有余额列](./data/upgrades#change-type){#mysql-balance .moved-anchor}、[迁移到选定的 ID](./data/upgrades#moving-to-chosen-ids){#moving-to-chosen-ids .moved-anchor}、[多个实体类共用一张表](./data/upgrades#shared-tables){#json-shared-tables .moved-anchor}、[快照的开发者须知](./data/upgrades#before-release){#data-snapshots-developers .moved-anchor} |
| 存储后端的差异 | [JSON 存储的取舍](./data/backends#json){#json-存储的取舍 .moved-anchor}、[无法读取的行](./data/backends#unreadable-rows){#unreadable-rows .moved-anchor} |
| 多台服务器共用数据库 | [多台服务器共用一个数据库](./data/shared-database){#several-servers .moved-anchor}、[服务器编号](./data/shared-database#server-id){#服务器编号 .moved-anchor}、[复制的服务器目录](./data/shared-database#copied-server){#复制的服务器目录 .moved-anchor}、[只能由一台服务器执行的工作](./data/shared-database#claim){#只能由一台服务器执行的工作 .moved-anchor}、[执行期间崩溃](./data/shared-database#crash){#执行期间崩溃 .moved-anchor}、[领取没有时间限制](./data/shared-database#no-lease){#领取没有时间限制 .moved-anchor} |
| 数据存储运维 | [后端不可用](../server/data-storage#unavailable-backend){#unavailable-backend .moved-anchor}、[config.yml 无法读取](../server/data-storage#unreadable-config){#unreadable-config .moved-anchor}、[JSON 存储的运维](../server/data-storage#json){#json-存储的运维 .moved-anchor}、[快照的限制](../server/data-storage#snapshot-limits){#data-snapshots-limits .moved-anchor} |
