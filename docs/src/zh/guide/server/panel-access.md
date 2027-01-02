# 面板的权限与日志

本页写给服主，说明 UltiCloud 面板能对服务器做什么、怎样限制它，以及哪些日志会发往面板。怎样绑定服务器，见[云端登录](../advanced/cloud-login)。每项功能的细节，见[用面板管理服务器](./panel-operations)。

## 决定面板能做什么 {#switches}

开关在 `plugins/UltiTools/config.yml` 的 `ultipanel.capabilities` 里。改完执行 `/ul reload`。

| 开关 | 默认 | 打开后面板可以 |
|---|---|---|
| `monitoring` | 开 | 查看性能、在线玩家、插件和世界，查看所有来过的玩家、封禁、世界设置和定时任务 |
| `logs` | 开 | 查看控制台日志 |
| `player-events` | 开 | 查看进服、离服，以及玩家用了哪个命令 |
| `file-read` | 开 | 列出、打开和下载文件，查看模块配置 |
| `file-write` | 关 | 新建、修改、移动、复制和上传文件，修改模块配置 |
| `file-delete` | 关 | 删除文件 |
| `commands` | 关 | 执行命令 |
| `server-properties` | 关 | 查看和修改 `server.properties` 的一部分设置 |
| `power-actions` | 关 | 停止和重启服务器 |
| `player-actions` | 关 | 踢出和传送玩家，修改游戏模式 |
| `player-bans` | 关 | 封禁和解封玩家 |
| `world-settings` | 关 | 修改游戏规则、难度、PvP、时间和天气，保存世界 |
| `schedule` | 关 | 新建、修改、删除和手动运行[定时任务](../advanced/server-schedule) |

::: warning 更新 UltiTools 后检查已经打开的开关
新版本的功能归到已有的开关下。已经打开的开关，更新后会允许新的操作，例如 `file-read` 从 7.12 起也允许下载文件。
:::

- 打开 `commands` 后，面板可以执行 `/ban`、`/gamerule` 这类命令，即使 `player-bans` 和 `world-settings` 关着。
- 关闭 `file-delete` 不能阻止面板把文件移到别处。要完全禁止改动文件，把 `file-write` 也关掉。
- 更新后，框架会把新的开关加进你的文件，默认是关。加不进去时日志里有一条警告，这个开关算作关闭，需要时自己加上这一行。
- `file-read` 默认是开的，`plugins/` 下的数据库和其他插件的配置都能下载。不希望这样时把它关掉。关掉以后，面板也不能修改已有的文件和模块设置。

## 限制命令 {#blocklist}

不完全信任能用面板的人时，不要打开 `commands`。

打开时，`ultipanel.commands.blocklist` 里的命令仍然不能执行。默认有 `op`、`deop`、`stop`、`restart`、`reload`、`ban-ip`、`pardon-ip`、`whitelist`、`save-off`、`save-all`、`execute`、`return` 和 `function`。改完要重启服务器，`/ul reload` 不会更新它。

- 大小写和 `插件名:` 前缀不影响，命令的别名也会检查。
- 有些原版命令有几个名称，互相不算别名，例如 `tp` 和 `teleport`。要禁止这样的命令，把每个名称都写进名单。
- 格式写错时，启动日志里有一条警告，改用默认的名单。写成 `[]` 表示不禁止任何命令。
- `/ulticloud login` 和 `/ulticloud logout` 始终不能从面板执行。

::: warning 黑名单不能拦住所有办法
其他插件的命令、数据包里的函数、稍后才执行的命令，都可能绕过它。真正的限制是不打开 `commands`。
:::

面板执行命令时，发送者有控制台的权限，但有些命令只接受真正的控制台，会拒绝它。结果里只有命令马上回复的文字，十分钟内稍后的回复显示在服务器控制台。控制台还会记录面板执行过的每条命令。

## 限制文件 {#files}

面板只能看到 `ultipanel.files.editable-roots` 里的目录，默认是 `plugins` 和 `logs`。

无论怎样设置，面板都不能：

- 修改或删除 UltiTools 自己的 `config.yml` 和它的备份。只能在服务器上编辑它。
- 读取 UltiCloud 的凭据和框架的内部文件。
- 上传或新建 `.jar` 文件。
- 删除目录。

凭据保存在服务器根目录的 `.ultikits/credentials.json`。不要把它发给别人，也不要复制到另一台服务器。

## 发往面板的日志 {#logs}

`logs` 打开时，控制台的每一行都按原样发给面板，包括玩家输入的命令。例如 `<player> issued server command: /login <密码>`。

只有插件或模块注册成敏感命令的，参数才会变成 `***`。你的登录插件没有注册时，密码会出现在面板上。不希望这样，把 `logs` 设为 `false`。

| 设置 | 作用 |
|---|---|
| `ultipanel.logging.levels` | 发送哪些级别，默认 `info`、`warning`、`error` |
| `ultipanel.logging.excluded-loggers` | 不发送哪些来源的日志，同时用于错误上报 |

两项都可以用 `/ul reload` 生效。网络中断时可能缺少一些日志，以服务器上的日志为准。

绑定以后，服务器还会在本机的 `.ultikits/history` 保存最近的性能读数、日志和进服记录，面板没有连接时也保存。关掉对应的开关就不再记录。保存多久见 [7.9.0 发布说明](../release-notes/7.9.0)。

自 v7.19.0 起，UltiCloud 拒绝凭据时，例如在面板点了 `撤销并重新配对`，这些记录会留着。服务器只是停止记录，重新绑定到同一台服务器后接着用，中间重启过也一样。

- `/ulticloud logout` 会删除这些记录。绑定到另一台服务器时，旧的记录也会删除。
- 吊销了凭据、又不打算再绑定时，请执行 `/ulticloud logout`。它会回答服务器没有绑定，但记录照样会删除。在那之前，超过七天的内容可能还留着。

## 隐藏服务器日志里的密码 <Badge type="info" text="7.10+" /> {#redaction}

注册过的敏感命令，在服务器自己的控制台和 `latest.log` 里也显示为 `***`。需要记录原文时这样设置，再执行 `/ul reload`：

```yaml
logging:
  redact-sensitive-commands: false
```

发往面板的文字不受这个设置影响，仍然会隐藏。

服务器报错的日志和其他插件写的日志里，仍然可能有原文。

## 操作日志 {#action-log}

面板做过的操作记在 `plugins/UltiTools/security/action.log.0`，包括被拒绝的。这份日志不能关闭。

默认每个文件 1 MiB，保留 5 个。需要保留更久时，调大 `ultipanel.logging.action-log` 下的 `max-size-bytes` 或 `max-files`，再执行 `/ul reload`。

- 下载文件和查看类的操作不记录。
- 传送玩家超过 25 秒时先记为 `UNKNOWN`，完成后再记一条结果。

## 错误上报 {#error-reports}

服务器日志里的严重错误会上报到面板，方便查看。关闭 `logs` 不影响它，要用单独的开关：

```yaml
ultipanel:
  logging:
    error-reporting:
      enabled: false
```

其他设置：

| 设置 | 默认 | 作用 |
|---|---|---|
| `dedup-window-seconds` | `300` | 这段时间里，相同的错误只上报一次 |
| `max-errors-per-batch` | `10` | 一次最多发送几条 |
| `sample-after-count` | `10` | 同一个错误超过这个次数后，只上报一部分 |
| `sample-rate` | `0.1` | 上报的比例，从 `0` 到 `1` |

这些值不加引号。写错时沿用原来的值。没有绑定时不收集；执行 `/ulticloud logout` 会丢弃还没有发出的报告。

## 请求被拒绝时 {#refusals}

面板显示的错误码：

| 错误码 | 原因 |
|---|---|
| `disabled_by_config`、`capability_not_accepted`、`power_disabled` | 开关没有打开，消息里写着是哪一个。改完执行 `/ul reload`，连接会自动重新建立 |
| `command_blocked` | 命令在黑名单里 |
| `path_not_allowed` | 文件不在允许的目录里，或者受保护 |
| `already_exists` | 目标文件已经存在，没有改动 |
| `rate_limited` | 同时进行的请求太多，稍后再试 |
