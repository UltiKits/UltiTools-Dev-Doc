---
description: "在模拟的服务器上启动真正的 UltiTools 和你的代码，用 JUnit 检查消息、日志、对话框、定时任务和存储。"
---

# 进程内测试

进程内测试在模拟的服务器上启动真正的 UltiTools 和你的代码。依赖和第一个测试见[测试](./testing)。

本页的例子都测同一个模块 `WelcomeModule`。除了[替换服务](#replace-a-service)和[修改配置](#change-a-setting)，外部插件也能用，只是要[从插件取服务](./testing#外部插件进程内测试)，不能注入到测试类。

## 消息 {#messages}

用 `MessageAssertions` 检查玩家收到的下一条消息。它比较文字和样式，所以改了译文不用改测试：

<<< @/../examples/src/test/java/com/example/welcome/MessagesTest.java#message{java}

玩家之前还收到过别的消息时，先用 `player.nextComponentMessage()` 一条条取走。

测试里怎样拿到 `Messages`：

| 你在测什么 | 取法 |
|---|---|
| 一个模块 | 在测试类里注入 `Messages` |
| 同时列出多个模块 | 注入目标模块的某个服务，从那个服务取它的 `Messages` |
| 外部插件 | 从插件的服务取，断言写 `MessageAssertions.forExternalPlugin(plugin, messages)` |

## 日志 <Badge type="info" text="7.10+" /> {#log}

`CapturedLog` 写成测试方法的参数就能拿到：

<<< @/../examples/src/test/java/com/example/welcome/MessagesTest.java#log{java}

- `assertWarning` 找警告，`assertError` 找错误。整行文字要与这条消息相同，模块名前缀会忽略。
- `assertNoWarnings()` 从模块和外部插件开始加载时算起，UltiTools 在加载它们时写的警告也算。更早的启动警告不算。只想检查某个操作，就先调用 `log.clear()`。
- 要查固定文字或异常，用 `log.entries()`。
- 只能看到 `getLogger()` 写的日志。`getSLF4JLogger()`、`getComponentLogger()` 写的和直接发给控制台的都看不到，对它们断言「没有警告」总会通过。

## 时间 {#time}

模拟服务器的时间不会自己走。用 `TestTime` 往前推：

<<< @/../examples/src/test/java/com/example/welcome/TimeTest.java#ticks{java}

`Heartbeat` 里有一个 `@Scheduled(delay = 20, period = 20)` 的方法，每次加一。

| 要测的任务 | 用哪个方法 |
|---|---|
| 服务器线程上的任务 | `advance(Duration)` 或 `advanceTicks(数量)` |
| 先去后台、再回到服务器线程的工作 | `advanceUntil(结果, 最长等待)` <Badge type="info" text="7.10+" /> |
| 到某个 tick 触发的异步任务 | `advanceTicksAndAwait(数量, 完成信号, 最长等待)` |

```java
int count = new TestTime(server).advanceUntil(visits.count(), Duration.ofSeconds(5));
```

- 同一个测试类里，时间接着上一个测试方法往下走。上例先记下 `before` 就是为了这个。要检查启动时注册的任务在第几个 tick 触发，单独写一个只有一个方法的测试类。
- `advanceUntil` 推进多少个 tick 不固定，别的定时任务也可能跟着运行。
- 延迟和周期直接写成数字的异步 `@Scheduled`，在真服务器上按实际时间计时，这里测不出它的频率。把注解传给 `advanceTicksFor` 或 `advanceTicksAndAwait`，遇到这种任务会直接报错，不会误判。

### 时钟 <Badge type="info" text="7.10+" /> {#clock}

代码要读当前时间时，注入 `java.time.Clock`，不要调用 `System.currentTimeMillis()`：

<<< @/../examples/src/test/java/com/example/welcome/Sessions.java{java}

在服务器上它就是系统时钟。在测试里，每推进一个 tick，它走 50 毫秒：

<<< @/../examples/src/test/java/com/example/welcome/TimeTest.java#clock{java}

`System.currentTimeMillis()` 和 `Instant.now()` 不跟着走。注入的 `Cooldowns` 也不跟着走，冷却要等实际时间过去才结束。

## 对话框 <Badge type="info" text="7.15+" /> {#dialogs}

`TestDialogs` 代替玩家看界面、点按钮、填表单：

<<< @/../examples/src/test/java/com/example/welcome/DialogTest.java#dialog{java}

| 方法 | 作用 |
|---|---|
| `current(player)` | 玩家眼前的界面，可读 `title()`、`body()`、`buttons()`、`labels()`、`values()` |
| `click(player, 值)` | 选择一个选项；确认框传 `true` 或 `false`，提示框传 `Ack.ACK` |
| `submit(player, 各字段的值)` | 提交表单，每个字段都要给 |
| `clickName(player, 名字)`、`clickKey(player, 键)` | 点[布局界面](./layout-pages)里的按钮 |
| `clickKey(player, 键, 各字段的值)` | 点表单下方自己加的按钮 |
| `close(player)` | 玩家关掉界面，没有回答 |
| `panelPack(player, false)` <Badge type="info" text="7.16+" /> | 假装玩家没装界面资源包，测普通样式 |

- 换页或重新显示表单后的 300 毫秒内，点击会被忽略，也不报错。先推进时间再操作。
- 翻页按钮的键是 `pages.page.NEXT` 和 `pages.page.PREVIOUS`。一页里有多个翻页器时，给它们各自指定键。
- 布局界面还能检查文字是否看得清：`dialogs.layout(player).orElseThrow().assertTextContrast()` <Badge type="info" text="7.16+" />。文字与背景的对比度低于 3:1 时失败。压在图片上的文字不检查，请在客户端里看。

## 替换服务 {#replace-a-service}

测试不该访问网络时，把那个服务换成假的。只支持模块：

<<< @/../examples/src/test/java/com/example/welcome/WeatherTest.java#replace{java}

方法必须是 `static`，带 `@ConfigureTestBeans`。测试类启动模块之前，它运行一次。

- UltiTools 不会处理你的替身：不注入字段，不应用 `@Transactional`，里面的命令、监听器和定时任务也不会注册。
- 要替换的类型只能对应一个服务。
- 替换 `@Configuration` 类时，替身里的 `@Bean` 方法照样运行，但 `@Autowired` 字段是 `null`。方法要用到它们，就在测试里先准备好。
- `@ConfigEntity` 配置类和 `UiService` 这类由 UltiTools 提供的对象不能替换。改配置用下一节的写法。

## 修改配置 {#change-a-setting}

让模块带着另一份配置启动。只支持模块：

<<< @/../examples/src/test/java/com/example/welcome/SettingsTest.java#override{java}

- `file` 改随模块发布的 YAML 里已有的键。默认值只写在 Java 字段里的键，用 `entity`。
- `value` 按 YAML 读。字符串里有逗号、`#`、`[`，或看起来像数字、`true` 时，在里面再加一层单引号，例如 `"'true'"`。
- 它只影响这个测试类，不会改你的默认配置文件。

## 存储 {#storage}

测试里的数据存在临时的 SQLite 文件里，读写方法与平时一样：

<<< @/../examples/src/test/java/com/example/welcome/StorageTest.java#data{java}

- 同一个测试类的方法共用数据。每个方法用不同的 ID，互相就不影响。换一个测试类，数据是空的。
- 外部插件用 `UltiToolsAPI.getDataOperator(plugin, 实体类)`。
- 这里只验证 SQLite。MySQL 和 JSON 的行为要在配置了它们的服务器上测。

### 存储失败 <Badge type="info" text="7.10+" /> {#storage-failures}

数据库写不进去时，玩家的钱和物品还在吗？让下一次写入失败，就能测出来：

<<< @/../examples/src/test/java/com/example/welcome/StorageTest.java#fault{java}

先选写入：`insert()`、`update()`、`delete()` 或 `commit()`。再选怎样失败：

| 方法 | 数据存进去了吗 |
|---|---|
| `failWith(异常)` | 没有 |
| `applyThenFailWith(异常)` | 存进去了，但调用仍然报错 |

- `commit()` 让下一个写过这张表的事务在提交时失败。要在事务开始之前指定。
- `StorageFaults.connectionLost()` 模拟数据库断线，没提交的事务全部丢失。磁盘写满等其他情况，传你自己的 `SQLException`。
- 一次调用只失败一次。到测试结束还没用上，测试会失败，说明你要测的那次写入根本没发生。
- 只有通过 `DataOperator` 的写入会失败，读取和 JSON 存储不会。

## 按更旧的 Paper API 编译 <Badge type="info" text="7.19+" /> {#older-paper-api}

模拟的服务器总是支持的最新 Minecraft 版本。你[按更旧的 Paper API 编译](./minecraft-versions)时，例如 1.21.8，测试会以 `ULTI-TEST-INPROC-003` 失败，原因是 `IncompatiblePaperVersionException`，或缺少某个 Paper 的类或字段。编译仍然用旧版本，只给测试换上最新版：

::: code-group

```xml [pom.xml]
<plugin>
  <groupId>org.apache.maven.plugins</groupId>
  <artifactId>maven-surefire-plugin</artifactId>
  <version>3.6.1</version>
  <configuration>
    <failIfNoTests>true</failIfNoTests>
    <classpathDependencyExcludes>
      <classpathDependencyExclude>io.papermc.paper:paper-api</classpathDependencyExclude>
      <classpathDependencyExclude>net.kyori:*</classpathDependencyExclude>
    </classpathDependencyExcludes>
    <additionalClasspathDependencies>
      <additionalClasspathDependency>
        <groupId>io.papermc.paper</groupId>
        <artifactId>paper-api</artifactId>
        <version>26.3.build.258-stable</version>
      </additionalClasspathDependency>
    </additionalClasspathDependencies>
  </configuration>
</plugin>
```

```kotlin [build.gradle.kts]
dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.8-R0.1-SNAPSHOT")
    testImplementation("io.papermc.paper:paper-api:26.3.build.258-stable")
}

tasks.compileJava {
    options.release = 21
}
```

:::

- Maven 需要 Surefire 3.2 或更新。更旧的版本会忽略第二个列表，在没有 Paper 的情况下运行。
- Gradle 要保留[项目依赖](./testing#项目依赖)里的 `setResourcesDir`。
- 这些测试说明代码在最新版本上能用，不能说明旧版本。旧版本要在[那个版本的服务器](./testing-real-server#server-version)上测。

## 与真服务器的差异 {#differences}

进程内测试通过，不代表打好的 JAR 能在 Paper 上加载。发布前再跑一次[真服务器测试](./testing-real-server)。下面这些也与真服务器不同：

| 内容 | 进程内测试里 |
|---|---|
| 依赖的模块 | 只能用编译后的类目录，不能用 JAR |
| `@Table` 实体 | 只在扫描包里找。模块打成 JAR 后会找整个 JAR。实体在别处时，写进 `@UltiToolsModule(additionalEntities = …)`，或在 `connect` 时列出 |
| 引导期内容 | 声明了它的模块，整个测试类会被跳过，`failOnSkip` 对此不起作用 |
| 外部插件的 `bootstrapper`、`loader` | 不运行 |
| 启动期间执行命令 | 不要这样做，之后注册的命令会不可用 |
| UltiCloud、更新检查、bStats | 不联网，都不运行 |
| 踢出玩家 | 不触发 `PlayerQuitEvent`。让他回来用 `server.addPlayer(player)` |

::: warning 玩家退出时不要靠 isOnline() 决定给不给物品
玩家退出会让他的任务提前结束。在这种任务的回调里，测试中 `player.isOnline()` 是 `false`，真服务器上却是 `true`，而玩家数据已经保存完了。这时给的物品会丢失，应当记下来等他回来再给。
:::

### 多个类目录 {#extra-class-directories}

少数工程把几个类目录打进同一个模块 JAR。测试默认只看主类所在的目录，其他目录要声明，每个目录写一个里面的类：

```java
@UltiToolsTest(value = MyModule.class, additionalModuleCodeSources =
        @UltiToolsTest.ModuleCodeSource(module = MyModule.class, marker = ClassInTheOtherDirectory.class))
```
