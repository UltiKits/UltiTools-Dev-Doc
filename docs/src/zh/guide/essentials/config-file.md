# 配置

配置是服主可以修改的设置，存在 YAML 文件里。你写一个 Java 类，每个字段对应文件里的一个键，字段的初始值就是默认值。框架负责创建文件、读取和检查，并支持 `/ul reload`。

## 第一个配置 {#first-config}

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/SpawnConfig.java

服务器启动时，框架自动找到这个类，并创建文件：

```yaml
teleport:
  # Send players to spawn when they join
  on-join: true
  # From 0 (silent) to 1
  sound-volume: 0.5
# Set with /setspawn
location: null
```

在别的类里，把它写进构造函数就能用：

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/SpawnService.java

::: warning 每次用到时再读取
不要把值抄到自己的字段里。重载之后，配置对象里是新值，抄下来的还是旧值。需要提前算好的数据，用 [`@OnConfigChange`](./config/reloading#hooks) 更新。
:::

## 文件位置 {#location}

`@ConfigEntity` 里的路径从下面的目录算起：

| 写法 | 目录 |
|---|---|
| 模块 | `plugins/UltiTools/pluginConfig/<模块名>/` |
| 外部插件 | `plugins/<插件名>/` |

`<模块名>` 是 `plugin.yml` 里的 `name`。路径要以 `.yml` 结尾。没有扩展名的路径表示一个[目录](#directory)。

通常不用自己写 YAML 文件。想带一份写好的，模块可以放在 `src/main/resources/config/` 下，第一次启动时会复制出来，缺少的键再用默认值补上。外部插件要在 `connect(this)` 之前自己调用 `saveResource`。

## 声明设置 {#entries}

`@ConfigEntry` 的参数都可以不写：

| 参数 | 作用 |
|---|---|
| `path` | 键的路径，`.` 表示下一层。不写时用字段名 |
| `comment` | 写在这个键上面的[注释](#comments) |
| `previousComments` | 以前版本用过的注释 |
| `bareNumber` | [没写单位的旧数字](./config/types#bare-numbers)按什么单位算 |
| `previousPaths` | 这个设置[以前的名字](#rename)，自 v7.17.0 起 |

- 服主可以把 `teleport.on-join` 写成两层，也可以写成一行 `teleport.on-join: true`，都能读。同一个设置用两种形式各写一次时，文件会被拒绝。
- 没写值的键（`on-join:`）读成 `null`。基本类型用默认值，`Duration` 和 `ConfigText` 有[自己的规则](./config/types)。
- 字段能用哪些类型，见[设置的类型](./config/types)。限制范围和长度，见[配置校验](../advanced/config-validation)。

### 构造函数 {#constructor}

照例子写一个公开的构造函数，参数是文件路径，原样传给 `super`。框架可能多创建几个临时对象，所以不要在构造函数里注册东西、启动任务或写文件。

也可以用公开的无参构造函数，这时 `super(...)` 里的路径要和注解里的一样。

### 取得配置对象 {#get-config}

首选上面的构造函数注入。拿不到注入的地方，用模块的 `getConfig(SpawnConfig.class)`。

`config.isPresentInFile("location")` 判断上次读取时文件里有没有这个键。它看的是文件，不是字段现在的值。

只能在服务器线程上修改和重载配置。

## 注释 {#comments}

`comment` 写什么，文件里就是什么。要跟着服务器的语言变化，写一个[语言文件](./message/annotation-text)里的键：

```java
@ConfigEntry(path = "teleport.on-join",
        comment = "{config.teleport.on_join}",
        previousComments = {"Send players to spawn when they join"})
private boolean teleportOnJoin = true;
```

```yaml
# src/main/resources/messages/zh.yml
config:
  teleport:
    on_join: "玩家进入服务器时传送到出生点"
```

- 启动和 `/ul reload` 时，框架会更新自己写过的注释。服主改过或自己写的注释不动。
- 你修改了注释的文字时，把旧的文字加进 `previousComments`。这样旧文件里的注释才会更新。
- 直接写文字的 `comment` 只在加入这个键时写一次，以后不更新。

## 改名和删除设置 {#rename-and-remove}

### 改名 {#rename}

自 v7.17.0 起，把旧名字写进 `previousPaths`，服主已经填好的值就不会丢。这个参数还是实验性的，以后可能调整。

```java
@ConfigEntry(path = "teleport.on-join",
        previousPaths = {"join-teleport", "tp-on-join"})
private boolean teleportOnJoin = true;
```

- 最近用过的名字写在前面。文件里有新名字时用新名字，否则用第一个找到的旧名字。
- 下次启动时，框架把值和它上面的注释抄到新名字下。旧的键一直留在文件里，UltiTools 不会删除它。这样退回模块的旧版本时，设置还在。两个键的值不同时，每次启动都有一条警告。不再需要退回时，服主可以自己删掉旧的键。
- 旧名字永远不要给别的设置用，即使以后的版本已经不把它写在 `previousPaths` 里。旧的键还在文件里，新设置会读到旧值。
- 只用于改名。含义、单位或文件变了，就不能用它。
- 新名字可以在旧名字下面，例如把 `spawn` 改成 `spawn.location`。这时框架读取旧的值，但启动时不会移动它，每次启动都有一条警告，直到服主自己改好文件。反过来，把 `spawn.location` 改成 `spawn`，模块不加载。
- record 的组件也能用，名字只能是一层。启动时只读取旧名字，不改文件。你的代码改了某条 record 再保存时，会写成新名字。
- 文件里只有旧名字时，用新名字调用 `isPresentInFile` 也返回 `true`。

::: warning 退回旧版本后又改了旧的键
再次升级前，要把旧键的值抄到新的键。两个键都在时，框架只看新的。
:::

7.17.0 之前没有这个参数。改名后旧键的值不再使用，设置回到默认值。请在发布说明里告诉服主。

### 删除 <Badge type="info" text="7.10+" /> {#removed-keys}

删掉字段以后，旧文件里的键会留着。用 `@RemovedKey` 告诉服主它去了哪里：

```java
@ConfigEntity("config/chat.yml")
@RemovedKey(path = "messages.prefix", now = "messages/<locale>.yml")
@RemovedKey(path = "legacy-mode")
public class ChatConfig extends AbstractConfigEntity {
```

启动时，日志列出文件里没有声明的键，并附上这句说明。值不会自动搬过去，文件也不改。

没有声明的键可能是打错的名字，也可能是你的代码自己在读。框架每个文件最多列 10 个，只在启动时列一次，从不删除它们。

## 一个目录放多个文件 {#directory}

每个传送点、每个礼包一个文件时，路径写成目录：

```java
@ConfigEntity("config/warps")
public class WarpConfig extends AbstractConfigEntity {
    @ConfigEntry(path = "enabled")
    private boolean enabled = true;

    public WarpConfig(String path) {
        super(path);
    }
}
```

```java
List<WarpConfig> warps = module.getConfigs(WarpConfig.class);
WarpConfig spawn =
        module.getConfig("config/warps/spawn.yml", WarpConfig.class);
```

- 只读这个目录里的 `.yml` 文件，不读子目录。目录不存在时，列表是空的。
- 路径里不能有 `.`，否则会被当成一个文件。
- 服主增加或删除文件后，`/ul reload` 会更新列表。每次用到时重新调用 `getConfigs`，不要留着旧的列表。
- 模块随带的文件被删掉后，下次启动会重新出现。请在配置里给服主一个开关，例如上面的 `enabled`。
- 外部插件没有公开的方法取得目录里的对象。

::: warning 不要保存已经删除的文件
文件被删掉并重载之后，你手里的旧对象还在。再保存它，会把文件写回来。
:::

## 注册配置 {#registration}

模块主类带 `@UltiToolsModule` 时，配置类自动注册，见[自动注册](../advanced/auto-register)。外部插件连接时也会自动注册。

关掉自动注册（`config = false`）后，在模块主类里列出它们：

```java
@Override
public List<AbstractConfigEntity> getAllConfigs() {
    return List.of(new SpawnConfig("config/spawn.yml"));
}
```

两种方式不要一起用。自动注册打开时，`getAllConfigs()` 里多出来的配置会让模块不加载。

## 文件读不了 {#unreadable-file}

YAML 写错、不是 UTF-8 或没有读取权限时，启动用默认值继续，日志里有一条 `SEVERE`。文件不会被覆盖。在修好并重载之前，也不能往这个文件写入。重载时遇到同样的错误，继续使用原来的值。

自 v7.18.0 起，`save()` 因为这个原因没能写入修改时，会记一条代码为 `ULTI-5012` 的警告，见 [`save()` 的规则](./config/saving#save)。

服主常问的引号、缩进和恢复默认值，见[修改配置文件](../server/configuration)。你可以把这一页直接发给服主。

## 各页内容 {#pages}

| 要做的事 | 页面 |
|---|---|
| 选字段的类型：时长、文字、声音、列表、位置 | [设置的类型](./config/types) |
| 一条设置里有几个固定的字段 | [用 record 保存一组值](./config/records) |
| 让管理员用命令修改设置 | [用命令修改配置](./config/saving) |
| 重载，并在重载后更新自己的数据 | [重载配置](./config/reloading) |
| 限制范围，检查几个设置之间的关系 | [配置校验](../advanced/config-validation) |
| 保存框架不认识的类 | [自定义配置转换器](../advanced/config-converters) |
| 用一个开关控制命令和监听器 | [功能开关与可选依赖](../advanced/conditional-registration) |
| 编辑礼包、菜单这类服主的文件 | [代管服主的文件](./config/operator-files) |

标题旁的小标记表示这个功能从哪个版本开始有。模块要在描述文件里写对应的 `api-version`，外部插件要求服务器安装那个版本或更高的 UltiTools。

## 旧链接去哪了 {#moved}

本页原来的内容分到了上面几页。打开旧链接会自动转到新位置；没有转过去时，在这里查找。

| 现在的页面 | 原来的标题 |
|---|---|
| 本页 | [创建 YAML 配置文件](#first-config){#创建-yaml-配置文件 .moved-anchor}、[操作配置文件](#first-config){#操作配置文件 .moved-anchor}、[创建配置文件对象](#first-config){#创建配置文件对象 .moved-anchor}、[@ConfigEntity](#location){#configentity .moved-anchor}、[@ConfigEntry](#entries){#configentry .moved-anchor}、[@Getter 和 @Setter](#entries){#getter-和-setter .moved-anchor}、[获取配置文件对象](#get-config){#获取配置文件对象 .moved-anchor}、[注册配置文件](#registration){#注册配置文件 .moved-anchor}、[自动注册](#registration){#自动注册 .moved-anchor}、[手动注册](#registration){#手动注册 .moved-anchor}、[读取器无法读取的排版](#unreadable-file){#读取器无法读取的排版 .moved-anchor} |
| 设置的类型 | [数值字段](./config/types#numbers){#数值字段 .moved-anchor}、[时长（Duration）](./config/types#durations){#durations .moved-anchor}、[不带单位的数字](./config/types#bare-numbers){#bare-numbers .moved-anchor}、[带颜色和占位符的文字（ConfigText）](./config/types#config-texts){#config-texts .moved-anchor}、[枚举与注册表值](./config/types#registry-values){#枚举与注册表值 .moved-anchor}、[集合与 null](./config/types#collections){#集合与-null .moved-anchor}、[保存的位置（Location）](./config/types#saved-locations){#saved-locations .moved-anchor} |
| 配置校验 | [配置校验](../advanced/config-validation){#配置校验 .moved-anchor} |
| 用命令修改配置 | [保存配置文件](./config/saving){#保存配置文件 .moved-anchor}、[写入约定](./config/saving#framework-writes){#写入约定 .moved-anchor}、[save()](./config/saving#save){#save .moved-anchor}、[服主命令](./config/saving#choosing){#服主命令 .moved-anchor}、[先写文件，再改内存](./config/saving#change-and-save){#先写文件-再改内存 .moved-anchor}、[存在性条件](./config/saving#entry-presence){#存在性条件 .moved-anchor}、[无法读取的条目](./config/saving#unread-entries){#unread-entries .moved-anchor}、[被拒绝的写入](./config/saving#failures){#被拒绝的写入 .moved-anchor} |
| 修改配置文件 | [删除的键、被清空的节与留空的设置](../server/configuration#empty-values){#删除的键、被清空的节与留空的设置 .moved-anchor}、[原子替换](../server/configuration#backups){#原子替换 .moved-anchor} |
| 代管服主的文件 | [模块代管的服主文件](./config/operator-files){#模块代管的服主文件 .moved-anchor}、[YAML 中的 ItemStack 持久化](./config/operator-files#items){#itemstack-yaml-round-trip .moved-anchor}、[选择性启用的崩溃安全 YAML 写入](./config/operator-files#crash-safe){#选择性启用的崩溃安全-yaml-写入 .moved-anchor}、[文件系统与元数据要求](./config/operator-files#crash-safe){#文件系统与元数据要求 .moved-anchor}、[发布与中断](./config/operator-files#crash-safe){#发布与中断 .moved-anchor}、[遗留临时文件](./config/operator-files#temporary-files){#遗留临时文件 .moved-anchor}、[已知限制](./config/operator-files#limits){#已知限制 .moved-anchor} |
| 重载配置 | [重载配置文件](./config/reloading){#重载配置文件 .moved-anchor}、[Bean 上的重载钩子](./config/reloading#hooks){#bean-reload-hooks .moved-anchor}、[旧副本与失败消息](./config/reloading#failures){#旧副本与失败消息 .moved-anchor} |
