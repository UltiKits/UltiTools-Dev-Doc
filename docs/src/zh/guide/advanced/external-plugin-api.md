# 外部插件 API

本指南介绍 UltiTools 7.x（示例面向 7.15）在 Paper 26.3、Java 25 上使用的 API。已有 6.x 或 7.0 插件可先查阅[UltiTools 6.x 迁移](./upgrading-to-7#external-paper-plugins)或 [6.5.0 归档指南](/zh/v6.5.0/guide/advanced/external-plugin-api.html)。

外部插件仍是普通 `JavaPlugin`，由 Paper 从 `plugins/` 目录加载，不由 UltiTools 作为模块加载。连接后，插件组件可以使用 UltiTools 的依赖注入、命令、数据等功能，无需继承 `UltiToolsPlugin`。

## 快速开始

如果不想手动搭建项目，可以用 CLI 4.1.0 及以上版本运行 `ultikits create --template external-plugin`。该模板支持每个 UltiTools 7.x 版本。它生成的 `plugin.yml` 中的 `api-version` 是 Paper 的版本（例如 `'26.3'`），不是 UltiTools 的 API 级别。参见[模板选择](./ultikits-cli#模板选择)。

### 1. 构建依赖

```xml
<dependency>
    <groupId>com.ultikits</groupId>
    <artifactId>UltiTools-API</artifactId>
    <version>7.15.2</version>
    <scope>provided</scope>
</dependency>
```

从 Maven Central 获取编译依赖。不要把 UltiTools-API 打进插件 JAR；Gradle 使用 `compileOnly`。框架 JAR 可从 GitHub Releases 或 Maven Central 下载，详见[快速开始](/zh/guide/quick-start)。

自 v7.14.1 起，如果 Paper 从带 `plugin.yml` 的插件 JAR 加载框架，启动日志会指出插件名。对未加载的内置副本调用 `connect` 也会提示打包问题。若 Paper 选中独立安装的框架，只有 Paper 的 `Ambiguous plugin name 'UltiTools'` 列出两个路径，不说明选中了哪份。请改用 Maven 的 `provided` 或 Gradle 的 `compileOnly`，重新构建并替换插件 JAR 后重启。

若示例导入了 Lombok，还需[配置 Lombok](../quick-start#lombok)，同时声明 `provided` 依赖和注解处理器。

### 2. 插件描述文件中的依赖

如果插件总会调用 `connect`，请在插件使用的描述文件中把 UltiTools 声明为必需的服务器依赖。

使用 `plugin.yml` 时，填写 `depend`：

```yaml
name: MyExternalPlugin
main: com.ultikits.docs.external.MyExternalPlugin
version: '1.0'
api-version: '26.3'
depend: [UltiTools]
```

在 `plugin.yml` 中，只有可选集成才改用 `softdepend: [UltiTools]`。

使用 `paper-plugin.yml` 时，填写 [`dependencies.server`](https://docs.papermc.io/paper/dev/getting-started/paper-plugins/#dependency-declaration)：

```yaml
name: MyExternalPlugin
main: com.ultikits.docs.external.MyExternalPlugin
version: '1.0'
api-version: '26.3'
dependencies:
  server:
    UltiTools: {load: BEFORE, required: true, join-classpath: true}
```

不要省略 `load: BEFORE`。省略后，Paper 不保证 UltiTools 排在你的插件之前。如果你的插件先启用，`connect` 会抛出 `IllegalStateException`，消息为 `Failed to connect plugin <name> to UltiTools`。`required: true` 要求安装 UltiTools；`join-classpath: true` 让你的插件可以访问 UltiTools 的类。

如果连接 UltiTools 是可选的，请在 `paper-plugin.yml` 的 `dependencies.server.UltiTools` 条目中设置 `required: false`。无论使用哪种描述文件，都应先检查 UltiTools 是否已启用，再进入使用其类型的代码，不要无条件调用 `connect`。

以下结果在 UltiTools 7.7.0 和 Paper 26.3 build 258 上测得。测试插件将集成代码放在独立的类中，只在 UltiTools 已启用时进入该代码。三种情况的依赖都声明了 `load: BEFORE` 和 `join-classpath: true`。

| UltiTools | `required` | 实测结果 |
| --- | --- | --- |
| 已安装 | `false` | UltiTools 先启用，测试插件随后连接成功。正常停服时，组件的 `@PreDestroy` 已执行，连接在测试插件的 `onDisable()` 回调执行前已断开，UltiTools 本身之后才停用。另一次测试中，显式调用 `disconnect` 也执行了 `@PreDestroy` 并断开连接。 |
| 未安装 | `false` | 同一插件独立启动和停用，独立命令可以执行，启动时的类加载记录中未出现其集成类。 |
| 未安装 | `true` | Paper 报告 `UnknownDependencyException`，测试插件未启用，独立命令不可用。此前 Paper 已执行该插件的引导代码。 |

两种描述文件中的 `api-version: '26.3'` 都是 Paper API 版本，不是 UltiTools 模块 API 级别 `700`。

如果 JAR 同时包含两种描述文件，Paper 26.3 使用 `paper-plugin.yml`，不读取 `plugin.yml` 作为第二份描述文件。请在 `paper-plugin.yml` 声明依赖；Paper 不会合并两份声明。

### 3. 连接与断开

在 `onEnable()` 中调用 `connect`：先准备被扫描 Bean 在初始化时需要的插件状态，再连接并使用所需服务。框架会在返回前创建并刷新子容器。两个重载都返回 `void`。在 `onDisable()` 中调用 `disconnect`；没有适配器时不执行任何操作。UltiTools 也会在 `PluginDisableEvent` 和自身关闭时断开连接。

<<< @/../examples/src/main/java/com/ultikits/docs/external/MyExternalPlugin.java

连接成功后，控制台会出现 `[UltiTools-API] External plugin connected: <name> v<version>`。对同一个已连接实例重复调用 `connect` 会被忽略，控制台记录 `[UltiTools-API] Plugin <name> is already connected. Ignoring duplicate connect().`，不会重新扫描或给本次连接追加实体。

UltiTools 尚未加载时，`connect` 抛出 `IllegalStateException`。自 v7.10.0 起，如果所配置的[存储后端](/zh/guide/essentials/data-storage#unavailable-backend)无法使用，UltiTools 会在启动时停用自身；自 v7.10.1 起，[`config.yml` 无法读取](/zh/guide/essentials/data-storage#unreadable-config)时也是如此。无论你的插件在 `paper-plugin.yml` 中写 `required: true`，还是在 `plugin.yml` 中写 `depend: [UltiTools]`，Paper 仍会调用它的 `onEnable()`，但会关闭已停用的 UltiTools 的类加载器。此时在 `onEnable()` 中首次使用 `UltiToolsAPI` 会抛出 `NoClassDefFoundError`，`catch (IllegalStateException)` 接不住它。如果这个类之前已经使用过，`connect` 会抛出 `IllegalStateException`。不要靠捕获它们在没有存储的情况下继续运行。如果 UltiTools 因 `config.yml` 无法读取而不启动，在它之后加载的插件在 `onLoad()` 中调用 `UltiTools.getInstance()` 就已经得到 `null`；如果原因是存储后端，此时仍会返回实例。注册抛出 `Exception` 时，API 将它包装成 `IllegalStateException`。自 v7.2.0 起，`getMessage()` 以 `Failed to connect plugin <name> to UltiTools` 开头，并附上异常原因的诊断首行；如果诊断首行含有 `ULTI-` 错误码，也会一并保留。用 `getCause()` 获取原异常。从注册过程中抛出的 `Error`（例如 `NoClassDefFoundError`）不会被包装。

注册失败时，UltiTools 撤销框架已做的注册，包括只完成一部分的步骤，再释放容器与数据作用域。清理失败以被抑制的异常的形式保留在原始失败上，重试前请检查这些异常。框架不会回滚插件代码自身的副作用。只在连接调用之外用 `isConnected` 查询状态，不要在 Bean 初始化器中把它当作就绪信号。

自 v7.13.0 起，[`/ul list`](./startup-phases#did-not-start) 会向服主列出已连接的外部插件，以及 `connect` 调用失败的外部插件，后者附有原因和修复方法。失败的插件之后连接成功时，对应条目会消失。`connect` 抛出的异常没有变化。不要在异常文字中写入密码。

自 v7.1.0 起，实体归属或数据目录冲突会在创建任何组件前终止连接。消息命名空间冲突仍在组件扫描前终止连接，不打开存储，也不创建插件数据目录。若在扫描过程中才失败（例如服务需要代理，但类是 `final`），存储可能已经打开。

请在服务器线程调用 `disconnect`。自 v7.3.0 起，从其他线程调用会先抛出 `IllegalStateException`，不释放任何资源，即使插件已断开。插件仍启用时，异步任务可用 `Bukkit.getScheduler().runTask(this, () -> UltiToolsAPI.disconnect(this))` 请求断开。不要在断开流程需要等待退出的异步框架命令里同步等待断开。

Paper 通常在服务器线程触发 `PluginDisableEvent`。如果自定义插件管理器在其他线程触发该事件，自动断开会在清除连接前失败。旧连接清除前，后续同名的 `connect` 请求会被视为重复请求而忽略。不要在其他线程禁用插件。

不要在插件自己的注册代码中调用 `disconnect`。自 v7.3.0 起，`connect` 仍在注册插件时，`disconnect` 不执行任何操作，也不会取消注册。请在 `connect` 成功返回后再调用 `disconnect`。

显式断开或禁用时自动断开，UltiTools 都会在[命令等待限额](../essentials/cmd-executor#执行线程与卸载)内等待框架已开始执行的异步命令。随后结束该连接的 `UiService` 界面会话。自 v7.10.0 起，接着在同一限额内完成其[串行队列](./scheduled-tasks#有序后台任务)已接受的任务。然后退役其 `Scheduler` 调度器，并等待[玩家数据的修改](./player-cache#player-data-unload)完成（最多 10 秒），被取消任务的回调所做的修改也包括在内。v7.11.0 之前，调度器在这段等待之后才退役。最后撤销注册，并运行托管 Bean 的 `@PreDestroy`。向已退役的调度器提交任务会抛出 `RejectedExecutionException`，[`runOrElse`](./scheduled-tasks#run-or-else) 除外，它会把原因传给回调；重连会获得新的调度器和界面服务。自 v7.10.0 起，断开连接还会移除通过该连接的 [`RecipeService`](../essentials/items#注册配方) 注册的配方。

Paper 调用插件的 `onDisable()` 之前，UltiTools 已断开该插件，因此在其中调用 `UiService#deliver` 不会发放任何物品，全部物品都报告为未送达。请提前发放，或用 [`OwedItems`](../essentials/items#owed-items) 保存。

自 v7.3.0 起，拆除完成前 `isConnected(this)` 仍返回真，`connect` 忽略对同一插件名的连接请求。请在 `disconnect` 返回后重连，不要从 `@PreDestroy` 重连。当前生效的命令绑定、Bukkit 监听器、EventBus 处理器和数据目录占用按连接释放。面板响应器仍按名释放，并在新连接注册前完成。断开不删除数据目录。

自 v7.5.0 起的已知限制：断开后，`Bukkit.getCommandMap().getCommand(name)` 仍可能返回一个包装对象，但无法通过它执行已断开插件的命令。请用 `UltiToolsAPI.isConnected(this)` 检查连接状态。Paper 每次查询都从当前 Brigadier 命令树的节点创建包装对象，UltiTools 只在 Paper 的命令生命周期事件中注册节点。带着相同的命令签名重连时，会复用保留的节点。

以代码订阅 EventBus 事件时，请传入插件名。断开会释放归该连接所有的处理器，以及仅按该插件名注册的处理器，包括在 `connect` 前或拆除期间注册的订阅。新连接的处理器不受影响。在框架注册作用域之外不传名称的订阅仍需自行调用 `unsubscribe()`。若已有同名模块加载，按名订阅会优先归到该模块，请自行取消这类订阅。通过扫描注册的 `@ModuleEventHandler` 方法已关联到其连接。

自 v7.2.0 起，直接调用 `PluginManager.registerExternal` 时，每次注册都须使用新的 `ExternalPluginAdapter`。复用会抛出 `IllegalStateException`，即使上次注册失败也一样。`UltiToolsAPI.connect` 建立连接时已创建新的适配器，使用此 API 无须修改。

框架关停时，仍先尝试断开外部插件，再卸载模块。自 v7.2.0 起，框架按插件或模块名记录每次清理失败，并继续处理其余插件或模块。断开失败不再阻止模块卸载。

自 v7.5.0 起，如果某个框架关停步骤抛出未被该步骤处理的 `VirtualMachineError`，UltiTools 仍按顺序尝试其余步骤，随后将第一个此类错误抛给 Paper。Paper 以 `SEVERE` 记录该错误，并继续自己的插件清理。其他清理失败仍只记录，不会中断框架关停，也不会抛给 Paper。

外部插件中由框架管理的 `@PreDestroy` 回调不受此变更影响。UltiTools 仍会捕获并记录这些回调抛出的错误，包括 `VirtualMachineError`，不会将它们抛给 Paper。

## 组件扫描

自 v7.6.0 起，使用 `UltiToolsAPI.getBeanRegistry(this)` 在插件自己的容器中[手动注册和查找 Bean](./ioc-container#手动注册)。请在 `connect(this)` 成功返回后获取注册表，断开开始后不要保留或使用它。自 v7.7.0 起，断开期间获取注册表也会抛出 `IllegalStateException`，与连接中或未连接时一致。模块作者应在自己的 `UltiToolsPlugin` 上调用 `getBeanRegistry()`。

默认扫描以 `main` 所在的包为起点，包含它的子包，不从 JAR 根目录开始，也不包括同级包。如果 `main` 位于默认包中，UltiTools 会跳过组件扫描。移走示例主类时，将示例组件放在新主类所在的包或子包内。`@Table` 使用独立扫描，搜索插件自己的 JAR，不限于这个组件包。

自 v7.2.0 起，扫描使用插件自己的 JAR 或类目录。如果实际运行类是测试时生成的子类，且没有代码来源位置，UltiTools 使用插件作者编写的类所在的位置。扫描不搜索其他类路径根目录，JAR 不需要包目录条目。`@ComponentScan` 指定的包在该来源中没有类时，框架输出 `WARNING` 并跳过该包。见[自动扫描](./ioc-container#自动扫描)。

共用编译输出目录时，使用互不重叠的包。例如，入口包为 `com.example` 的插件也会发现 `com.example.extra` 中的组件；如果这些组件依赖另一个插件的 Bean，连接可能失败。

`connect` 会自动注册命令和监听器，`JavaPlugin` 上的 `@EnableAutoRegister` 不改变这一行为。命令和监听器各自的 `manualRegister` 仍然有效。

| 组件 | 注册方式 |
|---|---|
| `@Service` | 创建托管 Bean，支持构造器注入和 `@Autowired` 字段注入。自 v7.1.0 起，注入 `Plugin`，或从实际运行类到 `PluginBase`（含两端）的任一类，均得到插件本身，见[插件实例的注入类型](#plugin-injection)。 |
| `@CmdExecutor` | 除非设置 `manualRegister = true`，否则会把带注解的 `BaseCommandExecutor` Bean 编译成 Brigadier 命令树。框架也会发现托管的 `BrigadierCommand` Bean。 |
| `@EventListener` | 除非设置 `manualRegister = true`，扫描器会以 UltiTools 名义注册实现 Bukkit `Listener` 的 Bean。自 v7.14.1 起，仅经框架重复注册同一生效对象时才跳过并警告。再以任一插件的名义调用 Bukkit 的 `registerEvents` 仍会让 `@EventHandler` 方法执行两次。 |
| `@Scheduled` | 自 v7.2.0 起，托管 Bean 的定时方法与通过注入的 `Scheduler` 提交的任务使用同一个连接的调度器。断开时，两种来源的排队任务与重复任务都会取消。时间可以使用字面量，也可以[绑定到配置项](#config-bound-timing)。异步的字面量周期按实际时间计时，每配置一 tick 等于 50 毫秒。 |
| `@PlayerCache` | 注册玩家缓存字段，在玩家退出时处理，包括已配置的保存回调。断开后停止跟踪这些字段。 |
| `@ModuleEventHandler` | 托管 Bean 的公开方法只接收一个 `ModuleEvent` 或其子类型参数时，可订阅共享事件总线。发布事件使用 `UltiToolsAPI.getEventBus().publish(event)`。 |

<<< @/../examples/src/main/java/com/ultikits/docs/external/GreetingService.java

<<< @/../examples/src/main/java/com/ultikits/docs/external/JoinListener.java

## 插件实例的注入类型 {#plugin-injection}

自 v7.1.0 起，下表适用于调用 `UltiToolsAPI.connect(this)` 的外部插件。模块的行为不变：在 `UltiToolsPlugin` 模块中注入 Bukkit 的 `Plugin`，得到的仍是 UltiTools。

| 构造器参数或字段的类型 | 注入结果 |
|---|---|
| `Plugin`、`PluginBase` | 调用 `connect` 的插件实例。 |
| `JavaPlugin`、插件主类、实际运行类 | 同一个插件实例。 |
| 插件主类与 `JavaPlugin` 之间自定义的基类 | 同一个插件实例。 |
| `CommandExecutor`、`TabExecutor`、`TabCompleter` | 自 v7.2.0 起，只在插件自己的容器中查找实现该接口的组件。未找到时，可选依赖保持缺失，必需依赖注入失败。 |
| `LifecycleEventOwner`、`Namespaced` | 自 v7.2.0 起，优先注入匹配的本地组件；没有时注入连接的插件实例。 |
| `UltiTools`（具体类） | 自 v7.2.0 起，框架插件不作为按类型查找的回退。没有匹配的本地组件时，可选依赖保持未注入，必需依赖使连接失败。 |
| `Scheduler`、`UiService` | 自 v7.2.0 起，每个连接获得自己的[调度器](./scheduled-tasks#调度器-api)和[界面服务](./ui-service)。 |
| `Cooldowns` | 自 v7.10.0 起，每个连接获得自己的[冷却服务](./player-cache#cooldowns-outside-commands)。 |
| `RecipeService` | 自 v7.10.0 起，每个连接获得自己的[配方服务](../essentials/items#注册配方)。 |
| `OwedItems` | 自 v7.10.0 起，每个连接以插件名保存[欠玩家的物品](../essentials/items#owed-items)。 |
| `PlayerDataService` | 自 v7.10.0 起，在内存中为[每名在线玩家保留一行已存储的数据](./player-cache#player-data)。每个连接获得自己的实例。 |
| `PlayerToggles` | 自 v7.14.0 起，每个连接以插件名注册[由玩家自己开关的选项](./player-toggles)。 |
| `PlayerHolds` | 自 v7.14.0 起，每个连接以插件名在一局游戏期间[保管玩家的背包和经验](./player-holds)。请声明 `depend: [UltiTools]`。 |

自 v7.2.0 起，按类型查找回退到框架插件时，如果连接的插件符合请求类型，容器就返回它，否则视为依赖缺失。其他框架 Bean 仍可用。`getBeanNamesForType` 仍会为匹配的类型列出 `ultiTools`，按名称调用 `getBean("ultiTools")` 仍会返回框架插件。需要框架插件时，用 `Bukkit.getPluginManager().getPlugin("UltiTools")` 取得。

`getBeanNamesForType` 属于旧版容器，不属于公开的 `BeanRegistry` 接口。通过公开 API，外部插件无法取得适配器来调用其已弃用的 `getContext()`。如需手动注册和查找 Bean，请使用 `UltiToolsAPI.getBeanRegistry(this)`。

要注入自己的命令处理器，请声明实现相应命令回调接口的组件。要取得连接的插件实例，请注入 `Plugin` 或主类。Paper 将 `LifecycleEventOwner` 标记为不可扩展，请使用插件实例，不要让组件实现它。`@Bean` 创建的对象按实际具体类注册，仅把方法的返回类型声明为 `Plugin` 等已绑定类型不会改变该类型的注入结果。

在异步操作期间保留的 `Player` 对象可能属于已经结束的连接。请用 `Bukkit.getPlayer(uuid)` 重新获取玩家，见[死亡或重新进服的玩家](./ui-service#dead-or-rejoined-players)。

## 命令注册

自 v7.2.0 起，在 `connect` 期间执行的 Bean 初始化方法可以通过 `TabCompletionManager.getInstance().register(key, completer)` 注册自定义补全器。UltiTools 将补全器归到本次连接，并在 `disconnect` 时移除。

自 v7.0.0 起，`connect` 发现并编译命令，UltiTools 在 `LifecycleEvents.COMMANDS` 事件中将命令树交给 Paper 的注册器。`LifecycleEvents.COMMANDS` 的处理器注册在 UltiTools 自己的生命周期管理器上，不在外部 `JavaPlugin` 上。Paper 26.3 正常启动时，`POSTWORLD` 插件在首次命令事件之前完成启用，因此在 `onEnable()` 里连接来得及。使用 `@CmdExecutor` 和 `@CmdMapping`，不需要 `commands:` 或独立的 Bukkit `onCommand` 处理器。命令名称由 Paper 事件注册，别名、权限和描述取自 `@CmdExecutor`。自 v7.13.0 起，命令也可以像在模块中一样[拒绝并说明原因](/zh/guide/essentials/cmd-executor#refusals)。

<<< @/../examples/src/main/java/com/ultikits/docs/external/GreetCommand.java

经 UltiTools 注册的命令使用 `ultitools:` 命名空间，例如 `/ultitools:<命令标签>`，不使用外部插件名。不需要在 `plugin.yml` 中声明 `commands:`。

以下控制台结果在 UltiTools 7.7.0 和 Paper 26.3 build 258 上测得。同一外部插件先只使用注解命令，随后额外添加 Bukkit 的 `commands.d1dupe` 声明及执行器。

| 控制台输入 | 仅注解命令 | 有 Bukkit 声明 |
| --- | --- | --- |
| `d1dupe` | 注解处理器执行一次 | 注解处理器执行一次 |
| `ultitools:d1dupe` | 注解处理器执行一次 | 注解处理器执行一次 |
| `d1commandprobe:d1dupe` | 未知命令 | Bukkit 处理器执行一次 |

外部插件的 `@CmdExecutor` 的 `description` 使用原文，即使插件有自己的消息目录也不查键。`@CmdMapping` 的 `description`（自 v7.10.0 起）则是该消息目录中的键，见[自动生成的帮助](/zh/guide/essentials/cmd-executor#generated-help)。插件自行编写的回复可显式使用 `Messages`。参数解析与补全见[命令执行器](/zh/guide/essentials/cmd-executor)。

外部插件的注解执行器应保留 `manualRegister` 的默认值 `false`。`connect` 跳过设置了 `manualRegister = true` 的执行器，外部插件 API 不提供事后注册这些执行器的方法。自 v7.10.0 起，控制台会在启动完成后列出这类执行器。如果执行器使用自定义 `TypeParser`，自 v7.10.0 起，请在扫描包内把解析器声明为 `@Component`：`connect` 会自动发现它，只有你的插件的命令使用它，插件断开连接时随之释放。参见[自定义类型解析器](/zh/guide/essentials/cmd-executor#自定义类型解析器)。如果你的插件跳过了组件扫描、要与其他插件共用解析器，或使用 v7.9 及更早版本，请在调用 `connect` 前通过 `TypeParserRegistry.getInstance().register(...)` 注册解析器（连接时会编译命令树），并在插件停用时注销它。自定义解析器只能替换 `Duration` 以及 `GameMode` 和 `Material` 以外的枚举类型的内置映射。

自 v7.1.0 起，每条诊断分 `What happened:`、`How to fix:`、`Where to read:` 三行。下表列出首行。

| 情况 | 控制台诊断 |
|---|---|
| 首次事件后才连接，新注册命令根或更改命令树 | `[ULTI-4020] What happened: Command /<label> from <owner> (<executor class>) was registered after start-up and will stay inactive until the next Paper command lifecycle.` |
| 根标签已被另一个 UltiTools 命令占用；自 v7.10.0 起也包括本插件的另一个类 | `[ULTI-4017] What happened: Command /<label> from <owner> (<executor class>) conflicts with <previous owner> (<previous class>); rejected.` |
| 只有别名已被另一个 UltiTools 命令占用（自 v7.10.0 起） | `[ULTI-4017] What happened: Alias /<alias> of /<label> from <owner> (<executor class>) is already used by <holding owner> (<holding class>); the alias was dropped and /<label> still works.` |
| Paper 注册器未返回请求的名称 | `[ULTI-4019] What happened: Command label /<label> from <owner> (<executor class>) was not registered by Paper (label occupied).` |

无效的映射可能导致连接失败。自 v7.1.0 起，注册失败诊断的首行是 `[ULTI-<code>] What happened: Cannot register command for <owner>; every command of <owner> was unregistered: <detail>`，其中 `<owner>` 是插件名，错误码取决于具体原因。格式被拒绝时，`<detail>` 的形式见[被拒绝的格式](/zh/guide/essentials/cmd-executor#被拒绝的格式)。仅命令名称冲突不代表 `connect` 失败。

`/minecraft:reload` 重载数据包并再次触发命令事件，不会断开插件。它还会丢掉运行期间添加的配方，通过 [`RecipeService`](../essentials/items#注册配方) 注册的除外。自 v7.2.0 起，`/ul reload` 重载已连接外部插件的[类型化配置](#typed-configuration)和消息覆盖，但不会重新连接插件或绑定命令。安装或更换 JAR 后应停服重启。不支持 Bukkit `/reload` 或用插件管理器热重载。

## 数据存储与事务

自 v7.0.0 起，`connect` 用该插件自己的类加载器发现本 JAR 中的 `@Table` 实体。如果实体属于你的插件，但放在类路径上的独立库中，可传入 `UltiToolsAPI.connect(this, LibraryEntity.class)`。显式传参只补充 JAR 扫描，不能认领其他插件的实体。用同一个插件实例调用 `UltiToolsAPI.getDataOperator(plugin, Entity.class)`。未注册到该插件的实体会被拒绝，错误码为 `ULTI-3010`（`ENTITY_NOT_OWNED`）。

自 v7.7.0 起，在框架关闭后调用 `UltiToolsAPI.getDataOperator(...)` 或 `UltiToolsAPI.getEventBus()` 会抛出 `IllegalStateException`，消息为 `UltiTools is not running`。禁用你的插件时，应停止使用框架服务的回调。

<<< @/../examples/src/main/java/com/ultikits/docs/external/StatsEntity.java

<<< @/../examples/src/main/java/com/ultikits/docs/external/StatsService.java

在托管服务中通过构造器注入 `JavaPlugin`。进程内测试包使用 MockBukkit 的类加载器，`JavaPlugin.getPlugin(MyExternalPlugin.class)` 在该环境中会抛出异常。

查询使用实体映射的列名。

可在托管服务的方法上使用 `@Transactional`，通过注入的 Bean 调用，不要自行 `new` 服务。框架为外部插件的数据作用域接入事务管理器，适用与模块相同的[代理和事务规则](/zh/guide/advanced/transactions)。

自 v7.1.0 起，外部插件在扫描组件前就已具备数据作用域和 AOP 通知（advice）。即使某个服务因为 `@Configuration` 类注入它而在扫描时就被创建，通过它调用方法时，`@Transactional` 也能按规则回滚，`@ExceptionCatch` 也能返回配置的兜底值。扫描时创建的组件也可以在初始化方法中为插件自己的实体获取数据操作器。

如果这类服务有需要拦截的方法，但服务类是 `final`、`sealed` 或只有私有构造器，`connect` 会失败。让类可以被继承、目标方法可以被覆写，并提供至少一个非私有构造器；如果不需要拦截，就移除相应注解。Kotlin 类和 Lombok `@Value` 类默认都是 `final`。

## 数据与配置文件位置

服主为全服选择[存储后端](/zh/guide/essentials/data-storage#entity-registration)，外部插件不能通过 UltiTools 另选后端。插件的本地文件放在自己的数据目录 `plugins/<插件名>/` 下，不放进 UltiTools 的模块目录。

| 后端或文件 | 位置 |
|---|---|
| SQLite | `plugins/<插件名>/data.db` |
| JSON | `plugins/<插件名>/data/<表名>/`，其中表名取自 `@Table` 的值。 |
| MySQL | 服主配置的共享数据库。UltiTools 直接使用 `@Table` 的值作为表名，不加前缀。请选择不与其他插件或模块冲突的表名。自 v7.10.0 起，MySQL 不可用时 UltiTools 不会启动，除非服主允许[回退到 JSON](/zh/guide/essentials/data-storage#unavailable-backend)，此时数据存放在 JSON 一行所列的位置。 |
| 消息覆盖 | 插件随 JAR 提供[消息目录](#external-plugin-messages)时，覆盖文件放在 `plugins/<插件名>/messages/<语言>.yml`，只写要改动的键。 |
| 插件配置 | [类型化配置](#typed-configuration)与 Bukkit 的 `config.yml` 都位于 `plugins/<插件名>/` 下。由 Bukkit 管理的文件用 `JavaPlugin.getConfig()` 读取，用 `reloadConfig()` 重载；UltiTools 的重载不会调用 `reloadConfig()`。 |

带有随包消息目录的插件连接成功后，UltiTools 会写出 `plugins/<插件名>/messages/reference/en.yml` 这样的参考副本。副本展示随包消息，不会被读作覆盖文件。每次连接成功，UltiTools 都会重写这些副本，并删除 `messages/reference/` 中其他符合命名规则的 `.yml` 文件（扩展名前只包含英文字母、数字、下划线或连字符）。请将覆盖文件直接放在 `messages/` 下，不要放进 `messages/reference/`。连接被拒绝时不写参考副本；断开只撤下内存中的消息目录，不删除文件。

自 v7.5.0 起，如果写入参考副本时抛出运行时异常，UltiTools 会记录警告，不会断开插件连接或撤下消息目录。

## 类型化配置 {#typed-configuration}

自 v7.2.0 起，`UltiToolsAPI.connect(this)` 从插件自己的 JAR 或编译输出目录中发现 `@ConfigEntity` 和 `@ConfigConverterFor` 顶层类，范围为入口类所在包及其子包。按[配置文件](/zh/guide/essentials/config-file)定义实体，再注入托管组件。实体路径相对于插件数据目录 `plugins/<插件名>/`。`{key}` 形式的注释使用插件自己的[消息目录](#external-plugin-messages)解析。自 v7.13.0 起，保存服主文字（可带颜色和占位符）的 [`ConfigText`](/zh/guide/essentials/config-file#config-texts) 设置在这里同样可用。

自 v7.14.1 起，重载时会扫描已注册目录，读入新增的 `.yml` 文件并移除已删除的条目。回复列出已删除和新增但未能读入的文件，控制台列出成功新增的文件。新增文件读入失败时，控制台会注明所属模块或插件和失败原因。修正文件后再次运行 `/ul reload` 即可，无需重启。外部插件没有公开 API 列出目录条目或按路径取得新对象。旧列表和已移除对象的引用不会自动更新。启动时无法读取的文件仍有使用默认值的条目，`isPresentInFile` 返回 `false`。

UltiTools 不为外部插件复制随包 YAML。文件缺失时，框架按实体字段的默认值生成文件。如果需要用随包 YAML 作为模板，在 `connect` 前调用 `saveResource`。配置实体的约束校验失败时，`connect` 抛出 `IllegalStateException`，诊断包含 `ULTI-5004`、文件名和 Java 字段名。

在服务器线程调用 `UltiToolsAPI.disconnect(this)`。框架释放已注册的配置实体，对未保存的改动发出警告，但不会保存这些改动。面板配置编辑器不列出或编辑外部插件的配置文件。

通过注入实体的 `addChangeListener(...)` 注册 `ConfigChangeListener`，即可在重载后处理变化。实体重载成功后调用 `onConfigReload`；重载被拒绝时，该实体的运行值保持不变，不通知它的监听器。自 v7.10.0 起，标注 `@OnConfigChange` 或 `@OnReload` 的 Bean 方法不需要监听器也能响应重载，参阅 [Bean 上的重载钩子](/zh/guide/essentials/config-file#bean-reload-hooks)。

自 v7.14.1 起，一个变更监听器缺类或依赖库不兼容时，框架记录警告并继续调用后续监听器。只有模块支持面板编辑。保存后若模块因依赖链接失败而无法重载，面板会提示文件已保存、重载失败。请服主检查警告中提到的依赖。

`/ul reload` 先重载模块，再重载已连接的外部插件，分别报告两组结果。`/ul reload <名称>` 按名称重载一个已连接的插件，不区分大小写，补全也包含已连接插件。模块与插件同名时，命令优先选择模块；要重载同名的外部插件，可以执行完整重载或调用 `UltiToolsAPI.reload(this)`。

`UltiToolsAPI.reload(JavaPlugin)` 与按名称重载使用相同的步骤。在 `connect` 返回后于服务器线程调用。对已连接插件从其他线程调用时，返回说明拒绝原因的部分重载报告 `ReloadReport`，不改变运行状态；连接完成前或断开后调用则抛出 `IllegalStateException`。重载先读取类型化配置，再应用配置绑定，刷新消息和框架写入的注释，最后检查[条件注册结果是否变化](/zh/guide/advanced/conditional-registration)。如果某个文件重载失败，API 抛出 `ConfigurationException`，该插件剩余的步骤（包括消息刷新）不再执行。完整重载仍会处理其他插件。

自 v7.10.0 起，插件自己的重载命令可以调用 `UltiToolsAPI.reloadAndReply(this, sender)`。它执行 `UltiToolsAPI.reload(this)`，并用 `/ul reload <name>` 的消息回复发送者。重载失败时记录日志并回复，不抛出异常；插件未连接时仍抛出 `IllegalStateException`。

每个文件只由 Bukkit 或配置实体中的一方写入。实体保存时会重读文件；如果 Bukkit 的改动与本次保存冲突，框架会跳过有冲突的键并记录警告，仍会写入其他可以保存的改动。Bukkit 的 `saveConfig()` 会用内存中的副本重写整个文件；如果该副本已过时，就可能覆盖实体写入的值和框架注释。

### 配置绑定的时间与冷却 {#config-bound-timing}

自 v7.2.0 起，已连接的外部插件可以将 `@Scheduled` 的周期或初始延迟，以及 `@CmdCD` 的冷却时间，绑定到插件自己注册的配置实体。定时任务用 `config` 指定实体，并设置 `periodKey`、`delayKey` 或两者；冷却用 `config` 和 `key`。注解规则和值的范围见[绑定到配置项的时间](./scheduled-tasks#绑定到配置项的时间)和[命令冷却](/zh/guide/essentials/cmd-executor#配置项绑定的冷却时间)。自 v7.13.0 起，[`Duration` 设置和 `bareNumber`](/zh/guide/essentials/config-file#durations) 在这里同样可用，也可以用于这些绑定。

`connect` 按与模块相同的规则校验绑定声明和取值范围。最低 `api-version` 检查只适用于模块。绑定声明无效时报告 `ULTI-5000`，绑定值超出范围时报告 `ULTI-5004`；两种情况都会拒绝连接并回滚该连接的注册。自 v7.3.0 起，框架在校验绑定之后才补写缺失的默认值或刷新注释。绑定校验拒绝时，既有配置文件的字节不变，缺失文件也不会创建。修正声明或取值后重新连接。

如果托管组件在 `connect` 执行期间对该插件自身的类型化配置调用 `save()`（例如在 `@PostConstruct` 中调用），变更会并入启动批次，绑定校验通过后才落盘。`connect` 成功返回后，`save()` 仍与以前一样立即写入。

`/ul reload`、`/ul reload <名称>` 和 `UltiToolsAPI.reload(this)` 都会应用有效的改动。任务重新调度时保持原有的触发相位：UltiTools 先取消旧触发器，再通过插件的调度器安排新触发器。新的冷却值只用于后续调用，不会重置已开始的冷却。绑定更新被拒绝时保留原有的时间设置，并报告为部分重载。断开时，框架会退役该连接的调度器，并取消其中绑定到配置的任务。

自 v7.10.0 起，同一次重载也会应用定时任务的 [`enabledKey`](./scheduled-tasks#on-off-setting)，以及命令和由框架发现的监听器上的 [`@EnabledBy`](./conditional-registration#enabled-by)。插件自行向 Bukkit 注册的监听器不受控制。UltiTools 不检查外部插件要求的框架版本，更早的版本会忽略这些设置；使用它们的插件应自行要求 7.10.0 或更高版本。

## 外部插件自己的消息目录 {#external-plugin-messages}

自 v7.0.0 起，在插件自己的 JAR 根目录下的 `messages/` 直接放入至少一份 `messages/<语言>.yml`，例如 `messages/en.yml` 或 `messages/zh-CN.yml`。去掉 `.yml` 后的文件名须是文本引擎认可的语言标识。`messages/config.yml`、子目录中的文件以及 `.yaml` 文件不会启用消息目录。自 v7.1.0 起，入口类所在的编译输出目录也可以按同样的规则提供消息，例如 Maven 的 `target/classes/messages/`。框架不搜索其他类路径根目录。文件格式和接收者语言选择与[模块消息](/zh/guide/essentials/messages)相同。在 `paper-plugin.yml` 中声明 `source-language`，如果没有该文件则用 `plugin.yml`；缺失或无效时用 `en`。自 v7.10.1 起，如果 Paper 接受该描述文件，但其中有空键（`'': value`）或引用自身的锚点，也使用 `en`：连接成功，日志中有一条警告指出插件和错误。在更早的版本中，连接会失败。修正描述文件后，`source-language` 才会生效。

有随包消息目录时，注入的 `Messages` 绑定到插件名规范化后的命名空间。例如，`MyExternalPlugin` 中的 `messages.key("greet.welcome")` 得到 `myexternalplugin:greet.welcome`。命名空间被 UltiTools、已加载模块或另一个外部消息目录占用时，框架拒绝连接；后到的模块也不能接管已有的外部消息目录。没有合规的随包消息目录时，不为插件加载消息目录或创建消息文件所在的目录，Bean 继承框架的 `Messages` 实例，但其命名空间不作保证。要渲染框架消息，应使用显式键，例如 `MessageKey.of("ultitools", "ul.help")`。

命名空间冲突会在组件扫描前被拒绝，不创建插件数据目录。自 v7.13.0 起，用 `/ul list` 查看原因；更早的版本请查看 Paper 控制台中插件启用失败条目的 `Caused by`。例如，插件与已加载模块同名时，原因中包含：

`[ULTI-6001] External plugin 'MatchingProbe' cannot use message namespace 'matchingprobe': it is already used by module 'MatchingProbe'`

准备消息目录时也可能抛出运行时异常，例如路径无效时的 `InvalidPathException`，或读取已签名 JAR 时签名验证失败导致的 `SecurityException`。这些错误不一定带有消息目录专用的 `ULTI-` 错误码。请查看 `connect` 异常的原因，并检查打包后的 JAR 及其路径。

调用 `UltiToolsAPI.reloadMessages(this)` 可单独重读随包文件与覆盖文件，不重载配置。任何线程均可调用，但它会在文本引擎锁内同步读文件。请在 `connect` 成功返回后调用，不要放在 Bean 初始化中。未连接、正在注册或已断开时会抛出 `IllegalStateException`，消息为 `Plugin <name> is not connected to UltiTools`。没有随包消息目录的已连接插件调用此方法不会执行任何操作。无效的覆盖文件会被忽略，控制台记录警告，查找可回退到随包文本。自 v7.2.0 起，`/ul reload` 和 `/ul reload <名称>` 在成功重载目标插件的类型化配置后，也会刷新它的消息覆盖。

不要在连接断开后继续持有插件自己的 `Messages` 视图。视图的生命周期见[外部插件消息](/zh/guide/essentials/messages#external-plugin-messages)。

## 面板与 UltiCloud

外部插件连接后可以[注册面板响应器和观察请求](/zh/guide/advanced/panel-integration#external-plugins)。自 v7.2.0 起，UltiTools 会向 UltiCloud 声明晚注册的响应器，无需执行 `/ul reload`；`JavaPlugin` 也可以[创建玩家链接并处理完成事件](/zh/guide/advanced/panel-integration#external-plugin-player-links)。

## 模块专属功能

| 功能 | 外部插件 |
|---|---|
| 模块生命周期 | 没有 `@UltiToolsModule` 生命周期、`registerSelf()` 或模块的 `onReload()` 钩子。使用 `JavaPlugin` 生命周期。自 v7.10.0 起，Bean 可以使用 `@OnReload`。 |
| 模块引导期 | `connect` 是启用阶段 API，不是 UltiTools 模块提前注册附魔、标签和数据包的入口。外部插件无论使用哪种描述文件，都不会获得 `ModuleBootstrapContext`。 |
| 模块准入与更新 | 模块的 `api-version` 级别和 `/upm` 不适用。将 JAR 作为服务器插件安装。 |

## 命令测试

[UltiTools 外部插件示例仓库](https://github.com/UltiKits/UltiTools-External-Example)演示了 `JavaPlugin` 的连接方式。请选择与框架版本相符的示例版本。

自 v7.1.0 起，实验性测试包支持用 `@UltiToolsTest(externalPlugins = MyPlugin.class)` 在进程内加载普通 `JavaPlugin`。插件在 `onEnable()` 中调用 `UltiToolsAPI.connect(this)` 后，可以向 MockBukkit 分派已注册的注解命令，并检查模拟玩家收到的回复。

以 `test` 作用域添加 `com.ultikits:ultitools-testkit`，并使用主、次版本相同的 UltiTools-API，例如上文的 7.15.2 依赖。7.15 测试包不能与 7.14.x 框架依赖一起使用。注解的完整类名是 `com.ultikits.ultitools.testkit.UltiToolsTest`。在 POM 现有的 `<dependencies>` 元素中添加以下测试依赖：

```xml
<dependency>
    <groupId>com.ultikits</groupId>
    <artifactId>ultitools-testkit</artifactId>
    <version>7.15.2</version>
    <scope>test</scope>
</dependency>
```

测试包要求在 `plugin.yml` 中声明 `depend: [UltiTools]`，或按上文在 `paper-plugin.yml` 中声明必需的服务器依赖（`load: BEFORE` 且允许访问类路径）；不接受 `softdepend`。主类不能是 `final`，须有 public 无参构造函数，并在启用期间完成连接。

自 v7.1.0 起，从编译后的类目录加载插件时，UltiTools 读取随包消息，并在入口类所在包及其子包中发现 `@Table` 实体。入口类在无名包时扫描整个类目录。框架不搜索其他类路径根目录。同一输出目录内的实体若在入口包外，`ULTI-3010` 会指出实体和扫描的包：把实体移至入口包或子包，或者显式传给 `UltiToolsAPI.connect(this, MyEntity.class)`。在 Paper 上仍扫描插件自己的整个 JAR。测试包使用的 MockBukkit 类加载器不支持通过 `JavaPlugin.getPlugin(MyPlugin.class)` 查找插件实例。插件服务可以改为通过构造函数注入 `JavaPlugin` 或插件自己的主类类型。测试示例和依赖配置见[模块与插件测试](./testing)。

不使用测试包，或只测试单个处理方法时，可以直接调用命令处理方法和补全提供方法，也可以通过反射检查注解声明的映射、别名和权限。直接调用会绕过框架分派，不能验证参数绑定或权限检查。

在 Paper 服务器上验证命令和别名实际注册、有权限和无权限的玩家看到预期的命令和补全建议，以及实际命令树能正确分派命令并给出语法错误提示。

如果不使用测试包，而是直接依赖 `org.mockbukkit.mockbukkit:mockbukkit-v26.3:4.123.0`，且在初始化注册表时失败，请检查夹具 `registries/registry_key_class_relation.json`。这个版本缺少 Paper 26.3 需要的 `minecraft:timeline` 和 `minecraft:world_clock` 映射。[UltiTools-Reborn](https://github.com/UltiKits/UltiTools-Reborn) 的对应夹具位于 `src/test/resources/registries/registry_key_class_relation.json`。请放在 `src/test/resources`，不要打入插件 JAR。

自 v7.1.0 起，测试包已包含与其 MockBukkit 和 Paper 版本匹配的注册表映射 `registries/registry_key_class_relation.json`，使用测试包时不必手工复制补丁。如果直接依赖 MockBukkit，请将测试包写在该依赖之前，或移除直接依赖，使用测试包引入的版本。
