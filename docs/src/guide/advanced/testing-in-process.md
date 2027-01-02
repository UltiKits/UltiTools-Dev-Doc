---
description: "Start the real UltiTools and your code on a simulated server, and check messages, logs, dialogs, scheduled tasks and storage in JUnit."
---

# In-process tests

An in-process test starts the real UltiTools and your code on a simulated server. [Testing](./testing) shows the dependencies and the first test.

All examples on this page test the same module, `WelcomeModule`. Except for [replacing a service](#replace-a-service) and [changing a setting](#change-a-setting), everything works for external plugins too. There, [get your services from the plugin](./testing#in-process-external-plugin-tests) instead of injecting them into the test class.

## Messages {#messages}

`MessageAssertions` checks the next message the player received. It compares text and style, so a changed translation does not break the test:

<<< @/../examples/src/test/java/com/example/welcome/MessagesTest.java#message{java}

If the player received other messages before, take them out one by one with `player.nextComponentMessage()`.

How a test gets `Messages`:

| What you test | How |
|---|---|
| One module | Inject `Messages` into the test class |
| Several modules at once | Inject a service of the module you mean and use its `Messages` |
| An external plugin | Take it from a service of the plugin and write `MessageAssertions.forExternalPlugin(plugin, messages)` |

## Logs <Badge type="info" text="7.10+" /> {#log}

Declare `CapturedLog` as a parameter of a test method to get it:

<<< @/../examples/src/test/java/com/example/welcome/MessagesTest.java#log{java}

- `assertWarning` looks for a warning and `assertError` for an error. The whole line must be this message. A module name in front of it is ignored.
- `assertNoWarnings()` counts from the moment modules and external plugins start to load, including warnings that UltiTools logs while loading them. Earlier startup warnings do not count. To check a single action, call `log.clear()` first.
- For fixed text or an exception, use `log.entries()`.
- Only lines written through `getLogger()` are visible. Lines from `getSLF4JLogger()` or `getComponentLogger()` and text sent to the console are not, so "no warnings" always passes for them.

## Time {#time}

Time stands still on the simulated server. Move it with `TestTime`:

<<< @/../examples/src/test/java/com/example/welcome/TimeTest.java#ticks{java}

`Heartbeat` has a method with `@Scheduled(delay = 20, period = 20)` that adds one each time.

| What you test | Method |
|---|---|
| A task on the server thread | `advance(Duration)` or `advanceTicks(count)` |
| Work that goes to the background and returns to the server thread | `advanceUntil(stage, timeout)` <Badge type="info" text="7.10+" /> |
| An asynchronous task due at a known tick | `advanceTicksAndAwait(count, completion, timeout)` |

```java
int count = new TestTime(server).advanceUntil(visits.count(), Duration.ofSeconds(5));
```

- Within one test class, time continues from the previous test method. That is why the example remembers `before`. To check the exact tick of a task that starts with the module, give it a test class with a single method.
- `advanceUntil` moves a varying number of ticks, so other scheduled tasks may run too.
- An asynchronous `@Scheduled` with a delay or period written as a number runs by real time on a server. You cannot test its frequency here. Pass the annotation to `advanceTicksFor` or `advanceTicksAndAwait`, and they refuse such a task instead of giving a wrong result.

### Clock <Badge type="info" text="7.10+" /> {#clock}

If your code needs the current time, inject `java.time.Clock` instead of calling `System.currentTimeMillis()`:

<<< @/../examples/src/test/java/com/example/welcome/Sessions.java{java}

On a server this is the system clock. In a test it moves 50 milliseconds with every tick:

<<< @/../examples/src/test/java/com/example/welcome/TimeTest.java#clock{java}

`System.currentTimeMillis()` and `Instant.now()` do not move with it. The injected `Cooldowns` does not either: a cooldown ends only when its time has really passed.

## Dialogs <Badge type="info" text="7.15+" /> {#dialogs}

`TestDialogs` reads the screen, clicks buttons and fills in forms in place of the player:

<<< @/../examples/src/test/java/com/example/welcome/DialogTest.java#dialog{java}

| Method | What it does |
|---|---|
| `current(player)` | The screen the player sees now. Read `title()`, `body()`, `buttons()`, `labels()` and `values()` |
| `click(player, value)` | Picks an option. Pass `true` or `false` to a confirmation and `Ack.ACK` to a notice |
| `submit(player, values)` | Submits a form. Give a value for every field |
| `clickName(player, name)`, `clickKey(player, key)` | Clicks a button of a [layout page](./layout-pages) |
| `clickKey(player, key, values)` | Clicks a button you added below a form |
| `close(player)` | The player closes the screen without an answer |
| `panelPack(player, false)` <Badge type="info" text="7.16+" /> | The player has no UI resource pack; tests the plain look |

- For 300 milliseconds after a page change or a form that is shown again, clicks are ignored without an error. Move the time first.
- The keys of the page buttons are `pages.page.NEXT` and `pages.page.PREVIOUS`. Give each pager its own key if a page has several.
- For a layout page you can also check that text is readable: `dialogs.layout(player).orElseThrow().assertTextContrast()` <Badge type="info" text="7.16+" />. It fails if the contrast between text and background is below 3:1. Text on images is not checked; look at it in a client.

## Replace a service {#replace-a-service}

If a test should not use the network, replace the service that does. This works for modules only:

<<< @/../examples/src/test/java/com/example/welcome/WeatherTest.java#replace{java}

The method must be `static` and have `@ConfigureTestBeans`. It runs once, before the module starts.

- UltiTools does nothing with your stand-in: it injects no fields, applies no `@Transactional`, and registers no commands, listeners or scheduled tasks of it.
- The type you replace must belong to exactly one service.
- If you replace a `@Configuration` class, the `@Bean` methods of the stand-in still run, but its `@Autowired` fields are `null`. If the methods need them, set them up in the test first.
- You cannot replace `@ConfigEntity` classes or objects that UltiTools provides, such as `UiService`. For configuration, see the next section.

## Change a setting {#change-a-setting}

Start the module with another configuration. This works for modules only:

<<< @/../examples/src/test/java/com/example/welcome/SettingsTest.java#override{java}

- `file` changes a key that exists in the YAML file you ship. If the default is only in the Java field, use `entity`.
- `value` is read as YAML. If a string contains a comma, `#` or `[`, or looks like a number or `true`, add single quotes inside it, for example `"'true'"`.
- It affects this test class only. Your default configuration file does not change.

## Storage {#storage}

In a test, data goes to a temporary SQLite file. You read and write as usual:

<<< @/../examples/src/test/java/com/example/welcome/StorageTest.java#data{java}

- The methods of one test class share the data. Use different IDs in each method and they do not affect each other. Another test class starts empty.
- In an external plugin, use `UltiToolsAPI.getDataOperator(plugin, EntityClass)`.
- This tests SQLite only. Test MySQL and JSON on a server that is set up for them.

### Storage failures <Badge type="info" text="7.10+" /> {#storage-failures}

Does the player keep the money and the item when the database cannot be written? Make the next write fail to find out:

<<< @/../examples/src/test/java/com/example/welcome/StorageTest.java#fault{java}

Choose the write first: `insert()`, `update()`, `delete()` or `commit()`. Then choose how it fails:

| Method | Was the data stored? |
|---|---|
| `failWith(exception)` | No |
| `applyThenFailWith(exception)` | Yes, but the call still fails |

- `commit()` makes the next transaction that wrote to this table fail when it commits. Call it before the transaction begins.
- `StorageFaults.connectionLost()` acts like a lost database connection: a transaction that was not committed loses everything. For another cause, such as a full disk, pass your own `SQLException`.
- One call makes one write fail. If it is still unused when the test ends, the test fails, because the write you wanted to test never happened.
- Only writes through a `DataOperator` can fail. Reads and JSON storage cannot.

## Compiling against an older Paper API <Badge type="info" text="7.19+" /> {#older-paper-api}

The simulated server is always the newest supported Minecraft version. If you [compile against an older Paper API](./minecraft-versions), such as 1.21.8, the test fails with `ULTI-TEST-INPROC-003` and the cause `IncompatiblePaperVersionException`, or with a missing Paper class or field. Keep compiling against the old version and give only the tests the newest one:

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

- Maven needs Surefire 3.2 or newer. Older versions ignore the second list and run without Paper.
- In Gradle, keep `setResourcesDir` from the [dependencies](./testing#dependencies).
- These tests show that your code works on the newest version, not on the old one. Test the old one on [a server of that version](./testing-real-server#server-version).

## Differences from a real server {#differences}

A passing in-process test does not prove that the packaged JAR loads on Paper. Run a [real-server test](./testing-real-server) before a release. These things differ too:

| Topic | In an in-process test |
|---|---|
| Modules you depend on | Only compiled class directories, no JARs |
| `@Table` entities | Found only in the scanned packages. In a module JAR, UltiTools searches the whole JAR. List an entity from elsewhere in `@UltiToolsModule(additionalEntities = …)` or in the `connect` call |
| Bootstrap content | If a module declares it, the whole test class is skipped, whatever `failOnSkip` says |
| `bootstrapper` and `loader` of an external plugin | Do not run |
| Running a command during startup | Do not do this. Commands registered later would not work |
| UltiCloud, update checks, bStats | There is no network access; none of them runs |
| Kicking a player | Does not fire `PlayerQuitEvent`. Bring the player back with `server.addPlayer(player)` |

::: warning Do not use isOnline() to decide about items when a player quits
A quit ends the player's tasks early. In the callback of such a task, `player.isOnline()` is `false` in a test, but `true` on a real server, where the player data has already been saved. An item given at that moment is lost, so record it and give it when the player returns.
:::

### Several class directories {#extra-class-directories}

A few projects pack several class directories into one module JAR. By default a test only reads the directory of the main class. Declare each other directory with one class from it:

```java
@UltiToolsTest(value = MyModule.class, additionalModuleCodeSources =
        @UltiToolsTest.ModuleCodeSource(module = MyModule.class, marker = ClassInTheOtherDirectory.class))
```
