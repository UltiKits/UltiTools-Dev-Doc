# 面板参考

本页列出框架自己占用的名称，以及面板会用到模块和插件的哪些部分。注册响应器的方法见[响应面板请求](../panel-integration)。

## 保留的类型 {#reserved-types}

框架自己的消息类型不能注册为响应器，会抛出 `ULTI-7003`。异常传出 `registerSelf()` 时模块不加载，传出外部插件的 `onEnable()` 时 Paper 会停用插件。

只有标识符恰好是下面第一列的名称时才会遇到：

| 标识符 | 保留的动作 |
|---|---|
| `bans` | `list`、`add`、`remove` |
| `command` | `ack`、`complete`、`execute`、`result` |
| `config` | `entries`、`tree`、`update` |
| `files` | `copy`、`create`、`delete`、`list`、`move`、`read`、`write`、`download.open`、`download.chunk`、`upload.open`、`upload.chunk`、`upload.commit`、`transfer.abort` |
| `player` | `action`、`command`、`join`、`leave`、`link.create`、`link.created`、`link.completed`、`link.expired` |
| `players` | `get`、`search`、`snapshot` |
| `properties` | `get`、`update` |
| `schedule` | `list`、`save`、`delete`、`run` |
| `server` | `info`、`power`、`scan` |
| `world` | `save`、`settings.get`、`settings.update` |

这些名称加上 `.result` 也保留。标识符还要避开 `backups`、`credential`、`error`、`history`、`log`、`module`、`op`、`outbox`、`plugins`、`settings`、`snapshot`、`stats`、`upm`、`watch` 和 `worlds`，它们下面也有保留的动作。

同一个标识符下的其他动作可以用，例如 `schedule.list-entries`。新版本可能增加保留的动作，所以最好换一个标识符。

## Capability 枚举 {#capability-enum}

`Capability` 列出服主的开关。新版本会增加常量，所以对它使用 `switch` 时要写 `default`，否则遇到新的常量会抛出 `MatchException`。

## 拒绝面板修改世界 <Badge type="info" text="7.11+" /> {#world-events}

面板修改游戏规则、时间和天气时，服务器照常触发自己的事件。取消下面的事件，就能拒绝面板的修改：

`WorldGameRuleChangeEvent`、`TimeSkipEvent`、`WeatherChangeEvent`、`ThunderChangeEvent`

面板会把这一项显示为被其他插件拒绝。

## 面板能显示的配置 {#configuration}

面板列出模块的这些设置，外部插件的配置不列出：

- 数字、开关和文字。
- `Duration` 和只有一行的 `ConfigText`，以及它们的列表 <Badge type="info" text="7.13+" />。

使用你自己写的 `Duration` 转换器的设置不列出。列表里有一项不是一行文字时，整个列表都不列出，也不能修改。

面板保存时，同样经过[配置校验](../config-validation)。被拒绝的值不写入文件。

## 命令的结果 {#command-output}

面板执行你的命令时，只有方法返回之前发给发送者的文字，才会出现在面板的结果里。`@RunAsync` 方法的回复，以及之后才发出的回复，只进服务器控制台。

颜色、悬停文字和打开网址、执行命令、复制文字这几种点击动作会保留 <Badge type="info" text="7.12+" />。

面板也会请求[命令补全](../../essentials/command/completion) <Badge type="info" text="7.11+" />。补全方法用时超过 2.5 秒时，面板得不到候选值。
