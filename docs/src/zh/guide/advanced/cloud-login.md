# 云端登录

本页写给服主，说明怎样把服务器绑定到 UltiCloud、查看连接，以及连不上时怎么办。绑定以后，你可以在网页面板里查看和管理服务器，见[面板的权限与日志](../server/panel-access)。

## 绑定服务器 {#link}

1. 在服务器控制台执行 `/ulticloud login`。
2. 控制台显示一个网址、一个设备码和一个直达链接。用浏览器打开，登录并确认。
3. 在控制台执行 `/ulticloud status`，看到 `连接状态：已连接` 就完成了。

设备码几分钟后过期。登录命令每 60 秒只能用一次。

凭据保存在服务器根目录的 `.ultikits/credentials.json`。不要发给别人，也不要复制到另一台服务器。

## 命令 {#commands}

这些命令需要管理员（OP）权限，在控制台或 RCON 里执行。两个登录命令和 `logout` 不能从面板执行。

| 命令 | 作用 |
|---|---|
| `/ulticloud login` | 申请设备码并绑定 |
| `/ulticloud login <code>` | 用面板给出的重新配对代码绑定 |
| `/ulticloud status` | 显示绑定的服务器和连接状态 |
| `/ulticloud reconnect` | 立即尝试连接。10 秒内只能用一次 |
| `/ulticloud logout` | 解除绑定 |

用 RCON 执行时，设备码和结果显示在服务器控制台。

## 解除绑定 {#unlink}

执行 `/ulticloud logout`。它让凭据失效，再从服务器上删除。

- 提示凭据可能仍然有效时，在面板的服务器设置里吊销凭据。
- 它还会删除 `.ultikits/history` 里的[服务器记录](../server/panel-access#logs)。想留着这些记录，就用面板上的重新配对码再绑定一次 <Badge type="info" text="7.19+" />。
- 提示本地删除失败时，查看服务器日志，再执行一次。

## 连接状态 {#status}

| `/ulticloud status` 显示 | 怎么办 |
|---|---|
| `已连接` | 正常 |
| `正在连接` | 等一会儿再看 |
| `<秒> 秒后重连` | 会自动重试，间隔最长 60 秒。一直这样时，检查服务器能否访问外网 |
| `已暂停 — 已达到套餐上限` | 每 15 分钟重试一次。续订后执行 `/ulticloud reconnect` |
| `已停止 — UltiCloud 不再接受此版本的 UltiTools` | 更新 UltiTools，重启服务器 |
| `已停止 — 另一个连接正在使用本服务器的凭据` | 有另一台服务器用了同一份凭据，见下文 |
| `已停止 — UltiCloud 应答的服务器 ID 与本服务器绑定的不同` | 联系 UltiCloud 支持，或者先 `logout` 再 `login` |
| `未连接` | 执行 `/ulticloud reconnect` |

## 凭据的问题 {#credentials}

**两台服务器用了同一份凭据。** 通常是复制了整个服务器目录。在复制出来的那台上停服，删除 `.ultikits/credentials.json`，启动后重新绑定；然后重启原来的服务器。

**恢复了凭据文件，或者提示凭据被拒绝。** 重启服务器，它会重新读取文件。`/ulticloud reconnect` 不会重新读取。

::: warning 提示重启来加载已保存的凭据时，不要执行 logout
`/ulticloud logout` 会让磁盘上那份还能用的凭据也失效。
:::

**在面板吊销了凭据，`/ulticloud login <code>` 却说服务器已经绑定。** 之前有另一台机器用同一份凭据接管了连接，所以这台服务器不知道凭据已被吊销。先执行 `/ulticloud reconnect` 或重启服务器，再登录一次。执行 `/ulticloud logout` 会删除它的记录。

## 给开发者 {#developers}

要确认玩家在网页上的身份，用[玩家链接](./player-link)，不要调用 `CloudAuthManager`，它是内部类。

## 旧链接去哪了 {#moved}

打开旧链接时，可以在这里找到原来的内容。

| 现在的页面 | 原来的标题 |
|---|---|
| 本页 | [服主命令](#commands){#服主命令 .moved-anchor}、[服务器绑定](#link){#服务器绑定 .moved-anchor}、[解除服务器绑定](#unlink){#解除服务器绑定 .moved-anchor}、[连接状态与重试](#status){#连接状态与重试 .moved-anchor}、[服务器运行期间凭据发生变化](#credentials){#服务器运行期间凭据发生变化 .moved-anchor}、[面板能力与模块 API](#developers){#面板能力与模块-api .moved-anchor} |
