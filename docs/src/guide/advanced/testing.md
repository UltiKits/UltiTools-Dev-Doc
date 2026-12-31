# Testing modules and plugins

As of v7.1.0, `com.ultikits:ultitools-testkit` offers two optional ways to test without a Minecraft client. Use MockBukkit to exercise your code with the real framework in the test JVM. Use headless Paper to check what the packaged JAR registers on a server. Neither layer shows what a player sees in a real client. The kit is experimental, with no promised date for stabilization. You can use other tools or omit it entirely.

| Capability | UltiTools module | Ordinary `JavaPlugin` |
| --- | --- | --- |
| In-process startup and annotated commands | List module entry classes in `value` | List plugin entry classes in `externalPlugins`; the plugin connects itself |
| Inject a bean into a test field | Yes, from a listed module | No, the extension searches module containers only |
| Compare rendered chat and advance ticks | Yes | Yes, with the connected plugin’s own catalogue |
| Check that message files agree (v7.10.0+) | Yes | Yes |
| Replace a bean before injection | Yes, for one listed module | No, `BeanOverrides.replace` targets an `UltiToolsPlugin` class |
| Override startup configuration | Yes, for one listed module | No, `ConfigOverride.module` selects an `UltiToolsPlugin`, not a plugin data folder |
| Assert log lines (v7.10.0+) | Yes | Yes, including `JavaPlugin.getLogger()` |
| Exercise SQLite storage | `module.getDataOperator(…)` | `UltiToolsAPI.getDataOperator(plugin, …)` after connection |
| Test one class with stand-ins, without starting UltiTools (v7.10.0+) | Yes | Yes |
| Check a packaged JAR and install dependencies on Paper | `MODULE` (default) | `EXTERNAL_PLUGIN` |
| Restart or crash the Paper server during a test (v7.14.0+) | Yes | Yes |

## Dependencies

Use JDK 25. Pin the framework and kit separately. Kit X.Y.n supports framework versions on the same X.Y line starting at X.Y.0. If there is no kit with the framework’s patch number, choose the latest available kit on that line. The kit declares the framework as `provided`; it does not choose the application’s runtime version.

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

Merge these entries into your existing POM. Pin the compiler and Surefire versions rather than relying on Maven defaults: older Surefire versions, such as 2.12.4, do not run Jupiter tests. With `failIfNoTests`, the build fails if no tests run.

The framework and test kit are available from Maven Central. Declare Paper API yourself: it is not transitive from the kit. In Gradle put the same Paper API coordinate on both `compileOnly` and `testImplementation`. In Maven declare the kit before any direct MockBukkit dependency so its registry mapping takes precedence, or remove the direct dependency. Without Paper, a test taking a `ServerMock` parameter may fail to compile, or Jupiter may report `NoClassDefFoundError: org/bukkit/Server` during discovery before the extension can report `ULTI-TEST-INPROC-018`. The dependency fix is the same.

The kit also brings the libraries that UltiTools needs in process, including the SQLite driver and `commons-dbutils`. It does not bring the Vault API, which is published only on JitPack: a transitive dependency would break every build without that repository. UltiTools itself does not need it in a test; `EconomyUtils` reports that no economy is available. If your own code or test uses Vault classes, declare `com.github.MilkBowl:VaultAPI:1.7.1` in `provided` scope and add the `https://jitpack.io` repository.

CLI 4.1.0 or later [generates tests](./ultikits-cli#scaffold-tests) for either project kind on 7.1.0 and later; 7.0.x projects do not include them. For a module, run `ultikits create`. For an external plugin, run `ultikits create my-plugin --template external-plugin`. For a working module with production commands and resources, see the framework’s [demo module](https://github.com/UltiKits/UltiTools-Reborn/tree/v7.1.0/examples/demo-module).

## In-process module tests

Put production classes and their resources, including the root `plugin.yml`, in the same class directory (normally `target/classes`). As of v7.5.0, the module descriptor and bundled YAML defaults may instead be in a separate resource directory, as in Gradle. Put both directories on the test classpath and set `main:` in exactly one file-based `plugin.yml` to the module's fully qualified entry class. Config overrides read defaults from that descriptor's directory. Keep `messages/` beside the compiled classes. Test classes can share the module’s Java package and remain in `target/test-classes`. Run Jupiter tests with `mvn test`.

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

Each annotated class gets one MockBukkit server and its own temporary root. Let the extension start and stop it. It attempts to remove temporary files at shutdown; deletion is not guaranteed. As of v7.5.0, if removal cannot be confirmed, warning `ULTI-TEST-INPROC-008` names the root without failing the test. Request `ServerMock` in a test or lifecycle method, not the constructor. List modules in dependency order. If a required module is available only as a dependency JAR, use the real-server layer with `alsoInstall` instead.

Do not register modules during the test or dispatch commands from module startup. MockBukkit fires Paper’s command registration event only once, on the first dispatch. A bootstrap hook can run, but a module declaring bootstrap content needs real Paper; its in-process test class aborts.

## In-process external plugin tests

Keep the plugin’s ordinary non-final `JavaPlugin` entry class with a public no-argument constructor. Put the test in the test source tree. This example uses the entry class's package to access package-private members; the kit does not require this. Place a matching `plugin.yml` with `depend: [UltiTools]` beside the compiled classes, or use `paper-plugin.yml` with a required UltiTools server dependency, `load: BEFORE` and classpath access. Gradle's default layout puts resources in a separate directory. Configure the build to put the descriptor and `messages/` in the same output directory as the compiled classes. The kit enables UltiTools, then the listed modules, then the external plugins. Your plugin calls `UltiToolsAPI.connect(this)` in `onEnable()` and `UltiToolsAPI.disconnect(this)` in `onDisable()`.

The kit does not expose the external plugin's beans. Here the service gives the plugin a reference to itself during construction; the test reads it after enable. The test also needs a command that handles `/welcomeguide hello` and replies with `Hello from WelcomePlugin!`.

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

The connection assertion checks the plugin instance; dispatching its own command separately checks its registration and reply. A test field cannot inject an external plugin’s beans. A component in the plugin can receive `JavaPlugin` or the plugin’s own main class by constructor injection. For bundled messages and the package boundary for `@Table` discovery, see the [external plugin API](./external-plugin-api#command-tests).

## Messages and scheduled work

`MessageAssertions` compares the next captured chat component, including styles, with the expected message rendered for the same player, locale and arguments. It checks the result, not which key the sender used. A test listing one module can inject `Messages`. With several modules, each supplies its own `Messages` and a test field of that type fails with `ULTI-TEST-INPROC-006`. Inject a concrete service from the target module instead and read its `Messages`. For an external plugin, inject `Messages` into a scanned service and expose that service through the plugin, as `WelcomeService` does above. After enable, pass its `Messages` to `MessageAssertions.forExternalPlugin`. If catalogue fallback still renders the bare namespaced key, `ULTI-TEST-INPROC-014` fails the assertion without consuming the inbox entry.

The module test injects `Messages`, clears the player's earlier messages and runs `demowelcome greet` before this assertion. `assertMessage` checks only the next message.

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

The external plugin's `/welcomeguide greet` subcommand sends `welcome.greeting` from its `messages/en.yml` catalogue.

As of v7.10.0, a test or lifecycle method can also request `CapturedLog` as a parameter, like `ServerMock`, to check what was logged. Here `messages` is the `Messages` of the module or external plugin under test, and the action logs `kit.unknown` as a warning:

```java
@Test
void warnsAboutAnUnknownKit(CapturedLog log) {
    log.clear();
    kits.give(player, "missing");
    log.assertWarning(messages.key("kit.unknown"), Arg.string("kit", "missing"));
}
```

`assertWarning` and `assertError` look for a WARNING or SEVERE line that is the message rendered without styles in the server's language. The `[name] ` prefix of a module logger is ignored; any other extra text is a mismatch. A key without a translation fails with `ULTI-TEST-INPROC-014`. `assertNoWarnings()` covers every visible line, the framework's own included. As of v7.14.1, if new startup warnings cause this assertion to fail, first address the issues they report. For literal text or an attached exception, read `log.entries()`.

A test method sees the lines logged while the class's modules and plugins started and the lines logged since its own setup began. Call `clear()` to leave out the lines logged so far. Only `java.util.logging` is captured, which includes `getLogger()` of a module or a `JavaPlugin`; SLF4J output and text sent to the console sender are not.

In the next module test, `heartbeat` is an injected `WelcomeHeartbeat` service. Its `markReady` method has `@Scheduled(delay = 2)` and increments the count returned by `runs()`. This is the only test method in its class.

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

For either project kind, `TestTime.advanceTicks` advances the mock scheduler on the server thread; `advance(Duration)` accepts nonnegative whole multiples of 50 ms. Neither sets the system clock; for a clock that follows the ticks, see [Clock](#clock). For synchronous annotated work use `advanceTicksFor`; for tick-triggered async work use `advanceTicksAndAwait` with the annotation and a fresh completion signal. For config-bound async work include one tick after the trigger so MockBukkit dispatches the body. Signal after the work, not before it. Waiting does not advance extra ticks. The annotation-aware helpers reject literal async schedules with `ULTI-TEST-INPROC-013` before advancing. The raw helpers cannot validate the schedule or establish Paper’s wall-clock cadence.

As of v7.7.0, if `advanceTicksAndAwait` times out, the assertion includes any asynchronous `@Scheduled` errors the framework logged during that call. Those errors explain what else happened during the wait; they do not identify which task was supposed to signal completion.

If any such failure was observed, the `AssertionError` uses the first task exception as its cause and attaches the `TimeoutException` as a suppressed exception. Otherwise, the `TimeoutException` is the cause.

As of v7.10.0, use `advanceUntil` for work that goes to the background and returns to the server thread, where one advance would run too early. It alternates between advancing one tick and waiting briefly, stops when the stage completes, and returns its result:

```java
Profile profile = new TestTime(server).advanceUntil(profiles.load(id), Duration.ofSeconds(5));
```

A stage that is already complete needs no tick. A failed, cancelled or late stage fails the test. The number of ticks depends on how long the background work takes, and they pass faster than on a server, so other scheduled work may run too. To assert an exact tick, keep using `advanceTicks`.

Ticks and the phase of registered tasks carry over between methods of a test class. Measure new tasks relative to their registration tick. To check the exact boundary of a startup task, use a separate test class with one method.

### Clock

As of v7.10.0, the framework provides a `java.time.Clock` that managed beans of modules and connected external plugins can inject. On a server it is the system clock. In an in-process test it starts at the system time of the server start and moves 50 ms with each tick, so `TestTime` moves the time your code reads:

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

If your module or plugin declares its own `Clock` bean, your beans receive that one and `TestTime` does not move it. The same applies to code that calls `System.currentTimeMillis()` or `Instant.now()` without a clock. The framework's `Clock` cannot be replaced with `BeanOverrides`, which replaces only beans that the module declares itself. Declare your own `Clock` bean if a test needs a fixed instant.

A test field receives the `Clock` through a listed module. With several modules, it receives the `Clock` that one of them declares, or the framework's if none does. If two modules declare different ones, the field fails with `ULTI-TEST-INPROC-006`; inject a service of the module you mean instead. In a class that lists only external plugins, read the time through your plugin instance.

## Dialog tests

As of v7.15.0, in-process module and external plugin tests can receive `TestDialogs` in an `@UltiToolsTest` test method. This experimental API may change. Use 7.15.0 or later for both the framework and the test kit, with matching major and minor versions. Place this example in the same package as `WelcomeModule`.

`current(player)` exposes server-side content, including the waiting screen. Read `title()`, `body()`, `buttons()`, `labels()` and `values()` for the title, body, buttons, field labels and inputs. Pass a choice value, a confirmation boolean or `Ack.ACK` to `click`. Supply every field by key to `submit`. Use `close` to simulate cancellation. This cannot verify client rendering.

Since 7.16.0, call `dialogs.panelPack(player, false)` before rendering to test the plain layout. The default is true. `dialogs.panelPack(false)` changes all players and clears overrides. For a standalone Yes-first confirmation simulate Escape with `dialogs.click(player, false)`. Use `dialogs.close(player)` for No-first or page confirmations. For an empty choice use `close` or `clickName`.

For automatic `Controls.pages` keys in `clickKey`, replace `pages.Page.NEXT` or `pages.页.NEXT` with `pages.page.NEXT` and use `pages.page.PREVIOUS` for Back. Explicit keys stay unchanged. Give each pager a unique key. Stepper and quantity keys still use the displayed name.

The experimental `TestLayout.assertTextContrast()` checks the centerline of each drawn text run against fills, gradients and solid circles, using the theme background for uncovered areas. It reports contrast below 3:1. Samples obscured by images or unsupported graphics are skipped. Native controls, borders, rounded corners and client effects are outside the check. Inspect skipped areas on a client.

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

After a page change, the server ignores answers for 300 ms except for [repeated clicks on unchanged targets](./layout-pages#page-clicks). After a validation retry, it ignores submissions for 300 ms. Use `TestTime.advance` to allow reading time, `advanceTicks` for timeouts and `player.setHealth(0)` for death. Inspect `result()` and `closeCause()` to check how the session ended.

## Message files

As of v7.10.0, `CatalogueAssertions` checks that the bundled `messages/<locale>.yml` files of a module or an external plugin agree with each other. It starts no server, so call it from a plain JUnit test without `@UltiToolsTest`:

```java
// ...
        CatalogueAssertions.of(MyModule.class).requireLocales("en", "zh")
                .sameKeysInEveryLocale().sameArgumentsInEveryLocale().everyValueParses();
// ...
```

Pass the module's main class or the plugin's `JavaPlugin` class. If classes and resources are in separate directories, the files are read from beside the `plugin.yml`, or an external plugin's `paper-plugin.yml`, that names this class as `main`. `of` fails if the project has no messages, or if UltiTools would log a warning when loading a file, for example for malformed YAML or for a `zh_TW.yml` without `zh.yml`. Each check reports every problem it found.

| Check | Fails when |
| --- | --- |
| `requireLocales` | One of the named files is missing. The other checks compare only the files that exist, so a single file always passes the key and argument checks |
| `sameKeysInEveryLocale` | A key is missing from a language. A regional file may omit keys that its base language defines |
| `sameArgumentsInEveryLocale` | A message uses different argument names in two files, including names in hover text and in the branches of a `choice` format. Formats may differ |
| `everyValueParses` | A value contains a legacy code such as `§a`, a built-in tag with a value it does not accept such as `<color:nope>`, or an argument format that is valid neither for a number nor for a date and time |

Where the framework replaces arguments, a tag that MiniMessage does not know counts as one, so escape literal text there as `\<name>`. The command, text or URL inside a `click` or `insert` tag is different: arguments are not replaced there and the check ignores them, so write `<click:suggest_command:'/msg <player> '>` without a backslash, which players would otherwise see. An argument named after a built-in tag that works on its own, such as `<gold>` or `<newline>`, looks like that tag and is not compared. MiniMessage accepts unclosed tags, so they are not reported. The check does not read source code: a key that your code uses but no file defines is not reported.

## Module bean replacements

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

Declare a static `@ConfigureTestBeans` callback on the annotated test class. It runs once before normal module injection. Use `BeanOverrides` only in the callback; nested tests share the existing setup. The stand-in belongs to the test: no injection, proxying, lifecycle calls, command registration, listeners or scheduled tasks are applied to it. Other modules keep their own bindings. The hook selects a listed module, not an external plugin or a real server.

If the stand-in replaces a `@Configuration` instance, its `@Bean` methods still run, except for factories replaced separately. Set up any state those methods need in the test; the framework does not inject the stand-in's fields or call its lifecycle methods first.

Replace one uniquely matching component or bean factory. Types already bound by the framework or configuration, such as config entities and `UiService`, cannot be replaced. Use `@ConfigOverride` for config entities. If the original implements several types, replacing one type also displaces the original for the others; do not rely on bindings that the replacement does not implement. The key is a raw `Class`: two beans differing only in generic arguments cannot be selected separately. Errors `ULTI-TEST-INPROC-019` through `022` distinguish missing or ambiguous definitions, duplicate requests, invalid stand-ins and unlisted modules.

## Module configuration overrides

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

`file` selects an existing key in bundled YAML; `entity` selects a declared `@ConfigEntry`, including a default supplied only by a Java field. The latter checks the field type and writes to the path in `@ConfigEntity`, not a different path chosen during manual registration. Supply one YAML flow value. An unquoted comma can separate values, and braces can denote a map. To keep the comma as text, include the YAML quotes inside the Java string, as in `"'Hello, friend'"` above. Also quote strings that look like numbers or booleans, or contain `[`, `]`, `#`, or a colon followed by a space. For example, `"'Use #1'"` preserves the hash and `"'true'"` reads as a string.

The kit stages new YAML for the listed module before loading it, so startup conditions see the override. It does not overwrite bundled defaults, existing configuration files, external plugin configuration or real-server settings, and does not change the earlier bootstrap hook. As of v7.5.0, reading bundled defaults no longer performs temporary file or backup cleanup beside the resource. Errors `ULTI-TEST-INPROC-015` to `017` cover the key or target, the value, and file preparation respectively. For a module not listed in the test, config overrides report `015`, while bean overrides report `022`.

## SQLite data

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

A module’s public `getDataOperator` uses a real SQLite file in the temporary server root, separate for each module. A connected external plugin uses `UltiToolsAPI.getDataOperator` with the same plugin instance and an entity it owns. A packaged module is scanned for `@Table` entities across the entire JAR. As of v7.1.0, a module loaded from a class directory discovers entities only in its component scan packages, selected by `scanBasePackages` or other scan settings. The default is the main class's package and subpackages. For an unregistered `@Table` entity with no known owner in the main class's output directory but outside all scanned packages and their subpackages, `ULTI-3010` lists the scan packages and says that a module JAR is scanned in full. Move your entity under one of the listed packages or add it to `@UltiToolsModule(additionalEntities = {MyEntity.class})`, keeping existing entries. If the entity is in a different output directory, such as `target/test-classes`, and has no known owner, the refusal recommends the owning module's exposed service or the EventBus, without package advice. Test methods in one class share data; use distinct records or clear them through the API. Another annotated class starts empty. This tests SQLite, not MySQL or JSON storage.

### Storage failures

As of v7.10.0, a test method can request `StorageFaults` as a parameter and make one write fail. Use it to check that a plugin keeps the player's money or item when a row was not stored. In this example, `register` catches the `DataAccessException` and returns `false`.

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

`insert()`, `update()`, `delete()` and `commit()` choose the write. Each one accepts two kinds of failure:

| Method | Is the row written? | Matches |
|---|---|---|
| `failWith(exception)` | No | The next such write |
| `applyThenFailWith(exception)` | Yes, but the call still fails | The next such write outside a transaction, or the next commit |

`commit()` selects the commit of the next transaction that writes to that table: a `@Transactional` method, `DataOperator.transaction` or `writeTransaction`, `insertAll`, `updateAll` or `Query.delete`. Plan the failure before the transaction starts. A single write outside a transaction has no separate commit.

`StorageFaults.connectionLost()` simulates a lost database connection. An open transaction loses everything it wrote, and `insertIfAbsent` outside a transaction returns `UNKNOWN`. Pass your own `SQLException` for another cause, such as a full disk. As of v7.10.1, the framework's error does not contain the message of that exception. Take the first `SQLException` in the `getCause()` chain and check its SQLState or error code instead. It is a replacement of the closest `java.sql` type, and only its message names the class of your exception. For `commit()`, the cause of `CommitOutcomeUnknownException` is your own exception, with its message.

Each call plans one failure. Unused plans are dropped when the test method ends, and the test fails with `ULTI-TEST-INPROC-024`, because the write it was meant to break never ran.

`on` accepts the entities of listed modules and of connected external plugins. The entity also identifies the plugin, because only one of them can own it. An entity that none of them owns is refused with `ULTI-TEST-INPROC-023`.

Only writes through a `DataOperator` to SQLite can fail. Reads and JSON storage are not covered.

## Unit tests without UltiTools

As of v7.10.0, the package `com.ultikits.ultitools.testkit.doubles` has stand-ins for a test that constructs a service itself. Your code still receives the ordinary UltiTools and Vault types, so it needs no change. Module authors and external plugin developers use them the same way.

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

| Stand-in | What it is | What it does not show |
| --- | --- | --- |
| `TestEconomy` | An economy plugin with balances in memory | How a particular economy plugin rounds, or which accounts it creates |
| `TestDatabase` | The framework’s SQLite store on a temporary file, which `close()` deletes | JSON or MySQL behavior |
| `TestMessages` | The project’s real `messages/<locale>.yml` files, found next to the compiled main class | Files edited by a server owner, and UltiTools’ own messages |
| `TestScheduler` | The framework’s scheduler on a clock that moves only when the test advances it | Races: async tasks run on another thread, but one at a time. Code that reads the system clock, which `advance` does not change |

Dependency injection, `@Transactional`, `@Scheduled`, commands and events need the running framework. Use `@UltiToolsTest` for them.

### Payments

Pass a `TestEconomy` to code that takes Vault’s `Economy`. For code that uses `EconomyUtils` or Bukkit’s services manager, call `install(server)`, which also works in an `@UltiToolsTest` class. Add `com.github.MilkBowl:VaultAPI:1.7.1` from `https://jitpack.io` in `test` or `provided` scope, because the kit does not bring it. The other stand-ins do not need Vault.

`rule` refuses chosen calls with a reason. A rule that throws makes the call throw. For example, this one checks that a buyer gets the money back when the seller’s account refuses it:

```java
// ...
        economy.rule((operation, player, amount) ->
                operation == Operation.DEPOSIT && player.equals(seller.getUniqueId()) ? "Account frozen" : null);
// ...
```

Some economy plugins return `null` from `format`. Use `economy.format(amount -> null)` to test that case.

### Scheduled work

```java
// ...
        var time = new TestScheduler();
        var reminder = new Reminder(time.scheduler());
        reminder.start();

        time.advance(Duration.ofMinutes(5));
// ...
```

`TestScheduler` needs no server. One `advance` runs everything that becomes due, in order, including tasks submitted along the way. Within a tick, global and region tasks run before entity tasks, as on Paper, and otherwise in the order they were submitted. An entity task that a global task submits runs on the next tick here; Paper can run it in the same tick. Nothing runs before the clock moves, not even `async().run(…)`; `advanceTicks(0)` runs async work that has no delay. `removeEntity(player)` ends the player’s tasks as a quit does, and `unload()` ends all of them as unloading the module or disconnecting the plugin does.

The clock waits for each async task. An async task that blocks on later work, such as `global().supply(…).join()`, fails the test after ten seconds. An async task that keeps resubmitting itself needs a delay; without one, `advance` never returns. Use `TestTime` for modules and plugins started by `@UltiToolsTest`.

## Differences from a real server

As of v7.1.0, `@UltiToolsTest` loads compiled classes on MockBukkit. Some code that runs on Paper is rejected in process; other code runs with different timing or without a server feature it needs.

### Stricter checks

- Module JARs (modules): the in-process loader accepts only class directories, even for dependency modules. This is a permanent limitation: the in-process layer uses a single class loader and does not exercise production JAR admission, isolated class loaders, dependency ordering or shutdown ordering. Supply compiled class directories for in-process tests. To test a published dependency JAR, use `@UltiToolsServerTest` on Paper with [additional JARs](#additional-jars) in `alsoInstall`.
- Entity discovery (both): a JAR identifies its owner, but several projects can share an output directory. In a class directory, a module discovers `@Table` entities only under its scan packages; an external plugin scans under its entry package. Move the entity under the appropriate package or declare it explicitly: see [`additionalEntities` for modules](#sqlite-data) and [`connect` for external plugins](./external-plugin-api#command-tests).
- Descriptor dependencies (external plugins): both `@UltiToolsTest` and `@UltiToolsServerTest` require UltiTools to load first and its classes to be visible. A `softdepend` alone is not enough. Use `depend: [UltiTools]` or the required Paper dependency with `load: BEFORE` and classpath access described in [external plugin setup](#in-process-external-plugin-tests). The packaged-JAR layer also accepts equivalent legacy Paper declarations as of v7.5.0.
- Entry class (external plugins): MockBukkit creates a subclass and calls a public no-argument constructor. Use a non-final entry class with that constructor as in the [external plugin example](#in-process-external-plugin-tests). This loading path does not run a Paper `bootstrapper` or `loader`; test those on the packaged JAR with `projectKind = EXTERNAL_PLUGIN`.

### Additional module class directories

As of v7.2.0, `@UltiToolsTest` does not search sibling compiler output directories by default. If your build combines separate class directories into one module JAR, declare each extra directory for the corresponding module using a class from that directory as its marker:

```java
@UltiToolsTest(value = MyModule.class, additionalModuleCodeSources =
    @UltiToolsTest.ModuleCodeSource(module = MyModule.class, marker = SiblingOutputMarker.class))
```

Keep the module's scan packages: the kit uses them to discover both components and `@Table` entities in the declared directories. Do not list dependency JARs or test classes as module code. If multiple plugins share a compiled directory, avoid overlapping or nested scan packages; use separate outputs to test that discovery stays within each plugin.

### Differences in behavior

- Resource directories (both): when Gradle outputs resources separately, startup can miss the descriptor or a message can render as its bare key. The kit reads from the entry class's output directory. Put the descriptor and `messages/` beside the classes as in the [module](#in-process-module-tests) or [external plugin](#in-process-external-plugin-tests) setup, or test the packaged JAR.
- Registration order (modules): the kit registers only the classes listed in `@UltiToolsTest`, in the order given. It neither finds unlisted dependencies nor sorts them by dependency as UltiTools does on a server. List every required module, dependencies first, as in [module setup](#in-process-module-tests).
- Async schedules (both): a literal async `@Scheduled` delay or period follows elapsed time on Paper. Advancing mock ticks cannot establish that cadence. Use the [tick helpers](#messages-and-scheduled-work) for tick-triggered work and check elapsed time on Paper.
- Player quits (both): as of v7.10.1, when a player leaves, waiting entity tasks end `RETIRED` without running and new ones are refused until the player joins again, as on Paper. This covers `disconnect()`, kicks, bans, refused joins and `ServerMock.setPlayers`. In v7.10.0 and earlier, the tasks stayed: a living player's still ran when due, and a dead player's repeating or [`WhenUnavailable.DEFER`](./scheduled-tasks#when-unavailable) task waited forever. The following differences from Paper remain:
  - A `PlayerMock` that you construct yourself or that `OfflinePlayerMock.join` creates keeps its tasks. So does a player removed by a direct call to `getPlayerList().clearOnlinePlayers()`; call `setPlayers(0)` instead.
  - A kick does not fire `PlayerQuitEvent`. To bring a kicked player back, call `server.addPlayer(player)`.
  - In the callback of a task that a quit or kick ended, `player.isOnline()` is `false`. On a server it is still `true`, although the player's data has already been saved. Do not use it there to decide whether to give an item, because the item would be lost.
- Server startup (both): the framework skips bStats, update checks and their operator join notices, UltiCloud login and WebSocket connection, and console mirroring during test boot to avoid network calls and external side effects. Check these on a real server.
- Command registration (both): MockBukkit fires the registration event only on the first command dispatch, so commands registered later can be absent. List all modules and external plugins up front and avoid dispatch during module startup; see [module setup](#in-process-module-tests).
- Storage backends (both): each test class uses isolated [SQLite data](#sqlite-data). Module configuration overrides do not switch the framework's backend. To check MySQL or JSON behavior, use a server configured for that backend.
- Listener test doubles (both): as of v7.2.0, neither load path registers in-process listener stand-ins with Bukkit. Use a real listener bean when testing event dispatch.

### Features unsupported in process

- Bootstrap content (modules): MockBukkit has no Paper bootstrap context to install content such as enchantments. Declaring content aborts the entire [module test class](#in-process-module-tests) before any test runs; a hook that declares none can run. Test the content on Paper with the packaged module.
- Unimplemented operations (both): a Bukkit or Paper call that MockBukkit does not implement aborts the test by default if the exception reaches Jupiter. See [skipped tests](#skipped-tests-and-diagnostics) for exceptions caught by commands and how to turn skips into failures. Use a supported operation or check the original behavior on Paper.

A passing in-process test does not verify the packaged JAR's contents or Paper's class loading. Use `@UltiToolsServerTest` to check that the packaged component actually registers, as in [headless Paper tests](#headless-paper-tests). See [component scanning](./ioc-container#automatic-scanning) for the rules by framework version.

## Headless Paper tests

Name integration tests `*IT` and add Maven Failsafe to the same `<plugins>` element. `mvn test` compiles them but does not run them; `mvn verify` runs them after the JAR is packaged. The kit uses the resolved framework JAR. For a nonstandard project JAR location set `ultitools.test.moduleJar` to the built file.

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

Real-server tests are skipped by default. Read the [Mojang EULA](https://aka.ms/MinecraftEULA). Only if you personally agree may you set the system property `ultitools.test.acceptMojangEula=true` or the environment variable `ULTITOOLS_ACCEPT_MOJANG_EULA=true`. This agreement is between you and Mojang; the kit cannot accept it for you. To skip even after accepting, set `ultitools.test.skipServerTests=true`.

As of v7.7.0, `ultitools.test.requireServerTests` defaults to `false`. Set it to `true` to fail test class setup with `ULTI-TEST-SERVER-001` instead of skipping when EULA consent is missing. This does not grant consent or override `ultitools.test.skipServerTests=true`. The setting applies to both modules and external plugins.

A module goes into `plugins/UltiTools/plugins/`. Check its descriptor name and its command in the running server:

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

An external plugin goes into Paper’s `plugins/`. The connection assertion checks that Paper has enabled the packaged plugin and UltiTools currently lists it as connected, not just that it logged a message at startup:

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

`RealServer.console` returns synchronous plain-text replies to the console sender, not broadcasts or later async output. `assertNoErrors()` checks console errors and exception traces since startup. Allow-list entries match case-sensitive substrings on the opening line only. Inspect `console.log` and `results.jsonl` in the fresh run directory under `target/ultitools-server/<class>/`; Failsafe also writes its usual report.

As of v7.15.0, both `RealServer.assertNoErrors` overloads ignore Paper’s `Thread failed main thread check: Accessing poi chunk off-main` and the resulting `Error executing task on Server` only during shutdown and only if every frame belongs to a recognized server or JDK class. Plugin or unknown frames keep the error reportable.

As of v7.7.1, if the probe cannot mark the end of the log being checked, the test still fails with the probe diagnostic. Any unallowed errors already present in `console.log` appear in its “What happened” section, and the probe's original cause, if any, remains the direct cause.

As of v7.7.1, a tagged message such as `[Plugin] Error: status` logged below `ERROR` or `SEVERE` does not open an error entry. If stack frames immediately follow that log record, the first frame opens the entry, so an allow-list entry for the status text does not match it. `ERROR` and `SEVERE` records still open entries. Text shaped like a Java class name, such as `[Plugin] ConfigError: status`, can still be reported as a header when followed by a frame. When logging exceptions, pass the exception object to the logger instead of printing your own stack frames.

As of v7.5.0, a packaged external plugin with `paper-plugin.yml` can declare the required UltiTools server dependency in either form. Use the current form for new projects:

```yaml
dependencies: {server: {UltiTools: {load: BEFORE, required: true, join-classpath: true}}}
```

For a descriptor using Paper's legacy dependency list, declare the load order separately:

```yaml
dependencies: [{name: UltiTools, required: true}]
load-after: [{name: UltiTools}]
```

Paper does not infer load order from a bare legacy dependency list. An optional dependency, a bootstrap-only declaration, a missing `load-after`, or a conflicting server `load-before` receives `ULTI-TEST-SERVER-018`. The in-process external plugin layer still requires the current form. Use unique YAML keys and a string `name`; write booleans unquoted rather than as strings or explicit nulls. The packaged external plugin JAR cannot be named `UltiTools-API.jar` or `UltiTools-TestProbe.jar`, which the kit reserves for its own JARs.

### Additional JARs

For either project kind, `alsoInstall` accepts a `groupId:artifactId` coordinate, a JAR path relative to the project directory or, as of v7.10.0, a [URL with a checksum](#jar-from-a-url). To use a coordinate, declare the dependency in `test` or `provided` scope. Exactly one JAR on the test classpath must contain `META-INF/maven/<groupId>/<artifactId>/pom.properties` for that coordinate. Otherwise, use a path. For example, a module project can add a dependency module, and an external plugin project can add a companion plugin:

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

Supply those dependencies before running the examples. The additional JAR’s own descriptor determines its destination, not the project kind, filename or array position. Paper and UltiTools still decide load order.

#### JAR from a URL

As of v7.10.0, append the JAR's SHA-256 to an HTTP(S) URL to install a plugin that is in no Maven repository:

```java
@UltiToolsServerTest(alsoInstall = "https://downloads.example.org/helper-2.4.jar"
        + "#sha256=<64 hex digits>")
```

The kit downloads the JAR, checks it and keeps it in `also-install` below the Paper cache directory. Later runs verify that copy and send no request, so they also work offline. If the download fails or the bytes have a different SHA-256, the class fails with `ULTI-TEST-SERVER-027`. A URL without a checksum or with credentials fails with `ULTI-TEST-SERVER-020`. The installed file is named after the checksum.

### Start with existing files

As of v7.10.0, `seed` names a directory that the kit copies into the new server directory before Paper starts. Use it to check that data saved by an earlier release still loads. It works for either project kind:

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

The path is relative to the project directory, and the layout is that of a server: `plugins/UltiTools/` for module data, `plugins/<name>/` for an external plugin's own folder, and `world/` if you need a world. Copy the directories from a stopped server, without credentials or real player data. Do not copy the hidden `.ultikits` directory at its root: it holds UltiCloud credentials and queued module changes, which UltiTools would apply at startup. The kit refuses it with `ULTI-TEST-SERVER-028`. Each run gets its own copy, so the originals do not change.

JARs directly in `plugins/`, `plugins/update/` or `plugins/UltiTools/plugins/` are refused with `ULTI-TEST-SERVER-028`, because they would be loaded next to the JAR under test. Install them with `alsoInstall`. If a seeded `bukkit.yml` sets `settings.update-folder` to another name, the kit does not check the JARs in that folder. Settings in a seeded `server.properties` apply, except for `server-ip` and `server-port`, which the kit always sets.

### Restart the server {#restart-the-server}

As of v7.14.0, a test can stop the server, let it crash, and start it again with the same files. Use it to check that your data survives a restart and that a crash loses only what you expect to lose:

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

An external plugin uses the same methods. Check the connection again after each start:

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

| Method | Effect |
| --- | --- |
| `stop()` | Stops the server normally, disables all plugins and returns when the process has ended |
| `kill()` | Ends the process at once, as in a crash. No plugin is disabled and nothing is saved |
| `start()` | Starts the server again in the same directory. No file is installed or reset |
| `restart()` | Calls `stop()`, then `start()` |

`kill()` is a hard kill: whatever your code had not saved at that moment is gone. That loss is what the test checks. It is not a power failure, because files that were already written stay as they are.

- `console` does not wait for a command marked `@RunAsync`. Wait for a visible result of the command before you call `kill()`.
- Add a control: a value that your code deliberately does not save must be gone after the crash.
- Call `assertNoErrors()` before `kill()` as well. The last log lines before a crash can be missing.
- To find errors in your shutdown code, call `stop()` and then `assertNoErrors()`. Nothing checks the log after the automatic stop at the end of the test class.
- All tests of a class share one server. Start it again before a test ends, use different values in each test, and do not run such tests in parallel.
- Players have to `join` again after a start. On a normal stop, plugins receive no `PlayerQuitEvent` for players who are still online.
- Files can be read and changed while the server is stopped. Of the `RealServer` methods that inspect it, only `assertNoErrors()`, `directory()` and `consoleLog()` work then. Others report `ULTI-TEST-SERVER-029`.
- Processes that your plugin started itself keep running after `kill()`. End them in the test.

To crash at an exact line, call `Runtime.getRuntime().halt(1)` in a command that exists only for the test. This command body crashes inside a transaction, before the commit:

```java
DataOperator<Guild> guilds = module.getDataOperator(Guild.class);
guilds.transaction(() -> {
    guilds.insert(new Guild("Lost"));
    Runtime.getRuntime().halt(1);
    return null;
});
```

The `console` call fails with `ULTI-TEST-SERVER-016`, because the server is gone. The test then starts the server and checks that the guild was not stored:

```java
assertThrows(RuntimeException.class, () -> server.console("guildtest halt"));
server.start();
assertFalse(server.console("guild list").contains("Lost"));
```

### Test players

As of v7.10.0, `RealServer.join` adds a player to the running test server. It works the same for modules and external plugins and needs no extra dependency. For a module with a `/shop` command that opens a screen titled “Shop”:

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

| Method | Effect |
| --- | --- |
| `command(line)` | Runs a command as the player and returns once the server has run it |
| `awaitScreen(title)` | Waits up to 30 seconds for a screen whose plain-text title matches exactly |
| `click(slot)` | Left-clicks a raw slot and returns once the server has handled the click |
| `clickAndDisconnect(slot)` | Has the server handle the click and remove the player in the same tick, so work the click defers, even with `runTask`, finds the player gone |
| `disconnect()` | As of v7.14.1, waits for packets already sent to be processed before closing the connection, then waits for player removal. A stalled network loop can time out. |
| `offersCommand(label)` | Checks the command tree the client last received |

Separate `click` and `disconnect` calls are handled in different ticks. The server sends a new command tree asynchronously after a permission change, so repeat `offersCommand` until it reports the change.

A player who is not an operator is kicked for spam after about ten commands in quick succession; run `server.console("op Alex")` first. The server may refuse commands that need a signed chat message, such as `/msg`, and then reports an error, which `assertNoErrors` finds.

The test server starts with its whitelist off, so players can join. Run `server.console("whitelist on")` to test a refusal. If a `server.properties` in your `seed` directory sets `white-list`, that value applies instead; with `true`, `join` is refused unless the seed also whitelists the player.

Test players are experimental and join through Paper's in-memory connection. They do not cover the real network, encryption, compression, account verification or anything the client draws. They do not move, acknowledge teleports or answer resource pack requests, and messages sent to them are not captured. Use a real client for those.

`join` uses Paper's internal classes. When the framework moves to another Paper version, `join` may return one release later than the rest of the test kit. Until then it fails with `ULTI-TEST-SERVER-025`, which names the Paper version and every missing server member. Server tests that do not call `join` are unaffected.

### Paper JVM and cache

As of v7.7.0, `ultitools.test.paperJvmArgs` defaults to empty. Give it whitespace-separated arguments such as `-Xms512m -Xmx1g` to configure only the Paper server JVM. The test kit does not use a shell to parse the value: quoting and arguments containing whitespace are not supported. This does not affect the test JVM or the Paperclip bundle-preparation JVM.

`ultitools.test.paperCacheDirectory` sets the cache root for the Paper launcher and bundle. It defaults to `${user.home}/.cache/ultitools-testkit/paper`. Relative paths resolve against the test JVM's working directory. As of v7.7.1, an invalid path string fails class setup with `ULTI-TEST-SERVER-002` before a run directory is created or Paper is downloaded.

### Network access and timeouts

Preparing a cold cache needs `fill.papermc.io`, the artifact host returned by Fill (currently `fill-data.papermc.io`), and `piston-data.mojang.com`. A warm cache avoids those downloads, but every fresh run directory needs Paper’s Maven Central mirror for framework runtime libraries (default `maven-central.storage-download.googleapis.com`).

In restricted networks, Paper can log a public-key fetch error. Earlier Paper versions may use different wording. For a test that deliberately runs without access to Minecraft Services, confirm the opening line in `console.log` and allow that message only on the affected test. For example, if the line contains `Failed to request Minecraft Services public key`, use `@UltiToolsServerTest(allowedErrors = "Failed to request Minecraft Services public key")`. `assertNoErrors()` does not ignore it by default.

With UltiTools 7.7.0 and Paper 26.3 build 258, a public-key request that received HTTP 503 produced `[Minecraft Services Discovery/ERROR]: Failed to request Minecraft Services public key`. The event came from the `Minecraft Services Discovery` thread, not `Server thread`. Paper still reached `Done` in that run; the error alone was not a startup failure.

| Limit | Setting | Default (seconds) |
| --- | --- | ---: |
| Wait for Paper readiness after cache preparation | Annotation `startupTimeoutSeconds` | 180 |
| Wait after sending `stop` | Annotation `shutdownTimeoutSeconds` | 30 |
| HTTP idle time waiting for headers or more body bytes, not total transfer time | `ultitools.test.paperDownloadIdleTimeoutSeconds` | 30 |
| Total cache lock wait | `ultitools.test.paperCacheLockTimeoutSeconds` | 600 |
| Initial Paperclip bundle preparation | `ultitools.test.paperBundleTimeoutSeconds` | 180 |
| Reply wait per test probe request (as of v7.7.0) | `ultitools.test.probeTimeoutSeconds` | 10 |

The probe timeout must be a positive integer in seconds. It limits how long the test waits for the reply but does not cancel the operation in Paper.

As of v7.7.1, an invalid probe timeout fails class setup with `ULTI-TEST-SERVER-002` before a run directory is created or Paper is downloaded.

## Skipped tests and diagnostics

An unsupported MockBukkit operation that reaches Jupiter aborts the test. If every test in the class aborts this way the kit prints a notice. If framework command code catches and logs the unsupported operation, it is counted in a notice, not as an aborted test. Set `-Dultitools.test.failOnSkip=true` to fail each test aborted by an unsupported operation, and to fail when framework command code logs one before the test ends. Wait for asynchronous commands before returning. The command log check does not cover scheduled task bodies; assert their results.

The bootstrap-content refusal (`ULTI-TEST-INPROC-004`) aborts the whole class regardless of `ultitools.test.failOnSkip`. No test method runs. The runner may display individual tests as skipped under the aborted class.

As of v7.7.0, if the test kit and the resolved `UltiTools-API` JAR have different major or minor versions, real-server setup fails with `ULTI-TEST-SERVER-003` before Paper starts. The diagnostic reports both versions. Use the same major.minor release line; patch versions and the presence of a snapshot suffix do not have to match. This check applies to both modules and external plugins.

In-process diagnostics start with `ULTI-TEST-INPROC-`; Paper diagnostics start with `ULTI-TEST-SERVER-`. With the test kit dependency resolved, run the [Maven plugin’s `docs` goal](./maven-plugin#docs-and-migration) and look up the identifier under `target/ultitools-docs/testkit/errors/`. The [project guidance for coding agents](./ai-agents) explains the rest of that directory.
