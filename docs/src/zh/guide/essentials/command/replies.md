# 命令的回复

命令没有运行时，UltiTools 会自己回复发送者。本页说明它在什么情况下回复什么，以及怎样修改文字。

## 输错命令时 {#mistakes}

| 情况 | 回复 |
|---|---|
| 第一个词就对不上 | 「未知指令」，后面是这条命令的[帮助](../cmd-executor#generated-help) |
| 前面对，后面的参数不对或没写完 | 「正确用法」，列出可用的格式 |
| 解析器拒绝了这个值 | 解析器给出的原因，见[自定义类型](./arguments#custom-type-parsers) |
| 没有类上的权限，或不符合类上的 `@CmdTarget` | 服务器自带的「命令不存在」 |
| 不符合方法上的 `@CmdTarget` | 「未知指令」或「正确用法」，和没有这个子命令时一样 |
| 没有方法上的权限 | 缺少的权限名 |
| 冷却中、锁被占用 | 剩余时间，或请稍候 |
| 方法抛出 [`Refusal`](./guards#refusals) | 你写的那句话 |
| 方法抛出其他异常 | 「命令执行出错」 |

- 有些语法错误由服务器直接回复，不经过 UltiTools，例如没有闭合的引号。
- 输入错误时，客户端不一定标红。能不能运行，以回复为准。
- 在控制台和面板里，命令末尾多一个空格可能导致失败，执行前请去掉。

## 回复的语言 {#language}

玩家看到自己客户端语言的文字，控制台和面板使用后备语言，见[消息与语言](../messages)。你在方法里直接发送的文字不会翻译。

服主可以在 `plugins/UltiTools/messages/<语言>.yml` 里改写下面的任何一条，写法和[语言文件](../messages)一样，然后执行 `/ul reload`。

## 全部回复 {#message-keys}

| 键 | 默认文字 |
|---|---|
| `command.error.op_required` | `你没有权限执行这个指令！` |
| `command.error.no_permission` | `执行此命令需要 <permission> 权限` |
| `command.error.player_only` | `只有游戏内可以执行这个指令！` |
| `command.error.console_only` | `只可以在后台执行这个指令！` |
| `command.error.sender_locked` | `请先等待上一条命令执行完毕！` |
| `command.error.server_locked` | `请先等待其他玩家发送的命令执行完毕！` |
| `command.error.feature_off` | `该功能已关闭。` |
| `command.error.cooldown` | `操作频繁，请 <seconds> 秒后再试` |
| `command.error.player_lookup_busy` | `玩家查询繁忙，请稍后重试。` |
| `command.error.player_lookup_failed` | `玩家查询出错，请稍后重试。` |
| `command.error.player_not_found` | `没找到这个玩家：<name>` |
| `command.error.world_not_found` | `没找到这个世界：<name>` |
| `command.error.execution_failed` | `命令执行出错: <error>` |
| `command.error.invalid_choice` | `<value> 不是可用的值。可用的值：<accepted>` |
| `command.argument.invalid` | `'<value>' 不是有效的值。` |
| `command.argument.duration.invalid` | `'<value>' 不是有效的时长。每个单位前都要写数字，从大到小排列：w（周）、d（天）、h（小时）、m（分钟）、s（秒）。例如：1d12h30m` |
| `command.argument.duration.too_long` | `时长 '<value>' 太长。` |
| `command.async.processing` | `处理中...` |
| `command.async.timeout` | `命令执行超时，已停止等待，命令仍在后台继续执行` |
| `command.confirm.title` | `确认命令` |
| `command.confirm.question` | `要执行 <command> 吗？` |
| `command.confirm.repeat` | `尚未执行。请在 <seconds> 秒内再次输入同一条命令来确认。` |
| `command.confirm.not_run` | `<command> 没有执行。` |
| `command.confirm.unsupported` | `这条命令需要确认，只能由玩家、控制台或面板执行。` |
| `command.reply.unknown` | `未知指令，请使用/<label> <help>获取帮助` |
| `command.reply.usage` | `正确用法: /<label> <format>` |
| `command.reply.argument_error` | `<error>` |
| `command.help.title` | `/<label> 的命令：` |
| `command.help.empty` | `/<label> 没有你能用的命令。` |
| `command.help.entry` | `<usage>` |
| `command.help.entry_described` | `<usage> - <description>` |
