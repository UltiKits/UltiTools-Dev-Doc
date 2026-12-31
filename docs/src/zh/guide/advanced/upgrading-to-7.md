# UltiTools 6.x 迁移

本页是把 UltiTools 6.x 模块和独立 Paper 插件迁到 7.x 的唯一指南。当前目标版本为 7.16.0，内容覆盖 7.0.0 删除的 API，以及 7.1.0 至 7.16.0 对既有代码有影响的行为变化。

6.x 模块 JAR 不能直接在 7.x 上运行，必须迁移源码、重新构建并安装新的 JAR。只修改 `plugin.yml` 的 `api-version` 不能让旧 JAR 兼容。

## 适用范围 {#scope}

- 从任意 6.x 版本迁到 7.x。目标环境是 Paper 26.3 build 258 和 Java 25。
- 6.0 至 6.4 的读者除本页外，还要完成 6.3.0、6.4.0 和 6.5.0 发布说明中的破坏性变更。[迁移对照表](#migration-table)的「生效版本」列标出移除或废弃发生的版本。
- 6.x 的模块和通过[外部插件 API](./external-plugin-api)连接的独立 Paper 插件都适用。两类项目都要重新构建，模块 JAR 还要满足整数 `api-version` 要求。
- 7.0.0 是破坏性 API 基线。7.1.0 至 7.16.0 的非实验性公开 API 保持二进制兼容，只有一个例外：`AbstractConfigEntity` 或 `BaseCommandExecutor` 的子类，如果已经声明了与[基类新增方法](../release-notes/7.10.0#框架新占用的方法名)同名、同参数、同返回类型的方法，就无法在 7.10.0 及以后的版本上加载。标有 `@ApiStatus.Experimental` 的 API 可以在任一 7.x 次版本中更改或移除。7.4.0 给 `@CmdParam` 增加了 `raw()` 元素，这是源码级不兼容：已有 JAR 仍可加载，直接实现该接口的类在下次重新编译时需要补上 `raw()`。7.10.0 以同样的方式给 `@CmdParam` 增加了 `byName()`，给 `@CmdMapping` 增加了 `description()`；7.13.0 给 `@ConfigEntry` 增加了 `bareNumber()`。
- 不支持原地降级到 6.x。需要回到 6.x 时，恢复与旧版本配套的升级前备份。

## 迁移步骤 {#steps}

| 步骤 | 做什么 | 详见 |
| --- | --- | --- |
| 1 | 备份服务器、旧 JAR、配置、世界和模块数据 | [升级前准备](#before-upgrade) |
| 2 | 升级到 Java 25 与 Paper 26.3，设置构建依赖和整数 `api-version` | [构建目标与模块准入](#build-target) |
| 3 | 替换被删除的类型和成员 | [已删除的公开 API](#removed-public-apis)、[迁移对照表](#migration-table) |
| 4 | 逐子系统迁移命令、文本、物品、调度、界面和配置 | 下列各节 |
| 5 | 核对 7.1 至 7.16 的行为变化 | [7.1 至 7.16 的行为变化](#later-changes) |
| 6 | 重新构建、检查产物、在测试服验证并部署 | [重新构建并检查产物](#rebuild-and-check)、[在服务器上应用与恢复](#apply-and-recover) |

## 升级前准备 {#before-upgrade}

1. 更换版本之前先备份服务器。成套保留旧框架和模块 JAR、配置、世界存档及模块数据。备份文件或数据库中的库存和序列化物品字符串：[7.0 写入的物品数据](#item-migration)无法用 6.x 读取。
2. 在旧 6.x 框架上，让每个待生效的 `/upm update` 完成一次启动确认，再安装 7.x。这一步适用于已暂存、但还没有在 6.x 上启动确认的更新。如果把它带入 7.x，新框架可能拒载暂存的 JAR，触发回滚；恢复出来的 6.x JAR 也低于新 API 下限。继续前先检查 6.x 启动日志。见[兼容性政策中的待生效更新限制][module admission]。
3. 安装 Java 25 和 Paper 26.3 build 258。Paper 启动时会解析框架的运行时库；服务器需要能访问 Paper 默认的 Maven Central 镜像（`maven-central.storage-download.googleapis.com`），或访问 Paper 环境变量 `PAPER_DEFAULT_CENTRAL_REPOSITORY` 指定的镜像，除非这些库已有缓存。解析失败时 Paper 可能只报告 `Error resolving libraries`。
4. 为每个仍在使用的模块准备 7.x 构建。旧 `lang/` 文件中服主修改过的译文不会被带过来，需要按[旧语言文件与配置注释](#legacy-language-files)移到覆盖文件。
5. 检查模块是否把数据写进了框架目录，或依赖框架供应的第三方库。这些内容在 7.x 中不会自动迁移，见[独立 Paper 插件](#external-paper-plugins)和[旧箱子页面与确认组件](#chest-and-confirmation)。

如果不想保留已暂存的 6.x 更新，先阅读 [6.x 的更新与卸载](./module-versioning#_6-x-的更新与卸载)。6.x 的 `/upm uninstall` 不只是撤销更新：它还会卸载模块并删除模块 JAR。

## 构建目标与模块准入 {#build-target}

自 v7.0.0 起，目标环境是 Paper 26.3 build 258 与 Java 25。使用 Java 25 工具链，设置 Java 25 编译目标，依赖 `com.ultikits:UltiTools-API` 7.x 和 `io.papermc.paper:paper-api:26.3.build.258-stable`。框架与 Paper API 由服务器提供，用 Maven `provided`（Gradle `compileOnly`），不要打进模块 JAR。检查原先依赖 UltiTools 供应的其他库。需要留在旧环境时，见[支持 1.21 以下的服务器](./older-servers)。

在模块 JAR 根目录的 `plugin.yml` 中声明 UltiTools API 级别：

```yaml
api-version: 700
```

自 v7.0.0 起，准入范围是 `700` 到运行中的框架 API 级别，含两端，且必须为整数。这不是 Paper 的 `api-version: '26.3'`。只修改旧 JAR 的声明无法修复对已删除 API 的引用。UltiTools 仍用共享的、优先委派给父加载器的 `URLClassLoader`，按原样加载重新构建的 JAR，不再改写字节码、探测服务端 API、执行启动及离线链接审计，也不再提供这些审计的内部类。容器跳过诊断只报告实际遇到的缺失符号，不会补全缺失的能力。

存在可读的元数据与 `main:` 条目时，整数和下限检查在解析主类之前执行。若 `plugin.yml` 无法读取或没有 `main:`，先修正元数据。启动日志区分以下准入问题：

| 声明 | 检查项 |
| --- | --- |
| 缺失或不是整数 | 日志含 `未声明有效的 api-version`（英文：`has no valid api-version`）。缺少键或只写键不带值时，显示 `<missing>`（英文）或 `<缺失>`（中文）；`''`、`'26.3'`、`'1.21'` 或 `'abc'` 等值带引号显示。带引号的整数（如 `'700'`）也有效。 |
| 整数低于 `700`，如 `630` | 日志列出声明值和下限；可搜索 `要求的最低级别`（英文：`below the minimum`）。请安装重新构建的 JAR。 |
| 整数高于运行中的框架 API 级别 | 已安装的框架版本低于模块声明所需的级别。 |

因整数或下限检查被拒的 JAR 不会为其他模块提供主类或辅助类，且只计入一次 `Failed`。拒载不会阻止其他符合条件且不依赖被拒模块的模块加载。例如，若 `630` 和 `700` 的两份 JAR 声明同一个主类，即使 `700` 的文件名排序在后，也可由它提供类。警告仍会列出两个副本；框架不会自动删除文件。当多个副本均符合准入要求时，[仍按文件名排序](./module-versioning#同一模块的两个副本)。

依赖其他服务器插件时，在模块描述文件的 `depend` 或 `softdepend` 中声明提供方。见[其他插件的类](./startup-phases#其他插件的类)与[运行库](./startup-phases#运行库)。

## 已删除的公开 API {#removed-public-apis}

在重新构建之前，按下表查找需要替换的 6.x 调用和类型。左栏是自 v7.0.0 起不再可用的 API，而不是仅标记为弃用的 API。

| 7.0 已删除的 6.x API | 7.x 替代写法 |
| --- | --- |
| `AbstractCommand`、`AbstractTabExecutor`、`AbstractPlayerCommandExecutor`、`AbstractConsoleCommandExecutor` | 继承 `BaseCommandExecutor`，需要限制发送者类型时用 `@CmdTarget`；见[命令](#command-migration)。 |
| `i18n(...)`、`MessageUtils`、`Localized`、`Language`、`FrameworkText`、`OfficialLanguageFiles` 和旧语言 getter | 注入 `Messages`；确实需要服务器后备语言时，用 `LocaleResolver#fallback()`。 |
| `@I18n`、`@UltiToolsModule(i18n = …)` 和 `supported()` | 删除声明、覆盖和调用，随模块打包 `messages/<语言>.yml`。 |
| `XVersionUtils`、`Sounds`、`Colors#getCode()` | 改用 Paper 与 Adventure API；用 `Colors#getGlassPaneMaterial()` 取玻璃板 `Material`。见[原生物品与音效](#items-and-sounds)。 |
| `ItemStackBuilder` | 构建 `ItemSpec` 后调用 `ItemRenderer#render(ItemSpec, Audience)`，或直接创建并编辑原生 `ItemStack`。 |
| `BaseInventoryPage`、`BasePaginationPage`、`IconWrapper`、`RenderNodeDiffer`、`DiffResult` | 用 `DeclarativeGui` 和 `ItemSpec`；分页用 `State` 和 `GridView`，自 v7.10.0 起也可用 [`PagedGrid`](/zh/guide/advanced/ui-service#paged-lists)。界面服务渲染网格快照。 |
| `BaseConfirmationPage`、`widgets.Confirm`、`InventoryConfirm`、`ChatConfirm`、`Buttons`、`ViewType`、`DependenceManagers#initInventoryAPI` | 确认界面改用 `ui.Confirm`，聊天确认由模块发送可点击的提示，带文字的按钮用 `TextButton`。无需替换旧物品栏初始化方法或 `ViewType`。 |
| `Toast`、`NotificationService#sendToastNotification` | 没有可直接替换的进度弹窗工具。改用标题、动作栏或聊天通知。 |
| `Hologram` | 生成并管理 Paper 的 `TextDisplay`。 |
| `NotificationService` 的旧发送方法签名和 `InMemoryNotificationService` 的无参构造器 | 注入 `NotificationService`，迁移到[返回 `void` 的方法](#notifications-migration)。 |
| `SecurityPolicy` 和 `ClassLoaderUtils` 上的类名过滤方法及审计桥接 | 删除这些调用，没有替代过滤器或审计。JAR 结构检查仍在，但不是沙箱。 |
| `ChatCallbackManager` 及隐藏命令 `/ultitools_callback` | 用 Adventure 的 `ClickEvent.callback` 自行发送可点击提示；见[确认与聊天回调](#confirm-migration)。 |
| 加载期链接审计的内部类，如 `LinkageAudit`、`ServerApiProbe`、`ClassRewriteRule` | 删除相关调用。没有替代的审计或探测器。 |

### 其他被删除的成员 {#other-removed-members}

下表列出没有进入迁移对照表、但会破坏源码或二进制兼容的公开成员。多数属于框架内部；标为「无模块侧替代」的成员不要在新代码中寻找对应写法。

| 6.x 成员 | 7.x 说明 |
| --- | --- |
| `BaseCommandExecutor#onCommand(...)`、`#onTabComplete(...)` | Bukkit 入口已删除。继续继承 `BaseCommandExecutor`，用注解映射或 `BrigadierCommand` 注册命令。 |
| `CommandContext#withParsedParams(Map<String, String[]>)` | 参数改为 `Map<String, Object>`；`getParsedParams()`、`getParam()`、`getParamValue()` 也返回类型化值。 |
| `CommandContext#getCommand()` | 改用 `getCommandName()`。 |
| `TabCompletionContext.of(CommandSender, Command, String[])`、`of(Player, Command, String[])`、`getCommand()` | 改用 `of(CommandSender, String, String[])` 和 `getCommandName()`。 |
| `ItemDisplay#builder(ItemStack)`、`getDisplayName()`、`getLore()`、`getItemStack()` | 改用 `builder(ItemSpec)`；`getIcon()` 返回 `ItemSpec`。 |
| `TextButton#getText()`、`#getLore()`、`#getClickHandler()` | 返回类型分别改为 `Text`、`List<Text>` 和 `GridAction`。 |
| `RenderNode(SlotKey, int, Icon)`、`getIcon`/`setIcon`、`getClickHandler`/`setClickHandler` | 改用 `GridItem`、`SlotBinding` 和 `GridAction`。 |
| `GuiRenderer(Gui, Player, ...)`、`getGui()`、`handleClick(...)` | 改用 `GuiRenderer(Text, int, GuiScheduler, Consumer<Grid>)`；点击由界面后端分派。 |
| `GuiScheduler()`、`GuiScheduler(Plugin)`、`GuiScheduler(Plugin, long)` | 改用 `GuiScheduler(Scheduler, Player)`。 |
| `StatefulDeclarativeGui(Player, String, String, int)` | 构造器与 `DeclarativeGui` 一致：`(UiService, Scheduler, Player, String, Text, int)`。 |
| `UltiTools#getServerJar()`、`UltiTools()` 公开构造器 | 已删除；框架实例由 Paper 构造。需要定位服务器 JAR 时，读取 `Bukkit.class` 的 `ProtectionDomain`。 |
| `UltiToolsPlugin#commitLanguageProvenance()` | 框架内部方法；无模块侧替代。 |
| `PluginManager#setModuleScanObserver(...)` | 框架内部观察者，无模块侧替代。 |
| `PluginInstallUtils#uninstallPlugin(...)`、`uninstallPluginReporting(...)` | 框架内部安装事务；无模块侧替代。 |
| `PluginInstallUtils#installReporting(...)` 返回 `InstallResult` | 框架内部方法；无模块侧替代。 |
| `ModuleFileTransactions#cancelStagedUpdates`、`forgetDeferredRemoval`、`recordDeferredRemoval`、`flushReports(Logger, Function)` | 框架内部安装事务，无模块侧替代。`flushReports` 现在接收 `Messages`。 |
| `PluginInitiationUtils#scheduleUnlessDisabling(...)` | 框架内部调度工具，无模块侧替代。 |

## 迁移对照表 {#migration-table}

五列依次为旧名、类型、状态（移除或废弃）、替代写法和该状态的生效版本。

<!-- @include: ../../../.framework-bundle/migration.zh.inc -->

## 命令 {#command-migration}

自 v7.0.0 起，UltiTools 将注解命令编译成 Brigadier 命令树，通过 Paper 的命令生命周期注册。6.x 接受的命令格式现在可能导致相应模块无法加载；当前格式规则见[命令执行器](../essentials/cmd-executor)。按[被拒绝的格式](../essentials/cmd-executor#被拒绝的格式)检查声明。

| 6.x API | 7.x 替代写法 |
| --- | --- |
| Bukkit `TabExecutor`、`onCommand`、`onTabComplete`；`matchMethod`、`parseParameters`、`validateParameterCount`、`parseParameterValue` | 使用 `BaseCommandExecutor` 的类型化映射；没有替代的字符串匹配器。 |
| `AbstractCommand`、`AbstractTabExecutor`、`AbstractPlayerCommandExecutor`、`AbstractConsoleCommandExecutor` | 使用带 `@CmdTarget` 的 `BaseCommandExecutor` 或 `BrigadierCommand`。 |
| `suggest(Player, Command, String[])`、`suggest(CommandSender, Command, String[])` | `suggest(CommandSender, String, String[])`。 |
| `CommandContext.getCommand()` 及构建器的 `command(...)` | `getCommandName()` 与 `commandName(String)`；`getParsedParams()` 返回 `Map<String, Object>`，`getParam` 与 `getParamValue` 返回 `Object`。 |
| 接收 `Class<? extends CommandExecutor>` 的 `CommandManager.register`；`registerCoreCommand(CommandExecutor)` | `Class<? extends BaseCommandExecutor>`；`registerCoreCommand(BaseCommandExecutor)`。 |
| `unregister(String)`；`getPluginByCommand(Command)` | 随模块或外部插件注销命令；`getPluginByLabel(String)` 通过主标签、别名或带命名空间的标签查询所属模块。 |
| `CommandTabCompletionDispatch`；`TabCompletionManager.suggest(Player, Command, String[])`、`createContext(Player, Command, String[])`、`suggestFirstArgs` | Brigadier 补全字面量；使用基于上下文的提供者入口。`TabCompletionContext.getCommand()` 改为 `getCommandName()`。无候选即返回空结果，控制台与 RCON 也一样。 |
| `WorldParser`、`GameModeParser`、`LocationParser`、`EnchantmentParser` 与隐式内置注册项 | 原生参数映射；只对未映射的类型显式注册自定义 `TypeParser`。自 v7.10.0 起，声明为 `@Component` 的解析器无需注册，枚举类型无需解析器。 |

`getMappings`、`handleHelp`、`getHelpCommand`、`createDefaultValidatorChain`、`executeCommand` 与 `buildMethodParams` 保留。详见框架的[兼容性说明](https://github.com/UltiKits/UltiTools-Reborn/blob/main/COMPATIBILITY.md#command-engine-as-of-700)。

参数输入还有以下与 6.x 不同的行为：

| 6.x 行为 | 7.x 行为 |
| --- | --- |
| 布尔值经 `Boolean.parseBoolean` 转换，`yes` 等输入静默变成 `false` | 只接受 `true` 和 `false`。 |
| 找不到玩家时把 `null` 传入参数 | 拒绝该次调用；玩家由 Paper 选择器解析。 |
| `Location` 写作 `world,x,y,z` | 在命令来源的世界内写作 `x y z`，支持相对坐标。 |
| `Material` 接受 `DIAMOND` 这类枚举拼写 | 接受小写资源键，如 `minecraft:diamond`。 |
| 数组参数可以是非贪婪形式 | 数组必须使用末尾的 `<name...>` 形式，否则编译失败。 |
| 无候选时按 Bukkit 约定回退到在线玩家或 `null` | 无候选即结果为空，所有发送者一致。 |

`@AsyncCommand(processingMessageKey = ...)` 使用 `<namespace>:<path>` 形式的消息键；值无效时记录警告并使用默认处理中提示。异步方法体在当前版本由框架调度器执行，卸载时最多等待约十秒，详见[执行线程与卸载](../essentials/cmd-executor#执行线程与卸载)。

## 文本与语言 {#messages-migration}

自 v7.0.0 起，`Messages` 是唯一的文本系统，`messages/<语言>.yml` 是唯一的消息目录。模块随包提供新的消息目录，服主修改过的旧译文需要手动迁移。

- 语言文件：将 `lang/` 中需要保留的译文移到 `src/main/resources/messages/<语言>.yml`，改用小写点分键和 MiniMessage 值。只读取 `.yml`，不解释 `§` 或 `&` 颜色码；旧文件不会自动导入。转换旧文字的方法见[旧式颜色码和占位符](../essentials/messages#legacy-text)。留在配置文件里的文字见[配置文件中的文字](../essentials/messages#configuration-texts)；自 v7.13.0 起，`ConfigText` 设置可以读取 `§` 和 `&` 颜色码。
- 源语言：模块自身文本不是英文时，在模块的 `plugin.yml` 中声明 `source-language`；默认为 `en`。
- 发送文本：用 `@Autowired` 注入 `com.ultikits.ultitools.text.Messages`，用 `messages.key(path)` 构造键，用 `messages.send(...)` 发送，按接收者解析语言；默认根据玩家客户端语言选择，也受服主语言设置及后备规则影响。玩家或服主的输入以 `Arg.string` 传入，绝不拼进模板。实体名称、文本展示实体和共享 Boss 栏使用 `messages.shared(Text)`。
- 默认值：新装时 `language` 与 `fallback-language` 均为 `auto`；主机时区不是中国时区时，控制台和后备语言为英文。见[语言选择](../essentials/messages#language-selection)。
- 旧文本 API：用 `Messages` 替换 `i18n(...)`。若确实需要服务器后备语言，注入 `LocaleResolver` 并调用 `fallback()`，不再调用 `getLanguageCode()` 或 `getConfiguredLanguage()`。
- 语言声明：删除 `supported()` 覆盖和旧语言声明，随模块打包各受支持语言的语言文件。

### 已删除的文本类型和入口 {#removed-text-apis}

| 6.x | 7.x |
| --- | --- |
| `i18n("original sentence")` | 注入 `Messages`，调用 `messages.send(sender, messages.key("a.b"), args…)`。 |
| `String.format(i18n(k), x)` | 在消息模板中写 `<name>` 等命名标签，传入 `Arg.string("name", x)`；数值用 `Arg.number`。 |
| `getLanguageCode()` | 需要服务器后备语言时注入 `LocaleResolver` 并调用 `fallback()`；给收件人发消息时直接用 `Messages`。 |
| `supported()`、`@I18n`、`@UltiToolsModule(i18n = …)` | 移除覆盖或声明，随模块打包 `messages/<语言>.yml`。 |
| `lang/<语言>.json`、`.yml`、`.yaml` | 随包提供 `messages/<语言>.yml`，用点分键替代句子键。 |
| `MessageUtils.sendMessage(...)` | 改用 `Messages.send(...)`；已有的 Adventure 组件用 `Text.literal(component)`。 |
| `@ConfigEntry(comment = "{k}")` | 在模块的 `messages/<语言>.yml` 中定义 `k`。若措辞有变，把 6.x 的旧文字列入 `@ConfigEntry(previousComments = …)`，框架才能识别并替换旧注释。 |

- 发送消息：`UltiToolsPlugin#i18n(String)`、`UltiToolsPlugin#i18n(String, String)`、`UltiTools#i18n(String)`、`UltiTools#i18n(String, String)` 和 `MessageUtils` 已删除。按上表改用 `Messages`。
- 读取语言：`UltiToolsPlugin#getLanguageCode()`、`UltiToolsPlugin#getConfiguredLanguage()`、`UltiToolsPlugin#getLanguage()`、`UltiTools#getLanguage()` 和 `Language` 已删除。需要服务器后备语言时用 `LocaleResolver#fallback()`；按收件人发送消息时用 `Messages`。
- 声明语言：`Localized`（包括 `Localized#supported()`）、`UltiToolsPlugin#supported()`、`UltiTools#supported()`、`@I18n` 和 `@UltiToolsModule` 的 `i18n` 属性已删除。删除覆盖和声明，改为随模块打包消息目录。
- 旧工具：`UltiToolsPlugin#overrideLostPlaceholders(...)`、`FrameworkText` 和 `OfficialLanguageFiles` 已删除。改用模板的命名参数，用消息目录和覆盖文件替代旧语言文件的管理方式。

<span id="existing-language-files"></span>
<span id="declaring-languages-is-deprecated"></span>
<span id="声明语言已弃用"></span>

### 旧语言文件与配置注释 {#legacy-language-files}

7.x 不再从模块 JAR 读取或解出旧 `lang/` 资源。`language: zh-myserver` 仍会选择基础语言 `zh`，但不会加载旧自定义文件。

启动时若发现旧目录，框架只记录一条 INFO：检查 `plugins/UltiTools/lang` 和 `plugins/UltiTools/pluginConfig/<模块名>/lang`，不递归，最多列出 20 个路径，其余只报数量。请将修改过的翻译手动写入[覆盖文件](../essentials/messages#operator-overrides)。

把 6.x 配置注释的译文从 `lang/` 移到 `messages/<语言>.yml` 时，如果改了措辞，请把旧文字原样列入 `@ConfigEntry(previousComments = …)`。框架才能识别并替换 `config.yml` 中自己写入的旧注释。无法识别的注释（包括只与 6.x 自定义 `lang/` 文件匹配的注释）原样保留为服主内容。例如：

```java
@ConfigEntry(comment = "{config.lock.timeout}", previousComments = {"锁等待超时"})
private int lockTimeout = 30;
```

```yaml
# messages/zh.yml
config.lock.timeout: "等待获取锁的最长时间"
```

`previousComments` 是当前 API：它列出框架以前写过的注释原文，匹配时替换为当前译文。

## 原生物品与音效 {#items-and-sounds}

自 v7.0.0 起，框架不再提供 XSeries 或跨版本的材质与音效兼容层。`Colors` 仍然存在，并新增 `getGlassPaneMaterial()`。同时维护 6.x 和 7.x 源码时，可直接用 `Material.CYAN_STAINED_GLASS_PANE` 等原生常量。

在 7.x 中把材质名转换为物品，请使用 `Material.matchMaterial`。它接受当前材质名（如 `DIAMOND`）和带命名空间的 key（如 `minecraft:stone`）；框架不查询旧名称，也不回退为其他物品。把材质交给 `ItemSpec.builder` 之前，先排除 `null`、纯方块和空气的结果，写法见[物品构建与存储](#item-migration)。

以下原生写法自 v7.0.0 起适用，使用 `org.bukkit.Material`、`org.bukkit.Sound`、`org.bukkit.enchantments.Enchantment`、`org.bukkit.inventory.ItemFlag` 和 Adventure 的 `net.kyori.adventure.text.Component`：

| 6.x 写法 | 7.x 原生替代 |
| --- | --- |
| XSeries 材质或 `XVersionUtils` 物品工厂 | `new ItemStack(Material.STONE)`，或 `itemRenderer.render(ItemSpec.builder(Material.STONE).build(), player)` |
| 将 `XVersionUtils.getSound(Sounds.ENTITY_ENDERMAN_TELEPORT)` 传给 `playSound` | `player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, volume, pitch)`（音量和音调沿用原调用） |
| 用 XSeries 附魔产生隐藏附魔的发光效果 | `ItemSpec.builder(Material.PAPER).glint(true).build()`，再渲染（只显示光泽，不添加附魔） |
| `XVersionUtils.sendActionBar(player, "Ready")` | `player.sendActionBar(Component.text("Ready"))` |

音效和附魔 API 在游戏逻辑执行时调用，不要放在静态初始化或枚举构造器中。纯视觉的光泽用 `ItemSpec.Builder#glint(true)`，已有物品栈用 `ItemMeta#setEnchantmentGlintOverride(Boolean)`；两者都不添加附魔。彩色玻璃使用 `new ItemStack(Colors.CYAN.getGlassPaneMaterial())`；现有 GUI 的玻璃颜色和按钮材质不变。

### `XVersionUtils` 方法对照 {#xversionutils-replacements}

自 v7.0.0 起，旧类中的全部 15 个公开方法在 Paper 26.3 上按下表替换。其中 `color` 是保留的 `Colors` 枚举值，物品构造器是 `org.bukkit.inventory.ItemStack`。「没有直接等价物」指单个 Paper 调用无法保留整个辅助方法的行为，需要在自己的代码中保留表内说明的检查。

| 已移除的 6.x 方法 | Paper 26.3 替代与需要保留的行为 |
| --- | --- |
| `getColoredPlaneGlass(Colors color)` | `new ItemStack(color.getGlassPaneMaterial())`；固定颜色可直接使用如 `Material.CYAN_STAINED_GLASS_PANE` |
| `getColoredWool(Colors color)` | `new ItemStack(Material.valueOf(color.name() + "_WOOL"))` |
| `getSign()` | `new ItemStack(Material.OAK_SIGN)` |
| `getEndEye()` | `new ItemStack(Material.ENDER_EYE)` |
| `getEmailMaterial(boolean isRead)` | `new ItemStack(isRead ? Material.FILLED_MAP : Material.PAPER)` |
| `getHead(OfflinePlayer player)` | `new ItemStack(player.isOp() ? Material.DRAGON_HEAD : Material.PLAYER_HEAD)`；旧辅助方法仅选择头颅类型，不设置玩家皮肤 |
| `getGrassBlock()` | `new ItemStack(Material.GRASS_BLOCK)` |
| `registerNewObjective(Scoreboard scoreboard, String name, String criteria, String displayName)` | 没有直接等价物：先调用 `scoreboard.getObjective(name)`，存在就返回；不存在时调用 `scoreboard.registerNewObjective(name, Criteria.DUMMY, displayName)`。旧辅助方法忽略 `criteria`，始终创建 dummy 类型的计分项 |
| `getSound(Sounds sound)` | 使用 `Sound.ENTITY_ENDERMAN_TELEPORT` 或其他对应的原生音效常量；调用方也要替换已删除的 `Sounds` 类型 |
| `getBed(Colors bedColor)` | `new ItemStack(Material.valueOf(bedColor.name() + "_BED"))` |
| `getItemDurability(ItemStack itemStack)` | 没有直接等价物：若 `itemStack.getItemMeta()` 是 `org.bukkit.inventory.meta.Damageable`，返回 `itemStack.getType().getMaxDurability() - damageable.getDamage()`，否则返回 `0`。单独的 `getDamage()` 是已损耗值，不是剩余耐久 |
| `getItemInHand(Player player, boolean isMainHand)` | `isMainHand ? player.getInventory().getItemInMainHand() : player.getInventory().getItemInOffHand()` |
| `sendActionBar(Player player, String message)` | 纯文本使用 `player.sendActionBar(Component.text(message))` |
| `sendPlayerList(Player player, String header, String footer)` | `player.setPlayerListHeaderFooter(header, footer)` 保留字符串调用；Adventure 纯文本可用 `player.sendPlayerListHeaderAndFooter(Component.text(header), Component.text(footer))` |
| `getBlockFace(Block placedBlock)` | 没有直接等价物：读取 `placedBlock.getBlockData()`；若它是 `org.bukkit.block.data.Directional`，返回 `directional.getFacing()`，否则返回 `org.bukkit.block.BlockFace.NORTH` |

模块若继续使用 XSeries，必须用 Maven Shade 或 Gradle Shadow 自行打包依赖并重定位包名（shade + relocate）。不能依赖框架提供，也不能只声明为 `provided`/`compileOnly`：由框架加载的 UltiTools 模块不能使用 Paper 的 `plugin.yml` `libraries:` 机制。[6.5.0 归档指南中的运行库说明](/zh/v6.5.0/guide/introduction.html)不是 7.x 的依赖供应承诺。

## 物品构建与存储 {#item-migration}

自 v7.0.0 起，`ItemStackBuilder` 整体删除。用 `ItemSpec` 描述物品，再用注入的 `ItemRenderer` 按接收者语言渲染。

名字和说明行移到模块的语言文件中，以 MiniMessage 编写。6.x 的构建器调用，例如

```java
ItemStack item = ItemStackBuilder.of(Material.DIAMOND).name("&aShop").lore("&7Click to buy").amount(3).glow().build();
```

在用 `@Autowired` 注入 `itemRenderer` 后改写为：

```java
ItemSpec spec = ItemSpec.builder(Material.DIAMOND)
        .name(messages.key("shop.name"))
        .addLore(messages.key("shop.click"))
        .amount(3)
        .glint(true)
        .build();
ItemStack item = itemRenderer.render(spec, player);
```

`render(spec, player)` 按玩家语言渲染；已知语言时可用 `render(spec, locale)`，按语言直接生成文本。每次调用都创建新的独立 `ItemStack`；渲染器是框架单例。

其余构建器方法的对应关系如下。表中 `builder` 是 `ItemSpec.Builder`，`stack` 是渲染出的或已有的 `ItemStack`，`key2` 和 `key3` 是模块语言文件中的 `MessageKey`：

| 6.x 调用 | 7.x 替代 |
| --- | --- |
| `.amount(n)` | `builder.amount(n)`；超出 1 到 99 时抛出 `IllegalArgumentException`，不再截断 |
| `.lore(...)` / `.addLore(...)` | `builder.lore(List.of(Text.of(key2), Text.of(key3)))` 替换全部说明行；`builder.addLore(key2)` 追加一行；固定组件用 `Text.literal(component)` |
| `.glow()` | `builder.glint(true)`；不添加附魔 |
| `.enchant(e, lvl)` | `builder.data(DataComponentTypes.ENCHANTMENTS, ItemEnchantments.itemEnchantments().add(e, lvl).build())` |
| `.removeEnchant(e)` | 渲染后调用 `stack.removeEnchantment(e)`；要移除整组附魔，用 `builder.remove(DataComponentTypes.ENCHANTMENTS)` |
| `.hideAttributes()` | `builder.hiddenInTooltip(Set.of(DataComponentTypes.ATTRIBUTE_MODIFIERS))` |
| `.flags(flags)` | 渲染后调用 `stack.editMeta(meta -> meta.addItemFlags(flags))` |
| `.hideAll()` | `stack.editMeta(meta -> meta.addItemFlags(ItemFlag.values()))`；与 6.x 一样，名字和说明行仍然显示。`builder.tooltipHidden(true)` 会隐藏整个提示框，包括名字和说明行 |
| `.unbreakable()` | `builder.data(DataComponentTypes.UNBREAKABLE)` |
| `.customModelData(n)` | `builder.data(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addFloat(n).build())` |
| `.leatherColor(c)` | `builder.data(DataComponentTypes.DYED_COLOR, DyedItemColor.dyedItemColor(c))` |
| `.leatherColor(r, g, b)` | `builder.data(DataComponentTypes.DYED_COLOR, DyedItemColor.dyedItemColor(Color.fromRGB(r, g, b)))` |
| `.skullOwner(player)` | `builder.data(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile(player.getPlayerProfile()))` |
| `.skullOwner(name)` | `builder.data(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile().name(name).build())` |
| `.skullOwner(uuid)` | `builder.data(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile().uuid(uuid).build())` |
| `.meta(consumer)` / `.item(consumer)` | 渲染后调用 `stack.editMeta(consumer)` / `consumer.accept(stack)` |
| `ItemStackBuilder.of(existingStack)` | `existingStack.clone()`，再调用 Paper 的 `setData` 和 `unsetData` |
| `.build()` / `.buildClone()` | `itemRenderer.render(spec, player)` 每次调用都创建新物品栈；复制已有物品栈用 `stack.clone()` |
| `ItemStackBuilder.of(String)` | `Material m = Material.matchMaterial(name);`，再 `m != null && m.isItem() && !m.isAir() ? ItemSpec.builder(m) : null`。已确认小写带命名空间的 key 也可用 `Registry.ITEM.get(Key.key(name))`，但非法 key 会抛 `InvalidKeyException` |

物品名称使用 `ITEM_NAME` 组件，不套用斜体自定义名称；说明行按与名称相同的语言渲染。颜色和斜体要写进文本本身，不要依赖框架默认样式。说明行在未显式设置斜体时保持非斜体，显式样式会保留。

`ItemStackUtils` 保留五个方法，仍可读取 6.x 由该工具写出的 Bukkit 对象流，这类已存数据无需预先转换。不保证能读取模块自定义格式。7.0 用 Paper 的物品字节格式写入 Base64 字符串，6.x 读不了新格式。升级前备份物品和库存数据；读取失败时不要自动用空库存覆盖原数据。回退时恢复版本匹配的备份。见[物品与物品存储](../essentials/items)。

## 调度 {#scheduler-and-screens}

自 v7.0.0 起，调度任务使用模块实例自己的服务。用 `@Autowired` 注入 `com.ultikits.ultitools.scheduling.Scheduler`；每个模块实例拥有一个，卸载模块会取消其任务，`@Scheduled` 也运行在其上。详见[调度器 API](./scheduled-tasks#调度器-api)。

- 6.x 中直接使用 Bukkit 调度器提交的任务改为通过注入的 `Scheduler` 提交，才能随模块卸载一起取消。失败加载也会退役该实例的调度器。
- 字面量 `@Scheduled(async = true)` 的周期按实际时间计算，每个配置 tick 为 50 毫秒，服务器卡顿不再拉长周期。绑定到配置项的异步任务仍按服务器 tick 触发。
- 负数的字面量 `@Scheduled(delay = ...)` 现在拒绝模块加载；6.x 把它当作 0。不需要初始等待时写 `delay = 0`。
- 不要在 `onUnregister()` 或 `@PreDestroy` 中提交任务：模块调度器已经退役，提交会抛出 `RejectedExecutionException`。卸载清理直接执行。
- 自 v7.3.0 起，实体重复任务在玩家死亡重生或切换维度时保留句柄，跳过不可用当次。7.3.0 的说明同时更正了 7.0–7.2 的 Javadoc：一次性任务被 Paper 跳过时以 `RETIRED` 结束，这一行为没有改变。

框架自身的工作改由其调度器运行，模块代码无需改动；可观察到的影响见[框架调度的工作](./scheduled-tasks#框架调度的工作)。

## 界面 {#gui-migration}

自 v7.0.0 起，模块通过注入的 `UiService` 显示界面。它把通知、确认、选择和表单作为 Paper 对话框打开，把箱子网格作为物品栏界面打开。[声明式 GUI](./declarative-gui)的页面也建立在同一个服务之上。

### 旧箱子页面与确认组件 {#chest-and-confirmation}

自 v7.0.0 起，不再保留旧箱子页面及确认组件的桥接，`DependenceManagers#initInventoryAPI` 也已删除。框架 JAR 不再打包 obliviate-invs 与 UniversalScheduler。6.x 没有对它们做重定位，所以曾依赖框架供应的 `mc.obliviate.*` 或 `com.github.Anon8281.*` 必须由模块自行打包，或改写相关代码；自行打包也不会恢复已删除的框架 API。`Colors` 仍然保留。

| 6.x | 7.x |
| --- | --- |
| 继承 `BaseInventoryPage`，实现 `setupContent`，使用 `createActionButton` / `addToBottomRow` | 继承 `DeclarativeGui`，用 `Container`、`TextButton` 和 `ItemDisplay` 构建组件树，在 `build(BuildContext)` 中返回，再调用 `open()` |
| 继承 `BasePaginationPage`，实现 `provideItems`，调用 `goToPage(n)` | 在 `StatefulWidget` 的 `State` 中保存页码，用 `GridView` 构建当前页切片，用 `setState` 翻页。自 v7.10.0 起，声明式 GUI 之外的列表界面可用 [`PagedGrid`](/zh/guide/advanced/ui-service#paged-lists) |
| `BaseConfirmationPage`、`InventoryConfirm`、`Confirm.gui(...)` | 界面服务的 `Confirm`（`com.ultikits.ultitools.ui.Confirm`），通过 `UiService#show` 显示；见 [UI：意图与会话](./ui-service#notice-and-confirm) |
| `ChatConfirm`、`Confirm.chat(...)` | 由模块自行发送可点击的聊天提示，见 [UI：意图与会话](./ui-service#chat-confirmation) |
| `Buttons`、`ViewType` | 没有替代类型；使用 `TextButton` 的标签或框架标签键 |
| obliviate-invs、UniversalScheduler | 不再随框架打包。需要时由模块自行引入并重定位。 |

6.x 的旧版界面见 [v6.5.0 归档指南](/zh/v6.5.0/guide/advanced/gui.html)。

### 声明式 GUI 的构造与组件

`DeclarativeGui` 不再继承 obliviate 的 `Gui`。构造器参数依次为 `UiService ui`、`Scheduler scheduler`、`Player viewer`、`String id`、`Text title` 和 `int rows`（固定 1 到 6 行）。`InventoryType` 构造器、`getPlayer()`（改为 `viewer()`）以及 Bukkit 物品栏事件入口已删除。`ItemDisplay` 接收 `ItemSpec`，点击使用 `onClick(GridAction)`。`open()` 返回 `GridSession`，要在观看者所属线程调用。详见[声明式 GUI](./declarative-gui)。

`onGuiOpen`、`onGuiClick` 和物品栏事件的 `onClose`/`onGuiClose` 不再作为入口：内容在 `build` 中描述，动作绑定到组件，需要关闭结果时实现 `onGuiClose(UiResult<Ack>)`。`ItemDisplay.builder` 改为接收 `ItemSpec`；`TextButton` 的文字和说明行改为 `Text` 与 `List<Text>`。`IconWrapper`、`RenderNodeDiffer` 和 `DiffResult` 已删除。`RenderNode`、`GuiRenderer`、`GuiScheduler` 和 `StatefulDeclarativeGui` 的构造器变化见[其他被删除的成员](#other-removed-members)。

### 确认与聊天回调 {#confirm-migration}

`Confirm` 是框架提供的唯一确认界面。箱子确认使用 `ui.show(player, Confirm.builder(...).build()).result()`，结果为 `UiResult.Completed(true/false)` 或 `UiResult.Closed(reason)`。聊天确认由模块自行实现：`ChatCallbackManager` 及其隐藏命令 `/ultitools_callback` 已删除，改用 Adventure 的 `ClickEvent.callback`，示例见 [UI：意图与会话](./ui-service#chat-confirmation)。

自行实现聊天回调时要注意：

- 回调在 Paper 的默认期限内有效（约 12 小时），过期后点击无效；6.x 的待处理回调不会过期。
- 点击不触发 `PlayerCommandPreprocessEvent`，不产生 `/ultitools_callback` 的控制台日志，也不会经过其他插件的命令拦截。
- 按钮动作抛出异常时 Paper 记录日志，但不踢出玩家；6.x 的回调命令会静默吞掉异常。
- 依次点击确认和取消会各执行一次，两个回调在有效期内相互独立；需要互斥时由模块自己保证。
- 卸载模块不会撤销已注册的回调；在过期前点击旧按钮仍可能执行已卸载模块的代码。需要撤销时在卸载钩子中自行记录并拒绝。

## 通知、进度弹窗与悬浮字 {#notifications-migration}

自 v7.0.0 起，旧的通知方法签名不再可用。迁移调用后重新编译，不要保留原来的 `boolean` 判断。

通知服务按收件玩家的语言渲染每个 `Text`，共有十二个发送方法：四个抽象方法和八个默认重载。签名变化如下：

| 7.0 之前 | 自 v7.0.0 起 |
| --- | --- |
| 消息、标题、副标题和动作栏的 `String` 参数 | `com.ultikits.ultitools.text.Text` |
| Boss 栏 `int` 秒数 | 正的 `java.time.Duration`；默认仍为 25 秒 |
| `org.bukkit.Sound` | Adventure 的 `net.kyori.adventure.sound.Sound`，按调用方给出的来源、音量和音调播放 |
| 标题淡入、停留、淡出的 `int` tick | Adventure 的 `Title.Times`；默认仍为 500 毫秒、2.5 秒、1 秒 |
| `boolean` 返回值 | `void`；必需参数为 `null` 时抛出以参数名为消息的 `NullPointerException`，时长为零或负数时抛出 `IllegalArgumentException` |
| 两个接收调用方 Bukkit `BossBar` 的重载 | 一个接收 Adventure `BossBar.Color` 和 `BossBar.Overlay` 的完整重载 |
| `new InMemoryNotificationService()` | `new InMemoryNotificationService(Messages, Scheduler)`，更推荐注入 `NotificationService` |
| Bean 名称 `inMemoryNotificationService` 和接口全限定类名字符串 | 按类型查找：`@Autowired NotificationService` 或 `getBean(NotificationService.class)` |

6.x 的调用

```java
notificationService.sendBossBarNotification(player, "Arena closes soon", 10);
```

在通过 `@Autowired` 注入 `messages` 和 `notifications` 后改写为：

```java
notifications.sendBossBarNotification(player, Text.of(messages.key("arena.closing")), Duration.ofSeconds(10));
```

把文字移到模块的语言文件中。玩家或服主输入的内容以 `Arg.string` 传入，并在消息目录中写 `<name>` 这样的占位符，不要拼进模板；固定文字用 `Text.plain(string)`。再次发送 Boss 栏通知现在会替换文字、颜色和样式，并重新开始唯一的倒计时；6.x 中文字保持不变，重叠的倒计时还会让 Boss 栏提前消失。各方法使用的线程和已知限制见[通知](../essentials/notifications)。

### 进度弹窗与悬浮字 {#display-and-toast}

自 v7.0.0 起，`Toast`、`NotificationService#sendToastNotification` 和 `Hologram` 已删除。

进度弹窗（Toast）：旧实现借助进度弹窗，依赖已弃用、跨版本不稳定的服务端内部接口，消息中的引号还可能破坏生成的 JSON。框架不提供替代的辅助类。`NotificationService` 提供 `sendTitleNotification`、`sendSubTitleNotification`、`sendActionBarNotification`、`sendBossBarNotification` 和 `sendMessageNotification`（聊天消息），其中部分重载还接收一个 `Sound`。请改用这些方法或聊天。

悬浮字（Hologram）：旧的 `Hologram` 为每行文字生成一个隐形盔甲架。请改用 Paper 原生的 `TextDisplay` 实体，单个显示实体即可包含多行文字。下面的示例关闭了实体持久化：

```java
World world = location.getWorld();
if (world == null) {
    throw new IllegalArgumentException("The display location must have a world");
}
TextDisplay display = world.spawn(location, TextDisplay.class, d -> {
    d.text(messages.shared(Text.of(messages.key("hologram.welcome"))));
    d.setBillboard(Display.Billboard.CENTER);
    d.setPersistent(false);
});
// later: display.remove();
```

- `World#spawn` 必须在拥有目标位置的线程上调用。在其它线程上时，先通过模块注入的 `Scheduler` 切换线程，例如 `scheduler.region(location).run(...)`，详见[调度器 API](./scheduled-tasks#调度器-api)。
- `Location#getWorld()` 可能返回 `null`，生成实体前要像示例那样检查。
- `messages` 是模块注入的 `com.ultikits.ultitools.text.Messages` 服务，它的 `shared(Text)` 方法为所有玩家共同看到的对象（例如文字显示实体）生成文本。

显示实体由调用方管理，不再需要时调用 `display.remove()` 移除。

## 配置 {#config-migration}

### 保存与落盘 {#config-save-and-flush}

6.x 中，路径没有在模块里注册时，`UltiToolsPlugin#saveConfig(path, type)` 抛出 `NullPointerException`。自 v7.0.0 起改为抛出 `IllegalStateException`，异常消息会指出模块和路径，并且不写任何文件。请先注册配置实体再保存。如果 6.x 代码靠捕获 `NullPointerException` 判断是否缺少注册，请改为确认 `getConfig(path, type)` 的返回值不是 `null`。不要为此捕获 `IllegalStateException`：不在服务器线程调用 `saveConfig` 时抛出的也是这个类型。已注册的实体不是请求类型的实例时仍抛出 `ClassCastException`。参见 [`save()`](../essentials/config-file#save)。

6.x 中，`datasource.flushRate` 为负数时，JSON 存储在启动后不久于后台落盘一次；此后的改动要到正常停服时才写入数据文件。自 v7.0.0 起，负数不启动周期落盘，那一次后台落盘也不再发生，UltiTools 会在启动时记录一条警告。正常停服仍与 6.x 一样尝试最后一次检查点写入。要恢复周期落盘，请设置为正数秒并重启服务器。参见 [JSON 存储的运维](../essentials/data-storage#json-存储的运维)。

### 配置发现 {#module-config-discovery}

自 v7.2.0 起，即使模块共用扫描包和类加载器，框架也只在模块自己的 JAR 或编译输出目录中自动发现 `@ConfigEntity` 和 `@ConfigConverterFor`。如果你的模块曾依赖从其他 JAR 发现配置类或转换器，请将这些类放入模块自己的 JAR 中，并确保它们位于扫描包内。已有 YAML 文件不会被删除或迁移。`PackageScanUtils` 已弃用，没有公开的替代 API；启用配置自动注册时，由框架负责发现配置类。

使用旧式连接器构造函数并启用了配置自动注册的模块，现在会发现自己的配置实体，并将文件写入连接器的资源目录。升级前检查新纳入注册的配置文件；如果校验失败，模块不会加载。

### 旧解析器、位置数据与写入顺序 {#legacy-config-data}

7.0 不提供 `@ConfigEntry(parser = ...)`。删掉该参数；自定义转换改成扫描包中的 `@ConfigConverterFor`，基本类型和普通映射直接使用内置转换。当前转换扩展点见[配置转换器](./config-converters)。

自 v7.0.0 起，Paper 26.3 保存 `Location` 时使用 `world_key`（`namespace:path`），而不是世界名。只有旧 `world` 的 6.x 数据仍可读取，无需批量改写；两者都有时 `world_key` 优先。手动换世界时，从目标世界已保存的位置复制 `world_key`，不要根据世界名猜。键无效或世界未加载时 Paper 不回退到 `world`，转换按失败处理。详见[保存的位置](../essentials/config-file#saved-locations)。

自 v7.3.0 起，模块和外部插件在加载期间先校验配置绑定，通过后才写入缺失的默认值和刷新注释。绑定被拒绝时，已有配置文件的字节不变，缺失的文件也不会创建。加载作用域之外的 `save()` 仍立即写入。

## 独立 Paper 插件 {#external-paper-plugins}

自 v7.0.0 起，使用[外部插件 API](./external-plugin-api)的独立 Paper 插件也应针对新环境重新构建，并迁移实际调用的 UltiTools API。保留 `JavaPlugin` 入口和 `onEnable()` 中的 `UltiToolsAPI.connect(this)`，在 Paper 插件描述文件中声明对 `UltiTools` 的依赖。按 Paper 插件安装，不要放进 UltiTools 模块目录。

UltiTools 模块 JAR 的整数 `api-version` 要求、模块引导声明和 `/upm` 步骤不适用于这种插件；其描述文件和加载由 Paper 管理。

### 7.1 起的注入身份与数据归属

自 v7.1.0 起，通过 `UltiToolsAPI.connect(this)` 连接到框架的插件，其组件的构造器参数和 `@Autowired` 字段在请求 `Plugin`、`PluginBase` 或插件自己的主类时收到该插件实例，而不是 UltiTools。用它注册的任务和监听器归插件；`new NamespacedKey(plugin, key)` 使用插件命名空间；`getDataFolder()`、`getConfig()`、`saveConfig()` 和 `saveResource()` 使用插件自己的数据目录。

升级前检查所有使用注入 `Plugin` 或 `PluginBase` 的代码，尤其是键、文件和配置读写。旧值仍在 `ultitools:<key>`、`plugins/UltiTools/` 或该目录的 `config.yml` 中，框架不会删除或迁移它们。先读新键，缺失时才读旧键，把值复制到新键并保存持有者。停服备份后，只移动属于自己插件的文件和设置，不要移动整个 `plugins/UltiTools/` 或替换它的 `config.yml`。

自 v7.1.0 起，扫描期创建的服务也会执行 `@Transactional` 和 `@ExceptionCatch`。需要拦截的方法所在类为 `final`、`sealed` 或只有私有构造器时，`connect` 会失败；让类可继承、方法可覆写并提供非私有构造器，或移除相关注解。

从 7.0 升级的插件，其数据归属迁移示例见框架的 [7.1 兼容性说明](https://github.com/UltiKits/UltiTools-Reborn/blob/main/COMPATIBILITY.md#71)。

### 7.2 起的注入与服务

自 v7.2.0 起，外部插件的 `@ConditionalOnConfig` 不再默认注册；它按插件数据目录读取命名文件，需要的组件要确保对应键为 `true`。按类型注入 `UltiTools` 不再返回框架实例；需要框架插件时用 `Bukkit.getPluginManager().getPlugin("UltiTools")`。

外部插件组件可以注入 `UiService`，并获得自己的 `Scheduler`。`@Scheduled` 与提交的任务属于本次连接；断开时框架先结束该连接的界面会话并退役任务，再执行 `@PreDestroy`。重连会得到新的服务实例。

### 7.3 起的断开线程规则

自 v7.3.0 起，`UltiToolsAPI.disconnect(this)` 在服务器线程以外调用时抛出 `IllegalStateException`，且不释放任何资源。请在 `onDisable` 中调用，或在插件仍启用时用 `Bukkit.getScheduler().runTask(this, ...)` 切回服务器线程。断开返回前，连接仍对 `isConnected` 可见；重连要等 `disconnect` 返回。

## 7.1 至 7.16 的行为变化 {#later-changes}

7.1.0 至 7.16.0 没有删除受支持的公开 API。迁移到 7.0 后，下面这些行为变化仍可能影响已有代码。逐版本完整记录见对应发布说明。

### 7.1.0

- 外部插件注入的 `Plugin`、`PluginBase` 和主类变为插件自身，键、数据目录和配置随之改变；旧数据不会自动迁移。见[7.1 起的注入身份与数据归属](#external-paper-plugins)。
- 扫描期创建的服务开始执行 `@Transactional` 和 `@ExceptionCatch`；不可代理的类会让 `connect` 失败。
- `UltiTools.getInstance()` 在框架正常禁用后返回 `null`；延迟回调里要判空，否则 `getEnv()`、`getPluginVersion()` 等访问会抛 `IllegalStateException`。
- 错误码细分：命令声明失败由 `ULTI-4006` 改为 `ULTI-4009` 至 `ULTI-4018`，配置绑定失败由 `ULTI-5000` 改为 `ULTI-5005` 至 `ULTI-5025`，模块加载失败使用 `ULTI-6005` 至 `ULTI-6023`，容器装配失败使用 `ULTI-2008` 至 `ULTI-2014`。按旧错误码匹配日志或测试的代码要更新。

### 7.2.0

- `@ConfigEntity` 和 `@ConfigConverterFor` 只在模块自己的 JAR 或编译输出中发现，`PackageScanUtils` 弃用。见[配置发现](#module-config-discovery)。
- 外部插件的 `@ConditionalOnConfig` 不再默认注册；按类型注入 `UltiTools` 不再返回框架实例；外部插件获得自己的 `Scheduler` 和 `UiService`。见[7.2 起的注入与服务](#external-paper-plugins)。
- 卸载模块会清空模块类上约定俗成的静态 `instance` 字段；`getInstance()` 在卸载后返回 `null`。
- 每个宿主的 `@Table` 实体归属在组件创建前保留；嵌套的 `connect` 不能占用已被加载宿主声明的实体。配置实体和转换器也按宿主身份归属。
- `@Scheduled` 方法按方法名、再按参数类型列表注册；子类声明不再排在继承方法之前。这不保证执行顺序。
- `@UltiToolsTest` 不再自动查找同级编译输出目录。打包了同级输出的模块要显式声明 `additionalModuleCodeSources`。

### 7.3.0

- 实体重复任务在玩家死亡重生或实体切换维度时保留句柄，跳过不可用当次，不补跑。7.3.0 的说明同时更正了 7.0–7.2 的 Javadoc：一次性任务被 Paper 跳过时以 `RETIRED` 结束，这一行为没有改变。
- `UltiToolsAPI.disconnect(this)` 在非服务器线程抛出 `IllegalStateException`。见[7.3 起的断开线程规则](#external-paper-plugins)。
- 配置先校验绑定，通过后才写缺失默认值和刷新注释；绑定被拒绝时文件不变。见[旧解析器、位置数据与写入顺序](#legacy-config-data)。
- `UiService.show` 在观看者调用时已离线，或首次打开任务运行时离线的情况下，以 `DISCONNECTED` 结束。`DeclarativeGui.open()` 在关闭结果尚未返回时重开会抛出 `IllegalStateException`。
- Boss 栏生命周期按 250 毫秒步进向上取整，默认 100 步（500 tick，约 25 秒）。通知方法可在任意线程调用；调度器关闭后提交 Boss 栏会抛 `RejectedExecutionException`。
- 每个容器的 `@PreDestroy` 按单例创建逆序执行，每个托管实例执行一次，即使有别名。
- 卸载队列在重启时按字节大小和 SHA-256 匹配 JAR，不按修改时间。要保留模块，在重启前用 `/upm revoke <模块名>`。
- 玩家链接的完成与过期通知使用投递时注册的处理器，不使用排队时的处理器。

### 7.4.0

- `@CmdParam(value = "name", raw = true)` 新增原样参数。直接实现 `CmdParam` 接口的类要补上 `raw()` 才能重新编译；已有注解用法不需修改。
- 容器重复注册不再重跑 Bean 后置处理器、字段注入或 `@PostConstruct`；再次注册同一实例只添加名称。别名也不再替换同类型绑定；需要替换时用 `registerType`。
- 聊天、标题和副标题通知的音效在玩家所属线程播放，或在该玩家的下一 tick 播放；玩家离开时跳过，不向调用方抛调度异常。
- 完整错误报告批次不再消耗窗口外的第一条报告；未处理的报告仍会进入后续批次。
- 玩家链接的完成与过期回调都改用投递时注册的处理器（7.3 只覆盖过期通知）；没有处理器时，过期通知记录警告后丢弃。

### 7.5.0

- 上级容器管理的单例被 `@Bean` 再次返回时，子容器只添加本地别名，不再执行后置处理、字段注入或 `@PostConstruct`。卸载只移除别名，不执行该实例的 `@PreDestroy`；资源需要独立生命周期时返回新实例。
- `@Autowired` 标在方法或构造器上会记录告警，该注解只用于字段注入。字段注入仍可用；需要构造器注入时移除该注解并只保留所需的有参构造器。
- `@CmdParam(raw = true)` 用在数值、布尔、`Player`、`GameMode` 或贪婪参数上不生效，注册时记录告警。移除这些参数上的选项，解析行为不变。
- 错误报告按来源类所在的 JAR 缓存模块归属，包括未匹配的结果，直到已加载模块集合变化。请在停服后移动或移除模块 JAR；运行期间移动会让归属过期或缺失。

### 7.6.0

- `UltiToolsPlugin#getContext()` 和 `ExternalPluginAdapter#getContext()` 已弃用并标记为将移除。手动注册和查找改用 `getBeanRegistry()` 或 `UltiToolsAPI.getBeanRegistry(this)`；两个旧方法仍返回原来的 `SimpleContainer`，但启用 `-Werror` 的构建会在每次使用处失败。6.5.0 已有 `getContext()`，从 6.x 迁来的代码会直接遇到这条警告。
- 每个容器用一把可重入锁将首次单例创建串行化，初始化回调也在锁内、由调用线程执行。查找已发布的 Bean 不必等待；其他线程查找仍在创建的单例时会等到创建完成，不再拿到提前引用。
- 容器关闭时不等待创建。关闭期间，需要创建单例的查找或注册新实例会抛出 `ContainerException`，从 `@PreDestroy` 调用也一样。
- `SlotContainer.end()` 可以延迟到当前存储手势结束。手势已提交，而 `onChange` 监听器在延迟的 `end()` 执行前取空容器时，该阶段的完成结果是 `EndOutcome.DRAINED`；取出的物品归 `drain()` 的调用方，容器不再执行处置。

### 7.7.0

- 外部插件只能在连接完成后、断开开始前取得 Bean 注册表。断开期间调用 `UltiToolsAPI.getBeanRegistry(plugin)` 会抛出 `IllegalStateException`；清理阶段需要的 Bean，请在断开开始前取得。
- Bean 实例化扩展为带 AOP 注解的 Bean 提供未经代理的实例时，框架记录一次警告，通知（advice）仍不会在该实例上执行。从 `existingInstance` 返回 `null` 可将构造交给容器；容器仅在有匹配的 AOP 通知器（advisor）时创建代理。容器关闭而拒绝创建 Bean 时，日志级别由 `SEVERE` 改为 `INFO`。
- 模块声明的内嵌数据包若在根目录 `pack.mcmeta` 中含有 `filter`（即使值为空），整个模块会被拒绝加载。只需要移除原版配方时，改在运行时调用 `Bukkit.removeRecipe`。
- 扫描到的执行器把 `@CmdExecutor` 和 `@CmdTarget` 写在类级组合注解中时（包括继承的声明），现在与直接标注的执行器执行相同的发送者校验；命令映射只能缩小发送者类型，不能扩大或切换。如果有映射违反此规则，扫描器会拒绝注册整个命令类，并记录 `ULTI-4018`。
- UltiTools 停止后，外部调用者请求事件总线或数据操作器会收到 `IllegalStateException`，不再是空指针异常。

### 7.7.1

从 7.7.0 升级只需替换框架 JAR 并重启服务器，不需要迁移数据、重写配置或修改 API 调用。完整变化见 [7.7.1 发布说明](../release-notes/7.7.1)。

- 有意手动注册命令、监听器和 `@ConfigEntity` 类的模块作者可以添加 `@EnableAutoRegister(cmdExecutor = false, eventListener = false, config = false)`，保留手动注册且不触发新增的 `ULTI-6000` 警告。使用 `UltiToolsAPI.connect(this)` 的外部插件不受影响。
- 模块容器和外部插件容器将单例的最后一个注册名称改绑到另一实例时，会移除旧实例在本容器中的全部类型绑定。旧实例仍有其他名称时保留绑定。`@PostConstruct` 内查找 Bean 时若因容器正在关闭而拒绝创建 Bean，即使查找发生在另一个容器，也会以 `INFO` 记录。
- 如果块状列表的长度不变，但写入 YAML 会移动列表项的独立注释，框架会拒绝写入。需要修改时，请手工编辑保持原样的文件，并按需重载。
- 在真服务器测试中，低于 `ERROR` 或 `SEVERE` 级别的带标签状态消息（如 `[Plugin] Error: status`）不再作为错误条目的首行。该日志记录后若紧跟堆栈帧，第一帧会成为首行，允许列表中匹配状态文本的条目不会匹配该错误条目。请把异常对象传给日志记录器，而不是自行打印堆栈帧。

### 7.7.2

从 7.7.1 升级时，请先停服，替换框架 JAR，再启动服务器。模块作者无须提高 `api-version`，外部插件保留原有的依赖声明和连接调用。升级前请查阅 [7.7.2 发布说明](../release-notes/7.7.2)，确认行为变化是否要求调整存储代码、组件注册方式或实验性 `RenderNode` API 的用法。

### 7.7.3

从 7.7.2 升级时，请先停服，替换框架 JAR，再启动服务器。模块作者无须提高 `api-version`。外部插件开发者可以保留原有的依赖声明和连接调用。详见 [7.7.3 发布说明](../release-notes/7.7.3)。

- `PluginManager.register(...)` 的两个重载都按 `getMainClass()` 的返回值识别模块。只有当返回值为 `"unknown"` 或 `null` 时，框架才使用实现类的全限定名。在 7.7.2 中，主类和版本都相同的实例可以同时运行。现在，注册主类相同的第二个实例时，如果两个版本比较相等，或任一版本为 `null`，框架会返回 `false` 并记录 `ULTI-6021`。只有严格更高的版本才能替换运行中的模块。如果多个实例需要同时运行，请为它们指定不同的主类。进程内测试注册模块时也遵循这些规则。
- 当映射的 Java 字段为 `String` 时，SQLite 和 MySQL 在 `update(column, value, id)` 和 `WhereCondition` 比较中将 `java.util.UUID` 参数绑定为 `uuid.toString()` 返回的文本。升级不会自动重试失败的写入或修复已损坏的行。
- 如果 Brigadier 别名直接重定向到模块或已连接的外部插件的命令，玩家补全时，补全钩子收到的别名不带命令开头的斜杠。如果代码原先匹配 `/short`，请改为匹配 `short`。用 `@CmdExecutor(alias = …)` 声明的别名不受影响。
- 内置中文消息目录补齐了管理员（OP）进服时看到的更新提示和 23 条 UltiCloud 回复的译文。如果自动化脚本在选用中文时仍匹配原来的英文文案，请更新匹配规则。

### 7.7.4

从 7.7.3 升级时，先停服，替换框架 JAR，再启动服务器。模块无须提高 `api-version`，外部插件的依赖声明和连接调用保持不变。详见 [7.7.4 发布说明](../release-notes/7.7.4)。

- 再次注册配置目录会保留同一配置类的已有实例及其当前值。要读取文件改动，请调用实体的 `reload()` 或运行 `/ul reload`。旧的单行映射请先拆成多行，保存后检查文件中是否有新增条目。
- 模块激活失败时，框架会清理通过命令和监听器管理器手动注册的命令、别名和监听器。请自行清理直接向 Bukkit 注册的内容和临时监听器。通过 `ListenerManager` 共享同一监听器实例时，每个匹配的事件只会触发一次回调。
- 使用 `@Transactional(readOnly = true)` 时，框架会跳过 SQLite 不支持的 JDBC 只读提示，不再记录警告。SQLite 仍允许写入。遇到 `ULTI-3006` 且提交结果未知时，重试前先重读数据或使用条件写入。
- 如果自动化脚本匹配 UltiCloud 的英文回复，请更新匹配规则。连接详情会随回复语言变化，凭据被拒与服务器 ID 不匹配的提示也有区别。

### 7.8.0

先核对 [7.8.0 升级注意事项](../release-notes/7.8.0#升级前要检查的事项)，再停服、替换 JAR 并重启。需要 7.8.0 的模块应设置 `api-version: 780`。外部插件应单独说明最低框架版本。

- 按实际存储的文本查找 `String` 列中的旧数字和枚举值。注意 MySQL 上带指数的 `BigDecimal` 以及 SQLite 写入时舍入的数字。MySQL 现在会在这类列上按文本比较数字参数。执行 `del` 或 `updateIf` 前，先用 `getAll` 核对命中的行。调用 `Query.delete()` 前，先用 `list()` 检查结果。
- 同步命令的 `OfflinePlayer` 和 `OfflinePlayer[]` 参数只接受在线或已缓存的玩家名。要查询任意名字，请用 `@RunAsync` 或 `@AsyncCommand`，并将有线程限制的操作调度到相应线程。每位发送者最多同时查询一次，全服最多四次。转账或封禁前请核实玩家身份。
- 继承内置发送者、权限、使用锁或冷却校验器的自定义校验器现在会在[查询玩家前执行](../release-notes/7.8.0#命令校验与补全)。若需要解析后的玩家对象，请直接实现 `CommandValidator`。
- 在 MySQL 严格模式下，事务内的 [`insertAll` 失败](../release-notes/7.8.0#查询与写入)时，`DataAccessException` 的原因不一定是 `BatchUpdateException`。请从原始异常 `SQLException` 中读取 SQL 状态和厂商错误码。
- MySQL 默认连续 30 秒未读到数据就超时。必要时调高 `mysql.socketTimeout`，写入或修改表结构超时后，等操作结束并核实结果再重试。要延长连接时间，请同时调高 `mysql.connectTimeout` 和 `mysql.connectionTimeout`。
- SQLite 在 WAL 模式下默认改用 `NORMAL`，断电可能丢失最近几次提交。需要每次提交都同步到磁盘时，将 `sqlite.synchronous` 设为 `FULL`。修改这些设置后请重启服务器。
- 升级到 7.9.0 前，为同名的 `@Bean` 方法指定不同的主名称，并更新按名称查找的代码。7.9.0 会[拒绝启动或连接](./ioc-container#工厂方法-bean)存在重名的模块或插件。模块的 `@EnableAutoRegister.scanPackage` 已弃用。仅在组件也应使用相同扫描范围时，才改用 `@UltiToolsModule(scanBasePackages = {...})`。请列出所有根包，需要时包含模块主类所在的包。

### 7.9.0

先核对 [7.9.0 升级注意事项](../release-notes/7.9.0#升级前要检查的事项)，再停服、替换 JAR 并重启。需要 7.9.0 的模块应设置 `api-version: 790`。外部插件应单独说明最低框架版本。

- 两个 `@Bean` 方法的主名称相同时，模块不会启动，外部插件调用 `UltiToolsAPI.connect(this)` 会抛出 `ULTI-2004`。请删除或[重命名重复的方法](../release-notes/7.9.0#重名的-bean)，并更新按名称查找的代码。
- 如果构建脚本或代码通过去掉版本号中的点来得到 API 级别，请在升级到 7.10.0 前修改，因为 [7.10.0 的级别是 `71000`](../release-notes/7.9.0#_7-10-0-起的模块-api-级别)。`UltiTools.getPluginVersion() >= 800` 这类判断在 7.10.0 上也会成立，要求 8.0.0 时应与 `80000` 比较。只要模块还支持更早的版本，就保留现有的 `api-version`。
- 执行 `/upm uninstall` 的脚本应使用模块的标识符。在停服日志中搜索 `could not be parsed` 的脚本需要更新，[新文本](../release-notes/7.9.0#依赖旧行为的脚本和代码)见发布说明。
- `EmailService#getLastError()` 不再包含完整地址，请改用传给发送方法的地址。
- 直接调用 `UsageLockValidator` 时，请为每次调用新建 `CommandContext`，并用该上下文或由它派生的上下文释放锁。
- 如果旧版本曾在 MySQL 上将 `char` 或 `Character` 字段写入 `latin1` 表，请先备份，再[修正已存储的值](../release-notes/7.9.0#mysql-上-latin1-表中的字符)。升级不会修复它们。
- 请在模块或插件启用期间注册[敏感命令](./panel-integration#敏感命令)。已绑定的服务器现在会把控制台日志保存到本机磁盘，如果注册得太晚，启动阶段的日志会保留这些命令的参数。

### 7.10.0

先核对 [7.10.0 升级注意事项](../release-notes/7.10.0#升级前要检查的事项)，再停服、替换 JAR 并重启。需要 7.10.0 的模块应设置 `api-version: 71000`，不是 `710` 或 `7100`。外部插件应单独说明最低框架版本。

- 如果服务器使用 MySQL，或者日志中有 `数据存储降级`（英文为 `Data store downgraded`），请先检查存储设置。`datasource.type` 指定的存储无法使用时，UltiTools [不再启动](../release-notes/7.10.0#无法使用的数据存储)，以前会改用 JSON。此时外部插件首次使用 `UltiToolsAPI` 会得到 `NoClassDefFoundError`。
- 检查模块 `plugin.yml` 中的 `permissions:` 一节。以前它被忽略，[现在会生效](../release-notes/7.10.0#模块-plugin-yml-中的权限)：`default: true` 会把节点授予所有玩家，`default: false` 会让管理员（OP）也没有该节点。
- 同一个模块或插件中有两个命令类声明了相同的根命令时，请合并两个类，或者更改其中一个根命令。后注册的类现在会被[拒绝并输出 `ULTI-4017`](../release-notes/7.10.0#重名的命令)。命令格式中有 `<name>` 参数时，也请更改其中的字面量 `[name]`。
- 如果配置类声明了 `loadWarnings()`，或命令执行器声明了 `refuseWhileOff(CommandContext)`，请将你的方法改名并重新编译。[参数和返回类型](../release-notes/7.10.0#框架新占用的方法名)与框架的新方法相同时，这个类会加载失败。
- 升级前请在日志中查找配置文件枚举值的警告。只有大小写不同的值，例如把 `BOTH` 写成 `both`，[现在会生效](../release-notes/7.10.0#以前被忽略的配置值)。以枚举为键的 Map 中有两个只有大小写不同的键时，请删除其中一个。
- 如果代码从服务器日志中读取敏感命令的参数，请改为在命令中直接读取。日志中的这些内容[现在显示为 `***`](../release-notes/7.10.0#服务器日志中的敏感命令)。
- 为每个针对 `Arg` 的 `switch` 添加 `default` 分支。重新编译后，`TextInput.MAX_LENGTH` 会从 256 变为 8192。使用它的表单如果有多个文本输入，或者你的存储放不下这么长的文本，请自行指定数值。
- 如果代码比较 `DataAccessException` 的具体类或完整消息、把 `/ul reload` 的部分重载当作失败，或者逐字比较消息文本，请更新代码。[变化的文本和类型](../release-notes/7.10.0#依赖旧行为的脚本和代码)见发布说明。

### 7.10.1

从 7.10.0 升级时，先检查以下各项，再停服、替换框架 JAR 并重启。模块保留现有的 `api-version`，外部插件保留原有的依赖声明和连接调用。以下只列出常见的几项，需要改动的全部内容见 [7.10.1 发布说明](../release-notes/7.10.1#可能需要你调整的地方)。

- 请检查 `plugins/UltiTools/config.yml` 是否有效。如果文件存在，但无法读出其中的设置，UltiTools [不再启动](../essentials/data-storage#unreadable-config)。请在服务器上编辑这个文件，面板[不能再写入它](./panel-integration#远程文件-api-边界)。
- 如果 UltiTools 通过 SSL 或 STARTTLS 发送邮件，请把 `email.smtp.host` 设为邮件服务器证书覆盖的 DNS 名。
- 存储计算得到的数之前，请用 `Double.isFinite` 检查。[各种存储都拒绝](../essentials/data-storage#non-finite-numbers) NaN 和无穷大。
- 如果代码或测试读取 [SQL 语句失败](./exception-handling#failed-sql-statements)时的消息，请改为检查 `getCause()` 链中第一个 `SQLException` 的 `getErrorCode()`。SQLite 和 MySQL 的数字不同。
- 请为 `@UsageLimit` 命令方法体中的每个外部调用设置时限。玩家退出后，[锁会继续保留](../essentials/cmd-executor#冷却与执行锁)，直到方法体结束。
- 如果脚本匹配 [`/upm uninstall` 和 `/upm update`](./module-versioning#upm-names) 的回复，或 [`ULTI-6011` 和 `ULTI-6017`](./module-versioning#其它链接错误) 的日志文字，请更新脚本。
- 如果 Tab 补全提供者会拼接 `String[]` 数组中带引号参数的片段，请[删除这些代码](../essentials/cmd-executor#含空格的候选值)。

### 7.11.0

先核对 [7.11.0 升级注意事项](../release-notes/7.11.0#升级前要检查的事项)，再停服、替换 JAR 并重启。需要 7.11.0 的模块应设置 `api-version: 71100`。外部插件应单独说明最低框架版本。

- 服务器已绑定 UltiCloud 时，请检查 `ultipanel.capabilities` 下的开关。`file-write`、`commands` 和 `monitoring` 现在[包含更多请求](./panel-integration#capabilities-7-11)。封禁玩家和修改世界各有单独的开关，默认关闭。
- 检查面板响应器的名称。框架新占用了 [28 个名称](../release-notes/7.11.0#保留的面板消息名称)，用其中的名称注册响应器会以 `ULTI-7003` 被拒绝。
- 为每个针对枚举 `Capability` 的 `switch` 表达式添加 `default` 分支并重新编译。该枚举新增了[两个常量](./panel-integration#capabilities-7-11)，没有 `default` 的旧构建遇到它们时会抛出 `MatchException`。
- 在模块或插件卸载期间退还时，请优先使用 `PlayerData#change`，它[现在可以在此时使用](./player-cache#player-data-unload)。`DataOperator#modify` 现在可能在该玩家之前的修改写入完成之前执行。
- 如果一台服务器上有超过 40 个模块和插件响应面板请求，请查看[能力名的数量上限](./panel-integration#capability-name-limit)。可用的名额比以前少。

### 7.12.0

先核对 [7.12.0 升级注意事项](../release-notes/7.12.0#升级前要检查的事项)，再停服、替换 JAR 并重启。需要 7.12.0 的模块应设置 `api-version: 71200`。外部插件应单独说明最低框架版本。

- 服务器已绑定 UltiCloud 时，请检查 `ultipanel.capabilities` 下的开关。默认开启的 `file-read` 现在[包含下载](./panel-integration#file-transfer)，`file-write` 包含上传。服务器的[定时任务](./server-schedule)有单独的开关，默认关闭。
- 检查面板响应器的名称。框架新占用了 [20 个名称](../release-notes/7.12.0#保留的面板消息名称)，用其中的名称注册响应器会以 `ULTI-7003` 被拒绝。
- 为每个针对枚举 `Capability` 的 `switch` 表达式添加 `default` 分支并重新编译。该枚举新增了[一个常量](./panel-integration#capabilities-7-12) `SCHEDULE`。
- 如果脚本或面板页面会读取[敏感命令](./panel-integration#sensitive-command-output)的输出，请修改。输出中出现的每个参数现在都显示为 `***`。
- 如果代码逐字比较消息 `ul.help`，或有消息覆盖文件替换了它，请补上 [`/ul schedule`](./server-schedule#commands) 的两行。
- 如果 `plugin.yml` 反复引用较大的 YAML 锚点，请改为只写一次。描述文件展开后[超过 100,000 个值](../release-notes/7.12.0#插件描述文件)的模块会被拒绝。
- 如果一台服务器上有超过 34 个模块和插件响应面板请求，请查看[能力名的数量上限](./panel-integration#capability-name-limit)。可用的名额比以前少。

### 7.12.1

从 7.12.0 升级时，停服、替换框架 JAR 并重启即可。模块保留现有的 `api-version`，外部插件保留原有的依赖声明和连接调用。需要改动的全部内容见 [7.12.1 发布说明](../release-notes/7.12.1#可能需要你调整的地方)。

- 如果模块的新版本会换算已存储的值，请停服后再更新。[在运行中替换](./player-cache#player-data-replacement)时，旧副本会在新副本启动之后才保存最后的值。所有存储类型都适用。
- 不要在实体的 [`onUpdate` 或 `onCreate`](./player-cache#player-data-change) 中等待另一次 `PlayerData` 修改或服务器线程。
- 如果你的校验器会计数或占用资源，请注意：覆盖的 `executeCommand` [在调用 `super.executeCommand` 之前抛出异常](../essentials/cmd-executor#冷却与执行锁)时，也会执行 `onRefused`。
- 如果日志过滤规则匹配 UltiTools 在服务器启动之前记录的警告，请更新规则。这些日志行现在使用[服务器日志的格式](../release-notes/7.12.1#模块加载)。

### 7.12.2

从 7.12.1 升级时，停服、替换框架 JAR 并重启即可。模块保留现有的 `api-version`，外部插件保留原有的依赖声明和连接调用。需要改动的全部内容见 [7.12.2 发布说明](../release-notes/7.12.2#可能需要你调整的地方)。

- 如果覆盖的 `executeCommand` 不调用 `super.executeCommand` 就返回，同时带有 `@CmdCD` 和 `@RunAsync` 或 `@AsyncCommand` 的映射现在会[留下一次冷却](../essentials/cmd-executor#冷却与执行锁)。请改用 `CommandValidator` 或抛出异常。
- 如果继承、包装或直接调用 `CooldownValidator`，请为每次不应留下冷却的调用执行或转发 [`onRefused`](../essentials/cmd-executor#冷却与执行锁)。
- 如果命令会保存设置，请向发送者显示 `ConfigWriteRefusedException#getReason()`。会删除[无法读取的条目](../essentials/config-file#unread-entries)的写入现在会被拒绝。
- 如果 `InventoryClickEvent` 监听器使用 `ignoreCancelled = true`，它不再收到框架[箱子界面外的空点击](./ui-service#icons-and-clicks)。
- 如果模块版本号带有 `+`，新构建需要替换运行中的构建时，请提高版本号本身。`+` 之后的内容[不再参与比较](./module-versioning#与框架版本号的区别)。

### 7.13.0

先核对 [7.13.0 升级注意事项](../release-notes/7.13.0#升级前要检查的事项)，再停服、替换 JAR 并重启。需要 7.13.0 的模块应设置 `api-version: 71300`。外部插件应单独说明最低框架版本。除了部分对 `Text` 使用 `switch` 的代码（见最后一项），现有代码不需要修改。第一项适用于所有服务器，其余各项只在使用新功能时适用。

- 如果脚本读取 `/ul list` 的输出，请只取[已加载模块的行](./startup-phases#did-not-start)。该命令现在还会显示外部插件和没有启动的内容。
- 命令开始抛出 [`Refusal`](../essentials/cmd-executor#refusals) 之前，请检查它的校验器。它们会在方法运行之后收到 [`onRefused`](../essentials/cmd-executor#校验、冷却与执行锁)，不再收到 `onComplete`。
- 把数值设置改为 `Duration` 时，请用 [`bareNumber`](../essentials/config-file#bare-numbers) 声明原来的单位。否则该设置会忽略已有文件中的数字，使用默认值。
- 如果希望 `@ExceptionCatch` 捕获 `Refusal`，请在 `value` 中[写出这个类](./exception-handling#refusals)，并保留 `Exception.class`。
- 把 `String` 设置改为 `ConfigText` 之前，请核对[不同之处](../essentials/config-file#config-texts)：已有的颜色码、标签和 `{name}` 会生效，没有值的键是空文字而不是 `null`，面板不显示含有换行的文字，带有 `@Size`、`@Pattern` 或 `@NotEmpty` 时会在加载时被拒绝。
- 如果代码对 `Text` 使用了没有 `default` 分支的 `switch`，请添加 `default` 分支并重新构建。`ConfigText` 是新的一种 `Text`：不添加就无法编译，已编译的 `switch` 收到它时会抛出 `MatchException`。

### 7.13.1

如果 UltiTools 通过 SSL 或 STARTTLS 发送邮件，而邮件服务器使用 Java 不信任的证书（例如自签名证书），请在升级前把证书导入 Java 的信任库，或用 `-Djavax.net.ssl.trustStore` 启动服务器。指定的信任库会取代 Java 自带的，请以 `cacerts` 的副本为基础。做法和需要改动的全部内容见 [7.13.1 发布说明](../release-notes/7.13.1#可能需要你调整的地方)。然后停服、替换框架 JAR 并重启。模块保留现有的 `api-version`，外部插件保留原有的依赖声明和连接调用。

- 如果代码用 `HttpDownloadUtils` 访问的服务器使用 Java 不信任的证书，请在自己的代码中打开该连接，并为它单独指定证书设置。
- 如果代码直接写入框架箱子界面的物品栏，请改用 `GridSession.update` 或绑定的 `SlotContainer`。框架现在会[还原被改动的槽位](./ui-service#redrawing)。
- 如果日志警告某个命令格式多次使用同一个参数名，请[为每个占位符使用各自的名称](../essentials/cmd-executor#被拒绝的格式)。
- 如果代码在 UltiTools 下载扩展之后等待 PlaceholderAPI 的 `ExpansionsLoadedEvent`，请改为监听 [`ExpansionRegisterEvent`](./scheduled-tasks#框架调度的工作)。

### 7.14.0

本次升级不需要修改任何内容。停服、替换框架 JAR 并重启即可。模块保留现有的 `api-version`，外部插件保留原有的依赖声明和连接调用。

- 服主：[数据快照](../essentials/data-storage#data-snapshots)默认开启，约占 SQLite 和 JSON 数据大小的 5 倍。请在升级前检查磁盘剩余空间。第一次启动会在打开已有数据之前先复制它，可能更慢。
- 如果你的代码使用了 `ultitools_player_toggles` 这个表名，请改用别的名称。注册[玩家开关](./player-toggles)时，框架会创建这张表。
- 如果用 [`@Placeholder`](./placeholders) 替换 PlaceholderAPI 扩展，请在同一个版本中移除旧的扩展。
- 其他模块或插件[保管着玩家的背包](./player-holds)期间，`UiService.deliver` 和归还物品的容器会把物品报告为未送达。已经处理 `Delivery.undelivered()` 的代码不需要修改。
- 降级到 7.14.0 之前的版本时，请先结束所有使用 `PlayerHolds` 的游戏，再正常停服。见[降级](./player-holds#downgrades)。

### 7.14.1

SQLite 和 MySQL 现在能读出用 `@SerializedName` 指定了别名的列字段的原值。升级无法恢复已被覆盖的值。

检查负责保存或发奖的退出监听器，重载后重新获取目录配置列表，SQL 转换失败时捕获 `DataAccessException`。依赖这些修复的模块至少声明 `api-version: 71401`。见 [7.14.1 发布说明](../release-notes/7.14.1)。

### 7.15.0

自 7.15.0 起，重新编译模块或外部插件时，请将 [`ChoiceOption`](./ui-service#dialog-appearance) 的三字段解构改为调用访问方法，或在 `tooltip` 后补上 `tone`、`icon` 和 `detail`。原有构造器仍可用。

配置实体和 `@ConfigEntity` 指向同一路径、末段不含点且磁盘和暂存资源中都没有该路径时，框架按空目录处理。要生成[单个配置文件](../essentials/config-file)，请改用 `settings.yml` 这样的名称，或在注册前放好原文件。已有文件不必改名。

升级后，玩家进服时可能多看到一次可选的资源包下载询问。如果其他插件不区分资源包 ID，拒绝下载或下载失败就会踢出玩家，请在升级前将[对话框面板](./ui-service#dialog-panel)设为 `"off"`，或将面板资源合入服务器资源包并选择 `merged`。

升级时，UltiTools 不会在已有的 `plugins/UltiTools/config.yml` 中补写 `dialog-panel`，缺少这一节时仍使用默认值。要关闭面板或更换下载地址，请手动添加这个顶层配置节。使用镜像时，将 `mode` 设为 `auto`，并在同一节中用 `url` 指定面板包的下载地址。服务器运行时修改配置后，请执行 `/ul reload`。要在升级前关闭面板，请先停服，添加以下配置，再替换框架 JAR。

```yaml
dialog-panel:
  mode: "off"
```

依赖这些行为的模块至少声明 `api-version: 71500`。外部插件请另行说明所需的 UltiTools 最低版本。见 [7.15.0 发布说明](../release-notes/7.15.0)。

### 7.15.1

游戏服务器默认通过游戏端口提供对话框资源包。恢复原有下载方式的步骤见 [7.15.1 发布说明](../release-notes/7.15.1)。

### 7.15.2

[资源包下载询问](./ui-service#pack-reply)发出后请求的新对话框或页面（例如登录表单）可能延迟显示。依赖这些修复的模块至少声明 `api-version: 71502`。等待时间和日志输出的变化见 [7.15.2 发布说明](../release-notes/7.15.2)。

### 7.16.0 {#upgrade-716}

依赖本版行为的模块请声明 `api-version: 71600` 或更高。已连接的外部插件请单独注明最低需要 UltiTools 7.16.0。Paper 的 `api-version` 无法限制框架版本。

- 单个字符串按修订版 UTF-8（modified UTF-8）编码后超过 65,535 字节时，框架会记录警告，不发送对话框。请将长文本拆成多个字符串。独立对话框以 `UNSUPPORTED` 关闭，`UiPage` 重绘失败时以 `INTERRUPTED` 关闭。标签和初始值过长时也请缩短。
- 读取其他调用方传入的选项前，先用 `options().isEmpty()` 检查列表是否为空。空列表的退出按钮索引为 `-1`。
- 读取[确认结果](./ui-service#notice-and-confirm)时先检查 `isCompleted()`，再调用 `value()`。按 Esc 可能直接关闭危险操作确认窗而不作答。要保持「是」在前，请用 `cancelFirst(false)`。设置按钮样式时请检查操作色。
- 对 `UiIntent<?>` 使用 `switch` 时请补上 `default` 分支。只列出旧类型的代码无法重新编译，旧字节码遇到 `Confirm.Mapped` 时可能抛出 `MatchException`。
- 更新[测试键名](./testing)和分页预期。原有的双参数 `onAsync` 仍可用。添加 `sensitive()` 时请移除 `initial(...)`。
- 在玩家重新连接前更新[面板镜像和合并包](./layout-settings)。

## 重新构建并检查产物 {#rebuild-and-check}

1. 使用前文的构建依赖重新构建迁移后的源码。如果提高了模块的 `api-version`，按[模块版本规范](./module-versioning#版本号的选择)提升模块自己的 MAJOR 版本号。
2. 打开构建后的 JAR，检查根目录 `plugin.yml` 中的 `main`、模块 `version` 和整数 `api-version` 是否符合预期。确认新的语言文件位于 `messages/<语言>.yml`，需要自行提供的私有库已打包，框架和 Paper API 未被打进产物。
3. 按[检查产物](./module-versioning#检查产物)对照你声明支持的 UltiTools 版本检查字节码中的符号引用，不要只对照编译版本。手动检查工具不是已移除的加载器审计，也不能证明运行时兼容。
4. 在匹配新基准的测试服务器验证功能：按适用情况用玩家和控制台运行命令，检查本地化输出、界面和确认操作、定时任务及有代表性的旧存储数据。也要查看启动日志；通过准入不代表所有调用路径都能正常运行。自 v7.13.0 起，[`/ul list`](./startup-phases#did-not-start) 会列出没有启动的模块和外部插件。

## 在服务器上应用与恢复 {#apply-and-recover}

1. 在 6.x 完成最后一次确认启动后停服。用重新构建的 JAR 替换 `plugins/UltiTools/plugins/` 下的旧模块，每个模块只留预期副本；再替换框架 JAR，在新的 Paper 与 Java 基准上启动。更换 JAR 需要完整重启；`/ul reload` 只重载配置及适用的消息覆盖文件。
2. 自 v7.0.0 起，`/upm install`、`/upm update`、`/upm uninstall` 排队到下次启动。用 `/upm pending` 核对，可在重启前用 `/upm revoke <模块名>` 撤销符合条件的请求。卸载不再立即停止运行中的模块。模块如果添加自定义附魔、贡献标签或内嵌数据包，请改在[引导钩子](./startup-phases#bootstrap-content)中声明，而不是在 `registerSelf()` 中声明。移除提供此类内容的模块前，备份世界并查看卸载警告。
3. 等待启动完成。自 v7.0.0 起，排队的文件变更在引导阶段应用；安装或更新须在启用阶段从预期 JAR 加载到预期版本后才确认。启动失败或中断时，框架可能移除未经确认的新装 JAR，或为未经确认的更新恢复旧 JAR。重试前先查看启动日志和 `/upm pending`，需服主处理的条目不可撤销。见[启动时应用与恢复](./module-versioning#启动时应用与恢复)。
4. 恢复模块 JAR 不会回滚数据。不支持在原地降级到 6.x；确实需要返回 6.x 时，恢复与旧版本配套的升级前备份，不要沿用 7.0 写入的文件。

[module admission]: https://github.com/UltiKits/UltiTools-Reborn/blob/main/COMPATIBILITY.md#module-api-floor-700-and-plain-module-loading-as-of-700
