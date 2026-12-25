# 面板集成

本页说明自 v7.0.0 起框架如何处理 UltiPanel 集成；该版本的变更概览见 [7.0.0 发布说明](/zh/guide/release-notes/7.0.0)。服务器绑定与连接状态见[云端登录](/zh/guide/advanced/cloud-login)。

自 v7.7.3 起，框架随附的中文消息目录为[设备码登录](./cloud-login.md)提供中文提示。在控制台执行 `/ulticloud login` 时会显示 `正在向 UltiCloud 请求设备码……`。收到设备码后，控制台先显示验证地址和设备码，再显示 ` 或直接打开此链接：<uri>` 和 `设备码将在 <minutes> 分钟后过期。正在等待确认……`。

## UltiCloud 协议 2.1.0 的历史 {#ulticloud-协议-2-1-0}

UltiTools 6.3.1 引入设备码登录与协议 2.1.0。协议变更见 [6.5.0 归档：面板集成](/zh/v6.5.0/guide/advanced/panel-integration.html#ulticloud-协议-2-1-0)，其中也有当时的[敏感命令](/zh/v6.5.0/guide/advanced/panel-integration.html#敏感命令)和[响应器注册](/zh/v6.5.0/guide/advanced/panel-integration.html#拥有一个请求-响应类型-panelresponderregistry)说明。下文说明框架处理哪些请求，不规定具体面板部署提供哪些组件。

## 能力开关 {#能力开关}

框架从 `plugins/UltiTools/config.yml` 的 `ultipanel.capabilities` 读取以下开关：

| 键 | 默认值 | 启用后的框架行为 |
|---|---|---|
| `monitoring` | `true` | 发送服务器指标以及玩家、插件和世界快照。自 v7.9.0 起，还在本地历史中记录每分钟读数和每小时总计。 |
| `logs` | `true` | 发送控制台日志行。自 v7.9.0 起，还在本地历史中记录这些日志行和面板发送的命令。 |
| `player-events` | `true` | 发送玩家进服、离服和命令事件。自 v7.9.0 起，还在本地历史中记录进服和离服。 |
| `file-read` | `true` | 允许读取和列出文件，以及读取模块配置。 |
| `file-write` | `false` | 允许写入文件和模块配置，但 [UltiTools 自己的 `config.yml`](#远程文件-api-边界) 除外。 |
| `file-delete` | `false` | 允许远程删除文件，但 [UltiTools 自己的 `config.yml`](#远程文件-api-边界) 除外。 |
| `commands` | `false` | 允许远程执行命令，仍受命令黑名单限制。 |
| `server-properties` | `false` | 允许读写 `server.properties` 中准许操作的键。 |
| `power-actions` | `false` | 允许结构化的停服和重启请求，不经过远程命令。 |
| `player-actions` | `false` | 允许踢出玩家、修改游戏模式和传送请求。 |

自 v7.9.0 起，无论面板是否连接，已绑定的服务器都会在本机的 `.ultikits/history` 中保存近期历史。关闭 `monitoring`、`logs` 或 `player-events` 后，对应的数据也不再记录。保存的内容和期限见 [7.9.0 发布说明](../release-notes/7.9.0#仅在有人查看时上传到-ulticloud)。

框架接收请求时检查适用的能力。如果会话未接受某项能力，或该能力的开关已关闭，框架会返回与原请求关联的 `error`，错误码为 `capability_not_accepted`，`details.capability` 给出能力名称。错误上报使用独立开关 `ultipanel.logging.error-reporting.enabled`，默认 `true`。`/ul reload` 会重载配置；已建立的会话在声明的能力集合改变后会重新连接，模块能力也包含在这个集合内。重载不会重读命令黑名单，也不会应用待生效的模块变更。

自 v7.8.0 起，面板连接断开或关闭 `monitoring` 时，框架会暂停为面板定期采样。启用监控后，每次建立连接时，框架都会先在服务端主线程采样，再发送首批状态和快照。

## 远程命令黑名单 {#远程命令黑名单}

对不可信的面板操作员，应保持 `ultipanel.capabilities.commands: false`。开启远程命令时，框架在启动时读取 `ultipanel.commands.blocklist`。要修改黑名单，先停服，编辑 `plugins/UltiTools/config.yml`，然后启动服务器；`/ul reload` 不会更新名单。

默认值为 `op`、`deop`、`stop`、`restart`、`reload`、`ban-ip`、`pardon-ip`、`whitelist`、`save-off`、`save-all`、`execute`、`return`、`function`。缺少该键时使用默认列表；格式不合规时整份列表被拒绝。框架不会扩充已有的有效列表，`[]` 可停用这份可配置的名单。无论名单内容如何，框架都拒绝从面板发起 `/ulticloud login`、`/ulticloud login <code>` 和 `/ulticloud logout`。

### 别名与嵌套命令 {#v6-5-0-的别名与失败处理}

框架检查去掉命名空间后的命令名，不区分大小写。分派前也检查解析出的命令已注册的写法：列入一个别名可能拦截同一命令的其他写法。直接拦截的请求返回 `command_blocked`，`details.matched` 给出匹配的名称。

同步嵌套调用进入框架命令执行器时会再次检查。嵌套拒绝属于普通的命令反馈，不会产生新的 `command_blocked` 结果。如果包装命令换了发送者，反馈不一定出现在外层命令结果里。黑名单不是沙箱，不能拦截任意包装命令、数据包函数或在后续 tick 分派的命令。

### 远程命令的结果 {#远程命令的结果}

框架通过自身调度器的 `global()` 上下文分派面板命令。Paper 的捕获式发送者有控制台权限，但不是控制台发送者本身。要求实际控制台发送者的命令可以拒绝它；框架不会改用控制台重试。

成功时，`command.result` 的 `data.output` 包含分派期间捕获的即时反馈。分派被拒绝时，捕获的反馈改放在 `command_failed` 错误的 `message` 中。即时反馈不会同时回显到控制台。捕获式发送者收到的后续反馈会在结果发出后最多十分钟内转发给控制台，不会补到命令结果里。框架另写审计回显。日志前缀之后的消息正文在英文中为 `[Remote command] > <command>`，在中文中为 `[远程命令] > <command>`。在 `language: auto` 下，面板发送者收到的框架命令反馈使用 `fallback-language`。

自 v7.0.0 起，框架的同步命令方法体在全局 tick 线程上运行。`@RunAsync` 和 `@AsyncCommand` 方法体使用框架的 `async()` 上下文，之后的回复不属于分派的即时结果。面板命令处理器会在分派前去掉输入两端的空白。如果你自行分派命令，也应先去掉这些空白：带尾随空格的字面量命令可能在进入恢复逻辑之前就被新解析器拒绝。

## 待生效的模块变更 {#pending-module-changes}

自 v7.0.0 起，`/upm install`、`/upm update` 和 `/upm uninstall` 将变更排到下次启动，不改动正在运行的模块。框架在已连接的会话中处理列出待生效变更以及逐项撤销符合条件条目的请求。`upm:pending` 能力没有独立配置开关。上次启动中失败、未完成或需要在服务器上手动处理的条目不能通过这个接口撤销。

同一连接上若有其他请求占用处理队列，撤销请求可能在超时后才执行。重试前先刷新待生效清单。你也可以在服务器上用 `/upm pending` 查看清单，用 `/upm revoke <模块名>` 撤销符合条件的一项。`/ul reload` 不会应用清单中的变更；见[在服务器上应用与恢复](/zh/guide/advanced/upgrading-to-7#apply-and-recover)。

自 v7.7.0 起，新记录的失败原因按服务器配置的语言显示，提到 JAR 时只显示文件名。`failure` 字段仍为字符串或 `null`。已有的原因文本仍可读取，启动日志会保留手动恢复所需的详细信息。

## 远程文件与配置 {#远程文件-api-边界}

`ultipanel.files.editable-roots` 默认包含相对于服务器根目录的 `plugins` 和 `logs`。文件能力仍然适用，扩大根目录范围不会开放框架的私有状态目录或远程操作日志。已保存的云端凭据在 `<服务器根目录>/.ultikits/credentials.json`，位于所有默认可编辑根目录之外，远程文件 API 还会按文件名拒绝它。目录列表最多返回 2,000 项，超出时标记为已截断。远程文件 API 不会删除目录。请求被路径策略拒绝时返回 `path_not_allowed`，`message` 给出原因。目录列表成功返回时，会省略路径策略拒绝的子项。

自 v7.10.1 起，无论可编辑根目录和能力开关如何设置，面板都不能写入或删除 UltiTools 自己的 `config.yml`；开启 `file-read` 时仍可读取。同目录下文件名以 `config.yml.` 开头的文件（例如备份）也是如此。这类请求返回 `path_not_allowed`。请在服务器上编辑该文件，然后执行 `/ul reload` 或重启；修改 `ultipanel.commands.blocklist` 后需要重启。其他插件和模块的配置不受影响。

编辑模块配置不同于直接写文件。模块配置处理器通过 `global()` 执行，并遵守框架的配置写入规则。配置验证、写入被拒绝的情形和变更生效时机，见[配置文件](/zh/guide/essentials/config-file)。

自 v7.7.2 起，如果面板的一次保存同时修改某项设置及其下的键，且两项编辑均通过校验，框架会拒绝整次保存，不写入文件。未通过校验的子项编辑不会阻止原本有效的父项编辑。同一个键有多次编辑时，仍以最后一个通过校验的值为准。

## 远程操作日志与实时日志 {#实时日志流}

框架把远程命令的准入结果记入远程操作日志，与命令回复和实时日志流分开。当前写入的文件是服务器根目录下的 `plugins/UltiTools/security/action.log.0`。随附的日志轮转配置为 `ultipanel.logging.action-log.max-size-bytes: 1048576` 和 `ultipanel.logging.action-log.max-files: 5`；远程操作日志没有关闭开关。自 v7.7.1 起，`/ul reload` 可应用这两项轮转设置，无需重启服务器。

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

用 `@ModuleEventHandler` 订阅。自 v7.0.0 起，框架通过自身调度器的 `global()` 上下文，在服务器的全局 tick 线程上发布事件。处理器不应长时间占用线程。该事件用于观察，不能取消；事件送达时响应器不一定已经完成。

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

响应器收到 `params` 的副本，其中 `actor` 由请求中单独提供并经校验的操作者对象替换。返回一个包含 JSON 值的 future；以 `null` 完成表示成功，结果为 `data: null`，而不返回 future、抛出异常或以异常完成都算失败。找不到响应器时返回 `module_not_found`，超过期限时返回 `deadline_exceeded`。响应只在接收该请求的连接上发出，不会在重连后转发到新连接。

响应器在注册表的工作线程上运行，不占用全局 tick 线程或连接读取线程。同一类型的多次调用也可能重叠。注册表允许四个工作线程同时调用响应器、最多 64 个请求等待；三秒期限包括排队、调用和等待 future 完成。超时不会中断被阻塞的工作线程。需要调用服务端 API 时，用模块注入的 `Scheduler` 切换到拥有该状态的上下文，例如全局状态用 `scheduler.global().supply(...)`，玩家状态用 `scheduler.entity(player)`。

自 v7.8.0 起，模块和外部插件的响应器完成 future 后，框架在连接线程上编码并发送回复。请在完成 future 前构造好整个 JSON 结果，完成后不要再修改它。并发请求的回复可能乱序到达，请用 `replyTo` 匹配请求。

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

外部插件可以在托管 Bean 上用 `@ModuleEventHandler` 方法接收 [PanelMessageEvent](#观察每一条消息-panelmessageevent)。面板的「插件」页列出 Bukkit 插件，其中包括外部插件。模块网页功能尚未上线，该页面不列出响应器。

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
