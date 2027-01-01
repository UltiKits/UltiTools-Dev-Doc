# 敏感命令

玩家每执行一条命令，服务器都会把整行写进日志，日志又会发往面板。命令的参数里有密码时，要注册这个命令，它的参数才会显示为 `***`。

## 更好的做法：用表单询问 {#form}

能不用命令就不用命令。用带 `TextInput` 的[表单](../ui-service#form)询问玩家，玩家的回答不是命令，不会写进命令日志。输入时，文字在玩家自己的屏幕上仍然看得见。

## 注册命令 {#register}

在启用时注册命令名和它的全部别名：

<!-- UltiCloudDocSnippetsTest: sensitive-commands -->
```java
// In registerSelf(): names and aliases, not full command lines.
UltiTools.getInstance().getSensitiveCommandRegistry().register("privateaction", "paction");
```

外部插件在 `onEnable()` 里这样做。也可以把 `SensitiveCommandRegistry` 注入 Bean，在 `@PostConstruct` 方法里注册 <Badge type="info" text="7.10+" />。

- 要在玩家第一次使用命令之前注册。在这之前写下的日志保留原文。
- 大小写和 `插件名:` 前缀不影响匹配，`/PAction` 和 `/mymine:paction` 都算。
- 名字要完全相同。`/privateactions` 是另一条命令。
- 重复注册没有影响。注册一直有效，直到服务器重启，不能取消。

## 隐藏的范围 {#scope}

| 位置 | 显示的内容 |
|---|---|
| 服务器控制台和 `latest.log` 里 `issued server command` 那一行 <Badge type="info" text="7.10+" /> | `Steve issued server command: /privateaction ***`。服主可以[关闭](../../server/panel-access#redaction) |
| 发往面板的日志 | 写成 `/命令 …` 时，命令名后面的文字都变成 `***`。你自己写的日志不要包含参数 |
| 从面板执行这条命令时的记录 | 命令名后面的文字都变成 `***` |
| 从面板执行这条命令时的输出 <Badge type="info" text="7.12+" /> | 输出中出现的每个参数变成 `***` |

从面板执行的敏感命令抛出异常时，日志和面板上只有异常的类型，没有消息。需要更多信息来排查时，自己写日志，并且不要包含参数。

## 命令的输出 {#output}

框架按玩家输入时的写法查找参数，所以输出里改变过的参数认不出来：

- 改成大写、只显示一部分、或编码过的参数不会被隐藏。
- 命令名后面的每个词都算参数，包括子命令和玩家名。执行 `logadmin reset Steve pw` 后，面板显示 `*** password of ***`。
- 一两个字符的参数，连同它所在的整个词一起隐藏。
- 命令返回之后才发出的文字，不做这项处理。

不要依赖这项处理。命令的回复里本来就不应该有密码。

## 仍然会出现原文的地方 {#limits}

- 命令抛出异常，或服务器拒绝执行命令时，服务器自己写的错误日志。
- 其他插件写的日志，例如在命令事件里记录的内容。
- 服务器重新读取 Log4j 设置的那一瞬间写下的命令。
- 服务器把全部日志改成异步时的每一行。这不是 Paper 的默认设置，框架会警告一次。

注册只隐藏命令的参数，不检查其他日志。自己写的日志里不要有密码。
