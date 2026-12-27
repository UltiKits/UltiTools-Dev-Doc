# 事务

本页介绍 UltiTools-API 7.0 的事务。请参阅[发布说明](../release-notes/7.0.0)和[迁移指南](./upgrading-to-7)。使用 6.x 时请参阅[v6.5.0 归档指南](/zh/v6.5.0/guide/advanced/transactions.html)。

MySQL、SQLite 和 JSON 都支持 `DataOperator#transaction(...)` 与 `@Transactional`。事务覆盖同一线程上加入同一插件事务的操作，不覆盖调度到其他线程的工作、其他插件的存储或发送玩家消息等副作用。

下方示例以模块及其已注册的实体为前提。把 `@Table` 类打包到模块自己的 JAR 中，或用 `@UltiToolsModule(additionalEntities = {...})` 声明额外的合格实体。独立 Paper 插件在 `onEnable()` 中调用 `UltiToolsAPI.connect(this)`，再用 `UltiToolsAPI.getDataOperator(this, Entity.class)` 获取操作器。框架也扫描该插件自己 JAR 中的 `@Table` 类；额外的合格实体可用 `UltiToolsAPI.connect(this, Entity.class, ...)` 声明。两个入口都不能访问其他模块的数据。

如果请求者的作用域未注册该实体，而且框架不知道哪个模块拥有它，获取操作器会抛出 `DataAccessException`（`ULTI-3010`，`ENTITY_NOT_OWNED`），通常提示：`Entity <class> is not registered to '<plugin>' -- use the owning module's exposed service or the EventBus instead.` 已知所属模块时，原文为 `Entity <class> belongs to module '<owner>', not '<plugin>' -- use <owner>'s exposed service or the EventBus instead.` 自 v7.1.0 起，归属未知且调用方从类目录加载时，可能收到[实体注册](../essentials/data-storage#entity-registration)中列出的扫描包提示。

`AccountEntity` 以分为单位存储余额。如果你使用过以 `balance` 存储余额的旧版示例，请先[填充 `balance_cents`](/zh/guide/essentials/data-storage#mysql-balance) 再切换。

## 基本用法

### 无返回值事务

使用 `transaction(Runnable)` 执行不需要返回值的操作：

```java
DataOperator<AccountEntity> dataOperator = plugin.getDataOperator(AccountEntity.class);

dataOperator.transaction(() -> {
    AccountEntity from = dataOperator.query()
        .where("player_id").eq(fromPlayer).first();
    AccountEntity to = dataOperator.query()
        .where("player_id").eq(toPlayer).first();

    from.setBalanceCents(from.getBalanceCents() - amountCents);
    to.setBalanceCents(to.getBalanceCents() + amountCents);

    try {
        dataOperator.update(from);
        dataOperator.update(to);
    } catch (IllegalAccessException e) {
        throw new RuntimeException(e);
    }
});
```

回调向外抛出异常时，会回滚它开启的事务，或将它加入的事务标记为仅回滚。在回调内捕获普通操作异常并不等同于让异常向外传播。示例假设金额为正数，两个账户都存在且不是同一个账户；写入的原子性本身不能在所有后端防止并发余额更新被覆盖。

### 带返回值事务

需要返回结果时使用 `transaction(Callable<R>)`：

```java
DataOperator<AccountEntity> dataOperator = plugin.getDataOperator(AccountEntity.class);

try {
    long newBalance = dataOperator.transaction(() -> {
        AccountEntity account = dataOperator.query()
            .where("player_id").eq(playerUuid).first();
        account.setBalanceCents(account.getBalanceCents() + depositCents);
        dataOperator.update(account);
        return account.getBalanceCents();
    });
    player.sendMessage("新余额: " + BigDecimal.valueOf(newBalance, 2));
} catch (Exception e) {
    player.sendMessage("事务失败: " + e.getMessage());
}
```

`Callable<R>` 重载声明 `throws Exception`。如果调用加入了已有事务，拿到结果不等于外层事务已经提交。

### 先读后写 <Badge type="tip" text="v7.10.0" />

自 v7.10.0 起，如果写入的内容取决于同一事务中读到的数据，请使用 `writeTransaction(...)`。它与 `transaction(...)` 一样有两个重载，提交和回滚规则也相同。独立 Paper 插件在 `UltiToolsAPI.getDataOperator(...)` 返回的操作器上调用它。

```java
DataOperator<AccountEntity> dataOperator = plugin.getDataOperator(AccountEntity.class);

boolean paid = dataOperator.writeTransaction(() -> {
    AccountEntity account = dataOperator.getById(accountId);
    if (account == null || account.getBalanceCents() < priceCents) {
        return false;
    }
    account.setBalanceCents(account.getBalanceCents() - priceCents);
    dataOperator.update(account);
    return true;
});
```

在 SQLite 上，普通 `transaction(...)` 读取数据后，如果另一个连接在此期间写入或正持有写锁，它的第一次写入会立即失败，不会等待。如果这次写入是 `modify`，它会返回 `CONTENDED` 而不抛出异常。`writeTransaction(...)` 在回调开始前就取得写锁。

| 后端 | 加锁 | 其他写入者能否改动回调已读取的数据 |
|------|------|------|
| SQLite | 回调开始前取得整个数据库文件的写锁 | 不能 |
| JSON | 第一次读取或写入某张表时锁住该表，与 `transaction(...)` 相同 | 不能 |
| MySQL | 开始时不加锁，等同于普通 `transaction(...)` | 能，其他线程或服务器都可以 |

如果模块可能在 MySQL 上运行，还需要用 `updateIf` 或 [`modify`](../essentials/data-storage#modify-in-transaction) 进行条件写入并检查返回结果。否则，写入可能覆盖读取之后发生的改动。如果结果是 `false` 或 `CONTENDED`，请结束回调，在新的 `writeTransaction(...)` 中完整重做，因为在同一事务中重新读取仍可能得到旧值。如果回调已经写入过数据，请抛出异常来结束回调，使这些写入回滚。

在 SQLite 上，对同一数据库文件的事务外写入和其他 `writeTransaction(...)` 调用都要等到回调结束，超过三秒则失败。已经读取过数据的普通 `transaction(...)` 或 `@Transactional` 方法不会等待，它的第一次写入会立即失败，因此也请改用 `writeTransaction(...)`。

回调应当简短，不要在其中等待其他线程、玩家或网络。`writeTransaction(...)` 自身也可能等待写锁，因此请在工作线程中调用。如果三秒后锁仍被占用，它会抛出 `DataAccessException`（`ULTI-3006`，`TRANSACTION_FAILED`），回调不会执行。

在另一个 `writeTransaction(...)` 中调用时，会加入该事务。在由 `transaction(...)` 或 `@Transactional` 开启的事务中调用时，因为已无法在事务开始时取得写锁，所有后端都会抛出 `IllegalStateException`。请用 `writeTransaction(...)` 开启最外层事务。`@Transactional` 没有对应的设置。

调用 `writeTransaction` 的模块必须声明 `api-version` 至少为 `71000`。连接的外部插件需要服务器安装 UltiTools 7.10.0 或更高版本。

## 批量操作

内置的 JSON、SQLite 和 MySQL `DataOperator` 实现在事务中执行 `insertAll` 和 `updateAll`。接口默认的 `updateAll` 只逐项调用 `update`，不会开启事务。以下示例使用内置操作器。

### insertAll

原子性批量插入多个实体：

```java
DataOperator<HomeEntity> homeOperator = plugin.getDataOperator(HomeEntity.class);
List<HomeEntity> homes = new ArrayList<>();
homes.add(HomeEntity.builder().name("base").playerId(uuid).build());
homes.add(HomeEntity.builder().name("mine").playerId(uuid).build());
homes.add(HomeEntity.builder().name("farm").playerId(uuid).build());

homeOperator.insertAll(homes);
```

JSON 遇到已有 id 时不执行写入。原子性不等于每个输入都新增一行。

### updateAll

原子性批量更新多个实体：

```java
List<AccountEntity> accounts = dataOperator.getAll();
for (AccountEntity account : accounts) {
    long cents = account.getBalanceCents();
    account.setBalanceCents(cents + cents * 5 / 100); // 5% 利息，不足一分的部分舍去
}

dataOperator.updateAll(accounts); // 全部更新或全部不更新
```

`updateAll(List<T>)` 声明 `throws IllegalAccessException`。除非调用方已有活动事务，否则上面的读取发生在批量事务之前。

## 工作原理

| 后端 | 机制 |
|------|------|
| MySQL / SQLite | 在当前线程的事务上绑定一条关闭自动提交的 JDBC 连接。批量语句也使用该事务。 |
| JSON | 写入暂存到提交时。回滚丢弃暂存写入，不改动已提交的数据。 |

回滚本身失败时，服务器会记录失败，不能据此认为写入已经撤销。

### 提交失败时 {#commit-outcome-unknown}

SQLite 或 MySQL 的提交可能在数据库已经应用之后才失败，例如连接在回执到达前断开。框架会丢弃该连接，也不会再次提交，但它无法知道写入是否已经保存。

自 v7.10.0 起，这样的提交会抛出 `CommitOutcomeUnknownException`。它是 `DataAccessException` 的子类，错误码（`ULTI-3006`，`TRANSACTION_FAILED`）和消息（`Failed to commit transaction`）与以前相同，已有的 `catch` 代码照常工作。`transaction(...)`、`writeTransaction(...)`、`@Transactional` 方法、`insertAll`、`updateAll` 和 `Query#delete()` 都可能抛出它。请在事务外面捕获。

不要把它当成“没有写入”：这时退款，可能让玩家拿到两份钱。请重新读取数据再决定，或者让这项操作可以安全地重复执行。做法是在事务开始前选定一个 ID，并在同一个事务中写入一行使用该 ID 的记录：

```java
public void deposit(String paymentId, String accountId, long amount) {
    try {
        payOnce(paymentId, accountId, amount);
    } catch (CommitOutcomeUnknownException e) {
        payOnce(paymentId, accountId, amount); // ID 相同：第一次若已保存，这里什么也不做。
    }
}

private void payOnce(String paymentId, String accountId, long amount) {
    payments.transaction(() -> {
        if (!payments.insertIfAbsent(new Payment(paymentId)).created()) {
            return; // 已经付过。
        }
        ModifyResult credited = accounts.modify(accountId, account -> {
            account.setCash(account.getCash() + amount);
            return true;
        });
        if (credited != ModifyResult.WRITTEN) {
            throw new IllegalStateException("Not credited: " + credited); // 全部回滚。
        }
    });
}
```

第二次也可能失败，例如数据库仍然离线。请保留这个付款 ID，以后用同一个 ID 再试。在 MySQL 上，这样做也比重新读取更安全：服务器可能还在完成那次丢失回执的提交，紧接着的读取会看不到它的写入，而 `insertIfAbsent` 会等待那次提交结束。

这个异常只在一个方向上成立。它表示“结果未知”，但抛出其他异常并不表示“没有写入”：

- 事务外的单条写入也可能在数据库保存该行之后才断开连接。它抛出普通的 `DataAccessException`（`ULTI-3008`）。只有 `insertIfAbsent` 会报告这种情况，结果为 [`UNKNOWN`](/zh/guide/essentials/data-storage#insert-if-absent)。如果需要 `CommitOutcomeUnknownException`，请把写入放进事务。
- JSON 从不抛出它。JSON 提交写不了事务日志记录时，抛出普通的 `DataAccessException`，不保存任何写入。
- 数据库也可能拒绝了提交，什么都没有保存；在 SQLite 上通常是这种情况。这个异常不区分两者。

如果失败的提交属于 `REQUIRES_NEW` 方法，异常只说明内层事务的结果，外层事务仍按自己的规则提交或回滚。`Query#delete()` 分批提交，因此之前的批次已经保存。

使用这个类的模块必须声明 `api-version` 至少为 `71000`。连接的外部插件需要服务器安装 UltiTools 7.10.0 或更高版本。

### JSON 事务行为

JSON 事务能读到自己暂存的写入，其他线程只看到已提交的数据。一次提交会同时发布该插件各张表的改动，但两次独立读取仍可能分别发生在提交前后。

- 第一次写入时锁表，其他写入者要等到事务结束。通过 `DataOperator#transaction(...)` 的任一重载开启事务时，第一次读表也会加锁。加入已有事务的调用沿用该事务的隔离级别。
- 默认 `@Transactional` 的读取不等待表锁。两个调用方可能读到同一个值，然后相互覆盖更新。可用 `updateIf` 检查期望值并处理返回结果，或选用 `REPEATABLE_READ` 或 `SERIALIZABLE`，在首次读表时加锁。
- 写入（包括事务外写入）或需要加锁的读取最多等表锁五秒，事务截止时间更早时则等到该时间。超时抛出 `DataAccessException`，消息以 `JSON write failed with a lock-wait timeout` 开头，读取也是如此。如果等待会形成环，调用立即失败，消息以 `JSON write failed with a deadlock` 开头。框架不会重试。事务内等待锁失败时，该事务会标记为仅回滚，已取得的锁保留到事务结束。
- 在 JSON 上，`REQUIRES_NEW` 与 `NOT_SUPPORTED` 不等待同一线程上被挂起的调用方所持有的锁。如果它们写入外层事务已暂存的同一个键，外层稍后提交时可能覆盖内层写入。独立的 JDBC 事务仍可能与被挂起的调用方争用锁。

有暂存改动的提交先在事务日志（journal）目录 `.ultitools-journal` 中写入记录并强制落盘，再以原子重命名将其标为已提交，最后发布内存中的改动。下次打开数据时先重放已提交的记录。检查点会写入表文件并清理已覆盖的记录。空事务提交不写记录。磁盘 I/O 在提交线程上执行，主线程上的事务应尽量短。

在 Linux 上，如果存储设备遵守落盘请求，完成的提交能抵御断电。Windows 和 macOS 能抵御服务器进程崩溃，但断电或操作系统崩溃可能使最近的提交整笔丢失。若记录已提交但强制目录落盘时发生 I/O 错误，服务器会记录以 `Could not force the directory <directory> to disk` 开头的 `WARNING`；在一次检查点成功完成前，不能保证该提交能抵御断电。

请在停服后备份 JSON 数据，或对整个数据目录使用文件系统快照，并让事务日志目录与表文件保持在一起。服务器运行时逐个复制文件，备份中可能只有半个事务。恢复时请[替换整个目录](/zh/guide/essentials/data-storage#json-存储的运维)，不要只恢复个别文件。不要通过删除事务日志目录来消除告警。模块的事务日志目录为 `plugins/UltiTools/data/<模块名>/.ultitools-journal`，已连接的独立插件为 `<插件数据目录>/data/.ultitools-journal`。已提交的记录损坏时，受影响插件的 JSON 数据保持关闭，错误会指明记录，恢复不会跳过它。只有能接受丢失该记录的改动时，才将其移出事务日志目录。如果模块因打开数据失败而未能加载，移出记录后请重启。参见 [JSON 存储的运维](/zh/guide/essentials/data-storage#json-存储的运维)。

同一插件的一个 `@Table` 值只用于一个实体类。自 v7.12.1 起，映射到同一张 JSON 表的所有类共用行数据、表锁和事务中暂存的改动，但[有一些限制](/zh/guide/essentials/data-storage#json-shared-tables)。在更早的版本中，它们可能使用不同的缓存和锁，上述保证不涵盖通过两个类访问数据的情况。

### JSON 实体 id

每个 JSON 实体存为 `<id>.json`。`insert` 创建新 id 时，若该 id 符合下列任一情况，就抛出指明该 id 的 `DataAccessException`（`ULTI-3007`，`DATA_ENTITY_INVALID`）予以拒绝，事务内外、所有操作系统上都一样：

- 为空串，或含 `/`、`\`、NUL 或其他控制字符（U+0000 至 U+001F、U+007F）；
- 是 `.` 或 `..`，或以点或空格结尾；
- 是 Windows 设备名（`CON`、`PRN`、`AUX`、`NUL`、`COM1` 至 `COM9`、`LPT1` 至 `LPT9`，以及 `COM` 或 `LPT` 后跟上标 `¹`、`²` 或 `³`，不分大小写），无论带不带扩展名：`con.txt` 也会被拒绝，因为检查的是第一个点之前的部分；
- 使文件名 `<id>.json` 的 UTF-8 长度超过 255 字节；
- 指向服务器自身文件系统无法命名的文件，或其路径规则会把它解读为表目录中 `<id>.json` 以外的文件。在 Windows 上即含 `<`、`>`、`:`、`"`、`|`、`?` 或 `*` 的 id，包括以一个字母加冒号开头的 id（如 `c:foo` 或 `p:<uuid>`）：Windows 会把它当作盘符前缀，文件会变成另一个 id 的文件或落到数据目录之外。Linux 文件系统通常接受这些字符。

除最后一条由文件系统自己决定外，其余规则在所有操作系统上都一样。被拒绝的插入不会把事务标记为仅回滚。插入已有 id 不会替换已存条目，也不会触发新文件名检查。已有文件不会因该检查改名或重写，仍可按该 id 读取、更新和删除。删除一个这些规则会拒绝的已有 id 后再插入它（在同一个事务中也一样）算作创建新 id，会被拒绝：要替换这样的条目，请用 `update`。落盘时若遇到文件系统无法命名的 id，会以指明表和 id 的错误失败，且不写入任何东西。启动恢复若在事务日志记录中遇到这样的 id（例如从 Linux 复制到 Windows 的记录），会以指明该记录、表和 id 的错误拒绝打开该插件的 JSON 数据，不改动任何文件，处理方式与损坏的记录相同。

建议使用小写 UUID 字符串。不要仅用字母大小写区分 id：在不区分大小写的文件系统上，它们可能指向同一个文件。

## 完整示例

此服务用 `Callable` 将 `update` 的受检异常交给调用方处理。这里只演示如何把写入放在同一事务中，不是完整的并发余额管理方案。

```java
import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.interfaces.DataOperator;

@Service
public class EconomyService {

    @Autowired
    private UltiToolsPlugin plugin;

    public void transfer(String fromUuid, String toUuid, long amountCents) throws Exception {
        DataOperator<AccountEntity> dataOperator =
            plugin.getDataOperator(AccountEntity.class);

        if (fromUuid.equals(toUuid) || amountCents <= 0) {
            throw new IllegalArgumentException("Invalid transfer");
        }
        dataOperator.transaction(() -> {
            AccountEntity from = dataOperator.query().where("player_id").eq(fromUuid).first();
            AccountEntity to = dataOperator.query().where("player_id").eq(toUuid).first();
            if (from == null || to == null || from.getBalanceCents() < amountCents) {
                throw new IllegalStateException("Missing account or insufficient balance");
            }
            from.setBalanceCents(from.getBalanceCents() - amountCents);
            to.setBalanceCents(to.getBalanceCents() + amountCents);
            dataOperator.update(from);
            dataOperator.update(to);
            return null;
        });
    }
}
```

## 声明式事务 <Badge type="tip" text="自 v6.3.0 起已接线" />

在容器创建的 Bean 上使用 `@Transactional`。两种写法使用插件数据作用域的同一个管理器：MySQL 和 SQLite 使用 `JdbcTransactionManager`，JSON 使用 `JsonTransactionManager`。事务注解适用于正常启用和运行阶段，不适用于早期引导钩子。如果存储无法提供事务管理器，容器会拒绝需要该注解的 Bean，而不会让它在无事务的情况下运行。

### 前置条件

自 v7.7.2 起，如果 `@Transactional` 只写在接口方法上，容器会发出警告。请把注解写在实现方法上，必要时重写接口的默认方法。警告的触发时机见 [IoC 容器](./ioc-container)。

让容器创建 Bean，例如扫描带 `@Service` 或 `@Component` 的类。容器会在注入依赖之前实例化 Byte Buddy 生成的子类。请调用托管实例，而不是自行 `new`；注册已经构造好的实例不会把它变成事务代理。

<<< @/../examples/src/main/java/com/ultikits/docs/transactions/PaymentService.java

### 基本用法

直接在服务方法上添加 `@Transactional` 注解：

<<< @/../examples/src/main/java/com/ultikits/docs/transactions/AccountService.java

新开启的事务在方法正常返回时尝试提交，异常按[回滚规则](#自定义回滚规则)处理。示例会拒绝向同一账户转账，并假设两个账户都存在且付款方余额充足。JSON 默认隔离级别下，并发读后写需要条件更新或读表加锁。

### 注解属性

`@Transactional` 注解接受多个配置选项：

| 属性 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| `propagation` | `Propagation` | `REQUIRED` | 事务传播行为 |
| `isolation` | `Isolation` | `DEFAULT` | 隔离级别 |
| `timeout` | `int` | `-1` | 超时时间（秒），仅正值设置截止时间 |
| `readOnly` | `boolean` | `false` | SQLite 忽略此设置，MySQL 请求只读模式，JSON 拒绝写入 |
| `rollbackFor` | `Class<? extends Throwable>[]` | `{}` | 触发回滚的异常类型 |
| `noRollbackFor` | `Class<? extends Throwable>[]` | `{}` | 不触发回滚的异常类型 |

`@Transactional` 可标注方法或类。对已选中拦截的方法，依次查找方法本身的注解、声明该方法的类或其父类链上的类级注解、被覆写的父类方法上的注解。各处设置不会合并。仅在子类上加类级注解，不会让它覆盖从父类继承且未覆写的方法。

### 传播行为

下列六种模式作用于当前线程和插件。没有 `NESTED` 模式，嵌套调用不是保存点。

| 模式 | 行为 |
|------|------|
| `REQUIRED`（默认） | 加入当前事务，若无事务则创建新事务 |
| `REQUIRES_NEW` | 总是创建新事务，挂起现有事务 |
| `SUPPORTS` | 加入现有事务，若无事务则非事务执行 |
| `NOT_SUPPORTED` | 总是非事务执行，挂起现有事务 |
| `MANDATORY` | 要求存在事务，不存在则抛出 `IllegalStateException` |
| `NEVER` | 禁止在事务内执行，若存在事务则抛出 `IllegalStateException` |

使用 `REQUIRES_NEW` 的例子：

<<< @/../examples/src/main/java/com/ultikits/docs/transactions/AuditService.java

自 v7.7.2 起，SQLite 打开数据库时请求使用预写日志（WAL）。在 WAL 模式下，外层读事务挂起时，独立写入仍可提交。读取方保留原快照，可能需要结束事务后再写入。如果 SQLite 拒绝启用 WAL，警告会列出数据库及其当前日志模式；在回滚日志模式下，挂起的读事务仍可能阻塞独立写入。

SQLite 等待其他线程释放锁时，会以很短的间隔重试，最多 3 秒。自 v7.12.1 起，等待期间间隔不再变长。此机制不保证写入顺序。挂起外层事务时，它仍占用一个连接。`REQUIRES_NEW` 或 `NOT_SUPPORTED` 中的数据库操作可能还需要一个连接。每个库的 10 个连接都被占用时，取连接最多会等 30 秒。有关 WAL 的掉电风险和 `FULL` 设置，参见[数据存储](../essentials/data-storage)。

自 v7.7.2 起，同一线程上的 `REQUIRES_NEW` 或 `NOT_SUPPORTED` 写入如果与被挂起的调用方冲突，会在 SQLite 上立即失败，即使两者访问同一数据库内的不同表。如果审计记录应与业务变更一起提交或回滚，请使用 `REQUIRED`。如果需要独立提交，请等外层事务结束并释放锁后，再调用由容器管理的审计服务。

加入方沿用外层的 `isolation`、`readOnly` 和 `timeout`，但仍使用自己的回滚规则。异常命中这些规则，或嵌套的编程式回调向外抛出异常时，即使调用方捕获异常，事务也会标记为仅回滚。事务不会立即结束，后续写入仍属于它。最外层尝试提交时会回滚并抛出 `UnexpectedRollbackException`。

同一方法还用了 `@ExceptionCatch` 时，事务通知（advice）在外层。如果内层把异常转换成正常返回，外层便不会按该异常触发回滚；但事务已有的仅回滚标记仍然有效。

如果加入方的异常继续传出外层注解方法，仍按外层方法的规则处理。回滚一般会继续抛出原异常。如果外层反而尝试提交已标记的事务，则优先抛出 `UnexpectedRollbackException`，原异常作为被抑制的异常附在其中。需要独立提交或回滚时可用 `REQUIRES_NEW`，但仍需考虑后端的锁行为。

### 隔离级别

JDBC 会把非默认隔离级别传给 `Connection.setTransactionIsolation`；`DEFAULT` 保持连接的隔离级别不变。依赖某个隔离级别前，请确认驱动的支持情况和实际行为。

| 级别 | JSON 行为 |
|------|-----------|
| `DEFAULT`、`READ_UNCOMMITTED`、`READ_COMMITTED` | 读取看见已提交的数据及本事务暂存的改动。第一次写入时锁表。 |
| `REPEATABLE_READ`、`SERIALIZABLE` | 首次读写时锁表，直到事务结束。两者采用相同的表锁行为，不等于数据库范围的 SQL 可串行化。 |

存储类型为 `json` 时，在[替换运行中的模块](/zh/guide/advanced/player-cache#player-data-replacement)期间，如果旧副本在某张表上有未结束的事务，新副本打开或写入这张表会等待该事务，最多五秒。

新开启的编程式 JSON 事务从首次读取起加锁。加入已有事务不会改变其隔离级别。

### 自定义回滚规则

默认情况下，`@Transactional` 遇到 `RuntimeException` 或 `Error` 时回滚，遇到受检异常则不回滚。`rollbackFor` 增加规则，不改变未匹配异常的默认处理。可用它将受检异常纳入规则：

```java
@Transactional(rollbackFor = BusinessException.class)
public void processOrder(Order order) throws BusinessException {
    if (!order.isValid()) {
        throw new BusinessException("订单无效");  // 触发回滚
    }
    // 处理订单...
}
```

使用 `noRollbackFor` 防止特定异常触发回滚：

```java
@Transactional(noRollbackFor = WarningException.class)
public void importData(String source) throws WarningException {
    try {
        // 执行导入...
    } catch (MinorIssueException e) {
        throw new WarningException("非关键问题");
    }
}
```

自 v7.13.0 起，[`Refusal`](./exception-handling#refusals) 按默认规则处理：事务回滚，发送者仍会看到这句话。要保留方法在拒绝之前写入的内容，请声明 `noRollbackFor = Refusal.class`。从 `transaction(...)` 或 `writeTransaction(...)` 的回调中传出的 `Refusal` 总会触发回滚。

如果加入事务的方法抛出 `Refusal`，而外层方法捕获它并继续执行，事务已经标记为仅回滚。最外层提交时会全部回滚，并抛出 `UnexpectedRollbackException`。要在拒绝之后继续，请在加入方上声明 `noRollbackFor = Refusal.class`，或在调用之前先检查条件。

当一个异常**同时**匹配 `rollbackFor` 与 `noRollbackFor` 时，胜出的是继承深度更浅的那条规则所列的
类；深度恰好相同——包括同一个类同时出现在两个数组里——时回滚胜出：

```java
class OrderException extends RuntimeException { }
class ValidationException extends OrderException { }

@Transactional(rollbackFor = ValidationException.class, noRollbackFor = OrderException.class)
public void processOrder(Order order) throws ValidationException {
    if (!order.hasShippingAddress()) {
        throw new ValidationException(); // 回滚：
        // ValidationException 对 rollbackFor 是深度 0（精确）匹配，对 noRollbackFor 是
        // 深度 1 匹配（往上一层到 OrderException）——更浅的匹配胜出。
    }
}
```

### 只读事务

在 SQLite 上，`readOnly = true` 不生效，写入仍可提交。自 v7.7.4 起，UltiTools 跳过 SQLite 不支持的 `Connection.setReadOnly(true)` 调用，开启只读事务时不再记录 `Failed to set read-only mode` 警告。

在 MySQL 上，UltiTools 开启只读事务时仍会调用 `Connection.setReadOnly(true)`。默认的 MySQL 驱动会拒绝只读事务中的写入。使用默认的驱动和连接池设置时，设置只读标志和归还连接时恢复标志各需要一次额外的数据库往返。如果驱动拒绝设置，事务管理器会记录 `Failed to set read-only mode` 警告。

<<< @/../examples/src/main/java/com/ultikits/docs/transactions/PlayerRepository.java

JSON 拒绝写入时抛出 `DataAccessException`：`Write to JSON table '<table>' rejected: the transaction is read-only.` 这次拒绝本身不把事务标记为仅回滚。如果异常传出注解方法或编程式回调，仍按该作用域的规则处理。

### 超时配置

只有正值 `timeout` 才为新事务设置截止时间，例如 `@Transactional(timeout = 30)`。默认值是 `-1`。加入已有事务不会重置时间预算。两种后端都不会打断 Java 代码、网络调用或其他非数据库工作。

自 v7.8.0 起，MySQL 驱动另有独立的 `mysql.socketTimeout`。即使事务还有剩余时间，等待网络读取也可能超时。

- JDBC 给框架操作器发出的语句设置 `setQueryTimeout`，包括批量操作直接发出的语句。语句准备时按剩余整秒数设限，最少一秒。截止时间已过时，语句仍可带一秒的查询超时运行；时间耗尽本身不会将事务标记为仅回滚。
- JSON 数据操作会检查截止时间，表锁等待也受其限制。因截止时间拒绝操作时，抛出消息以 `JSON transaction timeout` 开头的 `DataAccessException`，并标记事务为仅回滚。表锁等待失败用的是上面的锁等待提示。仅到达截止时间不会自动拒绝提交。

### 重要限制

类级 `@Transactional` 也拦截符合条件的 getter 和通过虚方法分派的自身调用。使用默认传播方式且当前没有事务时，在 SQL 后端上即使 getter 只读缓存，也会开启 JDBC 事务，取得连接并调用 `setAutoCommit(false)`。可只给需要事务的方法加注解，或将频繁的缓存读取移至另一个 Bean。

1. `private`、`static`、`final` 方法，以及在 Bean 所在包以外声明的包级可见方法不能被拦截。有事务管理器时，直接标注不合格的方法会被忽略并记录警告，格式为 `AOP annotation ignored on <bean>: <problem> The annotation has no effect; the module still loads.` 类级注解同样跳过不合格的方法。可以覆写的 `protected` 或同包包级可见方法可以拦截。
2. 在托管子类上，调用合格的 `this.transactionalMethod()` 时，虚方法分派会到达生成的覆写方法，无需自注入。直接调用 `super` 或调用自行 `new` 出来的对象不会进入该覆写方法。
3. 若至少有一个方法原本可以被拦截，Java `final` 或 `sealed` Bean 会创建失败。若没有方法可以被拦截，这类限制只会触发警告。无法使用子类代理时，请用已注册实体的操作器开启编程式事务。

## 编程式 vs 声明式

两种写法都可以原子地组织写入，但回滚规则和 JSON 默认读锁行为不同。

### 使用编程式事务（`dataOperator.transaction()`）当：

- 需要对事务边界进行细粒度控制
- 事务跨越多个服务调用
- 在容器创建的 Bean 之外工作
- 希望受检异常传出回调时触发回滚，而不必声明注解规则

### 使用声明式事务（`@Transactional`）当：
- 希望服务层代码更简洁易读
- 单个方法执行所有必须原子化的操作
- 想利用 AOP 处理横切关注点
- 构建包含多个事务方法的服务类

结合两者的例子：

<<< @/../examples/src/main/java/com/ultikits/docs/transactions/ComplexService.java
