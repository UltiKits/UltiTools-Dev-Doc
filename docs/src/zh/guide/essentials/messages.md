# 消息与语言

自 v7.0.0 起，框架在 `com.ultikits.ultitools.text` 包中提供一套文本引擎。消息是用 MiniMessage 编写的 Adventure 组件，每个玩家看到的是自己 Minecraft 客户端语言的版本，文本来自使用点分键的 YAML 语言文件。服主在覆盖文件里修改文本；玩家的语言没有译文时，以及控制台输出，使用后备语言。

::: info 自 v7.0.0 起
本页描述自 v7.0.0 起的框架行为。
:::

## 语言文件

自 v7.14.1 起，语言文件中悬停或点击标签有误时，只有该标签按原文显示，其他格式和参数照常渲染。适用情况包括物品、实体或物品组件名称未知，物品为空气，数量超出 1 至 99，网址无效，或命令含控制字符。每个键每种语言警告一次。框架不检查物品组件的值，值有误仍可能导致消息无法送达。

模块在 JAR 根目录的 `messages/` 下为每种语言放一个 UTF-8 文件，在 Maven 项目中即 `src/main/resources/messages/<语言>.yml`：

```text
src/main/resources/messages/en.yml
src/main/resources/messages/zh.yml
```

每个值是一段 MiniMessage 字符串。键是小写、以点分隔的路径，每段由 `a-z`、`0-9`、`_` 和 `-` 组成。嵌套映射与点分键等价，下面两份文件定义的是同一个键 `home.set.success`：

```yaml
home:
  set:
    success: "<green>已设置家 <home>。</green>"
```

```yaml
home.set.success: "<green>已设置家 <home>。</green>"
```

加载时的规则：

- 只读取 `.yml` 文件。`.yaml` 文件会被跳过并告警。文件名由字母、数字、`_` 或 `-` 加上 `.yml` 组成；`messages/` 的子目录中的文件不作为消息目录加载。
- 文件必须是 UTF-8，允许带 UTF-8 BOM。
- 标量键和值一律按文字读取。不加引号的 `yes`、`no`、`Yes`、`true`、`123`、`null` 和 `~` 保持为文本，不会转换成 YAML 的布尔值、数字或空值。
- 列表和非标量键会被拒绝并告警。嵌套映射只用于给点分路径分组。
- 请使用 `<green>` 等 MiniMessage 标签。`&a` 这类颜色码会原样显示。`§a` 这类旧颜色码会导致 MiniMessage 拒绝整条模板。框架记录一次格式警告，并原样显示文本，连 `<home>` 等参数也不会替换。
- 使用 `zh.yml` 这类只带语言的文件。添加 `zh_CN.yml` 这类地区变体时，同时提供基础文件 `zh.yml`：只有地区文件的语言会在加载时告警，且不会被其他地区或只带语言的请求选中。

## 源语言

源语言是模块自身文本所用的语言，在模块的 `plugin.yml` 中声明：

```yaml
source-language: en
```

省略这个键时，源语言为 `en`。无效的值会记录为 `Module '<name>' has invalid source-language '<value>'; using en`。源语言是查找过程中显示键本身之前最后尝试的消息目录（见[语言选择](#language-selection)），因此请为它提供完整的文件。

## 使用 `Messages`

每个模块有自己的 `Messages` 服务，像其他 Bean 一样注入：

```java
@Service
public class HomeNotices {
    @Autowired
    private Messages messages;

    public void homeSet(Player player, String homeName) {
        messages.send(player, messages.key("home.set.success"), Arg.string("home", homeName));
    }
}
```

注入的实例绑定到模块的命名空间。命名空间是模块 `plugin.yml` 中的名称转为小写，并把 `a-z`、`0-9`、`_`、`.`、`-` 以外的字符替换为 `_`（`MessageKey.namespaceFor`）。框架自己的命名空间是 `ultitools`。

- `messages.key(path)` 返回 `MessageKey` `<namespace>:<path>`。`MessageKey.of(namespace, path)` 与 `MessageKey.parse("namespace:path")` 可为任意命名空间构造键，所有命名空间都可以渲染。
- `Text.of(key, args...)` 是延迟消息：一个键加它的参数，只在知道观看者的语言时才渲染。名称、标题、标签和说明文字这类在投递前就要保存的文本使用它。`Text.plain(string)` 与 `Text.literal(component)` 是固定文本，所有语言下相同。自 v7.13.0 起，服主在配置文件中书写的 [`ConfigText`](#config-text) 也是 `Text`。
- `send(audience, text)` 与 `send(audience, key, args...)` 发送聊天文本，`sendActionBar(audience, text)` 发送动作栏文本。
- `render(text, viewer)` 与 `render(text, locale)` 返回 `Component` 而不发送。两者都有 `(key, viewer 或 locale, args...)` 的简写形式。
- `isDefined(key, locale)` 报告该语言（精确匹配或只看语言部分）是否定义了这个键，不经过后备。

自 v7.3.0 起，模块和通过 `UltiToolsAPI.connect(this)` 连接的外部插件都可以在注入的 `Messages` 上使用下列方法。模块必须在模块描述文件中声明 `api-version` 至少为 `730`。外部插件需要服务器安装 UltiTools 7.3.0 或更高版本，其描述文件仍填写 Paper API 版本。

| 方法 | 结果 |
| --- | --- |
| `text(path, args...)` | 构造延迟渲染的 `Text`，等同于 `Text.of(key(path), args...)`。可在渲染或发送前保存或复用该文本 |
| `sendPath(audience, path, args...)` | 按路径发送聊天文本，等同于 `send(audience, text(path, args...))` |
| `sendActionBar(audience, key, args...)` | 按 `MessageKey` 发送动作栏文本，等同于 `sendActionBar(audience, Text.of(key, args...))` |
| `sendActionBarPath(audience, path, args...)` | 按路径发送动作栏文本，等同于 `sendActionBar(audience, text(path, args...))` |

接受 `path` 的方法与 `key(path)` 一样使用当前 `Messages` 视图的命名空间；传入 `home.set.success`，不要传入 `namespace:home.set.success`。这些发送方法与直接传入 `Text` 的 `send` 和 `sendActionBar` 一样，按各接收者的语言渲染。

自 v7.10.0 起，`plain(text)` 返回可写入日志的 `String`：使用服务器的[后备语言](#language-selection)，不带颜色、装饰以及点击和悬停事件，保留换行。模块（`api-version` 至少为 `71000`）和已连接的外部插件都可以使用：

```java
getLogger().info(messages.plain(messages.text("shop.loaded", Arg.number("count", count))));
```

`Messages` 是线程安全的，可以在任何线程调用。缺少消息目录或键时不会抛出异常。

### 按接收者投递

`send`、`sendActionBar` 和 `forEachRecipient(audience, text, action)` 会展开转发型受众（如服务器受众或一组玩家），并逐一确定接收者的语言和地区。自 v7.8.0 起，同一次调用中，语言和地区设置相同的接收者共用一次渲染的结果。每个接收者仍会触发一次回调，转发型受众本身不会触发回调。调用期间加入的玩家可能被跳过，调用期间退出的玩家仍可能被传给该操作，此时发送不产生任何效果。

### 共享对象

实体名称、文本展示实体、共享 Boss 栏这类所有玩家看到同一份的对象，无法按接收者渲染，它们的文本使用 `messages.shared(text)`：

```java
display.text(messages.shared(Text.of(messages.key("hologram.welcome"))));
```

`language: auto` 时，翻译文本会变成由 Paper 按客户端渲染的可翻译组件，其后备内容是按后备语言渲染的文本。`language` 为具体语言时，文本在服务器端按强制语言渲染。固定文本保持原样。

自 v7.13.0 起，[`ConfigText`](#config-text) 只渲染一次：使用强制语言，`language: auto` 时使用后备语言。其中的数字和时长在这里不跟随每个玩家的语言。要按每个玩家的语言显示，请把文字分别发送给玩家。

## 参数

译文按名称引用参数，例如 `"欢迎，<player>！"`。不支持位置参数。参数名须匹配 `[a-z0-9_-]+`，在同一个 `Text` 内不能重复，并且优先于同名的 MiniMessage 内置标签。

| 工厂方法 | 值 | 译文中可写的格式 |
| --- | --- | --- |
| `Arg.string(name, value)` | `String` | 无，按原样显示 |
| `Arg.number(name, value)` | 不可变的 `Number`，如 `Integer`、`Long`、`Double`、`BigDecimal` | `<n>` 默认数字格式；`<n:'#,##0.00'>` `DecimalFormat` 模式；`<n:'de-DE':'#,##0.00'>` 指定语言；`<n:choice:'…'>` `ChoiceFormat` 模式 |
| `Arg.time(name, value)` | `Instant`、`ZonedDateTime`、`OffsetDateTime`、`LocalDateTime`、`LocalDate`、`LocalTime` | `<t>` 该语言的中等样式；`<t:'d MMMM yyyy'>` `DateTimeFormatter` 模式 |
| `Arg.duration(name, value)` | `Duration`，自 v7.10.0 起 | 无，按渲染语言显示为 `1 天 12 小时 30 分钟` |
| `Arg.text(name, text)` | `Text` | 无，按外层消息的语言渲染 |
| `Arg.component(name, component)` | `ComponentLike` | 无，是 `Arg.text(name, Text.literal(component))` 的简写 |

自 v7.3.0 起，`Arg.of(name, value)` 根据值的类型选择工厂方法：`Text` 对应 `Arg.text`，`ComponentLike` 对应 `Arg.component`，`Number` 对应 `Arg.number`，`TemporalAccessor` 对应 `Arg.time`。它不接受 `null`。其他值通过 `String.valueOf(value)` 调用 `toString()`，作为普通字符串参数显示，MiniMessage 不解析这个结果。

自 v7.10.0 起，`Arg.duration` 从天到秒显示所有不为零的单位。两周显示为 `14 天`，不足一秒的部分舍去，负的时长以 `-` 开头。单位名称取自框架自带的 `text.duration` 消息，提供英文和中文。其他语言按服务器后备语言显示单位名称，除非服主在 `plugins/UltiTools/messages/<语言>.yml` 中补充译文。`Arg.of` 仍把 `Duration` 显示为 ISO 格式，例如 `PT36H`。使用 `Arg.duration` 的模块必须声明 `api-version: 71000`；外部插件要求服务器安装 UltiTools 7.10.0 或更高版本。

请传入不可变值。例如，使用 `Integer` 而不是 `AtomicInteger`，后者的值发生变化时，渲染的数字也会变。`Date` 和 `Calendar` 会转为字符串；如果需要按语言格式化，先转换为 `Instant`。`MessageKey` 同样按 `namespace:path` 原样显示；如果要渲染对应的译文，使用 `Text.of(key)` 封装消息键。

选择模式按数字选取文本，例如 `<n:choice:'0#no items|1#one item|1<<n> items'>`；选中的文本会带着同样的参数按 MiniMessage 解析，因此其中的 `<n>` 输出格式化后的数字。

格式化使用请求的语言，即使消息文本来自后备消息目录。`Instant` 按服务器默认时区显示；带时区或偏移的值按其自身的时区或偏移显示。模式中含有 `:`、`<`、`>` 或引号时要加引号。引擎无法应用的格式不会让渲染抛出异常：该值按默认格式显示，并记录一次警告。自 v7.13.1 起，每个键、参数和语言文件各记录一次，警告中写的是该文件的语言；在更早的版本中，每种请求的语言各记录一次，写的是请求的语言。模板格式错误时同样如此。7.0 没有布尔选择，也没有复数类别。

```java
messages.send(player, messages.key("shop.bought"),
        Arg.number("count", 3),
        Arg.time("when", Instant.now()));
```

```yaml
shop:
  bought: "于 <when> 购买了 <count:'#,##0'> 件物品。"
```

### 来自玩家和服主的文本

玩家输入的文本，例如家的名称、聊天内容或告示牌文字，作为参数传入，通常用 `Arg.string`。其中的 MiniMessage 标签永远不会被解释，家名称里的 `<red>` 会原样显示为这五个字符。不要把这类文本拼接进 MiniMessage 模板。`Text.plain` 与 `Arg.string` 按原样显示字符。

Minecraft 客户端在纯文字里也会解析 `§` 颜色码。`Arg.string` 和 `Text.plain` 会保留这个字符，如果值可能来自文件、数据库或网站，请先删除它。自 v7.13.0 起，用 `with` 或 `orMessage` 传给 [`ConfigText`](#config-text-values) 的值不需要这一步。

自 v7.13.0 起，服主在配置文件中书写的、带颜色和占位符的文字声明为 [`ConfigText`](#config-text)。不需要格式的服主文字，例如服务器名称，请用 `Arg.string` 传入。

### 分页列表 {#chat-pages}

自 v7.10.0 起，`ChatPage` 为聊天栏选取列表的一页，模块和外部插件都可以使用。每一行由你自己的消息输出：

```java
ChatPage<Mail> page = ChatPage.of(mails, 8, number);
int position = page.first();
for (Mail mail : page.entries()) {
    messages.sendPath(sender, "mail.line",
        Arg.number("position", position++), Arg.string("subject", mail.subject()));
}
messages.sendPath(sender, "mail.footer",
    Arg.component("pages", page.turner(target -> "/mail list " + target)));
```

`turner` 输出 `« 2/5 »`。点击箭头会执行上一页或下一页对应的命令，没有对应页时不显示该箭头。页码从 1 开始，超出范围时选取最近的一页。`first()` 是本页第一项在整个列表中的位置。

如果后续命令要处理「刚才列表中的第 2 项」，请把展示过的列表保存在带 [`@PlayerCache`](/zh/guide/advanced/player-cache) 的 `Map<UUID, List<Mail>>` 字段中，并在处理前检查该项是否仍然存在。箱子界面中的列表使用 [`PagedGrid`](/zh/guide/advanced/ui-service)。

### 旧式颜色码和占位符 {#legacy-text}

自 v7.0.0 起，框架只用 MiniMessage 读取自身的文字和你的语言文件。要把 `&aWelcome, &l{PLAYER}&r!` 这样的文字移入语言文件，转换一次并复制输出的那一行：

```java
Component old = LegacyComponentSerializer.legacyAmpersand().deserialize("&aWelcome, &l{PLAYER}&r!");
String line = MiniMessage.miniMessage().serialize(old).replace("{PLAYER}", "<player>");
// <green>Welcome, <bold><player></bold></green>!
```

自 v7.13.0 起，留在配置文件里的文字不需要转换。请把设置声明为 [`ConfigText`](#config-text)，它能读取 `&a` 这类颜色码和 `{player}` 这类占位符。7.12 及更早版本请使用 [7.12.2 文档中的辅助类](https://github.com/UltiKits/UltiTools-Dev-Doc/tree/docs-v7.12.2/examples/src/main/java/com/ultikits/docs/text)。

### 来自 PlaceholderAPI 的文本 {#placeholderapi-text}

本节说明如何读取其他插件的占位符。要把自己的数据提供为占位符，见[占位符](../advanced/placeholders)。

自 v7.10.0 起，`PlaceholderApiText.resolve(viewer, text)` 会替换 `%player_name%` 这类 PlaceholderAPI 占位符。模块和外部插件都可以调用，都不需要自己声明对 PlaceholderAPI 的依赖。外部插件需要声明 `depend: [UltiTools]`，但不必先连接框架。模块作者必须声明 `api-version: 71000`，不是 `710`（见[按 API 级别选择版本](/zh/guide/advanced/module-versioning#按-api-级别选择版本)）。外部插件要求服务器安装 UltiTools 7.10.0 或更高版本。

```java
String rank = PlaceholderApiText.resolve(player, "%vault_rank%");
messages.sendPath(player, "profile.rank", Arg.string("rank", rank));
```

- `viewer` 可以是离线玩家，也可以是 `null`。没有在线玩家时，许多扩展返回空文本，另一些让占位符保持原样。传入 `null` 时，`%player_name%` 和 `%vault_rank%` 都会变成空文本。不要用「结果等于原文」判断是否缺少值。
- 未安装或未启用 PlaceholderAPI 时，原样返回文本。没有扩展处理的占位符保持原样。
- 在服务器线程调用。扩展在调用它的线程上运行，并且可能读取 Bukkit 状态，因此在其他线程调用会抛出 `IllegalStateException`，服务器没有安装 PlaceholderAPI 时也一样。
- 扩展抛出异常时，整段文本原样返回。框架会记录一条带堆栈的警告，整个服务器每分钟最多一条。
- PlaceholderAPI 在所有插件启用之后才加载它自己目录中的扩展。请在显示文本时解析，不要在模块或插件启动期间解析。

返回值不可信，因为许多扩展返回的是玩家自己填写的内容，例如昵称。不要把它当作 MiniMessage 解析，也不要拼接进模板，否则昵称可以加入点击事件。请用 `Arg.string` 传入，在 [`ConfigText`](#config-text-values) 中也一样。需要保留 `&` 颜色代码时，先转换为组件；扩展返回 `§` 代码时改用 `legacySection()`：

```java
Component colored = LegacyComponentSerializer.legacyAmpersand().deserialize(rank);
messages.sendPath(player, "profile.rank", Arg.component("rank", colored));
```

服主在 [`ConfigText`](#config-text) 中写的 PlaceholderAPI 占位符（例如 `%player_name%`）不会被替换。请改为提供你自己的占位符，例如 `{rank}`，并传入解析后的值。

如果由你的代码自行解析 MiniMessage 文本，并由服主在其中选择占位符，让服主写 `<papi:player_name>`，而不是 `%player_name%`，并把每个值作为纯文本插入：

```java
TagResolver papi = TagResolver.resolver("papi", (arguments, context) ->
        Tag.selfClosingInserting(Component.text(PlaceholderApiText.resolve(player,
                "%" + arguments.popOr("placeholder name").value() + "%"))));
Component line = MiniMessage.miniMessage().deserialize(operatorText, papi);
```

不要把玩家输入的文本作为 `text` 参数传入，否则玩家可以读取服务器上的任意占位符。

## 语言选择 {#language-selection}

`plugins/UltiTools/config.yml` 中有两个键控制语言。新装时两者都是 `auto`：

```yaml
language: "auto"
fallback-language: "auto"
```

`language` 决定玩家看到的语言：

- `auto` 跟随每个玩家当前的客户端语言。玩家语言在每次投递时读取，从不缓存，客户端改语言后下一条消息即生效。
- `en`、`zh` 这类具体语言对所有玩家强制生效。`zh-myserver` 这类自定义名称强制使用其官方前缀语言（`zh`）；没有匹配前缀的安全名称使用 `en`。

`fallback-language` 是控制台语言，也是玩家的语言没有译文时使用的语言。控制台、命令方块和其他非玩家受众始终使用它。它按以下顺序确定：

1. 具体的 `fallback-language`（如 `en` 或 `zh`）始终优先，并且不探测时区。
2. `fallback-language` 为 `auto`、空白或缺失时，沿用具体的 `language`，包括自定义名称的官方前缀。因此 `language: en` 加 `fallback-language: auto` 时，即使主机在中国，玩家和控制台也都用英文。
3. 只有 `language` 也为 `auto`、空白或缺失时才按时区规则选择。系统时区 ID `Asia/Shanghai`、`Asia/Urumqi`、`Asia/Hong_Kong`、`Asia/Macau` 以及别名 `PRC`、`Asia/Chongqing`、`Asia/Chungking`、`Asia/Harbin`、`Asia/Kashgar`、`Hongkong`、`Asia/Macao` 选择 `zh`，其他 ID 一律选择 `en`。不看 UTC 偏移：`Asia/Singapore` 和 `Etc/GMT-8` 都选择 `en`。

后备语言在启动时和每次成功的完整 `/ul reload` 时解析，并记录所选语言及原因，例如 `Fallback language: <language> (system time zone <zone>; set fallback-language in config.yml to override)`。无效的值会记录为 `Invalid language locale: <value>` 或 `Invalid fallback-language locale: <value>`。

自 v7.0.0 起，通过消息目录生成的框架日志（例如模块重载完成的日志）使用服务器后备语言。即使命令由玩家执行，完整 `/ul reload` 的汇总也使用后备语言。部分诊断（例如缺少配置注释键的警告）是固定英文。

云主机和容器常用 UTC，因此在那里新装默认使用英文。中文客户端在消息目录有中文译文的地方仍看到中文。想要中文，写 `fallback-language: zh` 并执行完整的 `/ul reload`。

已有的配置文件绝不会被改写。已有具体 `language: zh` 或 `en` 且没有后备键的配置，以该语言作为后备语言。没有 `language` 键的配置按 `auto` 处理，而不是 `zh`，也不会把这个键写回文件。

### 查找顺序

每条消息依次尝试：请求的语言、后备语言、模块的源语言，最后是带命名空间的键本身。每个候选先精确匹配，再只按语言部分匹配，所以 `zh_CN` 也会尝试 `zh`。自 v7.13.1 起，请求的语言、后备语言和源语言都没有的键只记录一次警告；在更早的版本中，每种请求的语言各记录一次。

## 服主覆盖文件 {#operator-overrides}

服主不修改模块 JAR，而是只把要改的键写进与随包文件同名的覆盖文件：

| 文本所属 | 覆盖文件 |
| --- | --- |
| 模块 | `plugins/UltiTools/pluginConfig/<模块名>/messages/<语言>.yml` |
| 框架 | `plugins/UltiTools/messages/<语言>.yml` |

使用新语言名称的覆盖文件会增加一种语言。覆盖文件遵守与随包文件相同的规则（只读 `.yml`、UTF-8、点分键、MiniMessage）。框架只读取这些文件，从不写入。

框架在它们旁边的 `messages/reference/` 中保存随包文件的只读参考副本。副本以下面的文件头开始，并按随包内容重写；修改副本没有任何效果：

```text
# Generated by UltiTools on every startup; edits here have no effect.
# Copy keys to the same-named override file in the parent directory instead.
```

自 v7.4.0 起，模块成功启用后才写入参考副本。如果模块未通过校验或未能启用，UltiTools 不会改动已有副本，也不会创建 `messages/reference/`。外部插件原本就在连接成功后才写入副本。

自 v7.5.0 起，如果写入参考副本时抛出运行时异常，UltiTools 会记录警告。模块保持启用，外部插件保持连接，各自的随包消息目录仍然可用。

## 配置文件中的文字 {#configuration-texts}

作为设置默认值提供的文字，会以某一种语言写进服主的文件，服主更换服务器语言后它不会改变。按文字由谁来写决定放在哪里：

| 文字 | 位置 |
| --- | --- |
| 措辞由你的模块或插件提供：回复、标题、物品名、帮助 | `messages/<语言>.yml`。服主在[覆盖文件](#operator-overrides)中修改。 |
| 只有服主才知道的内容：服务器名称、网站地址、服主自建商店的标题 | 设置项。默认值留空，或使用与语言无关的内容。 |
| 随附的措辞，但服主常会换成对所有人相同的一段文字 | 两处都放：语言文件提供文字，设置项默认为空，填写后优先使用。 |

### 服主书写的文字 {#config-text}

自 v7.13.0 起，保存服主文字的设置请声明为 `ConfigText`。模块必须声明 `api-version: 71300`；外部插件要求服务器安装 UltiTools 7.13.0 或更高版本。

```java
@ConfigEntry(path = "join-message", comment = "You can use {player} and {days}")
private ConfigText joinMessage = ConfigText.of("&aWelcome {player}! Day {days}");
```

发送时给出各占位符的值：

```java
messages.send(player, config.getJoinMessage().with(
        Arg.string("player", player.getName()),
        Arg.number("days", days)));
```

服主就可以这样写：

```yaml
join-message: '&6Welcome back, <bold>{player}</bold>! Day {days}'
```

Steve 看到金色的 `Welcome back, Steve! Day 3`，其中名字为粗体。

`ConfigText` 是一种 `Text`，因此凡是接受 `Text` 的地方都可以使用：聊天栏、动作栏、标题、物品名、菜单和 [`Refusal.of`](./cmd-executor#refusals)。服主写的文字在所有语言下相同，其中的数字、日期和时长跟随观看者的语言。

`with` 会忽略文字中没有用到的值。两个值同名时抛出 `IllegalArgumentException`。`raw()` 返回服主写的原文。列表、映射、引号等文件写法见[配置文件](./config-file#config-texts)。

### 服主可以使用的写法 {#config-text-syntax}

服主可以在同一段文字中使用颜色码、MiniMessage 标签和占位符。在文件中，[整段文字要放在单引号里](./config-file#config-texts)，下表省略了这对引号。下表中 `player` 的值为 `Steve`，`price` 的值为 `12345`：

| 文件中的文字 | 玩家看到的内容 |
| --- | --- |
| `&aHi {player}`、`<green>Hi {player}` 或 `<green>Hi <player>` | 绿色的 `Hi Steve` |
| `&#ff8800News` 或 `&x&f&f&8&8&0&0News` | 该颜色的 `News` |
| `&lNews &6today` | `News` 为粗体，`today` 为金色且不加粗：颜色码会结束前面颜色码的格式 |
| `<bold>News &6today` | 两个词都是粗体，`today` 为金色：颜色码不会结束标签的格式 |
| `<bold>&6at &ceight</bold> then` | `then` 没有颜色也不加粗：一对标签内的颜色码在标签结束时失效 |
| `<price:"#,##0.00"> coins` | `12,345.00 coins` |
| `<{player}> hi` | `<Steve> hi`：不构成已知标签的 `<` 是普通字符 |
| `{plyaer}` | `{plyaer}`：没有对应值的占位符保持原样 |
| `R&<i></i>D` | `R&D`。直接写 `R&D` 时，`&D` 是颜色码。 |
| `\<red>` | `<red>` |

还有以下规则：

- 颜色码是 `&` 或 `§` 加上 `0-9`、`a-f`、`k-o` 或 `r`，不区分大小写。其他 `&` 是普通字符，其他 `§` 会被去掉。`&r` 等同于 `<reset>`，会结束所有颜色和格式，包括标签的颜色和格式。
- 同一种格式的标签互相嵌套时（例如 `<b>` 和 `<!b>`），以最里面的标签为准。
- `{player}` 不区分大小写。内置标签优先于同名的占位符，因此 `{gold}` 显示你的值，`<gold>` 则是颜色。在语言文件中，参数优先。
- `&` 颜色码和 `{player}` 在标签内部不起作用。在悬停文字和数字的 `choice` 中，请使用标签和 `<player>`：`<hover:show_text:"<red><player> is online">`、`<count:choice:"0#nothing|1#one item|1<<count> items">`。点击事件的命令或网址不支持占位符。
- 不支持的标签按普通文字显示，包括 `<selector>`、`<nbt>`、`<score>`、显示文字以外内容的悬停事件、打开文件的点击事件，以及网址不是 `http` 或 `https` 的点击事件。网址没有写协议时会补上 `https://`。
- 末尾的一个换行会被去掉。
- 无法按这些规则显示的文字（例如标签嵌套过深）按原文显示，并在服务器日志中记录一条警告。

### 来自玩家的值 {#config-text-values}

玩家能够控制的内容一律用 `Arg.string` 传入，值会按原样显示。`with` 和 `orMessage` 会去掉值里的 `§` 及其后的颜色字母，`orMessage` 改为显示语言文件中的消息时也一样。

| `&a{player}` 中 `{player}` 的值 | 玩家看到的内容 |
| --- | --- |
| `&cAdmin` | 绿色的 `&cAdmin` |
| `<red>Admin` | 绿色的 `<red>Admin` |
| `{price}` | 绿色的 `{price}`，即使这次调用也提供了 `price` 的值 |
| `§cAdmin` | 绿色的 `Admin` |

不要自行把值拼进文字：

```java
// 错误：输入为 "&cAdmin" 时，消息显示红色的 "Admin"。
ConfigText.of(config.getChatFormat().raw().replace("{text}", typed));

// 正确：消息按输入的原样显示 "&cAdmin"。
config.getChatFormat().with(Arg.string("text", typed));
```

[`PlaceholderApiText.resolve`](#placeholderapi-text) 的结果同样如此，因为其中可能含有玩家自己填写的文字。`Arg.component` 和 `Arg.text` 会保留传入内容的颜色和事件，因此只用于你自己的文字。

### 留空的文字 {#config-text-empty}

没有值的键（`join-message:`）是空文字，不是 `null`。使用 `orMessage` 时，空白的文字会换成语言文件中的消息，按观看者的语言显示，并使用同样的值：

```java
messages.send(player, config.getJoinMessage().orMessage(messages.key("join.welcome"),
        Arg.string("player", player.getName()),
        Arg.number("days", days)));
```

没有[自带语言文件](#external-plugin-messages)的外部插件不要在这里使用 `messages.key`，因为得到的键属于框架。请把真实的文字写成设置的默认值，并且只使用 `with`。

`with` 会把空白的文字作为空消息发送。如果希望留空时不发送，请先判断：

```java
if (!config.getJoinMessage().raw().isBlank()) {
    messages.send(player, config.getJoinMessage().with(Arg.string("player", player.getName())));
}
```

### 迁移已有的默认文字

1. 把旧默认文字加入 `messages/en.yml` 和你提供的其他语言文件，并[转换为 MiniMessage](#legacy-text)。
2. 收集这项设置发布过的全部默认值，包括所有版本和所有语言。列表类设置按整个列表比较。
3. 把设置的默认值改为空文字。新文件得到空值，已有文件保留原内容。
4. 读取设置时，把空值和每一个旧默认值都视为「使用语言文件」。其他内容都是服主自己写的文字。

自 v7.13.0 起，用 `ConfigText` 只需少量代码。7.12 及更早版本请使用 [7.12.2 文档中的辅助类](https://github.com/UltiKits/UltiTools-Dev-Doc/tree/docs-v7.12.2/examples/src/main/java/com/ultikits/docs/text)。

```java
@ConfigEntry(path = "join-message", comment = "Own text for all languages; '' uses join.welcome from the message files")
private ConfigText joinMessage = ConfigText.of("");
```

```java
// 这项设置发布过的全部默认值，包括所有语言。
private static final Set<String> SHIPPED = Set.of(
        "&aWelcome, {PLAYER}!",
        "&a欢迎，{PLAYER}！");

public Text welcome(Player player) {
    ConfigText text = config.getJoinMessage();
    Arg name = Arg.string("player", player.getName());
    return SHIPPED.contains(text.raw())
            ? messages.text("join.welcome", name)
            : text.orMessage(messages.key("join.welcome"), name);
}
```

使用这段代码，更新后未改动的默认文字会跟随玩家的语言，改过的文字继续对所有语言生效。服主的文件不会被写入。不要替服主清空设置或创建覆盖文件：只要漏掉一个旧默认值，就会删除别人写的文字。

如果服主希望所有人都看到与旧默认值完全相同的文字，代码无法把它与从未改动过的情况区分开。在发布说明中写明这一点。服主可以把文字写进每种语言的覆盖文件。

通过 `UltiToolsAPI.connect(this)` 连接的外部插件，只要 JAR 中带有自己的 `messages/` 文件，也可以使用同样的代码。

## 重载 {#reloading}

自 v7.0.0 起，完整的 `/ul reload` 会重读框架自己的覆盖文件 `plugins/UltiTools/messages/<语言>.yml`，并重载各模块。自 v7.2.0 起，随后还会重载已连接的外部插件。`/ul reload <名称>` 重载指定模块或外部插件的消息，不重载框架的消息。

重载消息时，框架读取覆盖文件，也会从磁盘上的模块或外部插件 JAR 重读随包消息目录。如果运行中的模块或插件 JAR 被替换或删除，重载可能读到另一版本的消息，或读不到随包消息，但不会重载类。请先停服，再替换或删除 JAR。

| 改动 | 生效时机 |
| --- | --- |
| `config.yml` 中的 `language` 或 `fallback-language` | 成功的完整 `/ul reload`，或重启 |
| 模块覆盖文件 | 重载该模块（`/ul reload <模块名>`）、完整的 `/ul reload`，或重启 |
| 外部插件覆盖文件 | `/ul reload <名称>`、完整的 `/ul reload` 或 `UltiToolsAPI.reload(this)`（v7.2.0 起）；也可在连接后调用 `UltiToolsAPI.reloadMessages(this)`，或重启 |
| 框架覆盖文件 | 完整的 `/ul reload`，或重启 |
| 玩家的客户端语言 | 下一条消息 |

自 v7.0.0 起，如果覆盖文件无法解析为 YAML 消息目录，框架会记录一条警告，注明文件名；解析器若提供错误位置，警告也会包含该位置。重载会跳过该文件并继续，有随包文本时恢复随包文本，不沿用上一次有效的覆盖。删除覆盖文件后，下一次重载也会按同样的方式回退。

自 v7.5.0 起，启动时先记录选定的后备语言，再报告框架自带消息目录和覆盖文件的问题。无法解析的覆盖文件不会替换随包文本。自 v7.6.0 起，如果消息目录载入后依赖初始化失败，框架仍会先记录这些警告，再记录初始化失败。

启动时的旧 `lang/` 目录提示只检查框架数据目录和各直属模块配置目录，不检查外部插件的数据目录。自 v7.5.0 起，遇到无法访问的模块目录会跳过并继续检查；提示中的路径会把控制台控制字符和 `§` 显示为可见的转义序列（换行仍显示为空格）。自 v7.6.0 起，提示也会转义改变文字方向等 Unicode 格式字符，并将字面反斜杠写成两个反斜杠，以便与转义序列区分。提示不会改动旧文件。把这些文件迁到 `messages/<语言>.yml` 或服主覆盖文件的方法见[旧语言文件与配置注释](/zh/guide/advanced/upgrading-to-7#legacy-language-files)。

::: warning 更换框架 JAR 前先停服
自 v7.0.0 起，完整的 `/ul reload` 也会从磁盘上的框架 JAR 重读内置消息目录。运行中替换 JAR，或在 JAR 尚未拷贝完整时重载，都可能导致框架消息在重启前异常。
:::

## 外部插件自己的消息目录 {#external-plugin-messages}

自 v7.0.0 起，普通 `JavaPlugin` 通过 `UltiToolsAPI.connect(this)` 连接时，如果自己的 JAR 包含合规的 `messages/<语言>.yml`，就会获得绑定到自己命名空间的 `Messages`。文件格式和[语言选择](#language-selection)相同。没有随包消息目录时，插件继承框架的 `Messages` 实例，不会得到自己的消息目录，也不会创建消息文件所在的目录。继承的实例目前在 `ultitools` 命名空间解析消息路径，但不保证该命名空间不变。

将覆盖文件放在 `plugins/<插件名>/messages/<语言>.yml`，不要放到 `messages/reference/`。自 v7.2.0 起，完整重载、按名称重载和 `UltiToolsAPI.reload(this)` 都会在插件的类型化配置重载成功后刷新这些覆盖文件。连接成功后也可以用 `UltiToolsAPI.reloadMessages(this)` 只刷新消息，即使类型化配置无法重载也可以使用。v7.2.0 之前，`/ul reload` 不刷新外部插件的覆盖文件。消息目录的文件名、源语言和重载限制见[外部插件 API](/zh/guide/advanced/external-plugin-api#external-plugin-messages)。

断开连接会撤下已发布的消息目录。在该命名空间没有已发布的消息目录期间，旧的 `Messages` 视图查不到其中的键：`isDefined` 返回 `false`，渲染时使用带命名空间的键本身。之后若有消息目录在同一命名空间发布，旧视图可以渲染该消息目录的消息。断开时丢弃旧视图，重连后使用新注入的 `Messages`。

使用[旧式连接器构造器](../advanced/auto-register)的模块不发布消息目录，可以在同命名空间的外部插件之后加载，但不会替换外部插件的消息目录。

## 配置注释、命令描述与补全提示 {#module-annotation-text}

::: info 注解文本（自 v7.0.0 起）
配置注释、模块的 `@CmdExecutor` 的 `description` 和补全提示按服务器后备语言解析，不随玩家语言变化。`@CmdMapping` 的 `description` 按读者的语言显示，见[自动生成的帮助](./cmd-executor#generated-help)。
:::

`@ConfigEntry(comment = "{path}")` 中的令牌、`@CmdExecutor(description = …)`、没有匹配补全方法时的 `@CmdParam(suggest = …)`，都可以引用模块 `messages/` 内的键。路径最多 128 个字符，只允许小写字母、数字、下划线或连字符组成的片段，用点号分隔。单个小写词也可能匹配顶层键；如果想保留描述或提示原文，请写成完整句子。

框架先查服务器后备语言及其基础语言，再查模块源语言及其基础语言，两者都可使用服主覆盖。命中的 MiniMessage 文本转为纯文本。路径无效或没有可用译文时，注释保留原令牌，每次加载对该字段最多告警一次；描述和提示保留原文。

修改配置注释的译文时，如果改了措辞，请把旧文字原样列入 `@ConfigEntry(previousComments = …)`。框架才能识别并替换 `config.yml` 中自己写入的旧注释。无法识别的注释原样保留为服主内容。

例如，若原注释是「锁等待超时」，修改译文时应把这段旧文字保留在注解里：

```java
@ConfigEntry(comment = "{config.lock.timeout}", previousComments = {"锁等待超时"})
private int lockTimeout = 30;
```

```yaml
# messages/zh.yml
config.lock.timeout: "等待获取锁的最长时间"
```

成功执行完整 `/ul reload` 后，补全提示使用新的后备语言，框架能识别为自己写入的配置注释也会刷新。`@CmdExecutor` 的描述只在注册时解析，改动后需重启才能更新。

## 已知限制

- 时区规则使用时区 ID 而不是 UTC 偏移，并且只在启动和完整 `/ul reload` 时解析。
- 没有 `language` 键的配置按 `auto` 处理，而不是 `zh`。
