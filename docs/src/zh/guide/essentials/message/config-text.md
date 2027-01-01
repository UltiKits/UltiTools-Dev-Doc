# 服主书写的文字 <Badge type="info" text="7.13+" />

服务器名称、欢迎词这类文字由服主写在配置文件里。把设置声明成 `ConfigText`，服主就能用颜色和 `{player}` 这样的占位符，你不用自己替换。模块要声明 `api-version: 71300` 或更高。

## 文字放在哪里 {#where}

写进配置文件的默认文字只有一种语言，服务器换了语言它也不变。所以：

| 文字 | 放在哪里 |
|---|---|
| 你写的：回复、标题、物品名、帮助 | [语言文件](../messages)，服主可以[改](../../server/language#overrides) |
| 只有服主知道的：服务器名称、网址、商店的标题 | 设置。默认留空，或用哪种语言都一样的内容 |
| 你写了默认的，但服主常想换掉 | 两处都放。设置默认为空，填了就用它 |

## 声明和发送 {#send}

<<< @/../examples/src/main/java/com/ultikits/docs/mail/GreetingConfig.java#setting

<<< @/../examples/src/main/java/com/ultikits/docs/mail/Greeting.java#send

服主这样写：

```yaml
join-message: '&6欢迎回来，<bold>{player}</bold>！第 {days} 天'
```

玩家看到金色的「欢迎回来，Steve！第 3 天」，名字是粗体。设置留空时，玩家看到语言文件里的 `join.welcome`，按自己的语言。

- 不需要默认消息时，用 `with(参数…)` 代替 `orMessage`。
- `ConfigText` 也是 `Text`，能用在聊天栏、动作栏、标题、物品名、菜单和 [`Refusal.of`](../command/guards#refusals)。
- 服主写的文字对所有语言都一样，里面的数字和日期跟随玩家的语言。用 `shared` 时，数字和日期也只有一种语言。
- 没有用到的参数会被忽略。两个参数同名时抛出异常。
- `raw()` 返回服主写的原文。

### 留空时不发送 {#empty}

`with` 会把留空的文字当作空消息发出去，玩家看到一个空行。先判断：

```java
if (!config.getJoinMessage().raw().isBlank()) {
    messages.send(player, config.getJoinMessage().with(name));
}
```

没有带语言文件的[外部插件](../messages#external-plugin-messages)不要用 `messages.key`，它会指向框架的键。把默认文字写在设置里，只用 `with`。

## 来自玩家的内容 {#values}

玩家能控制的内容一律用 `Arg.string` 传入，它会原样显示：

| `{player}` 的值 | `&a{player}` 显示为 |
|---|---|
| `&cAdmin` | 绿色的 `&cAdmin` |
| `<red>Admin` | 绿色的 `<red>Admin` |
| `{days}` | 绿色的 `{days}` |
| `§cAdmin` | 绿色的 `Admin` |

::: danger 不要自己替换占位符
`raw().replace("{player}", name)` 会让玩家名字里的颜色码和标签生效。[别的插件的占位符](../../advanced/placeholders#reading)的值也一样，里面可能有玩家自己写的内容。
:::

`Arg.component` 和 `Arg.text` 会保留颜色和点击事件，只用来传你自己的文字。

## 服主可以用的写法 {#syntax}

把需要的几条写进设置的注释。整段文字要放在单引号里，下表省略了引号。假设 `player` 是 `Steve`，`price` 是 `12345`：

| 文件里 | 玩家看到 |
|---|---|
| `&a你好 {player}`、`<green>你好 {player}` 或 `<green>你好 <player>` | 绿色的 `你好 Steve` |
| `&#ff8800新闻` 或 `&x&f&f&8&8&0&0新闻` | 这种颜色的 `新闻` |
| `&l新闻 &6今天` | `今天` 是金色，不加粗。颜色码会结束前面颜色码的格式 |
| `<bold>新闻 &6今天` | `今天` 是金色，也加粗。颜色码不会结束标签 |
| `<bold>&6八点</bold>开始` | `开始` 没有颜色。标签里的颜色码到标签结束为止 |
| `<price:"#,##0.00"> 金币` | `12,345.00 金币` |
| `<{player}> 你好` | `<Steve> 你好` |
| `{plyaer}` | `{plyaer}`，没有这个值时原样显示 |
| `R&<i></i>D` | `R&D`。直接写 `R&D` 时，`&D` 是颜色码 |
| `\<red>` | `<red>` |

- 颜色码是 `&` 或 `§` 加 `0-9`、`a-f`、`k-o`、`r`，不分大小写。其他的 `&` 是普通字符，其他的 `§` 会去掉。`&r` 结束所有颜色和格式，包括标签的。
- 同一种格式的标签套在一起时，以最里面的为准。
- `{player}` 不分大小写。`{gold}` 是你的值，`<gold>` 是颜色。
- 标签里面不能用 `&` 和 `{player}`，要写标签和 `<player>`，例如 `<hover:show_text:"<red><player> 在线">`。点击的命令和网址里不能用占位符。
- `<selector>`、`<nbt>`、`<score>`、打开文件的点击、不显示文字的悬停，以及不是 `http` 或 `https` 的网址都不支持，会原样显示。没写协议的网址按 `https://` 处理。
- 结尾的一个换行会去掉。
- 标签套得太深等无法显示的文字，按原文显示，日志有一条警告。

怎样写引号、多行和列表，见[设置的类型](../config/types#config-texts)。

## 换掉已经发布的默认文字 {#replace-defaults}

以前把默认文字写在设置里，现在想让它跟随玩家的语言：

1. 把文字加进每个语言文件。
2. 把设置的默认值改成空的。已有的文件保持原样。
3. 读取时，把每一个发布过的默认值都当作没填：

<<< @/../examples/src/main/java/com/ultikits/docs/mail/Greeting.java#shipped

列表要拿整个列表来比较。这样，没改过的服主得到跟随语言的文字，改过的继续用自己的。

::: danger 不要替服主清空设置
只要漏掉一个旧的默认值，就会删掉别人写的文字。上面的做法不写文件。
:::

想让所有人都看到旧默认文字的服主，和从没改过的服主分不开。请在发布说明里写明，他们可以把文字写进[每种语言的文件](../../server/language#overrides)。

## 把 & 颜色码移进语言文件 {#legacy-text}

语言文件不认识 `&a`。用这段代码转换一次，把输出复制过去：

```java
Component old = LegacyComponentSerializer.legacyAmpersand()
        .deserialize("&aWelcome, &l{PLAYER}&r!");
String line = MiniMessage.miniMessage().serialize(old)
        .replace("{PLAYER}", "<player>");
// <green>Welcome, <bold><player></bold></green>!
```
