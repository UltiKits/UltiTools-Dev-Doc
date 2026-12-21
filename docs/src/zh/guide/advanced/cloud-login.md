# 云端登录

本页说明自 v7.0.0 起框架如何处理服务器绑定；变更概览见 [7.0.0 发布说明](/zh/guide/release-notes/7.0.0)。

## 服主命令

以下命令需要管理员（OP）权限，请在服务器控制台或通过 RCON 执行。即使[远程命令黑名单](/zh/guide/advanced/panel-integration#远程命令黑名单)为空，框架也会拒绝从面板执行 `/ulticloud login`（带或不带参数）和 `/ulticloud logout`。

| 命令 | 框架行为 |
|---|---|
| `/ulticloud login` | 申请设备码并轮询结果。 |
| `/ulticloud login <code>` | 兑换重新配对代码，不另行申请设备码。格式无效时直接拒绝，不发送请求。 |
| `/ulticloud logout` | 停止本地云端会话并取消等待中的登录，或者尝试吊销并删除已保存的服务器凭据。 |
| `/ulticloud status` | 显示是否已绑定；已绑定时显示服务器名称、服务器 ID 和连接状态。 |
| `/ulticloud reconnect` | 请求立即尝试连接。用 `/ulticloud status` 查看结果。 |

## 服务器绑定

`/ulticloud login` 会打印验证地址、设备码、直达链接和剩余有效时间（分钟）。按控制台提示操作。框架在后台轮询，保存服务器凭据后才开始连接。凭据保存在 `<服务器根目录>/.ultikits/credentials.json` 的 `cloud_credential` 条目中，这是框架自有的文件，[远程文件 API](/zh/guide/advanced/panel-integration#远程文件-api-边界) 不提供它。服务器已经绑定时，两种登录命令都会被拒绝；它们共用 60 秒的登录冷却时间。自 v7.7.4 起，已绑定的服务器没有名称时，两种登录命令和 `/ulticloud status` 都显示 `未命名服务器`。

自 v7.8.0 起，服务器启动和设备码绑定成功时的控制台日志也使用同一个未命名服务器标签。若脚本匹配日志中的 `linked as null`，请改为匹配服务器 ID。

自 v7.7.3 起，使用框架随附的中文消息目录时，通过 RCON 申请设备码会收到 `正在向 UltiCloud 请求设备码。设备码和链接将显示在服务器控制台。`。兑换重新配对代码时会收到 `正在向 UltiCloud 兑换重新配对代码。结果将显示在服务器控制台。`。请在服务器控制台查看设备码、链接或兑换结果。

## 解除服务器绑定

自 v7.0.0 起，`/ulticloud logout` 在尝试远程吊销前先停止本地会话。存在已保存的凭据时，吊销请求与本地删除在框架调度器的 `async()` 上下文执行，不占用服务器 tick 线程。吊销失败时仍可能已解除本地绑定，此时命令提示 `云端凭据可能仍然有效。请在面板的服务器设置 > 吊销凭据中将其吊销。`。本地删除失败会单独报告：查看服务器日志后再运行 `/ulticloud logout`。

## 连接状态与重试

已绑定不等于已连接。自 v7.7.3 起，使用框架随附的中文消息目录时，`/ulticloud status` 在已绑定时显示 `UltiCloud：已绑定为 <name>（服务器 ID：<server_id>）` 和 `连接状态：<connection>`，未绑定时显示 `UltiCloud：尚未绑定` 和 `使用 /ulticloud login 绑定此服务器。`。自 v7.7.4 起，连接详情也随命令回复语言显示。下表列出中文语言文件中的提示。

| `<connection>` | 含义 |
|---|---|
| `已连接` | 框架已接受该连接的 `welcome` 消息。 |
| `正在连接` | 正在尝试连接，包括套接字已打开但仍在等待 `welcome`。 |
| `<seconds> 秒后重连（第 <attempt> 次尝试）` | 已安排下一次尝试。 |
| `已暂停 — 已达到套餐上限，每 15 分钟重试一次（下次重试在 <minutes> 分钟后）。续订后请执行 /ulticloud reconnect。` | 框架收到套餐限制拒绝，保留凭据并延长重试间隔。 |
| `已停止 — UltiCloud 不再接受此版本的 UltiTools，请升级 UltiTools` | 已停止自动重试。升级 UltiTools 后重启服务器。 |
| `已停止 — 另一个连接正在使用本服务器的凭据` | 连接多次被替换，框架已停止自动重试。 |
| `已停止 — UltiCloud 应答的服务器 ID 与本服务器绑定的不同。请联系 UltiCloud 支持，或先执行 /ulticloud logout 再执行 /ulticloud login` | 连接报告的服务器 ID 不同，框架已停止自动重试。 |
| `未连接` | 仍然绑定，但当前既没有连接，也没有排定重试。 |

`/ulticloud reconnect` 的冷却时间为 10 秒，因连接状态被拒绝的调用也计入。`正在重新连接 UltiCloud。` 表示已安排一次尝试，不代表已经连上。已连接、正在连接、需要升级、未绑定或服务器 ID 不一致时，会分别给出对应的回复。在 `language: auto` 下，非玩家发送者的命令反馈使用 `fallback-language`；见[消息与语言](/zh/guide/essentials/messages)。

自 v7.7.2 起，普通重连的前两次分别随机等待 1 至 2 秒。此后每次重试的最长等待时间加倍，最多 60 秒；最短仍为 1 秒。套餐限制导致的较长重试间隔不变。

自 v7.8.0 起，心跳超时后，框架会先请求关闭旧连接。如果对端在 3 秒内没有响应，框架会强制关闭旧连接。重试仍遵循上述间隔。

### 服务器运行期间凭据发生变化

自 v7.3.0 起，如果 UltiCloud 拒绝当前连接所用的凭据，而 `credentials.json` 已保存另一份凭据，控制台会提示重启。框架会保留已保存的凭据，`/ulticloud reconnect` 不会从磁盘重新读取它。自 v7.7.4 起，`/ulticloud reconnect` 也会说明凭据被拒绝，并提示重启服务器以加载已保存的凭据。不要运行 `/ulticloud logout`，该命令会吊销这份凭据。

自 v7.7.4 起，如果被拒绝的凭据仍在磁盘上，命令会提示检查 `credentials.json`。如果服务器启动时未绑定，后来才恢复了凭据文件，请重启服务器加载它。

如果此服务器的连接连续三次被另一连接替换，UltiTools 会停止重试，但仍保留凭据，服务器依然处于绑定状态。确保只有一台服务器使用该凭据，然后重启服务器。服务器已绑定时，`/ulticloud login` 不能替换凭据。

## 面板能力与模块 API

`plugins/UltiTools/config.yml` 中 `ultipanel.capabilities` 的默认值见[面板集成](/zh/guide/advanced/panel-integration#能力开关)。`/ul reload` 可以重新协商声明的能力，但不会应用待生效的模块变更，也不会重载模块 JAR。

`CloudAuthManager` 是内部类。需要关联玩家的模块和已连接外部插件使用[玩家链接 API](/zh/guide/advanced/player-link)，而非服务器登录命令。命令参数脱敏见[敏感命令](/zh/guide/advanced/panel-integration#敏感命令)。
