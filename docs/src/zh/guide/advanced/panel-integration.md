# 面板集成

本页说明自 v7.0.0 起框架如何处理 UltiPanel 集成；该版本的变更概览见 [7.0.0 发布说明](/zh/guide/release-notes/7.0.0)。服务器绑定与连接状态见[云端登录](/zh/guide/advanced/cloud-login)。

自 v7.7.3 起，框架随附的中文消息目录为[设备码登录](./cloud-login.md)提供中文提示。在控制台执行 `/ulticloud login` 时会显示 `正在向 UltiCloud 请求设备码……`。收到设备码后，控制台先显示验证地址和设备码，再显示 ` 或直接打开此链接：<uri>` 和 `设备码将在 <minutes> 分钟后过期。正在等待确认……`。

## UltiCloud 协议 2.1.0 的历史 {#ulticloud-协议-2-1-0}

UltiTools 6.3.1 引入设备码登录与协议 2.1.0。协议变更见 [6.5.0 归档：面板集成](/zh/v6.5.0/guide/advanced/panel-integration.html#ulticloud-协议-2-1-0)，其中也有当时的[敏感命令](/zh/v6.5.0/guide/advanced/panel-integration.html#敏感命令)和[响应器注册](/zh/v6.5.0/guide/advanced/panel-integration.html#拥有一个请求-响应类型-panelresponderregistry)说明。下文说明框架处理哪些请求，不规定具体面板部署提供哪些组件。

## 能力开关 {#能力开关}

框架从 `plugins/UltiTools/config.yml` 的 `ultipanel.capabilities` 读取以下开关：

| 键 | 默认值 | 启用后的框架行为 |
|---|---|---|
| `monitoring` | `true` | 发送服务器指标以及玩家、插件和世界快照。自 v7.9.0 起，还在本地历史中记录每分钟读数和每小时总计。自 v7.11.0 起，还附带[性能读数](#performance-readings)，并允许面板读取[所有玩家](#player-directory)、[封禁](#player-bans)和[世界设置](#world-settings)。自 v7.12.0 起，还包括[服务器与插件信息](#server-and-plugin-information)、[区块扫描](#chunk-scan)，以及读取[定时任务](./server-schedule)列表。 |
| `logs` | `true` | 发送控制台日志行。自 v7.9.0 起，还在本地历史中记录这些日志行和面板发送的命令。 |
| `player-events` | `true` | 发送玩家进服、离服和命令事件。自 v7.9.0 起，还在本地历史中记录进服和离服。 |
| `file-read` | `true` | 允许读取和列出文件，以及读取模块配置。自 v7.12.0 起，还允许[下载](#file-transfer) 10 MiB 以内的文件。 |
| `file-write` | `false` | 允许写入文件和模块配置，自 v7.11.0 起还允许[新建、移动和复制文件](#file-changes)，自 v7.12.0 起还允许[上传](#file-transfer) 10 MiB 以内的新文件，但 [UltiTools 自己的 `config.yml`](#远程文件-api-边界) 除外。 |
| `file-delete` | `false` | 允许远程删除文件，但 [UltiTools 自己的 `config.yml`](#远程文件-api-边界) 除外。 |
| `commands` | `false` | 允许远程执行命令，自 v7.11.0 起还允许[补全命令](#command-completion)，两者都受命令黑名单限制。自 v7.12.0 起，执行命令的[定时任务](./server-schedule#checks)也需要它。 |
| `server-properties` | `false` | 允许读写 `server.properties` 中准许操作的键。 |
| `power-actions` | `false` | 允许结构化的停服和重启请求，不经过远程命令。自 v7.12.0 起，重启服务器的[定时任务](./server-schedule#checks)也需要它。 |
| `player-actions` | `false` | 允许踢出玩家、修改游戏模式和传送请求。 |
| `player-bans` | `false` | 自 v7.11.0 起，允许[封禁和解封玩家](#player-bans)。 |
| `world-settings` | `false` | 自 v7.11.0 起，允许[修改世界设置和保存世界](#world-settings)。 |
| `schedule` | `false` | 自 v7.12.0 起，允许[新建、修改、删除和手动运行定时任务](./server-schedule#create)。关闭后，已有的任务照常运行。 |

要更改开关，请在服务器上编辑该文件，然后执行 `/ul reload`。首次以 v7.11.0 或更高版本启动时，框架会在已有的 `config.yml` 中加入 `player-bans: false` 和 `world-settings: false` 及其注释。v7.12.0 以同样的方式加入 `schedule: false`。文件的其余内容不变。如果不改动其他部分就无法加入某一行（例如各项的值是手工对齐的），框架不会修改文件，并记录一条警告。此时该开关视为关闭，需要你自行添加这一行。

已有的开关保留原值，因此已经开启某个开关的服务器，升级后也会允许该开关的新操作。在 v7.12.0 中，这包括下载文件，因为 `file-read` 默认开启。

`player-bans` 和 `world-settings` 与远程命令互不影响。`commands` 开启时，即使这两个开关关闭，面板也可以执行 `/ban`、`/gamerule` 等命令，因为默认的[黑名单](#远程命令黑名单)不包含它们。反过来，黑名单也不限制这两个开关允许的操作。

自 v7.9.0 起，无论面板是否连接，已绑定的服务器都会在本机的 `.ultikits/history` 中保存近期历史。关闭 `monitoring`、`logs` 或 `player-events` 后，对应的数据也不再记录。保存的内容和期限见 [7.9.0 发布说明](../release-notes/7.9.0#仅在有人查看时上传到-ulticloud)。

框架接收请求时检查适用的能力。如果会话未接受某项能力，或该能力的开关已关闭，框架会返回与原请求关联的 `error`，错误码为 `capability_not_accepted`，`details.capability` 给出能力名称。错误上报使用独立开关 `ultipanel.logging.error-reporting.enabled`，默认 `true`。`/ul reload` 会重载配置；已建立的会话在声明的能力集合改变后会重新连接，模块能力也包含在这个集合内。重载不会重读命令黑名单，也不会应用待生效的模块变更。

在停服的几秒内，需要服务器线程的只读请求得不到回复，或者会失败。具体有哪些请求见[兼容性说明](https://github.com/UltiKits/UltiTools-Reborn/blob/v7.12.0/COMPATIBILITY.md#shutdown-window)。

### 空服暂停期间的请求 {#paused-server}

自 v7.12.1 起，Paper 因无人在线而暂停服务器（`server.properties` 中的 `pause-when-empty-seconds`）时，需要服务器线程的面板请求仍会执行并得到回复。这包括命令及其补全、玩家目录、玩家操作、封禁、世界设置与保存、模块配置、请求的快照，以及停服和重启。在更早的版本中，这些请求要等到服务器恢复运行，例如有玩家进服。

模块和外部插件无须改动。由面板触发的命令、配置修改和 [`PanelMessageEvent`](#观察每一条消息-panelmessageevent) 处理器，现在在暂停期间也会运行。它们交给 `scheduler.global()` 的工作仍要等服务器恢复运行，与在控制台输入的命令一样。

### v7.11.0 新增的能力 {#capabilities-7-11}

下表中的能力始终会声明，因此声明了某项能力不代表对应的开关已打开。开关关闭时，请求的回复是 `disabled_by_config`，`details.setting` 给出完整的键。面板也必须支持该能力；在此之前，它不会发送这些请求。

| 能力 | 请求 | 开关 |
|---|---|---|
| `players:directory` | `players.search`、`players.get` | `monitoring` |
| `players:bans` | `bans.list` | `monitoring` |
| `players:bans` | `bans.add`、`bans.remove` | `player-bans` |
| `worlds:settings` | `world.settings.get` | `monitoring` |
| `worlds:settings` | `world.settings.update`、`world.save` | `world-settings` |
| `telemetry:performance` | 无；在 `status` 和保存的每分钟读数中加入 `performance` | `monitoring` |
| `commands:complete` | `command.complete` | `commands` |
| `files:manage` | `files.create`、`files.move`、`files.copy` | `file-write` |

这两个新开关还为公开枚举 `Capability` 增加了常量 `PLAYER_BANS` 和 `WORLD_SETTINGS`。在按旧版本编译的模块或外部插件中，针对 `Capability` 且没有 `default` 的 `switch` 表达式遇到它们时会抛出 `MatchException`。请添加 `default` 分支并重新编译。其他代码无须改动。

### v7.12.0 新增的能力 {#capabilities-7-12}

这些能力同样始终会声明。开关关闭时，需要该开关的请求回复 `disabled_by_config`，`details.setting` 给出完整的键。

| 能力 | 请求 | 开关 |
|---|---|---|
| `schedule` | `schedule.list` | `monitoring` |
| `schedule` | `schedule.save`、`schedule.delete`、`schedule.run` | `schedule` |
| `files:transfer` | `files.download.open`、`files.download.chunk` | `file-read` |
| `files:transfer` | `files.upload.open`、`files.upload.chunk`、`files.upload.commit` | `file-write` |
| `files:transfer` | `files.transfer.abort` | 无；两个开关都关闭时也接受 |
| `server:info` | `server.info` | `monitoring` |
| `telemetry:plugin-details` | 无；在 `plugins.snapshot` 中加入 `details` 和 `notLoaded` | `monitoring` |
| `server:scan` | `server.scan` | `monitoring` |
| `commands:formatted` | 无；在 `command.result` 中加入 `formatted` | `commands` |

新开关为枚举 `Capability` 增加了常量 `SCHEDULE`。上文对没有 `default` 的 `switch` 表达式的建议同样适用。

自 v7.8.0 起，面板连接断开或关闭 `monitoring` 时，框架会暂停为面板定期采样。启用监控后，每次建立连接时，框架都会先在服务端主线程采样，再发送首批状态和快照。

## 远程命令黑名单 {#远程命令黑名单}

对不可信的面板操作员，应保持 `ultipanel.capabilities.commands: false`。开启远程命令时，框架在启动时读取 `ultipanel.commands.blocklist`。要修改黑名单，先停服，编辑 `plugins/UltiTools/config.yml`，然后启动服务器；`/ul reload` 不会更新名单。

默认值为 `op`、`deop`、`stop`、`restart`、`reload`、`ban-ip`、`pardon-ip`、`whitelist`、`save-off`、`save-all`、`execute`、`return`、`function`。缺少该键时使用默认列表；格式不合规时整份列表被拒绝。框架不会扩充已有的有效列表，`[]` 可停用这份可配置的名单。无论名单内容如何，框架都拒绝从面板发起 `/ulticloud login`、`/ulticloud login <code>` 和 `/ulticloud logout`。

### 别名与嵌套命令 {#v6-5-0-的别名与失败处理}

框架检查去掉命名空间后的命令名，不区分大小写。分派前也检查解析出的命令已注册的写法：列入一个别名可能拦截同一命令的其他写法。直接拦截的请求返回 `command_blocked`，`details.matched` 给出匹配的名称。

同步嵌套调用进入框架命令执行器时会再次检查。嵌套拒绝属于普通的命令反馈，不会产生新的 `command_blocked` 结果。如果包装命令换了发送者，反馈不一定出现在外层命令结果里。黑名单不是沙箱，不能拦截任意包装命令、数据包函数或在后续 tick 分派的命令。

### 远程命令的结果 {#远程命令的结果}

框架在服务器线程上分派面板命令，自 v7.12.1 起[空服暂停期间](#paused-server)也是如此。Paper 的捕获式发送者有控制台权限，但不是控制台发送者本身。要求实际控制台发送者的命令可以拒绝它；框架不会改用控制台重试。

成功时，`command.result` 的 `data.output` 包含分派期间捕获的即时反馈。分派被拒绝时，捕获的反馈改放在 `command_failed` 错误的 `message` 中。即时反馈不会同时回显到控制台。捕获式发送者收到的后续反馈会在结果发出后最多十分钟内转发给控制台，不会补到命令结果里。框架另写审计回显。日志前缀之后的消息正文在英文中为 `[Remote command] > <command>`，在中文中为 `[远程命令] > <command>`。在 `language: auto` 下，面板发送者收到的框架命令反馈使用 `fallback-language`。

自 v7.0.0 起，框架的同步命令方法体在全局 tick 线程上运行。`@RunAsync` 和 `@AsyncCommand` 方法体使用框架的 `async()` 上下文，之后的回复不属于分派的即时结果。面板命令处理器会在分派前去掉输入两端的空白。如果你自行分派命令，也应先去掉这些空白：带尾随空格的字面量命令可能在进入恢复逻辑之前就被新解析器拒绝。

#### 颜色、悬停文字与点击动作 {#command-output-formatted}

自 v7.12.0 起，面板命令的结果除纯文本行外，还保留命令输出中的颜色、文字样式、悬停文字和点击动作。更早的版本只发送纯文本行。模块和外部插件无须改动：命令发给发送者的内容都会保留，无论是组件还是带 `§` 代码的字符串。

- 优先发送纯文本行。两种版本合计超过连接的输出上限（65,536 字节），或某一行包含超过 200 段不同样式的文字时，整个结果都不带颜色。
- 保留打开 `http://` 或 `https://` 地址、执行或建议命令，以及复制文字的点击动作。其他动作会被去掉，超过 1,000 个字符的值以及 `http`、`https` 不是小写的地址也会被去掉。文字本身始终保留。
- 悬停文字以纯文本发送，最多 1,000 个字符。物品显示 ID 和数量，实体显示名称、类型和 UUID。
- 不保留随机字符样式、字体和阴影颜色。

UltiCloud 未接受 `commands:formatted` 时，面板仍收到纯文本行。控制台中列出未接受能力的那一行不会包含它。

### 命令补全 {#command-completion}

自 v7.11.0 起，面板控制台可以补全命令，效果与在服务器控制台按 Tab 相同。该功能由 `commands` 开关控制。

黑名单中的命令没有候选值，也不会出现在候选值中；名单拒绝执行的各种写法都是如此。`execute ... run` 或 `return run` 之后的命令也会检查。与执行命令时一样，Brigadier 重定向（例如指向 `teleport` 的 `tp`）需要单独列入名单。其他插件通过事件为 `run` 之后的命令提供的候选值不在检查范围内。

模块和外部插件的补全器，以及它们的 `AsyncTabCompleteEvent` 和 `TabCompleteEvent` 监听器，都无须改动。它们收到的发送者与执行面板命令时相同：拥有控制台权限，但不是 `Player`。

- 一次回复最多包含 100 个候选值，每个最多 256 个字符。
- 补全器或监听器用时超过 2.5 秒时，面板得不到候选值。补全器在服务器线程上运行，无法中断。
- 监听器处理或取消 `AsyncTabCompleteEvent` 时，面板只显示事件中的内容，或者什么都不显示。Paper 自己的控制台此时仍会加入 Brigadier 的候选值，除非在 Paper 的配置中关闭。

输入的内容可能包含密码。框架不会把它写入日志、远程操作日志、命令历史或错误报告。补全器或监听器失败，或回复用时过长时，框架每分钟最多记录一行日志，写明命令或插件以及异常类型。`@CmdParam(suggest = ...)` 方法失败时每次都会记录，但只有方法名和异常类型。如果插件自行把这些内容写入日志，则仍会出现。

## 玩家与封禁 {#players-and-bans}

### 所有玩家 {#player-directory}

自 v7.11.0 起，面板可以列出所有来过服务器的玩家、按名称搜索，并打开单个玩家的详情：首次和最近一次进服时间、游戏时长、死亡次数、击杀数、进服次数、是否为管理员（OP），以及生效中的封禁。更早的版本只报告在线玩家。该功能由 `monitoring` 开关控制，默认开启。IP 地址和位置始终不会发送。

首次请求会在后台线程上把主世界 `players/data` 中的每个文件读取一次。读完之前，框架会告知面板列表尚不完整。此后，列表随玩家进服和离服更新。

该列表有以下限制：

- 玩家按 UUID 区分。在离线模式的服务器上，改名会得到新的 UUID，因此同一个人会列出两次。
- 服务器运行期间手动添加或删除的玩家文件，要等重启或该玩家进服后才会反映出来。
- 面板翻页期间，列表顺序保持不变。这期间进服的新玩家，要重新加载列表后才会出现。
- 进服次数是服务器记录的已结束次数（`LEAVE_GAME`）加上当前这一次。服务器崩溃会少计一次。
- 如果玩家自 Minecraft 1.12 以后没有再进过服，死亡次数、游戏时长等统计在其再次进服之前都是未知。

### 玩家封禁 {#player-bans}

自 v7.11.0 起，面板可以读取服务器自带的玩家封禁名单，封禁在线和离线玩家，以及解除封禁。读取需要 `monitoring`。封禁和解封需要 `player-bans`，该开关默认关闭。

面板的封禁就是普通的服务器封禁，来源为 `UltiPanel`。没有 UltiCloud 时它仍然有效，也可以用 `/pardon` 解除。面板也能解除在游戏内做出的封禁。模块和外部插件通过 Bukkit 封禁名单添加的封禁，会以它们自己写入的来源显示。IP 封禁、白名单和其他插件自行保存的封禁名单既不读取，也不修改。如果有插件取消了踢出，玩家会一直在线，直到自行断开；封禁已经生效，面板收到的结果为 `kicked: false`。

每次封禁或解封，无论执行还是被拒绝，都会记入远程操作日志。

玩家的名称超过 16 个字符、含有空格，或含有可打印 ASCII 以外的其他字符（例如中文）时，Paper 26.3 不允许其进服，离线模式的服务器也一样。旧记录（`usercache.json`、玩家文件和 `banned-players.json`）中仍可能有这样的名称，Paper 不会为其建立档案。这时封禁使用服务器仍保存在 `usercache.json` 中的名称；没有保存时只使用 UUID。面板会列出所有这类封禁，也可以解除，但不显示名称，除非该 UUID 正是这个名称在离线模式下的 UUID。

#### 未能保存的封禁 {#ban-not-saved}

Paper 先修改内存中的封禁名单，再写入 `banned-players.json`，因此即使写入失败，封禁或解封也会生效，与 `/ban` 相同。每次从面板修改后，框架都会读回该文件。如果文件中没有这次修改，面板会显示失败，并说明修改已经生效但没有保存。再次尝试时，回复为 `already_banned` 或 `not_banned`。远程操作日志把这次修改记为已执行。

重启会撤销这样的修改。磁盘写满时还可能只写入文件的一部分，重启后其中的封禁会全部丢失。重启之前，请先释放磁盘空间或让该文件可写，再封禁或解封任意一名玩家。这次写入会保存整个名单，包括之前的修改。

## 世界设置 {#world-settings}

自 v7.11.0 起，面板可以读取和修改世界的游戏规则、难度、PvP、时间和天气，也可以保存单个世界。读取需要 `monitoring`。修改和保存需要 `world-settings`，该开关默认关闭。

- 面板列出服务器已注册的布尔和整数规则及其默认值。服务器限制了整数规则的范围时，也会显示该范围。
- 没有时钟的世界（例如下界）没有时间设置，服务器不运行天气的世界没有天气设置。极限模式的世界只接受 `hard` 难度。
- 一次请求中的各项修改分别执行。某一项被拒绝时，其他项不受影响，该项保留原值，除非其他插件把它换成了自己的值。
- Paper 的 `config/paper-global.yml` 中 `time.affects-all-worlds` 开启时，修改一个世界的时间，也会修改使用同一时钟的所有世界。
- 修改、保存和被拒绝的请求都会记入远程操作日志，写明世界和设置名称，不含具体的值。服务器不认识的规则 id 只计数。读取不记录。

如果插件取消或替换了游戏规则、时间或天气的修改，框架会遵从插件的结果，面板把该项显示为被其他插件拒绝（`managed_by_plugin`）。模块和外部插件的监听器都适用，都无须改动。这些事件是服务器自己的事件，例如 `WorldGameRuleChangeEvent`、`TimeSkipEvent`、`WeatherChangeEvent` 和 `ThunderChangeEvent`，在服务器线程上触发。

### 保存世界 {#world-save}

服务器完成保存调用后，回复为 `ok`。写入错误（例如磁盘已满）只出现在控制台。自动保存开启时，服务器会在第一次手动保存时输出以下警告。这属于正常现象，不影响保存：`A manual (plugin-induced) save has been detected while server is configured to auto-save`。

保存期间会占用服务器线程，用时取决于该世界加载和改动的内容多少。超过 25 秒时，框架会告知面板保存没有按时完成，但保存仍会继续。如果用时超过 `spigot.yml` 中的 `timeout-time`（默认 60 秒），服务器的看门狗会认为服务器已经卡死并将其关闭。

## 性能读数 {#performance-readings}

自 v7.11.0 起，已绑定的服务器还会在 TPS 下降之前报告负载：最近一分钟的平均和最长每刻耗时，以及所有世界的实体总数和已加载区块总数。在更早的版本中，每刻耗时 10 毫秒和 48 毫秒时报告的都是 20 TPS。这些值包含在实时状态中，也包含在面板 7 天曲线所用的每分钟读数中。`monitoring` 开关决定是否记录和发送。

- 面板不支持这些值时，框架不会发送。控制台中列出云端未接受能力的那一行会包含 `telemetry:performance`。
- 服务器无法给出的值为 `null`，不是 0。测得第一个 tick 之前，以及服务器暂停满一分钟之后，每刻耗时为 `null`。tick 在结束时才计入，因此卡顿要在结束之后才会显示。
- 升级之前保存的每分钟读数没有这些值。降级到 7.10.x 后，已保存的读数仍可完整读取，新增的值会被忽略。

## 服务器与插件信息 {#server-and-plugin-information}

自 v7.12.0 起，面板可以显示已绑定服务器的运行环境、各插件的依赖，以及插件目录中没有加载的文件。更早的版本只报告每个插件的名称、版本、描述和状态。该功能由 `monitoring` 开关控制。

**服务器。** 回复包含 Java 的版本、供应商和垃圾回收器，操作系统，处理器数量，以及服务端软件及其 Minecraft 版本、构建号和发布通道，还会列出当前 UltiTools 版本编译和测试时所用的 Paper 构建。服务器的启动参数可能包含密码，因此框架既不读取，也不发送。

**已加载的插件。** 面板会收到每个插件的作者、网站、必需依赖和可选依赖，以及其中未加载的必需依赖。这些内容来自插件自己的 `plugin.yml` 或 `paper-plugin.yml`。只发送以 `http://` 或 `https://` 开头的网站。

**没有加载的文件。** 对于直接位于服务器 `plugins/` 目录下、但没有对应已加载插件的 JAR，面板会收到文件名，不会收到路径。原因是以下之一：

| 原因 | 含义 |
|---|---|
| `missing_dependency` | 必需的插件没有加载，回复中会列出它的名称。 |
| `invalid_descriptor` | 缺少描述文件、描述文件不是有效的 YAML，或缺少必需的条目。 |
| `api_version` | 服务器不接受该插件的 `api-version`。 |
| `unknown` | 无法判断原因。服务器启动后新增或改动的文件始终属于这一类。 |

`plugins/UltiTools/plugins/` 中的 UltiTools 模块不是 Paper 插件，两份列表都不包含它们。模块和外部插件无须改动。UltiCloud 未接受 `telemetry:plugin-details` 时，插件列表的内容与以前相同。

## 各区块的实体 {#chunk-scan}

自 v7.12.0 起，面板可以查询哪些已加载区块中的实体和方块实体最多，以及它们的类型。[每刻耗时](#performance-readings)较高时，可以据此找出负载的来源。该功能由 `monitoring` 开关控制。

- 收到请求后才会扫描。扫描每刻约占用 2 毫秒，最迟 20 秒后回复。届时尚未完成的，回复包含已统计的部分，并带有 `complete: false`。扫描期间收到的请求会得到同一份结果。
- 扫描中有一个 tick 耗时较长，因为服务器在一次调用中列出一个世界的全部已加载区块。有 10,000 个已加载区块时，服务器启动后的第一次扫描约需 7 毫秒，最多约 15 毫秒，之后的扫描约需 1 至 2 毫秒。
- 只统计已加载的区块，扫描不会加载区块。
- 扫描期间世界仍在变化。移动到其他区块的实体可能被统计两次，也可能没有统计到。轮到之前就已卸载的区块按已扫描、内容为空计算。
- 实体包括在线玩家、掉落物，以及动物和怪物以外的其他实体。

模块和外部插件无须改动。

## 待生效的模块变更 {#pending-module-changes}

自 v7.0.0 起，`/upm install`、`/upm update` 和 `/upm uninstall` 将变更排到下次启动，不改动正在运行的模块。框架在已连接的会话中处理列出待生效变更以及逐项撤销符合条件条目的请求。`upm:pending` 能力没有独立配置开关。上次启动中失败、未完成或需要在服务器上手动处理的条目不能通过这个接口撤销。

同一连接上若有其他请求占用处理队列，撤销请求可能在超时后才执行。重试前先刷新待生效清单。你也可以在服务器上用 `/upm pending` 查看清单，用 `/upm revoke <模块名>` 撤销符合条件的一项。`/ul reload` 不会应用清单中的变更；见[在服务器上应用与恢复](/zh/guide/advanced/upgrading-to-7#apply-and-recover)。

自 v7.7.0 起，新记录的失败原因按服务器配置的语言显示，提到 JAR 时只显示文件名。`failure` 字段仍为字符串或 `null`。已有的原因文本仍可读取，启动日志会保留手动恢复所需的详细信息。

## 远程文件与配置 {#远程文件-api-边界}

`ultipanel.files.editable-roots` 默认包含相对于服务器根目录的 `plugins` 和 `logs`。文件能力仍然适用，扩大根目录范围不会开放框架的私有状态目录或远程操作日志。已保存的云端凭据在 `<服务器根目录>/.ultikits/credentials.json`，位于所有默认可编辑根目录之外，远程文件 API 还会按文件名拒绝它。目录列表最多返回 2,000 项，超出时标记为已截断。远程文件 API 不会删除目录。请求被路径策略拒绝时返回 `path_not_allowed`，`message` 给出原因。目录列表成功返回时，会省略路径策略拒绝的子项。

自 v7.10.1 起，无论可编辑根目录和能力开关如何设置，面板都不能写入或删除 UltiTools 自己的 `config.yml`；开启 `file-read` 时仍可读取。同目录下文件名以 `config.yml.` 开头的文件（例如备份）也是如此。这类请求返回 `path_not_allowed`。请在服务器上编辑该文件，然后执行 `/ul reload` 或重启；修改 `ultipanel.commands.blocklist` 后需要重启。其他插件和模块的配置不受影响。

自 v7.11.0 起，读取、写入和删除文件时，除了请求中的名称，还会检查文件在磁盘上的名称。如果服务器无权列出文件所在的目录，就无法确定这个名称，请求会以 `path_not_allowed` 被拒绝。服务器的文件系统无法表示的路径也得到同样的回复，并记入远程操作日志。更早的版本回复 `internal_error`，且不记录。

### 新建、移动和复制文件 {#file-changes}

自 v7.11.0 起，面板可以在可编辑根目录内新建空文件或目录、移动或重命名文件，以及复制文件。该功能由 `file-write` 开关控制。如果它已经开启，升级后面板就可以执行这些操作。如果不希望面板改动文件，请把它设为 `false`，再执行 `/ul reload`。

- 不会覆盖任何内容。目标名称已存在时，回复为 `already_exists`，不做任何改动。在不区分大小写的文件系统上，只改变大小写的重命名也会这样被拒绝。
- 来源和目标都要通过可编辑根目录和受保护文件的检查，因此 `a.txt` 不能改名为 `a.jar`。
- 不能移动或复制目录（`is_directory`），不能移动符号链接。复制根目录内的链接时，得到的是它所指向文件的副本。
- 移动只需要 `file-write`。把 `file-delete` 设为 `false`，不能阻止面板把文件移到可编辑根目录内的其他位置。文件内容会保留。
- 不能移动到另一个文件系统。请先复制文件，再删除原文件。
- 不能在框架会按名称删除文件的位置放入新内容（`path_not_allowed`）。这包括以 `.jar.part` 结尾，或以 `.tmp-` 加 16 位十六进制数字结尾的名称，`plugins/UltiTools/bootstrap` 和 `messages/reference` 目录，以及名称以 `.ultitools-journal` 结尾的目录。
- UltiTools 自己的 `config.yml`，以及同目录下文件名以 `config.yml.` 开头的文件，不能通过这些操作新建、移动或替换，但仍可复制。

每个得出结果的请求在远程操作日志中记一条，移动或复制的目标写为 `<来源> -> <目标>`。模块和外部插件无须改动。它们不会收到这些改动的通知，下次读取文件时才会看到。

副本保留来源文件的权限。框架先在目标旁边写入名为 `.ultitools-copy-<数字>.tmp` 的文件，写完后再改为目标名称。超过 25 秒、服务器停止、可用空间不足，或来源文件在此期间发生变化时，框架会放弃复制，不留下任何文件。超过面板文件大小上限的来源文件（例如日志）可以继续增长，副本到开始复制时的文件末尾为止。复制结束之前，面板的其他文件请求、`server.properties` 请求和[待生效的模块变更](#pending-module-changes)请求都会等待；自 v7.12.0 起，管理[定时任务](./server-schedule)的请求也是如此。任务本身仍按时执行。

崩溃或断电可能留下以下情况：

- 复制期间崩溃会留下临时文件，它不会自动删除。请在没有复制正在进行时删除它。
- 在没有硬链接的文件系统上，如果恰好在文件获得新名称时崩溃，可能留下一个同名的空文件。其他程序在那一刻写入该文件的内容会丢失。
- 断电之后，刚复制完的文件可能不完整，因为框架不会强制把副本写入磁盘。

### 下载和上传文件 {#file-transfer}

自 v7.12.0 起，面板可以下载可编辑根目录内 10 MiB（10,485,760 字节）以内的文件，也可以把这一大小以内的文件作为新文件上传到其中。两个方向都会拒绝受保护的文件。UltiTools 自己的 `config.yml` 可以下载，但不能上传。下载需要 `file-read`，默认开启。上传需要 `file-write`，默认关闭。如果不允许某个方向，请把对应的开关设为 `false`，再执行 `/ul reload`。该开关控制的其他功能也会一并关闭。

面板只能打开 384 KiB 以内的文本文件，下载则不限内容，例如 `plugins/` 下的数据库和 `logs/` 下压缩的旧日志。下载不会记入远程操作日志。关闭 `file-read` 后，面板也不能列出目录、打开文件或显示模块配置，因此即使 `file-write` 已开启，也不能编辑已有文件或模块设置。

- 上传不会替换已有文件。上传开始或结束时目标名称已存在的，回复为 `already_exists`，不做任何改动。
- 上传目标与[复制](#file-changes)的目标遵守相同的规则。`.jar` 和其他受保护的文件、UltiTools 自己的 `config.yml`，以及框架会清理的名称都会被拒绝（`path_not_allowed`）。
- 在面板结束上传之前，内容保存在内存中。结束时框架先检查长度和 SHA-256，再写入文件。文件要么完整出现，要么不出现，唯一的例外是下文所述没有硬链接的文件系统上的崩溃。
- 下载得到的是开始下载时的文件内容。
- 一台服务器最多同时进行两个传输，第三个会收到 `rate_limited`。两个传输合计最多占用 20 MiB 内存。
- 传输在被放弃、60 秒没有请求，以及连接断开或框架停止时结束。此时不会留下任何文件，也无法继续传输。

面板每结束一次上传，无论是否被拒绝，都会在远程操作日志中记一条 `files.upload.commit`。下载和没有进行到这一步的上传不记录。模块和外部插件无须改动。它们不会收到文件上传的通知，下次查看时才会看到。

上传有以下已知限制：

- 写入已完成的上传时崩溃，会在目标旁边留下 `.ultitools-copy-<数字>.tmp` 文件，它不会自动删除。请在没有上传或复制正在进行时删除它。
- 在没有硬链接的文件系统上，如果恰好在文件获得新名称时崩溃，可能留下一个同名的空文件。其他程序在那一刻写入该文件的内容会丢失。
- 面板对文件、`server.properties`、待生效的模块变更和定时任务的请求逐个处理，因此传输文件时它们也要等待。已有 64 个这类请求在等待时，下一个会被拒绝（`rate_limited`）。如果被拒绝的是结束上传的请求，该上传仍保持打开，可以在 60 秒内再次结束。

### 模块配置 {#module-configuration}

编辑模块配置不同于直接写文件。模块配置处理器在服务器线程上执行，并遵守框架的配置写入规则。配置验证、写入被拒绝的情形和变更生效时机，见[配置文件](/zh/guide/essentials/config-file)。

自 v7.13.0 起，`config.entries` 以 `string` 类型列出模块的 [`Duration`](/zh/guide/essentials/config-file#durations) 设置。值为文件中的文字，不是有效时长时也照样显示。不带单位的数字会加上设置声明的单位，例如 `30` 显示为 `30s`。提交的内容不是有效时长时，该键的修改会被拒绝。使用作者自己的 `Duration` 转换器的设置仍不列出，外部插件的配置文件也不列出。

自 v7.13.0 起，[`ConfigText`](/zh/guide/essentials/config-file#config-texts) 设置同样以 `string` 类型列出，`ConfigText` 或 `Duration` 的列表以 `string_list` 类型列出。没有值的键或列表项显示为空文字。含有换行的文字不列出。文件中只要有一个列表项不是一行文字（例如映射），整个列表都不列出，也不能修改。

自 v7.7.2 起，如果面板的一次保存同时修改某项设置及其下的键，且两项编辑均通过校验，框架会拒绝整次保存，不写入文件。未通过校验的子项编辑不会阻止原本有效的父项编辑。同一个键有多次编辑时，仍以最后一个通过校验的值为准。

## 远程操作日志与实时日志 {#实时日志流}

框架把远程命令的准入结果记入远程操作日志，与命令回复和实时日志流分开。当前写入的文件是服务器根目录下的 `plugins/UltiTools/security/action.log.0`。随附的日志轮转配置为 `ultipanel.logging.action-log.max-size-bytes: 1048576` 和 `ultipanel.logging.action-log.max-files: 5`；远程操作日志没有关闭开关。自 v7.7.1 起，`/ul reload` 可应用这两项轮转设置，无需重启服务器。

自 v7.12.0 起，[定时任务](./server-schedule#log)也会写入该日志：任务记为 `schedule.run`，操作者为 `schedule`；其中每条命令另记一条，操作者为 `schedule:<任务名>`。

自 v7.7.0 起，远程传送超过 25 秒回复期限时，操作日志先记为 `UNKNOWN`。超时不会取消传送。传送最终完成或失败时，框架会另记一条操作日志，不再向面板回复。

`logs` 能力控制实时控制台日志转发。转发的日志行保留生成时的语言，框架不会再次翻译。自 v7.7.0 起，随附的 `config.yml` 不再提供无效的 `ultipanel.logging.batch` 键。框架仍忽略旧配置中的这些值。云端日志流仍大约每秒发送一次 `log.lines`，批次已满也会发送。默认级别是 `info`、`warning`、`error`，默认没有配置排除的记录器。自 v7.7.1 起，`/ul reload` 会把 `ultipanel.logging.levels` 应用到实时日志流，把 `ultipanel.logging.excluded-loggers` 同时应用到实时日志和基于日志的错误上报。以服务器上的日志为准，不要把实时日志流当作完整记录。

自 v7.7.2 起，框架使用实时日志剩余的容量，从旧到新补发启动日志。持续的实时日志可能延迟补发；连接关闭或被替换时会丢弃剩余的启动日志。Java 日志消息使用 `{0}` 等带编号的参数和资源包，百分号按原样处理。

实时日志流总体上不做脱敏。它按服务器打印的原样转发控制台日志行，包括带参数的玩家命令行，例如 `<player> issued server command: /login <password>`。只有注册为敏感命令的命令，参数才会被替换为 `***`（见[敏感命令](#敏感命令)）。随附的 `config.yml` 把 `ultipanel.capabilities.logs` 设为 `true`；不希望面板收到控制台日志行时，把它设为 `false`。

查找消息服务或渲染消息时若抛出 `RuntimeException`，部分框架诊断（包括服务器控制台、面板和 UltiCloud 诊断）只显示消息键（`namespace:path`），不含参数。例如，依赖启动失败或后台任务在停服后期写日志时可能出现这种情况。类加载失败等 `Error` 仍会传播。

启用错误上报后，框架收集 `java.util.logging` 的 `SEVERE` 记录和经镜像转入的 Log4j `ERROR` 记录所附带的异常，包括 Paper 的命令错误。关闭 `logs` 不影响错误上报。若 Log4j 使用异步记录器，或找不到 Paper 的 JUL 转发器，原生 Log4j 记录既不转发也不用于错误上报；`java.util.logging` 记录仍可用于两者。

自 v7.7.1 起，有效云凭据保存在当前位置时，框架从 `onLoad` 开始收集，无需等待连接就绪。从 v6.3.0 之前的版本直接升级时，迁移旧凭据之前的错误只写入本地日志。没有有效云凭据时，不为云端上报排队，包括首次配对前和服主登出后；登出会丢弃原云端绑定队列中的报告。v7.7.1 以前，未配对的服务器也可能排队收集报告。本地日志不受影响。

尚未连上或已检测到断线时，同一云端绑定的报告留在有上限的内存队列中，直到网关接受 `errors` 能力。连接拒绝发送的报告留在队列中。网关不逐条确认收件：如果网络已经中断，但心跳尚未检测到断线（约 90 秒），在此期间被连接接收的报告可能丢失。

`ultipanel.logging.error-reporting.enabled` 控制是否收集。`/ul reload` 会应用错误上报设置；修改 `dedup-window-seconds` 后，定时重置去重窗口的周期也会更新。

自 v7.4.0 起，收集器读满一批后，未读取的第一条报告仍留在队列中，供后续批次处理。

自 v7.6.0 起，200 条错误报告队列首次拒收报告时，收集器会记录丢弃条数，无需等待取出报告或连接面板。选定批次后无法放回队列的报告也计入。收集器每秒最多记录一行，间隔内的丢弃条数计入下次允许记录日志的拒收或取出操作。

自 v7.7.0 起，定时重置去重窗口时也会在同一频率限制允许的情况下记录尚未报告的丢弃条数。窗口默认每五分钟重置一次，因此即使之后没有新报告，也没有取出批次，仍能记录突发丢弃的剩余条数。

自 v7.5.0 起，命令冷却配置未解析时，框架仍记录失败日志，但只上报一次错误；如果执行器属于已加载模块，报告会包含模块归属。

自 v7.7.2 起，错误报告发出后再次出现的相同错误计入下一个去重窗口，仍受采样和队列上限约束。在 `ultipanel.logging.error-reporting` 下请使用不加引号的 YAML 数值：`max-errors-per-batch` 和 `dedup-window-seconds` 使用正的 32 位整数，`sample-after-count` 使用非负的 32 位整数，`sample-rate` 使用 `[0, 1]` 内的数值。无效值会保留此前的有效设置或启动默认值（依次为 `10`、`300`、`10`、`0.1`）。去重窗口无效时，收集器的所有设置保持不变。

## 敏感命令 {#敏感命令}

模块命令如果接受敏感参数，应注册命令名及其所有别名。重复注册无副作用，注册持续到服务器重启；框架的注册表已包含 `ulticloud`。

<!-- UltiCloudDocSnippetsTest: sensitive-commands -->
```java
// In registerSelf(): names and aliases, not full command lines.
UltiTools.getInstance().getSensitiveCommandRegistry().register("privateaction", "paction");
```

自 v7.10.0 起，也可以把 `SensitiveCommandRegistry` 注入模块或已连接外部插件的托管 Bean，在 `@PostConstruct` 方法中调用 `register`。

`com.ultikits.ultitools.websocket.SensitiveCommandRegistry` 匹配命令名时忽略命名空间和大小写。框架会在转发的日志文本，以及自身生成的远程命令回显、拒绝和审计记录中，把匹配命令的参数替换为 `***`。框架不会改写其他插件打印到本地控制台的文本。不要在命令回复或日志消息中输出敏感值；注册并不提供通用的敏感信息过滤。

自 v7.9.0 起，框架能识别早期版本漏掉的已注册命令写法。更长的命令名（如 `/privateactions`）仍是另一条命令。模块和外部插件注册的命令都适用。

自 v7.9.0 起，如果远程控制台执行的命令抛出异常，且框架会对其参数脱敏，那么日志和返回面板的回复只保留异常类型，不含异常消息，因为消息可能重复参数内容。日志还会保留堆栈帧。如果排查问题需要更多信息，请在命令中自行记录，并且不要包含参数。

### 敏感命令的输出 {#sensitive-command-output}

自 v7.12.0 起，从面板执行已注册的命令时，该命令的每个参数在输出行、命令被拒绝时的回复，以及悬停文字和点击动作的值中，也会被替换为 `***`。更早的版本按原样发送输出。其他命令的输出不变。模块和外部插件已经注册的命令无须改动即可生效。

- 注册的命令名之后的每个词都算参数，包括子命令和玩家名。执行 `logadmin reset Steve pw` 后，面板显示 `*** password of ***`。框架自己注册了 `ulticloud`，因此 `ulticloud help` 的输出中，凡是 `help` 都显示为 `***`。
- 只有一两个字符的参数，会连同它所在的整个词一起隐藏。对于 `pin 7`，输出 `PIN7 is 7, not 17` 变为 `*** is ***, not ***`。
- 框架按输入时的写法识别参数，两侧有无引号均可。如果命令以其他形式输出参数，例如改为大写、只输出一部分、经过编码，或去掉了其中的转义引号，则无法识别。
- 命令返回之后才输出的行会进入服务器控制台和日志流，那里只对已注册的 `/命令` 之后的文字脱敏。

命令仍然不应输出敏感内容。

### 服务器自己的日志 {#server-command-log}

玩家每执行一条命令，服务端都会在控制台和 `logs/latest.log` 写一行 `<player> issued server command: ...`。v7.10.0 之前，这一行始终保留玩家输入的原文。

自 v7.10.0 起，框架也会对这一行脱敏，适用于同一批已注册的命令：`Steve issued server command: /privateaction ***`。模块和外部插件注册的命令都有效，不需要额外调用。请在模块或插件启用时注册，早于玩家第一次使用该命令；注册之前写下的日志行保留原文。未注册的命令和其他日志行不变。

只是在参数里提到已注册命令的命令也不变。`/msg Alex try /privateaction first` 在服务器日志中保持完整；面板日志流把整行当作普通文本处理，会显示为 `/msg Alex try /privateaction ***`。通过 `/execute ... run` 执行的已注册命令，两边都会脱敏。

该功能默认开启。如需按原文记录，在 `plugins/UltiTools/config.yml` 中这样设置，再执行 `/ul reload`。发往面板的文本仍会脱敏。

```yaml
logging:
  redact-sensitive-commands: false
```

以下位置仍可能出现原文：

- 命令抛出异常，或服务端因命令未签名而拒绝时，服务端写的错误日志；
- 其他插件写的日志，例如在命令事件中记录的内容；
- 服务器的 Log4j 配置被替换的那一瞬间写下的命令；
- 整个 Log4j 上下文都是异步的服务器上的所有日志行。这不是 Paper 的默认配置；遇到这种情况，框架会输出一次警告。

如果想让敏感内容完全不经过命令，请用带 `TextInput` 的 [`Form`](./ui-service.md#form) 询问玩家。玩家的回答不是命令，服务端不会为它写命令日志。Paper 只在 `DEBUG` 级别记录对话框提交的内容，默认不开启。输入内容在玩家屏幕上不会被遮盖。

## 模块扩展点 {#模块扩展点}

### 请求观察：`PanelMessageEvent` {#观察每一条消息-panelmessageevent}

框架把交给响应器的 `module.request` 作为 `com.ultikits.ultitools.events.PanelMessageEvent` 发布到[模块事件总线](/zh/guide/advanced/module-eventbus)。`getType()`、`getData()` 和 `getRawMessage()` 分别提供解析后的类型、响应器输入和请求信封；JSON 对象是副本。没有匹配响应器的请求，以及不走模块请求路径的框架协议消息，不会产生此事件。

用 `@ModuleEventHandler` 订阅。框架在服务器线程上发布事件，自 v7.12.1 起[空服暂停期间](#paused-server)也是如此。此时处理器交给 `scheduler.global()` 的工作要等服务器恢复运行。处理器不应长时间占用线程。该事件用于观察，不能取消；事件送达时响应器不一定已经完成。

### 响应器注册：`PanelResponderRegistry` {#拥有一个请求-响应类型-panelresponderregistry}

在 `registerSelf()` 中调用 `UltiTools.getInstance().getPanelResponderRegistry()`。将类型注册为 `<identifier>.<action>`，其中标识符是模块的 UltiCloud 标识符。框架去掉 `identify-string` 首尾的空白并转为小写。自 v6.5.0 起，如果该值缺失或无效，框架会对 `plugin.yml` 的名称做同样的处理，并在结果有效时用作标识符。两者都有效但不同时，使用 `identify-string`。

框架只会把请求交给目标模块拥有的响应器。模块能力以 `modules:<identifier>@<X.Y.Z>` 声明，版本后缀不用于补足版本号的分段。若握手没有接受该能力，框架会直接拒绝请求，不执行模块代码。

<!-- UltiCloudDocSnippetsTest: module-responders -->
```java
@Override
public boolean registerSelf() {
    UltiTools.getInstance().getPanelResponderRegistry().registerResponder(
            "example.status", data -> CompletableFuture.completedFuture(new JsonPrimitive("ready")),
            getPluginName(), this);
    return true;
}
```

示例假定模块标识符为 `example`；`CompletableFuture` 来自 `java.util.concurrent`，`JsonPrimitive` 来自 `com.google.gson`。第三个参数是所属模块名，第四个参数把注册显式绑定到当前实例。三参数写法优先采用调用线程当前正在加载的实例，否则用与所属模块名匹配的已加载实例（若有）。不要在构造器里只按名称注册。框架在卸载时释放归属于该实例的响应器，并拒绝注册框架保留的类型或重复注册同一类型。

自 v7.11.0 起，框架还保留以下类型：`files.create`、`files.move`、`files.copy`、`command.complete`、`server.info`、`server.scan`、`players.search`、`players.get`、`bans.list`、`bans.add`、`bans.remove`、`world.settings.get`、`world.settings.update` 和 `world.save`，以及在这些名称后加 `.result` 的类型。以完全相同的名称注册响应器会抛出 `ULTI-7003`，模块和外部插件都是如此。如果异常传出 `registerSelf()`，该模块不会加载；如果传出外部插件的 `onEnable()`，Paper 会禁用该插件。请更改动作名称，并让面板一侧发送新名称。同一前缀下的其他动作不受影响。

自 v7.12.0 起，以下十个类型及其 `.result` 名称同样由框架保留：`files.download.open`、`files.download.chunk`、`files.upload.open`、`files.upload.chunk`、`files.upload.commit`、`files.transfer.abort`、`schedule.list`、`schedule.save`、`schedule.delete` 和 `schedule.run`。例如，标识符为 `schedule` 的模块应注册 `schedule.list-entries`，而不是 `schedule.list`。

响应器收到 `params` 的副本，其中 `actor` 由请求中单独提供并经校验的操作者对象替换。返回一个包含 JSON 值的 future；以 `null` 完成表示成功，结果为 `data: null`，而不返回 future、抛出异常或以异常完成都算失败。找不到响应器时返回 `module_not_found`，超过期限时返回 `deadline_exceeded`。响应只在接收该请求的连接上发出，不会在重连后转发到新连接。

响应器在注册表的工作线程上运行，不占用全局 tick 线程或连接读取线程。同一类型的多次调用也可能重叠。注册表允许四个工作线程同时调用响应器、最多 64 个请求等待；三秒期限包括排队、调用和等待 future 完成。超时不会中断被阻塞的工作线程。需要调用服务端 API 时，用模块注入的 `Scheduler` 切换到拥有该状态的上下文，例如全局状态用 `scheduler.global().supply(...)`，玩家状态用 `scheduler.entity(player)`。空服暂停期间，`scheduler.global()` 不执行任务，等待这类任务的响应器会超过期限。

自 v7.8.0 起，模块和外部插件的响应器完成 future 后，框架在连接线程上编码并发送回复。请在完成 future 前构造好整个 JSON 结果，完成后不要再修改它。并发请求的回复可能乱序到达，请用 `replyTo` 匹配请求。

### 能力名的数量上限 {#capability-name-limit}

一条连接最多声明 64 个能力名。框架自己的能力名排在前面，之后每个响应面板请求的模块或外部插件各占一个。框架在 v7.11.0 中比 v7.10.1 多用 6 个，在 v7.12.0 中又多用 6 个：

| 框架版本 | 默认开关下剩余的名额 | 开关全部打开时剩余的名额 |
|---|---|---|
| 7.10.1 | 53 | 46 |
| 7.11.0 | 47 | 40 |
| 7.12.0 | 41 | 34 |

超出名额的模块和外部插件没有面板功能。被排除的是标识符按字母顺序排在最后的那些，日志不会写明是哪些。

### 外部插件 {#external-plugins}

在 `JavaPlugin` 中成功调用 `UltiToolsAPI.connect(this)` 后，通过 `UltiTools.getInstance().getPanelResponderRegistry()` 获取注册表。使用三参数的 `registerResponder` 重载，第三个参数传入 `getName()` 返回的名称，不要传入规范化后的标识符或 `plugin.yml` 中的原始值。Bukkit 会把 `plugin.yml` 插件名中的空格替换为下划线。断开时按插件名注销，以其他名称注册的响应器不会被这一操作释放。如果错误名称能形成合法标识符，但不匹配任何已加载模块或已连接插件，握手中的版本会是 `0.0.0`。

<!-- UltiCloudDocSnippetsTest: external-plugin-responders -->
```java
private void registerPanelResponders() {
    UltiTools.getInstance().getPanelResponderRegistry().registerResponder(
            "example-plugin.status", data -> CompletableFuture.completedFuture(new JsonPrimitive("ready")),
            getName());
}
```

此示例需要导入 `com.ultikits.ultitools.UltiTools`、`java.util.concurrent.CompletableFuture` 和 `com.google.gson.JsonPrimitive`。

示例假定插件描述中有 `name: Example-Plugin`。UltiTools 去掉名称首尾的空白并转为小写，作为 `<identifier>.<action>` 中的标识符。标识符最多 64 个字符，以 ASCII 字母开头，由小写字母和数字组成的各段之间可用单个点或连字符分隔。`My_Plugin`、`My Plugin` 和 `2Plugin` 无法形成合法标识符，UltiTools 会记录警告，不在握手中声明其响应器。插件名和标识符都不要与 UltiTools 模块或其他外部插件重复。

自 v7.2.0 起，握手使用已连接外部插件自己的描述文件版本来声明 `modules:<identifier>@<X.Y.Z>`，版本统一为 `X.Y.Z`。连接建立后，UltiTools 每五秒检查一次声明的能力集合。连续两次观察到相同的变更后集合会触发一次重连，通常在变更后约十秒内触发，另加正常的重连等待。晚注册和断开连接都会纳入检查，不必执行 `/ul reload`。为已经声明的能力增加响应器不会触发重连。

外部插件可以在托管 Bean 上用 `@ModuleEventHandler` 方法接收 [PanelMessageEvent](#观察每一条消息-panelmessageevent)。面板的「插件」页列出 Bukkit 插件，其中包括外部插件。自 v7.12.0 起，还可以显示插件描述文件中的[作者、网站和依赖](#server-and-plugin-information)。模块网页功能尚未上线，该页面不列出响应器。

#### 玩家链接 {#external-plugin-player-links}

自 v7.2.0 起，通过 `UltiTools.getInstance().getCloudPlayerLinks()` 获取 `CloudPlayerLinks`，并将 `JavaPlugin` 实例作为第一个参数传入。`create` 返回一次性链接请求的 future。请求参数、结果和处理器约定见[玩家链接](/zh/guide/advanced/player-link)。

<!-- UltiCloudDocSnippetsTest: external-plugin-player-links -->
```java
private CompletableFuture<CloudPlayerLinks.LinkCreation> requestPlayerLink(
        UUID playerUuid, String playerName, CloudPlayerLinks.GameAuth gameAuth,
        Set<CloudPlayerLinks.LinkProof> offeredProofs) {
    CloudPlayerLinks links = UltiTools.getInstance().getCloudPlayerLinks();
    return links.create(this, playerUuid, playerName, gameAuth, offeredProofs);
}

private void registerPlayerLinkHandler(CloudPlayerLinks.LinkEventHandler handler) {
    CloudPlayerLinks links = UltiTools.getInstance().getCloudPlayerLinks();
    links.setHandler(this, handler);
}
```

此示例需要导入 `com.ultikits.ultitools.UltiTools`、`com.ultikits.ultitools.websocket.CloudPlayerLinks`、`java.util.UUID`、`java.util.Set` 和 `java.util.concurrent.CompletableFuture`。

在 `UltiToolsAPI.connect(this)` 成功后调用 `setHandler`。插件未连接或已有其他所有者时，调用会抛出 `IllegalStateException`。每台服务器只有一个处理器，模块和外部插件不能同时持有它。处理器回调在专用工作线程上执行，不在主线程上。需要调用服务端 API 时，将操作提交到拥有相应状态的调度上下文。

调用 `links.removeHandler(this)` 可主动释放处理器。插件与框架断开连接时，UltiTools 也会释放处理器，包括 Paper 禁用插件引发的自动断开。如果框架的插件管理器已不可用，断开时无法执行这一步清理。
