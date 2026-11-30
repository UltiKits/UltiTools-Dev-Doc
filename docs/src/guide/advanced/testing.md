# Testing modules and plugins

As of v7.1.0, `com.ultikits:ultitools-testkit` offers two optional ways to test without a Minecraft client. Use MockBukkit to exercise your code with the real framework in the test JVM. Use headless Paper to check what the packaged JAR registers on a server. Neither layer shows what a player sees in a real client. The kit is experimental, with no promised date for stabilization. You can use other tools or omit it entirely.

| Capability | UltiTools module | Ordinary `JavaPlugin` |
| --- | --- | --- |
| In-process startup and annotated commands | List module entry classes in `value` | List plugin entry classes in `externalPlugins`; the plugin connects itself |
| Inject a bean into a test field | Yes, from a listed module | No, the extension searches module containers only |
| Compare rendered chat and advance ticks | Yes | Yes, with the connected plugin’s own catalogue |
| Replace a bean before injection | Yes, for one listed module | No, `BeanOverrides.replace` targets an `UltiToolsPlugin` class |
| Override startup configuration | Yes, for one listed module | No, `ConfigOverride.module` selects an `UltiToolsPlugin`, not a plugin data folder |
| Exercise SQLite storage | `module.getDataOperator(…)` | `UltiToolsAPI.getDataOperator(plugin, …)` after connection |
| Check a packaged JAR and install dependencies on Paper | `MODULE` (default) | `EXTERNAL_PLUGIN` |

## Dependencies

Use JDK 25. Pin the framework and kit separately. Kit X.Y.n supports framework versions on the same X.Y line starting at X.Y.0. If there is no kit with the framework’s patch number, choose the latest available kit on that line. The kit declares the framework as `provided`; it does not choose the application’s runtime version.

```xml
  <properties>
    <maven.compiler.release>25</maven.compiler.release>
    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
    <ultitools.version>7.1.0-SNAPSHOT</ultitools.version>
    <ultitools.testkit.version>7.1.0-SNAPSHOT</ultitools.testkit.version>
  </properties>

  <repositories>
    <repository>
      <id>papermc</id>
      <url>https://repo.papermc.io/repository/maven-public/</url>
      <snapshots><enabled>false</enabled></snapshots>
    </repository>
    <repository>
      <id>central-snapshots</id>
      <url>https://central.sonatype.com/repository/maven-snapshots/</url>
      <releases><enabled>false</enabled></releases>
      <snapshots><enabled>true</enabled></snapshots>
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
```

Before the 7.1.0 release, both previews come from Central’s snapshot repository. Declare Paper API yourself: it is not transitive from the kit. In Gradle put the same Paper API coordinate on both `compileOnly` and `testImplementation`. In Maven declare the kit before any direct MockBukkit dependency so its registry mapping takes precedence, or remove the direct dependency. Without Paper, a test taking a `ServerMock` parameter may fail to compile, or Jupiter may report `NoClassDefFoundError: org/bukkit/Server` during discovery before the extension can report `ULTI-TEST-INPROC-018`. The dependency fix is the same.

The [CLI templates](./ultikits-cli#scaffold-tests) for the 7.1 line generate tests for both project kinds. For a working module with production commands and resources, see the framework’s [demo module](https://github.com/UltiKits/UltiTools-Reborn/tree/89376f270/examples/demo-module).

## In-process module tests

Put production classes and their resources, including the root `plugin.yml`, in the same class directory (normally `target/classes`). The standard Gradle layout puts resources in a separate output root; that layout does not provide the resources where the kit looks. Test classes can share the module’s Java package and remain in `target/test-classes`. Run Jupiter tests with `mvn test`.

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

Each annotated class gets one MockBukkit server and its own temporary root. Let the extension start and stop it. It attempts to remove temporary files at shutdown; deletion is not guaranteed. Request `ServerMock` in a test or lifecycle method, not the constructor. List modules in dependency order. If a required module is available only as a dependency JAR, use the real-server layer with `alsoInstall` instead.

Do not register modules during the test or dispatch commands from module startup. MockBukkit fires Paper’s command registration event only once, on the first dispatch. A bootstrap hook can run, but a module declaring bootstrap content needs real Paper; its in-process test class aborts.

## In-process external plugin tests

Keep the plugin’s ordinary non-final `JavaPlugin` entry class with a public no-argument constructor. Put the test in the same package as the entry class, in the test source tree. Place a matching `plugin.yml` with `depend: [UltiTools]` beside the compiled classes, or use `paper-plugin.yml` with a required UltiTools server dependency, `load: BEFORE` and classpath access. The kit enables UltiTools, then the listed modules, then the external plugins. Your plugin calls `UltiToolsAPI.connect(this)` in `onEnable()` and `UltiToolsAPI.disconnect(this)` in `onDisable()`.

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

`MessageAssertions` compares the next captured chat component, including styles, with the expected message rendered for the same player, locale and arguments. It checks the result, not which key the sender used. A module test can inject `Messages`. For an external plugin, obtain its `Messages` from a scanned component and pass it to `MessageAssertions.forExternalPlugin`. If catalogue fallback still renders the bare namespaced key, `ULTI-TEST-INPROC-014` fails the assertion without consuming the inbox entry.

```java
// ...
        new MessageAssertions(messages).assertMessage(player, messages.key("welcome.greeting"),
                Arg.string("greeting", "Hello, traveler!"));
// ...
```

```java
// ...
        MessageAssertions.forExternalPlugin(plugin, messages).assertMessage(player, key);
// ...
```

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

For either project kind, `TestTime.advanceTicks` advances the mock scheduler on the server thread; `advance(Duration)` accepts nonnegative whole multiples of 50 ms. Neither sets the system clock. For synchronous annotated work use `advanceTicksFor`; for tick-triggered async work use `advanceTicksAndAwait` with the annotation and a fresh completion signal. For config-bound async work include one tick after the trigger so MockBukkit dispatches the body. Signal after the work, not before it. Waiting does not advance extra ticks. The annotation-aware helpers reject literal async schedules with `ULTI-TEST-INPROC-013` before advancing. The raw helpers cannot validate the schedule or establish Paper’s wall-clock cadence.

Ticks and the phase of registered tasks carry over between methods of a test class. Measure new tasks relative to their registration tick. To check the exact boundary of a startup task, use a separate test class with one method.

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

Replace one uniquely matching component or bean factory. If the original implements several types, replacing one type also displaces the original for the others; do not rely on bindings that the replacement does not implement. The key is a raw `Class`: two beans differing only in generic arguments cannot be selected separately. Errors `ULTI-TEST-INPROC-019` through `022` distinguish missing or ambiguous definitions, duplicate requests, invalid stand-ins and unlisted modules.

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

`file` selects an existing key in bundled YAML; `entity` selects a declared `@ConfigEntry`, including a default supplied only by a Java field. The latter checks the field type and writes to the path in `@ConfigEntity`, not a different path chosen during manual registration. Supply one YAML flow value. An unquoted comma can separate values, and braces can denote a map. To keep the comma as text, include the YAML quotes inside the Java string, as in `"'Hello, friend'"` above.

The kit stages new YAML for the listed module before loading it, so startup conditions see the override. It does not overwrite bundled defaults, existing configuration files, external plugin configuration or real-server settings, and does not change the earlier bootstrap hook. Reading bundled defaults can clean up matching stale temporary files and eligible framework backups beside the resource; keep independent copies outside the compiled resource directory. Errors `ULTI-TEST-INPROC-015` to `017` cover the key or target, the value, and file preparation respectively.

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

A module’s public `getDataOperator` uses a real SQLite file in the temporary server root, separate for each module. A connected external plugin uses `UltiToolsAPI.getDataOperator` with the same plugin instance and an entity it owns. There is no need to pass a module entity explicitly just because it was loaded from a class directory. Test methods in one class share data; use distinct records or clear them through the API. Another annotated class starts empty. This tests SQLite, not MySQL or JSON storage.

## Headless Paper tests

Name integration tests `*IT` and bind Maven Failsafe as follows. `mvn test` compiles them but does not run them; `mvn verify` runs them after the JAR is packaged. The kit uses the resolved framework JAR. For a nonstandard project JAR location set `ultitools.test.moduleJar` to the built file.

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

`RealServer.console` returns synchronous plain-text replies to the console sender, not broadcasts or later async output. `assertNoErrors()` checks console errors and exception traces since startup. Allow-list entries match case-sensitive substrings on the opening line, not a stack frame. Inspect `console.log` and `results.jsonl` in the fresh run directory under `target/ultitools-server/<class>/`; Failsafe also writes its usual report.

### Additional JARs

For either project kind, `alsoInstall` accepts `groupId:artifactId` resolved on the test classpath or a JAR path relative to the project directory. For example, a module project can add a dependency module, and an external plugin project can add a companion plugin:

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

### Network access and timeouts

Preparing a cold cache needs `fill.papermc.io`, the artifact host returned by Fill (currently `fill-data.papermc.io`), and `piston-data.mojang.com`. A warm cache avoids those downloads, but every fresh run directory needs Paper’s Maven Central mirror for framework runtime libraries (default `maven-central.storage-download.googleapis.com`).

| Limit | Setting | Default (seconds) |
| --- | --- | ---: |
| Wait for Paper readiness after cache preparation | Annotation `startupTimeoutSeconds` | 180 |
| Wait after sending `stop` | Annotation `shutdownTimeoutSeconds` | 30 |
| HTTP idle time waiting for headers or more body bytes, not total transfer time | `ultitools.test.paperDownloadIdleTimeoutSeconds` | 30 |
| Total cache lock wait | `ultitools.test.paperCacheLockTimeoutSeconds` | 600 |
| Initial Paperclip bundle preparation | `ultitools.test.paperBundleTimeoutSeconds` | 180 |

## Skipped tests and diagnostics

An unsupported MockBukkit operation that reaches Jupiter aborts the test. If every test in the class aborts this way the kit prints a notice. If framework command code catches and logs the unsupported operation, it is counted in a notice, not as an aborted test. Set `-Dultitools.test.failOnSkip=true` to fail on either case.

In-process diagnostics start with `ULTI-TEST-INPROC-`; Paper diagnostics start with `ULTI-TEST-SERVER-`. With the test kit dependency resolved, run the [Maven plugin’s `docs` goal](./maven-plugin#docs-and-migration) and look up the identifier under `target/ultitools-docs/testkit/errors/`. The [project guidance for coding agents](./ai-agents) explains the rest of that directory.
