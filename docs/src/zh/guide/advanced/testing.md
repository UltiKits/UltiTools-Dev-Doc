# 模块与插件测试

自 v7.1.0 起，`com.ultikits:ultitools-testkit` 提供两种不需要 Minecraft 客户端的测试方式。在 MockBukkit 上，可以在测试 JVM 内用真实框架执行代码；在无客户端的 Paper 上，可以检查打包后的 JAR 在服务器中注册了什么。两者都不能验证玩家在真实客户端看到的效果。测试包是可选的实验性工具，没有承诺的转正时间。你可以使用其他工具，也可以不使用测试包。

| 能力 | UltiTools 模块 | 普通 `JavaPlugin` |
| --- | --- | --- |
| 进程内启动与注解命令 | 在 `value` 中列出模块入口类 | 在 `externalPlugins` 中列出插件入口类，由插件自行连接 |
| 向测试字段注入 Bean | 可以，来自列出的模块 | 不可以，扩展只查询模块容器 |
| 比较聊天消息、推进 tick | 可以 | 可以，使用已连接插件自己的消息目录 |
| 核对语言文件是否一致（v7.10.0+） | 可以 | 可以 |
| 注入前替换 Bean | 可以，限指定模块 | 不可以，`BeanOverrides.replace` 的目标是 `UltiToolsPlugin` 类 |
| 覆盖启动配置 | 可以，限指定模块 | 不可以，`ConfigOverride.module` 选择 `UltiToolsPlugin`，不选择插件数据目录 |
| 断言日志（v7.10.0+） | 可以 | 可以，包括 `JavaPlugin.getLogger()` |
| 测试 SQLite 存储 | `module.getDataOperator(…)` | 连接后用 `UltiToolsAPI.getDataOperator(plugin, …)` |
| 不启动 UltiTools，用替身测试单个类（v7.10.0+） | 可以 | 可以 |
| 在 Paper 上检查打包的 JAR、安装依赖 | `MODULE`（默认） | `EXTERNAL_PLUGIN` |
| 在测试中重启 Paper 服务器或让它崩溃（v7.14.0+） | 可以 | 可以 |

## 项目依赖

使用 JDK 25，分别指定框架和测试包版本。X.Y.n 测试包支持同一 X.Y 线上不低于 X.Y.0 的框架。框架某个补丁版没有同号测试包时，选用该 X.Y 线上最新的测试包。测试包以 `provided` 作用域声明框架，不替项目选择运行时版本。

```xml
  <properties>
    <maven.compiler.release>25</maven.compiler.release>
    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
    <ultitools.version>7.16.0</ultitools.version>
    <ultitools.testkit.version>7.16.0</ultitools.testkit.version>
  </properties>

  <repositories>
    <repository>
      <id>papermc</id>
      <url>https://repo.papermc.io/repository/maven-public/</url>
      <snapshots><enabled>false</enabled></snapshots>
    </repository>
  </repositories>

  <dependencies>
    <dependency>
      <groupId>com.ultikits</groupId>
      <artifactId>UltiTools-API</artifactId>
      <version>${ultitools.version}</version>
      <scope>provided</scope>
    </dependency>
    <dependency>
      <groupId>io.papermc.paper</groupId>
      <artifactId>paper-api</artifactId>
      <version>26.3.build.258-stable</version>
      <scope>provided</scope>
    </dependency>
    <dependency>
      <groupId>com.ultikits</groupId>
      <artifactId>ultitools-testkit</artifactId>
      <version>${ultitools.testkit.version}</version>
      <scope>test</scope>
    </dependency>
    <dependency>
      <groupId>org.junit.jupiter</groupId>
      <artifactId>junit-jupiter</artifactId>
      <version>6.1.3</version>
      <scope>test</scope>
    </dependency>
    <dependency>
      <groupId>org.junit.platform</groupId>
      <artifactId>junit-platform-launcher</artifactId>
      <version>6.1.3</version>
      <scope>test</scope>
    </dependency>
  </dependencies>

  <build>
    <plugins>
      <plugin>
        <groupId>org.apache.maven.plugins</groupId>
        <artifactId>maven-compiler-plugin</artifactId>
        <version>3.16.0</version>
      </plugin>
      <plugin>
        <groupId>org.apache.maven.plugins</groupId>
        <artifactId>maven-surefire-plugin</artifactId>
        <version>3.6.1</version>
        <configuration>
          <failIfNoTests>true</failIfNoTests>
        </configuration>
      </plugin>
    </plugins>
  </build>
```

把这些配置合并到现有 POM，固定编译插件和 Surefire 的版本，不要依赖 Maven 的默认值。较旧的 Surefire（如 2.12.4）不运行 Jupiter 测试。设置 `failIfNoTests` 后，没有测试运行时构建会失败。

框架和测试包均来自 Maven Central。显式声明 Paper API，测试包不会传递该依赖。Gradle 项目在 `compileOnly` 和 `testImplementation` 中添加同一 Paper API 坐标。Maven 项目若直接依赖 MockBukkit，将测试包写在它之前，使测试包的注册表映射优先；也可以移除直接依赖。缺少 Paper 时，带 `ServerMock` 参数的测试可能无法编译，或在 Jupiter 发现测试时先报 `NoClassDefFoundError: org/bukkit/Server`，扩展来不及报告 `ULTI-TEST-INPROC-018`。两种情况都通过补全依赖解决。

测试包还会带上 UltiTools 在进程内运行所需的库，包括 SQLite 驱动和 `commons-dbutils`。它不带 Vault API：该库只发布在 JitPack 上，若作为传递依赖，没有配置该仓库的项目都会构建失败。UltiTools 本身在测试中不需要它，`EconomyUtils` 会报告经济服务不可用。如果你的代码或测试用到 Vault 的类，请以 `provided` 范围声明 `com.github.MilkBowl:VaultAPI:1.7.1`，并添加仓库 `https://jitpack.io`。

面向 7.1.0 及以上版本时，CLI 4.1.0 及以上版本可以为两类项目[生成测试](./ultikits-cli#scaffold-tests)；7.0.x 项目不包含这些测试。模块使用 `ultikits create`，外部插件使用 `ultikits create my-plugin --template external-plugin`。含实际命令和资源的模块可参考框架的[示范模块](https://github.com/UltiKits/UltiTools-Reborn/tree/v7.1.0/examples/demo-module)。

## 模块进程内测试

把生产类和资源放在同一个编译输出目录（通常是 `target/classes`），根目录要有 `plugin.yml`。自 v7.5.0 起，模块描述符和随包 YAML 默认值也可放在单独的资源目录中，例如 Gradle 的默认布局。将两个目录都加入测试类路径，并且只在一份目录中的 `plugin.yml` 里用 `main:` 声明模块入口类的全限定名。配置覆盖从该描述符所在的目录读取默认值。`messages/` 仍要放在编译类旁。测试类可与模块放在同一个 Java 包，编译后仍位于 `target/test-classes`。用 `mvn test` 运行 Jupiter 测试。

```java
package org.example.welcome;

import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@UltiToolsTest(WelcomeModule.class)
class WelcomeCommandTest {
    @Autowired
    private GreetingService greetings;

    @Test
    void dispatchesTheModuleCommandAndChecksItsReply(ServerMock server) {
        assertEquals("Hello, traveler!", greetings.greeting());

        var player = server.addPlayer("Alex");
        while (player.nextComponentMessage() != null) {
            // Discard messages sent before the command.
        }
        assertTrue(player.performCommand("demowelcome greet"));
        var reply = player.nextComponentMessage();
        assertNotNull(reply);
        assertEquals("Hello, traveler!", PlainTextComponentSerializer.plainText().serialize(reply));
    }
}
```

每个带注解的测试类有一台 MockBukkit 服务器和独立的临时根目录。让扩展启动和关闭服务器。关闭时会尝试清理临时文件，但不保证删除成功。自 v7.5.0 起，无法确认已删除时，警告 `ULTI-TEST-INPROC-008` 会指出临时根目录，不会因此让测试失败。`ServerMock` 可作为测试方法或生命周期方法的参数，不能作为构造函数参数。模块按依赖顺序列出。必需模块只有依赖 JAR 时，改用真服务器测试，并通过 `alsoInstall` 安装。

不要在测试中注册模块，也不要在模块启动期间执行命令。MockBukkit 只在第一次分派命令时触发一次 Paper 命令注册事件。引导钩子可以执行，但实际声明了引导期内容的模块需要在真 Paper 上测试，其进程内测试类会中止。

## 外部插件进程内测试

保留普通 `JavaPlugin` 入口。主类不能是 `final`，须有 public 无参构造函数。把测试类放在测试源码目录。本例的测试类与入口类同包是为了访问包内可见成员，测试包没有这项要求。编译后的类旁边须有匹配的 `plugin.yml`，声明 `depend: [UltiTools]`；也可使用 `paper-plugin.yml`，声明必需的 UltiTools 服务器依赖、`load: BEFORE` 和类路径访问。Gradle 默认将资源单独输出，请把描述符和 `messages/` 输出到编译后的类所在的目录。测试包依次启用 UltiTools、列出的模块和外部插件。插件自己在 `onEnable()` 中调用 `UltiToolsAPI.connect(this)`，在 `onDisable()` 中调用 `UltiToolsAPI.disconnect(this)`。

测试包不直接提供外部插件的 Bean。本例的服务在构造时把自己交给插件，测试在插件启用后通过插件读取该服务。测试还需要一个处理 `/welcomeguide hello` 并回复 `Hello from WelcomePlugin!` 的命令。

```java
package example.guide.welcome;

import com.ultikits.ultitools.api.UltiToolsAPI;
import org.bukkit.plugin.java.JavaPlugin;

public class WelcomePlugin extends JavaPlugin {
    private WelcomeService welcomeService;

    public WelcomePlugin() {}

    @Override
    public void onEnable() {
        UltiToolsAPI.connect(this);
    }

    @Override
    public void onDisable() {
        UltiToolsAPI.disconnect(this);
    }

    void setWelcomeService(WelcomeService welcomeService) {
        this.welcomeService = welcomeService;
    }

    WelcomeService welcomeService() {
        return welcomeService;
    }
}
```

```java
package example.guide.welcome;

import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.text.Messages;
import org.bukkit.plugin.java.JavaPlugin;

@Service
public class WelcomeService {
    final JavaPlugin owner;
    final WelcomePlugin main;

    @Autowired
    Messages messages;

    // ...

    public WelcomeService(JavaPlugin owner, WelcomePlugin main) {
        this.owner = owner;
        this.main = main;
        main.setWelcomeService(this);
    }

    // ...
}
```

```java
package example.guide.welcome;

import com.ultikits.ultitools.testkit.UltiToolsTest;
import net.kyori.adventure.text.Component;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;

import static com.ultikits.ultitools.testkit.UltiToolsTestAssertions.assertExternalPluginConnected;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

@UltiToolsTest(externalPlugins = WelcomePlugin.class)
class WelcomeCommandTest {
    @Test
    void connectedPluginRunsItsAnnotatedCommand(ServerMock server) {
        var plugin = (WelcomePlugin) server.getPluginManager().getPlugin("WelcomePlugin");
        assertExternalPluginConnected(plugin);

        var player = server.addPlayer();
        assertTrue(player.performCommand("welcomeguide hello"));
        assertEquals(Component.text("Hello from WelcomePlugin!"), player.nextComponentMessage());
    }

    @Test
    void injectsTheSamePluginAsJavaPluginAndAsTheMainClass(ServerMock server) {
        var plugin = (WelcomePlugin) server.getPluginManager().getPlugin("WelcomePlugin");
        assertExternalPluginConnected(plugin);
        var service = plugin.welcomeService();
        assertNotNull(service);
        assertSame(plugin, service.owner);
        assertSame(plugin, service.main);
        assertThrows(IllegalArgumentException.class, () -> JavaPlugin.getPlugin(WelcomePlugin.class));
    }
}
```

连接断言检查插件实例；另行分派插件自己的命令，才会检查注册和回复。测试类的字段不能注入外部插件的 Bean。插件组件可以通过构造函数注入 `JavaPlugin` 或自己的主类类型。随包消息的位置和 `@Table` 实体的扫描范围见[外部插件 API](./external-plugin-api#命令测试)。

## 消息与定时任务

`MessageAssertions` 用同一玩家、语言和参数渲染预期消息，与收到的下一条聊天组件比较，包含样式。它检查渲染结果，不检查发送者用了哪个键。只列出一个模块时，测试可以注入 `Messages`。列出多个模块时，每个模块都有自己的 `Messages`，注入该类型的测试字段会报 `ULTI-TEST-INPROC-006`。改为注入目标模块的具体服务类，再从该服务取得 `Messages`。外部插件则把 `Messages` 注入扫描到的服务，再像上面的 `WelcomeService` 那样通过插件提供该服务。测试在插件启用后读取服务，把其中的 `Messages` 传给 `MessageAssertions.forExternalPlugin`。按语言回退后若仍只渲染出带命名空间的键，断言以 `ULTI-TEST-INPROC-014` 失败，不消耗收件箱里的消息。

模块测试先注入 `Messages`，清空玩家之前收到的消息，再执行 `demowelcome greet`。下面的 `assertMessage` 只检查下一条消息。

```java
// ...
        new MessageAssertions(messages).assertMessage(player, messages.key("welcome.greeting"),
                Arg.string("greeting", "Hello, traveler!"));
// ...
```

```java
// ...
        var plugin = (WelcomePlugin) server.getPluginManager().getPlugin("WelcomePlugin");
        assertExternalPluginConnected(plugin);
        var messages = plugin.welcomeService().messages;
        var key = messages.key("welcome.greeting");
        var player = server.addPlayer();
        player.setLocale(Locale.ENGLISH);

        assertEquals(Component.text("Welcome from the bundled catalogue!", NamedTextColor.GREEN),
                messages.render(key, Locale.ENGLISH));
        assertTrue(player.performCommand("welcomeguide greet"));
        MessageAssertions.forExternalPlugin(plugin, messages).assertMessage(player, key);
// ...
```

外部插件的 `/welcomeguide greet` 子命令发送 `welcome.greeting`，英文消息定义在插件的 `messages/en.yml` 中。

自 v7.10.0 起，测试方法和生命周期方法还可以像 `ServerMock` 那样声明一个 `CapturedLog` 参数，用来检查写了哪些日志。下例中 `messages` 是被测模块或外部插件的 `Messages`，被测操作会把 `kit.unknown` 记为警告：

```java
@Test
void warnsAboutAnUnknownKit(CapturedLog log) {
    log.clear();
    kits.give(player, "missing");
    log.assertWarning(messages.key("kit.unknown"), Arg.string("kit", "missing"));
}
```

`assertWarning` 和 `assertError` 分别查找 WARNING 和 SEVERE 级别的日志，内容须等于按服务器语言渲染、去掉样式后的消息。模块日志自带的 `[名称] ` 前缀会被忽略，多出其他文字则不匹配。键没有译文时以 `ULTI-TEST-INPROC-014` 失败。`assertNoWarnings()` 检查当前能看到的全部日志，包括框架自己写的。自 v7.14.1 起，如果新增的启动警告导致断言失败，请先处理警告指出的问题。要检查固定文字或附带的异常，读取 `log.entries()`。

每个测试方法能看到两部分日志：本测试类的模块和插件启动期间写的，以及本方法的准备阶段开始之后写的。调用 `clear()` 可以排除此前的日志。这里只收集 `java.util.logging`，模块和 `JavaPlugin` 的 `getLogger()` 都在其中；SLF4J 的输出和发给控制台的消息不在其中。

下一个模块测试中的 `heartbeat` 是注入的 `WelcomeHeartbeat` 服务。它的 `markReady` 方法标有 `@Scheduled(delay = 2)`，每次执行都会增加 `runs()` 返回的次数。这个测试类只有一个测试方法。

```java
// ...
        var time = new TestTime(server);
        var schedule = WelcomeHeartbeat.class.getMethod("markReady").getAnnotation(Scheduled.class);
        time.advanceTicksFor(1, schedule);
        assertEquals(0, heartbeat.runs());
        time.advanceTicksFor(1, schedule);
        assertEquals(1, heartbeat.runs());
// ...
```

两类项目都可以用 `TestTime.advanceTicks` 在服务器线程推进模拟调度器；`advance(Duration)` 只接受 50 毫秒的非负整数倍，两者都不改变系统时钟；需要随 tick 前进的时钟，见[时钟](#clock)。测试同步注解任务用 `advanceTicksFor`；测试由 tick 触发的异步工作用带注解参数的 `advanceTicksAndAwait`，每次传入新的完成信号。异步配置绑定任务需要推进到触发 tick 后再多一个 tick，让 MockBukkit 分派任务体。被测工作完成后再发出信号，等待期间不会额外推进 tick。带注解参数的两个方法遇到使用字面量的异步计划时会在推进前报 `ULTI-TEST-INPROC-013`。不带注解的方法不校验计划，也不能证明 Paper 上按实际时间执行的频率。

自 v7.7.0 起，`advanceTicksAndAwait` 超时时，断言会附带框架在本次调用期间记录的异步 `@Scheduled` 异常。这些异常说明等待期间还发生了什么，但不能据此判断本应由哪个任务发出完成信号。

如果观察到这类异常，`AssertionError` 的直接原因是第一个任务异常，`TimeoutException` 则作为被抑制的异常附在其中。否则，直接原因是 `TimeoutException`。

自 v7.10.0 起，如果被测工作先转到后台、再回到服务器线程，用 `advanceUntil`；这类工作只推进一次 tick 往往太早。它交替执行「推进一个 tick」和「短暂等待」，在传入的 `CompletionStage` 完成后停止，并返回其结果：

```java
Profile profile = new TestTime(server).advanceUntil(profiles.load(id), Duration.ofSeconds(5));
```

传入时已经完成的，不再推进 tick。失败、被取消或超时都会让测试失败。推进多少个 tick 取决于后台工作用时，而且比真实服务器上快，因此其他定时任务也可能执行。要断言准确的 tick，仍用 `advanceTicks`。

时钟和已注册任务的进度在同一测试类的方法之间延续。测试中新建的任务应以注册时的 tick 为起点。如果要验证启动时注册的任务在哪一个 tick 触发，把这条断言放进只有一个测试方法的独立测试类。

### 时钟 {#clock}

自 v7.10.0 起，框架提供 `java.time.Clock`，模块和已连接外部插件的托管 Bean 都可以注入。在服务器上它是系统时钟。在进程内测试中，它从服务器启动时的系统时间开始，每个 tick 前进 50 毫秒，因此 `TestTime` 会推进代码读到的时间：

```java
@UltiToolsTest(WelcomeModule.class)
class SessionExpiryTest {
    @Autowired
    private Clock clock;
    @Autowired
    private SessionService sessions; // receives the same Clock through its constructor

    @Test
    void expiresAfterFiveMinutes(ServerMock server) {
        var session = sessions.open();
        new TestTime(server).advance(Duration.ofMinutes(5));
        assertTrue(session.isExpiredAt(clock.instant()));
    }
}
```

如果模块或插件声明了自己的 `Clock` Bean，注入的就是它，`TestTime` 不会推进它。直接调用 `System.currentTimeMillis()` 或不带时钟的 `Instant.now()` 也不受影响。`BeanOverrides` 只能替换模块自己声明的 Bean，不能替换框架的 `Clock`。测试需要固定时刻时，请声明自己的 `Clock` Bean。

测试字段通过列出的模块取得 `Clock`。列出多个模块时，字段得到其中某个模块自己声明的 `Clock`；都没有声明时得到框架的。如果两个模块声明了不同的 `Clock`，该字段报 `ULTI-TEST-INPROC-006`，请改为注入目标模块的服务。只列出外部插件的测试类，请通过插件实例读取时间。

## 对话框测试

自 v7.15.0 起，模块和外部插件的进程内测试都可以在 `@UltiToolsTest` 测试方法中接收实验性的 `TestDialogs`，后续版本可能调整。框架和测试包都请使用 7.15.0 或更高版本，且主版本和次版本一致。以下示例与 `WelcomeModule` 放在同一个包中。

`current(player)` 返回服务器当前显示的内容，包括等待页面。用 `title()`、`body()`、`buttons()`、`labels()` 和 `values()` 读取标题、正文、按钮、字段标签和输入值。`click` 接受选项的值、确认的布尔值或 `Ack.ACK`。`submit` 按字段键提供全部值，`close` 模拟玩家取消。测试包无法验证客户端的实际外观。

自 7.16.0 起，在绘制前调用 `dialogs.panelPack(player, false)` 可测试普通布局，默认值为 true。`dialogs.panelPack(false)` 对所有玩家生效并清除单独设置。在「是」排在前面的独立确认窗中，用 `dialogs.click(player, false)` 模拟 Esc。「否」在前或在页面内时，请用 `dialogs.close(player)`。空列表可用 `close` 或 `clickName`。

用 `clickKey` 操作 `Controls.pages` 时，自动键名 `pages.Page.NEXT` 和 `pages.页.NEXT` 统一改为 `pages.page.NEXT`，上一页用 `pages.page.PREVIOUS`。显式指定的键名不变。同页多个翻页器应分别指定不同的键。步进器和数量条仍使用显示名。

实验性的 `TestLayout.assertTextContrast()` 沿每段绘制文字的中线取样，与底层填充色、渐变或实心圆比较，未覆盖处使用主题背景色，报告低于 3:1 的对比度。被图片或不支持的图形遮挡的采样点会跳过。原版控件、边框、圆角和客户端效果不在检查范围内。请在客户端检查跳过的区域。

```java
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.time.TestTime;
import com.ultikits.ultitools.testkit.ui.TestDialogs;
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.*;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;
import static org.junit.jupiter.api.Assertions.*;

@UltiToolsTest(WelcomeModule.class)
class OrderTest {
    @Autowired private UiService ui;

    @Test void retry(ServerMock server, TestDialogs dialogs) {
        var time = new TestTime(server);
        var player = server.addPlayer();
        var choice = Choice.<Integer>builder(Text.plain("Menu"))
            .option(7, Text.plain("Order")).build();
        var menu = ui.show(player, choice);
        time.advanceTicks(4);
        assertEquals("Menu", dialogs.current(player).orElseThrow().title());
        dialogs.click(player, 7);
        time.advanceTicks(4);
        assertEquals(new UiResult.Completed<>(7), menu.result().toCompletableFuture().getNow(null));

        var name = TextInput.builder("name", Text.plain("Name")).build();
        var form = Form.builder(Text.plain("Order")).input(name)
            .required(name, Text.plain("Missing")).build();
        var session = ui.show(player, form);
        time.advanceTicks(4);
        dialogs.submit(player, Map.of("name", ""));
        time.advanceTicks(4);
        var retry = dialogs.current(player).orElseThrow();
        assertEquals("Missing", retry.body().getFirst());
        assertEquals("", retry.values().get("name"));
        time.advance(Duration.ofSeconds(1));
        dialogs.submit(player, Map.of("name", "Alex"));
        time.advanceTicks(4);
        assertEquals("Alex", session.result().toCompletableFuture().getNow(null).value().get(name));

        var next = ui.show(player, choice);
        time.advanceTicks(4);
        dialogs.close(player);
        time.advanceTicks(4);
        assertEquals(new UiResult.Closed<>(CloseReason.PLAYER),
                     next.result().toCompletableFuture().getNow(null));
    }
}
```

换页后，除符合[连续点击条件](./layout-pages#page-clicks)的动作外，前 300 毫秒内的回答无效。校验失败后重新显示表单时，前 300 毫秒内的提交无效。用 `TestTime.advance` 模拟阅读时间，测试超时时用 `advanceTicks`，模拟死亡时用 `player.setHealth(0)`。检查 `result()` 和 `closeCause()` 确认会话如何结束。

## 语言文件核对

自 v7.10.0 起，`CatalogueAssertions` 可以核对模块或外部插件随包的各个 `messages/<locale>.yml` 是否一致。它不启动服务器，在普通的 JUnit 测试里调用即可，不需要 `@UltiToolsTest`：

```java
// ...
        CatalogueAssertions.of(MyModule.class).requireLocales("en", "zh")
                .sameKeysInEveryLocale().sameArgumentsInEveryLocale().everyValueParses();
// ...
```

参数传模块主类，或外部插件的 `JavaPlugin` 主类。类与资源不在同一目录时，读取 `main` 为该类的 `plugin.yml`（外部插件也可以是 `paper-plugin.yml`）旁边的语言文件。工程没有任何消息，或者 UltiTools 加载某个文件时会记录警告（例如 YAML 格式错误，或只有 `zh_TW.yml` 而没有 `zh.yml`），`of` 就会失败。每项检查一次列出发现的全部问题。

| 检查 | 失败条件 |
| --- | --- |
| `requireLocales` | 缺少指定的某个语言文件。其他检查只比较已有的文件，只有一个文件时，键和参数的检查总会通过 |
| `sameKeysInEveryLocale` | 某种语言缺少某个键。地区文件可以省略其基础语言已定义的键 |
| `sameArgumentsInEveryLocale` | 同一条消息在两个文件中使用的参数名不同，包括悬停文本和 `choice` 格式各分支中的参数。格式可以不同 |
| `everyValueParses` | 文本含有 `§a` 这类旧式代码，内置标签的值无效（例如 `<color:nope>`），或参数格式既不适用于数字，也不适用于日期时间 |

在框架会替换参数的位置，MiniMessage 不认识的标签按参数处理，因此这些位置的字面文本要转义为 `\<name>`。`click` 和 `insert` 标签内的命令、文本或网址不同：框架不替换其中的参数，核对也会忽略它们。因此直接写 `<click:suggest_command:'/msg <player> '>`，不要加反斜杠，否则玩家会看到反斜杠。参数与可单独使用的内置标签同名时（例如 `<gold>`、`<newline>`），无法与该标签区分，不参与比较。MiniMessage 接受未闭合的标签，因此不报告这种情况。核对不读取源代码，代码用到但所有文件都未定义的键不会报告。

## 模块 Bean 替换

```java
package org.example.welcome;

import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.beans.BeanOverrides;
import com.ultikits.ultitools.testkit.beans.ConfigureTestBeans;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@UltiToolsTest(WelcomeModule.class)
class GreetingReplacementTest {
    @ConfigureTestBeans
    static void replaceGreetingService(BeanOverrides beans) {
        beans.replace(WelcomeModule.class, GreetingService.class, () -> "Hello from the stand-in!");
    }

    @Test
    void theProductionCommandUsesTheReplacement(ServerMock server) {
        var player = server.addPlayer("Alex");
        while (player.nextComponentMessage() != null) {
            // Discard messages sent before the command.
        }
        assertTrue(player.performCommand("demowelcome greet"));
        var reply = player.nextComponentMessage();
        assertNotNull(reply);
        assertEquals("Hello from the stand-in!", PlainTextComponentSerializer.plainText().serialize(reply));
    }
}
```

在带注解的测试类中声明静态 `@ConfigureTestBeans` 方法，每个类在模块正常注入前调用一次。`BeanOverrides` 只在该方法中使用；嵌套测试共用已有配置。替身由测试负责：框架不向它注入依赖，不代理它，不调用生命周期方法，也不把它注册为命令、监听器或定时任务。其他模块保留自己的绑定。替换只针对列出的模块，不适用于外部插件或真服务器。

如果替身取代的是 `@Configuration` 实例，其 `@Bean` 方法仍会执行，单独替换的工厂方法除外。请在测试中准备这些方法所需的状态；框架不会先向替身注入字段或调用其生命周期方法。

要替换的类型必须能唯一匹配一个扫描组件或 Bean 工厂。已由框架或配置注册的类型（如配置实体和 `UiService`）不能替换。要覆盖配置实体的值，使用 `@ConfigOverride`。原组件以多个类型注册时，替换其中一个类型也会移除其他类型对原组件的绑定，不能依赖替身没有实现的类型。选择依据是原始 `Class`，无法区分仅泛型参数不同的两个 Bean。`ULTI-TEST-INPROC-019` 至 `022` 分别对应缺失或有歧义的定义、重复请求、无效替身和未列出的模块。

## 模块配置覆盖

```java
package org.example.welcome;

import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.config.ConfigOverride;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

@UltiToolsTest(value = WelcomeModule.class, config = {
    @ConfigOverride(module = WelcomeModule.class, file = "config/welcome.yml",
                    key = "salutation", value = "'Hello, friend'"),
    @ConfigOverride(module = WelcomeModule.class, entity = WelcomeSettings.class,
                    key = "recipient", value = "Casey")
})
class WelcomeConfigTest {
    @Autowired
    private WelcomeModule module;

    @Test
    void bindsTheQuotedYamlStringIncludingItsComma() {
        assertEquals("Hello, friend", module.getConfig(WelcomeSettings.class).salutation());
    }

    @Test
    void overridesASettingWhoseDefaultIsOnlyInJava() {
        assertEquals("Casey", module.getConfig(WelcomeSettings.class).recipient());
    }
}
```

`file` 选择随包 YAML 中已有的键；`entity` 选择用 `@ConfigEntry` 声明的字段，包括只有 Java 字段初始值的键。后者检查字段类型，写入 `@ConfigEntity` 指定的路径，而不是模块手动注册的其他路径。`value` 接受一个 YAML 流式值。未加 YAML 引号的逗号可能分隔出多个值，花括号可能表示映射。如上例 `"'Hello, friend'"`，在 Java 字符串内保留 YAML 引号即可保留逗号。字符串看起来像数字或布尔值，或含有 `[`、`]`、`#`、冒号加空格时，也要加 YAML 引号。例如，`"'Use #1'"` 保留井号，`"'true'"` 读作字符串。

测试包在指定模块加载前创建新的 YAML，启动条件也能读到覆盖值。它不覆盖随包默认配置、已有配置文件、外部插件配置或真服务器设置，也不改变更早执行的引导钩子。自 v7.5.0 起，读取随包默认值不再清理资源旁的临时文件或备份。`ULTI-TEST-INPROC-015` 至 `017` 分别与键或目标、值和文件准备有关。指定未列入测试的模块时，配置覆盖报告 `015`，Bean 替换报告 `022`。

## SQLite 数据

```java
// ...
        var entries = module.getDataOperator(WelcomeEntry.class);
        assertTrue(entries.getAll().isEmpty());
        entries.insert(new WelcomeEntry("first-greeting", "Casey"));

        var stored = entries.getById("first-greeting");
        assertNotNull(stored);
        assertEquals("Casey", stored.getRecipient());
// ...
```

模块通过公开的 `getDataOperator` 访问真实的 SQLite 文件。文件位于临时服务器根目录下，每个模块各用一份。已连接的外部插件使用 `UltiToolsAPI.getDataOperator`，传入连接时的插件实例和归它所有的实体。模块打成 JAR 后，框架扫描整个 JAR 中的 `@Table` 实体。自 v7.1.0 起，从类目录加载模块时，只在组件扫描包内自动发现实体。扫描包由 `scanBasePackages` 等扫描设置指定，默认是主类所在包及其子包。在主类所在的输出目录中访问未注册、没有已知归属的 `@Table` 实体时，如果它在所有扫描包及其子包之外，`ULTI-3010` 会列出扫描包，并说明模块 JAR 会被全量扫描。把自己的实体移入列出的任一扫描包，或将它追加到 `@UltiToolsModule(additionalEntities = {MyEntity.class})`，保留已有条目。如果实体在其他输出目录（如 `target/test-classes`）中且没有已知归属，报错只建议使用所属模块公开的服务或 EventBus，不给扫描包建议。同一测试类的各方法共用数据；需要独立状态时，使用不同记录或通过数据 API 清理。另一个测试类从空数据开始。这样的测试验证的是 SQLite，不是 MySQL 或 JSON 后端。

### 存储失败

自 v7.10.0 起，测试方法可以声明 `StorageFaults` 参数，让一次写入失败。用它检查数据没有存入时，插件是否保住了玩家的钱或物品。下例中的 `register` 捕获 `DataAccessException` 并返回 `false`。

```java
// ...
    @Test
    void reportsAnEntryThatWasNotStored(StorageFaults faults) {
        faults.on(WelcomeEntry.class).insert().failWith(StorageFaults.connectionLost());
        assertFalse(welcome.register("Robin"));
        assertTrue(module.getDataOperator(WelcomeEntry.class).getAll().stream()
                .noneMatch(entry -> "Robin".equals(entry.getRecipient())));
    }
// ...
```

`insert()`、`update()`、`delete()` 和 `commit()` 用来选择写入，每种都可以指定两种失败：

| 方法 | 数据是否写入 | 匹配的写入 |
|---|---|---|
| `failWith(exception)` | 否 | 下一次同类写入 |
| `applyThenFailWith(exception)` | 是，但调用仍然失败 | 下一次在事务之外的同类写入，或下一次提交 |

`commit()` 选择的是下一个写过该表的事务的提交，包括 `@Transactional` 方法、`DataOperator.transaction` 或 `writeTransaction`、`insertAll`、`updateAll` 和 `Query.delete`。请在事务开始前指定失败。事务之外的单次写入没有单独的提交。

`StorageFaults.connectionLost()` 模拟数据库连接断开。已打开的事务会丢失它写入的全部内容，事务之外的 `insertIfAbsent` 返回 `UNKNOWN`。要模拟磁盘已满等其他原因，请传入自己的 `SQLException`。自 v7.10.1 起，框架的错误不包含该异常的消息。请改为沿 `getCause()` 链取第一个 `SQLException`，检查它的 SQLState 或错误码。它是替换后的异常，类型是最接近的 `java.sql` 类型，你传入的异常的类名只出现在它的消息中。`commit()` 失败时，`CommitOutcomeUnknownException` 的 cause 就是你传入的异常，消息也在。

每次调用只指定一次失败。测试方法结束时，没有用到的指定会被清除，测试以 `ULTI-TEST-INPROC-024` 失败，因为要让它失败的那次写入没有发生。

`on` 接受列出的模块和已连接外部插件的实体。一个实体只能归其中一个所有，所以指定实体就确定了插件。不归它们任何一个所有的实体会以 `ULTI-TEST-INPROC-023` 拒绝。

只有通过 `DataOperator` 写入 SQLite 的操作可以失败，不包括读取和 JSON 存储。

## 不启动 UltiTools 的单元测试

自 v7.10.0 起，`com.ultikits.ultitools.testkit.doubles` 包提供一组替身，供自行构造服务对象的测试使用。被测代码拿到的仍是普通的 UltiTools 和 Vault 类型，无需改动。模块作者和外部插件开发者的用法相同。

```java
// ...
    @Test
    void buysAHome() {
        var server = MockBukkit.mock();
        try (var database = new TestDatabase(); var texts = TestMessages.of(MyModule.class)) {
            var economy = new TestEconomy().install(server);
            var player = server.addPlayer();
            economy.setBalance(player, 100);
            var service = new HomeService(database.operator(Home.class), texts.messages());

            assertTrue(service.buy(player, "base"));

            assertEquals(75, economy.balanceOf(player));
            assertEquals(1, database.operator(Home.class).getAll().size());
        } finally {
            MockBukkit.unmock();
        }
    }
// ...
```

| 替身 | 实际内容 | 不能说明的问题 |
| --- | --- | --- |
| `TestEconomy` | 余额存在内存里的经济插件 | 具体某个经济插件怎样取整、会创建哪些账户 |
| `TestDatabase` | 框架自己的 SQLite 存储，数据库是临时文件，`close()` 时删除 | JSON 或 MySQL 的行为 |
| `TestMessages` | 工程真实的 `messages/<locale>.yml`，从编译后的主类所在目录读取 | 服主修改过的文件，以及 UltiTools 自己的消息 |
| `TestScheduler` | 框架自己的调度器，时钟只在测试推进时才走 | 竞态：异步任务在另一个线程上运行，但一次只运行一个。读取系统时钟的代码：`advance` 不改变系统时钟 |

依赖注入、`@Transactional`、`@Scheduled`、命令和事件需要运行中的框架，请使用 `@UltiToolsTest`。

### 付款

被测代码接收 Vault 的 `Economy` 时，直接传入 `TestEconomy`。被测代码使用 `EconomyUtils` 或 Bukkit 服务管理器时，调用 `install(server)`，在 `@UltiToolsTest` 类中同样可用。测试包不附带 Vault API，请自行以 `test` 或 `provided` 范围加入 `https://jitpack.io` 上的 `com.github.MilkBowl:VaultAPI:1.7.1`。其他替身不需要 Vault。

`rule` 可以拒绝指定的调用并给出原因，规则抛出异常时调用也会抛出。下面的规则用来检查卖家账户拒收时，买家能否拿回钱：

```java
// ...
        economy.rule((operation, player, amount) ->
                operation == Operation.DEPOSIT && player.equals(seller.getUniqueId()) ? "Account frozen" : null);
// ...
```

有些经济插件的 `format` 会返回 `null`，用 `economy.format(amount -> null)` 测试这种情况。

### 定时任务

```java
// ...
        var time = new TestScheduler();
        var reminder = new Reminder(time.scheduler());
        reminder.start();

        time.advance(Duration.ofMinutes(5));
// ...
```

`TestScheduler` 不需要服务器。一次 `advance` 会按顺序运行所有到期的任务，包括途中新提交的任务。同一 tick 内，全局任务和区域任务先于实体任务运行，与 Paper 一致；其余按提交顺序。全局任务里提交的实体任务在这里要到下一 tick 才运行，Paper 可能在同一 tick 内就运行它。时钟不走就什么都不运行，`async().run(…)` 也不例外；`advanceTicks(0)` 运行没有延迟的异步任务。`removeEntity(player)` 像玩家退出那样结束该玩家的任务，`unload()` 像卸载模块或断开插件那样结束全部任务。

时钟会等待每个异步任务结束。异步任务如果阻塞等待之后的任务，例如 `global().supply(…).join()`，测试会在十秒后失败。不断重新提交自己的异步任务必须带延迟，否则 `advance` 永远不会返回。由 `@UltiToolsTest` 启动的模块和插件请使用 `TestTime`。

## 与真服务器的差异

自 v7.1.0 起，`@UltiToolsTest` 在 MockBukkit 上加载编译后的类。有些写法在 Paper 上能运行，进程内测试却不接受；有些可以运行，但执行时机不同，或缺少所需的服务器功能。

### 更严格的检查

- 模块 JAR（模块）：进程内加载器只接受类目录，依赖模块也不例外。这是永久限制，因为进程内测试只使用单个类加载器，不经过正式运行时的 JAR 准入、独立类加载器、依赖排序或关闭排序。进程内测试请提供编译后的类目录；测试已发布的依赖 JAR 时，请使用 `@UltiToolsServerTest` 在 Paper 上通过 `alsoInstall` 安装[附加 JAR](#附加-jar)。
- 实体扫描（两类项目）：JAR 能区分实体归属，多个项目却可能共用一个输出目录。从类目录加载时，模块只在扫描包及其子包中发现 `@Table` 实体，外部插件只扫描入口包及其子包。把实体移到相应包下，或显式声明：模块用 [`additionalEntities`](#sqlite-数据)，外部插件在 [`connect` 调用](./external-plugin-api#命令测试)中列出实体类。
- 描述符依赖（外部插件）：`@UltiToolsTest` 和 `@UltiToolsServerTest` 都要求 UltiTools 先加载，且插件能访问框架类，仅声明 `softdepend` 不够。使用 `depend: [UltiTools]`，或按[外部插件进程内测试](#外部插件进程内测试)声明必需的 Paper 依赖，指定 `load: BEFORE` 并允许类路径访问。自 v7.5.0 起，打包 JAR 的测试也接受等价的旧式 Paper 声明。
- 入口类（外部插件）：MockBukkit 创建主类的子类并调用 public 无参构造函数。按[外部插件示例](#外部插件进程内测试)使用非 `final` 主类并提供该构造函数。这种加载方式不执行 Paper 的 `bootstrapper` 或 `loader`；要验证它们，用 `projectKind = EXTERNAL_PLUGIN` 测试打好的 JAR。

### 模块的附加类目录

自 v7.2.0 起，`@UltiToolsTest` 默认不搜索同级编译输出目录。如果构建时将多个类目录打包进同一个模块 JAR，请为该模块声明每个附加目录，并用该目录中的一个类作为标记：

```java
@UltiToolsTest(value = MyModule.class, additionalModuleCodeSources =
    @UltiToolsTest.ModuleCodeSource(module = MyModule.class, marker = SiblingOutputMarker.class))
```

保留模块的扫描包设置：测试包按这些包在已声明的目录中发现组件和 `@Table` 实体。不要把依赖 JAR 或测试类声明成模块代码。如果多个插件共用编译目录，不要用重叠或互相嵌套的扫描包；要验证各插件只扫描自己的代码，请使用各自独立的输出目录。

### 行为差异

- 资源目录（两类项目）：Gradle 将资源单独输出时，启动时可能找不到描述符，消息也可能只显示键名。测试包从入口类的输出目录读取资源。按[模块](#模块进程内测试)或[外部插件](#外部插件进程内测试)的布局，把描述符和 `messages/` 放在类的输出目录中，或测试打好的 JAR。
- 注册顺序（模块）：测试包按 `@UltiToolsTest` 中列出的顺序注册模块，不会发现未列出的依赖，也不像真服务器那样按依赖排序。按[模块进程内测试](#模块进程内测试)列全所需模块，把依赖放在使用它的模块之前。
- 异步定时任务（两类项目）：在 Paper 上，异步 `@Scheduled` 的字面量延迟或周期按实际经过的时间计算，推进模拟 tick 不能验证其执行频率。[推进 tick 的辅助方法](#消息与定时任务)适用于按 tick 触发的任务；要验证实际时间间隔，请在 Paper 上测。
- 玩家退出（两类项目）：自 v7.10.1 起，玩家离开时，等待中的实体任务以 `RETIRED` 结束，不再执行；玩家重新加入之前，提交新任务会被拒绝。这与 Paper 一致，适用于 `disconnect()`、踢出、封禁、登录被拒和 `ServerMock.setPlayers`。在 v7.10.0 及更早的版本中，任务会保留：活着的玩家的任务到期时照样执行，已死亡玩家的重复任务或 [`WhenUnavailable.DEFER`](./scheduled-tasks#when-unavailable) 任务会一直等待。与 Paper 仍有以下差异：
  - 你自己构造的 `PlayerMock`，以及由 `OfflinePlayerMock.join` 创建的玩家，其任务仍会保留。直接调用 `getPlayerList().clearOnlinePlayers()` 移除的玩家也是如此，请改用 `setPlayers(0)`。
  - 踢出玩家不触发 `PlayerQuitEvent`。要让被踢出的玩家回来，请调用 `server.addPlayer(player)`。
  - 在因退出或踢出而结束的任务的回调中，`player.isOnline()` 为 `false`。在服务器上它仍为 `true`，但玩家数据已经保存。不要在回调中用它决定是否给予物品，否则物品会丢失。
- 服务器启动（两类项目）：为避免联网和改变外部状态，框架在测试启动时跳过 bStats、更新检查及管理员（OP）加入时的更新提示、UltiCloud 登录与 WebSocket 连接，以及控制台日志镜像。这些行为要在真服务器上检查。
- 命令注册（两类项目）：MockBukkit 只在首次分派命令时触发注册事件，之后注册的命令可能不可用。按[模块进程内测试](#模块进程内测试)的说明，预先列出所有模块和外部插件，不要在模块启动时分派命令。
- 存储后端（两类项目）：每个测试类使用独立的 [SQLite 数据](#sqlite-数据)。模块配置覆盖不会切换框架的存储后端。要验证 MySQL 或 JSON 行为，请在配置了相应后端的服务器上测试。
- 监听器测试替身（两类项目）：自 v7.2.0 起，两种加载方式都不会向 Bukkit 注册进程内测试的监听器替身。需要验证事件分派时，请使用真实的监听器 Bean。

### 进程内不支持的功能

- 引导期内容（模块）：MockBukkit 没有用于安装附魔等内容的 Paper 引导上下文。只要模块声明了内容，整个[模块测试类](#模块进程内测试)就会在运行测试前中止；不声明内容的钩子可以运行。用打好的模块在 Paper 上测试这些内容。
- 未实现的操作（两类项目）：调用 MockBukkit 未实现的 Bukkit 或 Paper 操作时，如果异常传播到 Jupiter，默认中止该测试。命令捕获异常时的行为，以及如何将跳过改为失败，见[跳过的测试与错误诊断](#跳过的测试与错误诊断)。改用受支持的操作，或在 Paper 上验证原有行为。

进程内测试通过，不能验证打好的 JAR 的内容或 Paper 的类加载行为。用 `@UltiToolsServerTest` 检查打包后的组件是否实际注册，参见[无客户端的 Paper 测试](#无客户端的-paper-测试)。各版本的规则见[组件扫描](./ioc-container#自动扫描)。

## 无客户端的 Paper 测试

集成测试以 `IT` 结尾，并将 Maven Failsafe 加入同一个 `<plugins>`。`mvn test` 编译这些类但不运行；`mvn verify` 在 JAR 打包后运行。测试包使用项目解析到的框架 JAR。若项目 JAR 不在标准位置，用 `ultitools.test.moduleJar` 指定构建出来的文件。

```xml
      <plugin>
        <groupId>org.apache.maven.plugins</groupId>
        <artifactId>maven-failsafe-plugin</artifactId>
        <version>3.6.1</version>
        <executions>
          <execution>
            <goals>
              <goal>integration-test</goal>
              <goal>verify</goal>
            </goals>
          </execution>
        </executions>
      </plugin>
```

真服务器测试默认跳过。请自行阅读 [Mojang EULA](https://aka.ms/MinecraftEULA)。只有你本人同意后，才可以自行设置系统属性 `ultitools.test.acceptMojangEula=true` 或环境变量 `ULTITOOLS_ACCEPT_MOJANG_EULA=true`。协议存在于你与 Mojang 之间，测试包不能替你同意。即使已经同意，仍可用 `ultitools.test.skipServerTests=true` 跳过。

自 v7.7.0 起，`ultitools.test.requireServerTests` 默认为 `false`。设为 `true` 后，未同意 EULA 时，测试类的初始化会报 `ULTI-TEST-SERVER-001`，而不是跳过。该设置不代表同意 EULA，也不覆盖 `ultitools.test.skipServerTests=true`。模块和外部插件都适用。

模块安装到 `plugins/UltiTools/plugins/`。以下断言按描述符中的名称检查运行中的模块及其命令：

```java
package org.example.welcome;

import com.ultikits.ultitools.testkit.server.RealServer;
import com.ultikits.ultitools.testkit.server.UltiToolsServerTest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

@UltiToolsServerTest
class WelcomeServerIT {
    @Test
    void runsThePackagedModuleOnPaper(RealServer server) {
        server.assertModuleLoaded("WelcomeModule");
        server.assertCommandRegistered("demowelcome");
        assertEquals("Hello, traveler!", server.console("demowelcome greet"));
        server.assertNoErrors();
    }
}
```

外部插件安装到 Paper 的 `plugins/`。连接断言检查 Paper 已启用打包的插件，而且 UltiTools 当前仍将它列为已连接，并非只看启动日志：

```java
package example.guide.welcome;

import com.ultikits.ultitools.testkit.server.RealServer;
import com.ultikits.ultitools.testkit.server.UltiToolsServerTest;
import org.junit.jupiter.api.Test;

import static com.ultikits.ultitools.testkit.server.UltiToolsServerTest.ProjectKind.EXTERNAL_PLUGIN;
import static org.junit.jupiter.api.Assertions.assertEquals;

@UltiToolsServerTest(projectKind = EXTERNAL_PLUGIN)
class WelcomeServerIT {
    @Test
    void packagedPluginConnectsAndReplies(RealServer server) {
        server.assertExternalPluginConnected();
        server.assertCommandRegistered("welcomeguide");
        assertEquals("Hello from WelcomePlugin!", server.console("welcomeguide hello"));
        server.assertNoErrors();
    }
}
```

`RealServer.console` 返回该控制台发送者同步收到的纯文本回复，不包括广播或之后的异步输出。`assertNoErrors()` 检查启动以来的错误日志和异常堆栈。允许项只匹配每条报告首行中区分大小写的子串。每次在 `target/ultitools-server/<类名>/` 下新建运行目录，其中有 `console.log` 和 `results.jsonl`；Failsafe 另有自己的报告。

自 v7.15.0 起，`RealServer.assertNoErrors` 的两个重载只在停服期间忽略 Paper 的 `Thread failed main thread check: Accessing poi chunk off-main` 及由此引起的 `Error executing task on Server`。整个堆栈必须都属于可识别的服务器或 JDK 类。出现插件或未知调用帧时仍会报告。

自 v7.7.1 起，如果探针无法标记待检查的日志终点，测试仍以探针诊断失败。`console.log` 中已记录且未被允许的错误会列在诊断的 `What happened`（发生了什么）部分；如果探针诊断有原始原因，它仍是直接原因。

自 v7.7.1 起，低于 `ERROR` 或 `SEVERE` 级别的带标签消息（如 `[Plugin] Error: status`）不会成为错误条目的首行。如果该日志记录后紧跟堆栈帧，第一帧会成为首行，因此针对状态文本的允许项不会匹配该条目。`ERROR` 或 `SEVERE` 级别的记录仍会作为首行。形似 Java 类名的文本（如 `[Plugin] ConfigError: status`）后面紧跟堆栈帧时，仍可能成为首行。记录异常时，把异常对象传给日志记录器，不要自行打印堆栈帧。

自 v7.5.0 起，打包的外部插件可在 `paper-plugin.yml` 中用以下两种方式声明必需的 UltiTools 服务器依赖。新项目请使用当前格式：

```yaml
dependencies: {server: {UltiTools: {load: BEFORE, required: true, join-classpath: true}}}
```

如果描述符使用 Paper 的旧式依赖列表，请另行声明加载顺序：

```yaml
dependencies: [{name: UltiTools, required: true}]
load-after: [{name: UltiTools}]
```

Paper 不会单凭旧式依赖列表推断加载顺序。可选依赖、仅引导阶段的依赖、缺少 `load-after` 或服务器 `load-before` 冲突都会收到 `ULTI-TEST-SERVER-018`。外部插件的进程内测试仍须使用当前格式。YAML 键不得重复，`name` 须为字符串；布尔值不加引号，也不要显式写空值。外部插件的 JAR 不得命名为 `UltiTools-API.jar` 或 `UltiTools-TestProbe.jar`，这两个名称由测试包保留。

### 附加 JAR

两类项目都可用 `alsoInstall` 指定 `groupId:artifactId` 坐标、相对于项目目录的 JAR 路径，或自 v7.10.0 起指定[带校验和的 URL](#jar-from-a-url)。使用坐标时，以 `test` 或 `provided` 范围声明依赖。测试类路径上必须恰好有一个 JAR 含有该坐标对应的 `META-INF/maven/<groupId>/<artifactId>/pom.properties`。否则使用路径。以下分别是模块项目添加依赖模块、外部插件项目添加配套插件的示例：

```java
package org.example.welcome;

import com.ultikits.ultitools.testkit.server.RealServer;
import com.ultikits.ultitools.testkit.server.UltiToolsServerTest;
import org.junit.jupiter.api.Test;

// Supply this additional module JAR before running this example.
@UltiToolsServerTest(alsoInstall = "test-dependencies/companion-module.jar")
class AlsoInstallExampleIT {
    @Test
    void loadsBothModules(RealServer server) {
        server.assertModuleLoaded("WelcomeModule");
        server.assertModuleLoaded("CompanionModule");
    }
}
```

```java
package example.guide.welcome;

import com.ultikits.ultitools.testkit.server.RealServer;
import com.ultikits.ultitools.testkit.server.UltiToolsServerTest;
import org.junit.jupiter.api.Test;

import static com.ultikits.ultitools.testkit.server.UltiToolsServerTest.ProjectKind.EXTERNAL_PLUGIN;

// Before running this example, place a Paper plugin that registers companionping at this path.
@UltiToolsServerTest(projectKind = EXTERNAL_PLUGIN, alsoInstall = "fixtures/companion.jar")
class WelcomeWithCompanionIT {
    @Test
    void startsWithTheCompanionPlugin(RealServer server) {
        server.assertExternalPluginConnected();
        server.assertCommandRegistered("companionping");
        server.assertNoErrors();
    }
}
```

运行前须提供示例列出的依赖。附加 JAR 的安装位置由它自己的描述符决定，不取决于被测项目的类型、文件名或数组位置。加载顺序仍由 Paper 和 UltiTools 决定。

#### 从 URL 安装 JAR {#jar-from-a-url}

自 v7.10.0 起，对于不在任何 Maven 仓库中的插件，可以在 HTTP(S) URL 后附上 JAR 的 SHA-256 来安装：

```java
@UltiToolsServerTest(alsoInstall = "https://downloads.example.org/helper-2.4.jar"
        + "#sha256=<64 hex digits>")
```

测试包下载并校验 JAR，把它保存在 Paper 缓存目录下的 `also-install` 中。以后运行时只校验这份副本，不发送请求，因此离线也能运行。下载失败或 SHA-256 不一致时，测试类报 `ULTI-TEST-SERVER-027` 并失败。URL 缺少校验和或带有凭据时报 `ULTI-TEST-SERVER-020`。安装后的文件以校验和命名。

### 使用已有文件启动 {#start-with-existing-files}

自 v7.10.0 起，`seed` 指定一个目录，测试包在 Paper 启动前把它复制到新的服务器目录。可以用它检查旧版本保存的数据能否继续加载。两类项目都可使用：

```java
@UltiToolsServerTest(seed = "src/test/resources/v1-server")
class UpgradeFromV1IT {
    @Test
    void loadsDataFromTheEarlierRelease(RealServer server) {
        server.assertModuleLoaded("WelcomeModule");
        server.assertNoErrors();
    }
}
```

路径相对于项目目录，目录结构与服务器相同：模块数据放在 `plugins/UltiTools/`，外部插件自己的文件夹是 `plugins/<name>/`，需要世界时再加 `world/`。请从已停止的服务器复制这些目录，不要包含凭据或真实玩家数据。不要复制根目录下的隐藏目录 `.ultikits`：它保存 UltiCloud 凭据和排队的模块变更，UltiTools 会在启动时应用这些变更。测试包会拒绝它并报 `ULTI-TEST-SERVER-028`。每次运行都使用单独的副本，原文件不会改变。

直接放在 `plugins/`、`plugins/update/` 或 `plugins/UltiTools/plugins/` 中的 JAR 会与被测 JAR 一起加载，因此测试包会拒绝并报 `ULTI-TEST-SERVER-028`。请改用 `alsoInstall` 安装。如果目录中的 `bukkit.yml` 把 `settings.update-folder` 改成了别的名字，测试包不会检查那个目录里的 JAR。目录中 `server.properties` 的设置会生效，但 `server-ip` 和 `server-port` 始终由测试包设置。

### 重启服务器 {#restart-the-server}

自 v7.14.0 起，测试可以停止服务器、让它崩溃，再用同一批文件重新启动。用它可以检查数据在重启后是否还在，以及崩溃时是否只丢失预期会丢失的内容：

```java
package com.example.guild;

import com.ultikits.ultitools.testkit.server.RealServer;
import com.ultikits.ultitools.testkit.server.UltiToolsServerTest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

@UltiToolsServerTest
class GuildRestartIT {
    @Test
    void keepsAGuildAfterACrash(RealServer server) {
        server.console("guild create Owls");
        server.kill();
        server.start();
        assertTrue(server.console("guild list").contains("Owls"));
        server.assertNoErrors();
    }
}
```

外部插件使用同样的方法。每次启动后，请再次检查连接：

```java
package com.example.guild;

import com.ultikits.ultitools.testkit.server.RealServer;
import com.ultikits.ultitools.testkit.server.UltiToolsServerTest;
import org.junit.jupiter.api.Test;

import static com.ultikits.ultitools.testkit.server.UltiToolsServerTest.ProjectKind.EXTERNAL_PLUGIN;
import static org.junit.jupiter.api.Assertions.assertTrue;

@UltiToolsServerTest(projectKind = EXTERNAL_PLUGIN)
class ExternalRestartIT {
    @Test
    void keepsAGuildAfterANormalRestart(RealServer server) {
        server.console("guild create Finches");
        server.restart();
        server.assertExternalPluginConnected();
        assertTrue(server.console("guild list").contains("Finches"));
        server.assertNoErrors();
    }
}
```

| 方法 | 效果 |
| --- | --- |
| `stop()` | 正常停服，停用所有插件，进程结束后返回 |
| `kill()` | 立即结束进程，相当于崩溃。不停用任何插件，也不保存任何内容 |
| `start()` | 在同一个目录中重新启动服务器，不重新安装或重置任何文件 |
| `restart()` | 先调用 `stop()`，再调用 `start()` |

`kill()` 是强制结束：你的代码当时还没有保存的内容都会丢失，测试检查的就是这种丢失。它不等同于断电，已经写入的文件保持原样。

- `console` 不等待带有 `@RunAsync` 的命令。请先等到该命令的可见结果，再调用 `kill()`。
- 请加入对照：代码有意不保存的值，在崩溃后必须消失。
- 调用 `kill()` 之前也要调用 `assertNoErrors()`，因为崩溃前的最后几行日志可能缺失。
- 要找出停服代码中的错误，请先调用 `stop()`，再调用 `assertNoErrors()`。测试类结束时的自动停服之后，不会再检查日志。
- 同一个类的所有测试共用一个服务器。请在测试结束前重新启动它，每个测试使用不同的值，也不要并行运行这类测试。
- 重新启动后，玩家需要再次 `join`。正常停服时，插件不会收到仍在线玩家的 `PlayerQuitEvent`。
- 服务器停止期间可以读取和修改文件。此时 `RealServer` 的查询方法中只有 `assertNoErrors()`、`directory()` 和 `consoleLog()` 可用，其他方法报 `ULTI-TEST-SERVER-029`。
- 插件自己启动的进程在 `kill()` 之后仍会运行，请在测试中结束它们。

要在某一行精确地崩溃，请在只供测试使用的命令中调用 `Runtime.getRuntime().halt(1)`。下面的命令内容在事务提交之前崩溃：

```java
DataOperator<Guild> guilds = module.getDataOperator(Guild.class);
guilds.transaction(() -> {
    guilds.insert(new Guild("Lost"));
    Runtime.getRuntime().halt(1);
    return null;
});
```

服务器已经结束，因此 `console` 调用以 `ULTI-TEST-SERVER-016` 失败。随后测试启动服务器，检查公会没有被存储：

```java
assertThrows(RuntimeException.class, () -> server.console("guildtest halt"));
server.start();
assertFalse(server.console("guild list").contains("Lost"));
```

### 测试玩家

自 v7.10.0 起，`RealServer.join` 可让一个玩家进入正在运行的测试服务器。模块和外部插件的用法相同，不需要额外依赖。假设某个模块的 `/shop` 命令会打开标题为 “Shop” 的界面：

```java
package org.example.shop;

import com.ultikits.ultitools.testkit.server.RealServer;
import com.ultikits.ultitools.testkit.server.TestPlayer;
import com.ultikits.ultitools.testkit.server.UltiToolsServerTest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

@UltiToolsServerTest
class ShopPlayerIT {
    @Test
    void survivesAPlayerWhoLeavesInTheTickOfTheClick(RealServer server) {
        TestPlayer player = server.join("Alex");
        assertTrue(player.offersCommand("shop"));
        player.command("shop");
        player.awaitScreen("Shop");
        player.clickAndDisconnect(4);
        server.assertNoErrors();
    }
}
```

| 方法 | 效果 |
| --- | --- |
| `command(line)` | 以该玩家身份执行命令，服务器执行完后返回 |
| `awaitScreen(title)` | 等待纯文本标题完全一致的界面打开，最多 30 秒 |
| `click(slot)` | 左键点击原始槽位，服务器处理完点击后返回 |
| `clickAndDisconnect(slot)` | 让服务器在同一 tick 内处理点击并移除该玩家；点击推迟执行的任务（包括用 `runTask` 推迟的）运行时，玩家已经离开 |
| `disconnect()` | 自 v7.14.1 起，等待已发送的数据包处理完毕再断开连接，服务器移除玩家后返回。网络循环停滞时可能超时。 |
| `offersCommand(label)` | 检查客户端最近一次收到的命令树 |

分别调用 `click` 和 `disconnect` 时，两者在不同的 tick 处理。权限变化后，服务器会异步发送新的命令树，请重复调用 `offersCommand`，直到出现预期的变化。

非管理员玩家连续快速执行约十条命令后，会因刷屏被踢出；请先运行 `server.console("op Alex")`。需要签名聊天消息的命令（如 `/msg`）可能被服务器拒绝，此时服务器会记录错误，`assertNoErrors` 能发现。

测试服务器启动时白名单是关闭的，玩家可以直接加入。要测试白名单拒绝，请先运行 `server.console("whitelist on")`。如果 `seed` 目录中的 `server.properties` 设置了 `white-list`，则以该值为准；设为 `true` 时，除非预置数据也把该玩家加入了白名单，否则 `join` 会被拒绝。

测试玩家属于实验性功能，通过 Paper 的内存连接进入服务器。它不覆盖真实网络、加密、压缩、账号验证和客户端画面，也不会移动、确认传送或回应资源包请求；发给它的消息不会被记录。这些情况请用真实客户端测试。

`join` 使用 Paper 的内部类。框架改用另一个 Paper 版本后，`join` 可能比测试包的其他部分晚一个版本恢复。在此之前，它会报 `ULTI-TEST-SERVER-025`，并指出 Paper 版本和所有缺失的服务器成员。不调用 `join` 的真服测试不受影响。

### Paper JVM 与缓存

自 v7.7.0 起，`ultitools.test.paperJvmArgs` 默认不添加参数。用空白分隔参数，例如 `-Xms512m -Xmx1g`，只配置 Paper 服务器 JVM。测试包不通过 Shell 解析该值，不支持引号转义或包含空白的单个参数。该设置不影响测试 JVM 或 Paperclip 准备服务器包时使用的 JVM。

`ultitools.test.paperCacheDirectory` 设置 Paper 启动器和服务器包的缓存根目录，默认为 `${user.home}/.cache/ultitools-testkit/paper`。相对路径以测试 JVM 的工作目录为基准。自 v7.7.1 起，无效的路径字符串会在创建运行目录或下载 Paper 之前使测试类的初始化失败，并报告 `ULTI-TEST-SERVER-002`。

### 网络访问与超时

首次准备缓存需要访问 `fill.papermc.io`、Fill 返回的构件主机（目前是 `fill-data.papermc.io`）和 `piston-data.mojang.com`。缓存可用时不再需要这几处下载，但每个新的运行目录仍需访问 Paper 配置的 Maven Central 镜像，以取得框架运行库（默认主机 `maven-central.storage-download.googleapis.com`）。

网络受限时，Paper 可能记录公钥获取错误。较早的 Paper 版本可能使用不同的消息文本。如果测试有意不访问 Minecraft Services，请核对 `console.log` 中该错误的首行，只在受影响的测试中放行这条消息。例如，若首行包含 `Failed to request Minecraft Services public key`，请使用 `@UltiToolsServerTest(allowedErrors = "Failed to request Minecraft Services public key")`。`assertNoErrors()` 默认不会忽略它。

在 UltiTools 7.7.0 和 Paper 26.3 build 258 上，公钥请求收到 HTTP 503 时，日志记录了 `[Minecraft Services Discovery/ERROR]: Failed to request Minecraft Services public key`。该事件来自 `Minecraft Services Discovery` 线程，不是 `Server thread`。这次运行中 Paper 仍到达 `Done`，不能仅凭这条错误判断启动失败。

| 限制 | 设置 | 默认值（秒） |
| --- | --- | ---: |
| 缓存准备完成后等待 Paper 就绪 | 注解 `startupTimeoutSeconds` | 180 |
| 发出 `stop` 后等待退出 | 注解 `shutdownTimeoutSeconds` | 30 |
| HTTP 等待响应头或后续数据的空闲时间，非整个传输时长 | `ultitools.test.paperDownloadIdleTimeoutSeconds` | 30 |
| 等待缓存锁的总时长 | `ultitools.test.paperCacheLockTimeoutSeconds` | 600 |
| Paperclip 首次准备服务器包 | `ultitools.test.paperBundleTimeoutSeconds` | 180 |
| 每次测试探针请求等待回复的时间（自 v7.7.0 起） | `ultitools.test.probeTimeoutSeconds` | 10 |

探针超时必须为正整数秒。超时只结束测试对回复的等待，不会取消 Paper 内的操作。

自 v7.7.1 起，无效的探针超时值会在创建运行目录或下载 Paper 之前使测试类的初始化失败，并报告 `ULTI-TEST-SERVER-002`。

## 跳过的测试与错误诊断

MockBukkit 不支持的操作若传播到 Jupiter，会中止该测试。同一类的全部测试都因此中止时，测试包会给出提示。若框架命令代码捕获并记录了不支持的操作，它只计入提示，不计为中止。设置 `-Dultitools.test.failOnSkip=true` 后，每个因不支持的操作而中止的测试都会失败；测试结束前，框架命令代码记录到不支持的操作时也会失败。测试返回前须等待异步命令完成。命令日志检查不覆盖定时任务的方法体，请断言任务结果。

当测试模块声明了引导期内容时，`ULTI-TEST-INPROC-004` 会中止整个类，不受 `ultitools.test.failOnSkip` 影响。测试方法都不会运行，测试工具可能把该类下的各项显示为跳过。

自 v7.7.0 起，如果测试包与解析到的 `UltiTools-API` JAR 的主版本或次版本不一致，真服务器测试会在 Paper 启动前失败，并报告 `ULTI-TEST-SERVER-003`。诊断会列出两个版本。请对齐主版本和次版本；补丁版本以及是否带快照后缀不必一致。模块和外部插件都适用。

进程内错误的前缀是 `ULTI-TEST-INPROC-`，真服务器错误的前缀是 `ULTI-TEST-SERVER-`。解析到测试包依赖后，运行 [Maven 插件的 `docs` 目标](./maven-plugin#docs-and-migration)，在 `target/ultitools-docs/testkit/errors/` 中按编号查找。该目录的其他内容见[编程助手的项目指南](./ai-agents)。
