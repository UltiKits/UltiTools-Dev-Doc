# 代管服主的文件

礼包、菜单、商店这类 YAML 文件，键由服主决定，不适合写成配置类。服主会手工编辑它们，你的编辑界面或命令也要能改。`OperatorFiles` 只改你指定的键，服主写的注释、排版和其他键都保持不变。模块和外部插件都能用。

## 选择方法 {#choosing}

| 文件 | 用什么 |
|---|---|
| 键是固定的，每个键对应一个字段 | [配置类](../config-file) |
| 每个文件的键都一样，文件个数由服主决定 | [一个目录放多个文件](../config-file#directory) |
| 键由服主决定，程序只改其中几个 | `OperatorFiles` |
| 程序自己的数据，服主不编辑 | [数据库](../data-storage) |

不要用 `OperatorFiles` 修改带 `@ConfigEntity` 的文件，那里用[写入设置的方法](./saving)。

## 修改文件 {#edit}

打开编辑界面时读取文件，保存时传入那时的快照，只写要改的键。到保存时才读取，就会盖掉服主在这期间的修改。

<<< @/../examples/src/main/java/com/ultikits/docs/kits/KitFiles.java#edit

键的路径是一个 `List`，每一项是一层。名字里有 `.` 也还是一个键。

| 结果 | 含义 | 怎么办 |
|---|---|---|
| `WRITTEN` | 已经写入 | 更新内存里的数据 |
| `UNCHANGED` | 文件里本来就是这个值 | 和 `WRITTEN` 一样处理 |
| `FILE_CHANGED` | 读取以后文件被改过，没有写入 | 重新读取，再让管理员决定 |
| `REFUSED` | 没有写入，日志里有原因 | 告诉管理员没有保存 |

只有前两种结果出现以后，才更新内存里的数据。它不会创建、删除或改名文件。磁盘出错时抛出 `IOException`。

### 连续修改 <Badge type="info" text="7.10+" /> {#write-and-report}

编辑界面要保存很多次时，用 `writeAndReport`。它返回下一次要用的快照，不用重新读取：

```java
OperatorFiles.WriteReport report =
        OperatorFiles.writeAndReport(snapshot, changes);
snapshot = report.getSnapshot().orElse(snapshot);
```

服主在两次保存之间改了文件，下一次会得到 `FILE_CHANGED`，不会盖掉服主的修改。

结果是 `REFUSED` 时，`report.getRefusal()` 说明原因：

| 原因 | 含义 |
|---|---|
| `UNEDITABLE_CONTENT` | 文件读不了，或这个键不能单独修改。服主要先改好文件 |
| `UNSUPPORTED_TARGET` | 文件是只读的，或是符号链接。可能是服主有意设置的，不要换别的办法写 |
| `UNSUPPORTED_FILE_SYSTEM` | 磁盘不支持[防崩溃写入](#crash-safe)。可以改用 `OperatorFiles` |

后两种只来自 `CrashSafeYamlFiles`。以后可能增加新的原因，遇到不认识的就不要写。

## 保存物品 {#items}

只能写文字、数字、`true`／`false`、列表和映射。`ItemStack` 要先用 `ItemStackUtils.serializeItemsOrThrow` <Badge type="info" text="7.10+" /> 转成文字，读回时用 `deserializeItemsOrThrow`。直接传 `ItemStack` 会抛出 `IllegalArgumentException`，文件不变。

数组里的空位会保留，读回来是 `null`。

## 创建文件 {#create}

<<< @/../examples/src/main/java/com/ultikits/docs/kits/KitFiles.java#create

文件已经存在时，它返回 `FILE_CHANGED`，不覆盖。它和下一节的写入有同样的要求，在 Windows 上不能用。

## 防崩溃写入 {#crash-safe}

`OperatorFiles` 在多数情况下也是先写一个临时文件，再整个替换。替换不了时，它先备份，再直接改写原文件。丢了就没法恢复的文件，可以改用 `CrashSafeYamlFiles`，它从不直接改写原文件。写到一半服务器进程崩溃时，文件要么是旧的，要么是完整的新内容。

`write` 和 `writeAndReport` 的用法与 `OperatorFiles` 相同，代价是条件更严：

- 只支持 Linux、macOS 这类系统的本地磁盘，不支持 Windows 和网络磁盘。
- 文件必须可写，不能是符号链接。
- 每次写入都会换成一个新文件。权限和所有者会保留，ACL、硬链接不会。
- 新建的文件只有运行服务器的用户能读写。
- 不保证操作系统崩溃或断电时的结果，也不能一次写多个文件。

### 留下的临时文件 {#temporary-files}

服务器在写入途中崩溃时，可能留下 `<名称>.ultitools-stage-<32 位字符>.tmp`。框架以后不会使用它，也不会删除它。停下服务器，确认正式的文件没有问题，再删掉它。

## 限制 {#limits}

- 不要让别的程序和服务器同时写同一个文件。
- 路径要由你的代码决定。这些方法不检查文件是否在你的目录里，不要直接使用玩家输入的名字。
- 文件里用了 YAML 锚点或别名时不能修改。
