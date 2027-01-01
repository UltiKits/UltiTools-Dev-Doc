# 用命令修改配置

配置文件属于服主。程序只在有人要求时才写它，例如管理员执行 `/setspawn`。写入时只改那一项，服主写的注释、排版和其他设置都保持原样。模块和外部插件的做法相同。

## 选择方法 {#choosing}

![选择写入方法。不是管理员要求的修改，就不写配置文件，程序的数据存进数据库。改一个或几个设置用 changeAndSave。改映射里的一条时，新增或修改用 putOperatorEntry，删除用 removeOperatorEntry。](./choose-write.svg)

玩家数据、计数、上次运行的时间，这些不是服主的设置，请存进[数据库](../data-storage)。

::: warning 不要先改字段再调用 save()
`save()` 没写成时不抛异常。命令会告诉管理员「已保存」，重启后修改却没了。请用图里的三个方法，没写成它们会抛出异常。
:::

## 修改设置 <Badge type="info" text="7.10+" /> {#change-and-save}

`changeAndSave` 填设置的路径和新值：

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/SpawnCommand.java#set

它先写文件，写好以后才换掉内存里的值。无论抛出什么异常，文件和内存都和调用前一样，不需要撤回。

要同时改几个设置，传入一个 `Map`，键是路径。它们要么全部生效，要么都不变：

```java
config.changeAndSave(Map.of("enabled", true, "max-per-minute", 5));
```

## 修改映射里的一条 <Badge type="info" text="7.10+" /> {#map-entries}

设置是 `Map` 时，一次只写一条。服主手加的其他条目不受影响。下面的命令新增一条自动回复：

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/AutoReplyCommand.java#add

删除用 `removeOperatorEntry`。条目不存在时它什么也不做，也不抛异常，所以先检查：

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/AutoReplyCommand.java#remove

::: danger 不要用 changeAndSave 写整个映射
它会用内存里的映射替换文件里的整个映射。服主手加、还没有重载的条目会全部丢失。
:::

### 条目是否已经存在 {#entry-presence}

`putOperatorEntry` 的最后一个参数规定什么时候才写。它看的是磁盘上的文件，不是内存：

| 参数 | 用在哪里 | 不符合时 |
|---|---|---|
| `MUST_BE_ABSENT` | 新增命令，不会覆盖服主刚手加的同名条目 | 抛出 `ConfigEntryPresenceException` |
| `MUST_BE_PRESENT` | 修改命令，不会把服主刚删掉的条目写回去 | 抛出 `ConfigEntryPresenceException` |
| 不写 | 有没有都写 | 直接写入 |

值为 `null` 的条目（`name: ~`）也算存在。这个异常不写警告日志，要由你的命令告诉管理员。

## 没有保存时 {#failures}

| 异常 | 原因 | 怎么办 |
|---|---|---|
| `ConfigWriteRefusedException` | 框架不肯写，原因见下面 | 把 `getReason()` 显示给管理员 |
| `ConfigEntryPresenceException` | 上一节的条件不成立，它是上一行的子类 | 先捕获它，单独说明 |
| `IOException` | 磁盘出错 | 记录日志，告诉管理员没有保存 |
| `ConfigurationException` | 新值没通过[校验](../../advanced/config-validation) | 先在命令里检查参数 |
| `IllegalArgumentException` | 路径没有声明，或值的类型不对 | 修改代码 |

`getReason()` 只写设置的名称和原因，不含值，可以直接显示。一定要显示它，否则管理员以为已经保存。

常见的拒绝原因有：

- 上次读取文件失败，或启动时没能写入这个文件。修好文件或写入权限，再重载。
- 文件里这一项写错了，正在用默认值，而且它写了 [`USE_DEFAULT`](../../advanced/config-validation#use-default) 或含有 [record](./records)。先改好文件。其他设置写错时，新值会直接盖掉写错的内容。
- 配置类重写了 [`check`](../../advanced/config-validation#check)，而文件在读取之后改过。先重载，再试一次。
- 那一项的写法不能单独修改，例如用了 YAML 锚点，或和别的键写在同一行。服主要把它改成一行一个键。
- 设置里有[读不出来的条目](#unread-entries)。

文件写法的具体要求见[修改配置文件](../../server/configuration#refused)。

## 新值的要求 {#new-values}

- 传入新的对象，不要修改配置里正在用的那个。改列表时先复制一份，改好再传。直接改原来的对象再传进来，会抛出 `IllegalArgumentException`。
- 值要符合字段的类型、校验注解和 [`check`](../../advanced/config-validation#check)。
- 只能在服务器线程上调用。异步命令里要先切回来，见[异步命令](../command/async)。在别的线程上调用会抛出 `IllegalStateException`。
- 写入不会触发 [`@OnConfigChange`](./reloading#hooks)。要更新界面或缓存时，在命令里自己调用。
- 新增和删除会换成一个新的映射对象。每次都从配置读取映射，不要一直留着旧的。

## 读不出来的条目 {#unread-entries}

列表或映射里有一条写错了，例如材料名拼错，或位置所在的世界还没加载。读取时会跳过它并警告，但它还在文件里。为了不删掉它，写入有这些限制：

| 调用 | 结果 |
|---|---|
| `changeAndSave` 或 `saveOperatorChange` 写整个设置 | 拒绝 |
| `putOperatorEntry`、`removeOperatorEntry` 改别的条目 | 正常写入 |
| 替换或删除值读不出来的那一条 | 正常写入 |
| 那一条的内部有一部分读不出来，例如它的列表里有一项写错 | 拒绝 |
| 键读不出来，用 `putOperatorEntry`、`removeOperatorEntry` | 抛出 `IllegalArgumentException` |
| 键读不出来，用 `saveOperatorMapEntry` | 从文件里删除这一条 |

列表里只写了 `-` 的空项也算读不出来，元素类型是 `Object` 或 [`ConfigText`](./types#config-texts) 时除外。

改好文件，或加载那个世界，再重载，就恢复正常。以最近一次读取为准，世界后来加载了也要重载。

## 其他写入方法 {#other-methods}

下面的方法都要你先改字段。没写成时，你还要自己把字段改回去，所以优先用前面的三个方法。

| 方法 | 写什么 | 没写成时 |
|---|---|---|
| `saveOperatorMapEntry(路径, 键…)` | 映射里的一条。多写几个键，可以只写里面一层 | 抛出异常 |
| `saveOperatorChange(路径…)` | 字段现在的值 | 抛出异常 |
| `save()` | 程序改过的全部设置 | 通常只写警告日志 |

`saveOperatorMapEntry` 的第一个参数也可以是 `EntryPresence`。映射里还有映射，而你只想改内层的一个键时，才需要它：

```java
// warps: { home: { price: 5 } }，只写 price
config.getWarps().get("home").put("price", 10);
config.saveOperatorMapEntry("warps", "home", "price");
```

`save()` 和 `saveOperatorChange` 不运行 `check`，写进去的值可能让下次启动失败。

### `save()` 的规则 {#save}

- 只写程序改过的设置，而且文件里那一项必须还是读取时的样子。服主改过或删掉的设置不会被覆盖。
- 某一项没写成时不抛异常，只写一条警告，代码是 `ULTI-5021`。新值留在内存里，重启后丢失。
- 上次读取这个文件失败，或启动时没能写入它时，什么也不写，也不抛异常。自 v7.18.0 起，它会记一条代码为 `ULTI-5012` 的警告，写明文件和改过的设置。每次有新的修改才警告一次，定时保存不会刷屏。
- 自 v7.18.0 起，文件用了 YAML 锚点时，每次有新的修改也会警告，代码是 `ULTI-5021`。
- 不补缺少的键，不改注释。

出现 `ULTI-5012` 以后，修改留在内存里，重启后丢失。修好文件并重载以后：

- 启动时就读不了的文件，以文件里的值为准，这些修改作废。
- 只是后来重载失败，或启动时没能写入，修改会保留，下一次 `save()` 写进文件。服主在文件里改过同一项时，以文件为准。
- 改过的设置不在文件里时，它留在内存里，`save()` 不会写入。

想马上告诉管理员没有保存，用 [`changeAndSave`](#change-and-save) 或 `saveOperator` 开头的方法，它们会抛出异常。

`module.saveConfig(路径, 类型)` 的规则相同，路径填文件的路径。这个文件没有注册过时抛出 `IllegalStateException`。

## 框架自己的写入 {#framework-writes}

没有人要求时，框架只做下面两件事：

- 文件不存在时，用默认值和注释创建它。
- 启动时补上文件里缺少的键，并更新[框架自己写的注释](../config-file#comments)。

关服、卸载和更换模块时都不保存配置。程序改了字段却没有写入，这些修改会丢失，日志里用 `ULTI-5025` 列出它们的名称。框架也不会改正写错的值。
