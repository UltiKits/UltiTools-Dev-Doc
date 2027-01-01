# 消息与语言

给玩家看的话写在语言文件里，不写在代码里。每个玩家看到自己 Minecraft 客户端语言的版本，服主也可以改文字。模块和外部插件都能用。

- 服主自己写的文字，例如服务器名称和欢迎词，见[服主书写的文字](./message/config-text)。
- 显示别的插件的 `%…%` 占位符，见[占位符](../advanced/placeholders#reading)。

## 第一条消息 {#first-message}

在 `src/main/resources/messages/` 里，给每种语言写一个文件：

```yaml
# zh.yml
mail:
  received: "<green><player> 给你写了一封信：</green><text>"
```

```yaml
# en.yml
mail:
  received: "<green><player> sent you a letter:</green> <text>"
```

通过构造函数注入 `Messages`，再发送：

<<< @/../examples/src/main/java/com/ultikits/docs/mail/Mailbox.java#received

中文客户端的玩家看到绿色的「Alex 给你写了一封信：」和信的内容。

## 语言文件 {#files}

`<green>` 这类标签是 [MiniMessage](https://docs.papermc.io/adventure/minimessage/format/)，决定颜色、点击和悬停。`<player>` 这类是你传入的参数。

| 规则 | 说明 |
|---|---|
| 文件名 | `zh.yml`、`en.yml`。`.yaml` 和子目录里的文件不会读取 |
| 地区 | 写了 `zh_CN.yml`，也要有 `zh.yml`，否则只有这个地区的玩家能用，并且有警告 |
| 编码 | UTF-8 |
| 键 | 小写字母、数字、`_`、`-`，用 `.` 分层。`mail.received: "…"` 和分两层写是同一个键 |
| 值 | 都当作文字，不能是列表 |
| 颜色 | 只能用标签。`&a` 会原样显示。有 `§a` 时，整条消息连同参数都原样显示，并有警告 |

点击或悬停的标签写错时，只有那个标签原样显示，日志有一条警告。例外是悬停里物品的组件：框架不检查它的值，写错时消息可能发不出去。

## 发送 {#sending}

| 方法 | 作用 |
|---|---|
| `sendPath(接收者, "路径", 参数…)` <Badge type="info" text="7.3+" /> | 发到聊天栏 |
| `sendActionBarPath(接收者, "路径", 参数…)` <Badge type="info" text="7.3+" /> | 发到动作栏 |
| `text("路径", 参数…)` <Badge type="info" text="7.3+" /> | 得到一个 `Text`，以后再发送，或交给菜单标题、物品名 |
| `send(接收者, text)`、`sendActionBar(接收者, text)` | 发送 `Text` |
| `render(text, 玩家)` | 得到 Adventure 的 `Component`，不发送 |
| `plain(text)` <Badge type="info" text="7.10+" /> | 得到没有颜色的 `String`，用来写日志 |
| `isDefined(键, 语言)` | 这种语言里有没有这个键 |

- 接收者可以是一名玩家、一组玩家或整个服务器，每人收到自己语言的版本。
- 路径只在自己的语言文件里找。要用别处的键，写 `Text.of(MessageKey.of("命名空间", "路径"))`。命名空间是模块名的小写，框架自己的是 `ultitools`。
- 可以在任何线程上调用。缺少文件或键时不抛异常，显示键名。
- 用标了 7.3+ 的方法时，模块要声明 `api-version: 730`，7.10+ 的要声明 `71000`。外部插件不改自己的 `api-version`，但服务器上的 UltiTools 要是 7.3.0 或 7.10.0 以上。

写日志：

<<< @/../examples/src/main/java/com/ultikits/docs/mail/Mailbox.java#log

### 所有人看到同一份的文字 {#shared}

实体的名字、悬浮文字、共用的 Boss 栏只有一份，不能每人不同。用 `shared`：

<<< @/../examples/src/main/java/com/ultikits/docs/mail/Mailbox.java#shared

客户端会自己换成它的语言。直接用 `render(text, 玩家)` 的结果时，所有人看到的都是那名玩家的语言。

## 参数 {#arguments}

| 写法 | 显示什么 |
|---|---|
| `Arg.string("名称", 文字)` | 原样显示 |
| `Arg.number("名称", 数字)` | 按语言的习惯显示数字 |
| `Arg.time("名称", 时间)` | 日期或时间，例如 `Instant`、`LocalDate` |
| `Arg.duration("名称", 时长)` <Badge type="info" text="7.10+" /> | 例如 `1 天 12 小时`。不足一秒的部分舍去 |
| `Arg.text("名称", text)` | 另一条消息 |
| `Arg.component("名称", component)` | 一个 Adventure 组件 |
| `Arg.of("名称", 值)` <Badge type="info" text="7.3+" /> | 按值的类型选择，认不出的当作文字。`Duration` 也当作文字，要用 `Arg.duration` |

- 名称只能用小写字母、数字、`_` 和 `-`，同一条消息里不能重复。
- 传入不会再变的值。例如传 `AtomicInteger` 时，显示的数字可能和发送时不同。
- `Arg.duration` 的单位只有中文和英文。其他语言的玩家看到后备语言的单位，服主可以补上。

### 玩家输入的文字 {#player-text}

::: danger 不要把玩家输入的文字拼进消息
拼进去以后，玩家写的标签会生效，可以加上点击就执行的命令。请用 `Arg.string` 传入，这样 `<red>` 会原样显示。
:::

客户端也认识 `§` 颜色码，`Arg.string` 会保留它。文字来自文件、数据库或网站时，先去掉 `§`。

### 数字和时间的格式 {#formats}

格式写在语言文件里，译者可以为每种语言选择：

```yaml
mail:
  loaded: "读取了 <count:'#,##0'> 封信。"
  sent_at: "写于 <when:'yyyy年M月d日'>，<wait>后可以打开。"
```

| 写法 | 含义 |
|---|---|
| `<count:'#,##0.00'>` | Java 的 `DecimalFormat` 格式 |
| `<count:'de-DE':'#,##0.00'>` | 指定地区的数字格式 |
| `<count:choice:'0#没有信\|1#一封信\|1<<count> 封信'>` | 按数字选一段文字 |
| `<when:'yyyy-MM-dd'>` | Java 的 `DateTimeFormatter` 格式 |

- 格式里有 `:`、`<`、`>` 或引号时，要用引号括起来。
- `Instant` 按服务器的时区显示。
- 格式写错时用默认的格式，并警告一次。

## 分页列表 <Badge type="info" text="7.10+" /> {#chat-pages}

`ChatPage` 从列表里取出一页，并生成可以点击的 `« 2/5 »`：

<<< @/../examples/src/main/java/com/ultikits/docs/mail/Mailbox.java#pages

页码从 1 开始，超出范围时用最近的一页。箱子菜单里的列表用 [`PagedGrid`](../advanced/ui/chest#paged)。

::: tip 列表在两条命令之间可能会变
玩家说「删除第 2 封」时，他指的是刚才看到的列表。把它存进带 [`@PlayerCache`](../advanced/player-cache) 的字段，处理前再检查那一项还在不在。
:::

## 显示哪种语言 {#language}

![一条消息怎样选择语言。依次查找玩家的语言、服务器的后备语言、模块的源语言，都没有时显示键名。每一步先找完整的地区，例如 zh_CN，再找语言 zh。](./message/lookup.svg)

- 玩家的语言取自客户端。服主可以[强制所有人用一种语言](../server/language)。
- 后备语言由服主设置。控制台和命令方块总是用它，日志也用它。
- 源语言写在模块的 `plugin.yml` 里，例如 `source-language: zh`，不写就是 `en`。这种语言的文件要写全，它是最后的选择。
- 每一种语言里，服主改过的文字优先。

看到 `mymodule:mail.received` 这样的文字时，说明这三种语言里都没有这个键，日志里有一条警告。

## 服主怎样改文字 {#operator-overrides}

服主不用改你的 JAR。他们把要改的键写进 `plugins/UltiTools/pluginConfig/<模块名>/messages/<语言>.yml`，也可以这样增加一种语言。旁边的 `reference/` 里有你的原文，供他们参考。

详细做法写在[语言与文字](../server/language#overrides)，可以把这一页发给服主。

## 重载 {#reloading}

`/ul reload` 会重新读取服主改过的文字。在代码里：

- 模块重载配置时，消息一起重载。
- 外部插件调用 `UltiToolsAPI.reload(this)` <Badge type="info" text="7.2+" />，或只重载消息的 `UltiToolsAPI.reloadMessages(this)`。

重载也会重新读取 JAR 里的语言文件，所以不要在服务器运行时替换 JAR。

## 外部插件 {#external-plugin-messages}

JAR 里有合格的 `messages/<语言>.yml` 时，连接以后注入的 `Messages` 就用你自己的文件，命名空间是插件名。服主的文件在 `plugins/<插件名>/messages/<语言>.yml`。

::: warning 没有带语言文件时，得到的是框架的 Messages
这时你的路径会在框架的文件里查找，玩家看到的是键名，启动时没有任何提示。
:::

断开以后不要再用旧的 `Messages`，重连后使用新注入的。

## 旧链接去哪了 {#moved}

打开旧链接时，可以在这里找到原来的内容。

| 现在的页面 | 原来的标题 |
|---|---|
| 本页 | [语言文件](#files){#语言文件 .moved-anchor}、[源语言](#files){#源语言 .moved-anchor}、[使用 Messages](#sending){#使用-messages .moved-anchor}、[按接收者投递](#sending){#按接收者投递 .moved-anchor}、[共享对象](#shared){#共享对象 .moved-anchor}、[参数](#arguments){#参数 .moved-anchor}、[来自玩家和服主的文本](#player-text){#来自玩家和服主的文本 .moved-anchor}、[语言选择](#language){#language-selection .moved-anchor}、[查找顺序](#operator-overrides){#查找顺序 .moved-anchor} |
| 服主书写的文字 | [旧式颜色码和占位符](./message/config-text#legacy-text){#legacy-text .moved-anchor}、[配置文件中的文字](./message/config-text){#configuration-texts .moved-anchor}、[服主书写的文字](./message/config-text#send){#config-text .moved-anchor}、[服主可以使用的写法](./message/config-text#syntax){#config-text-syntax .moved-anchor}、[来自玩家的值](./message/config-text#values){#config-text-values .moved-anchor}、[留空的文字](./message/config-text#empty){#config-text-empty .moved-anchor}、[迁移已有的默认文字](./message/config-text#replace-defaults){#迁移已有的默认文字 .moved-anchor} |
| 占位符 | [来自 PlaceholderAPI 的文本](../advanced/placeholders#reading){#placeholderapi-text .moved-anchor} |
| 注解里的文字 | [配置注释、命令描述与补全提示](./message/annotation-text){#module-annotation-text .moved-anchor} |
| 语言与文字 | [已知限制](../server/language#language){#已知限制 .moved-anchor} |
