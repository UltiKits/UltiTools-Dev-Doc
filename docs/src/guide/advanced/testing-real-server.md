# Real-server tests

A real-server test installs your packaged JAR on a real Paper server. It then checks whether the JAR loaded, whether the commands are registered and whether data survives a restart. The test kit downloads and starts Paper itself. You need no Minecraft client. It works for modules and external plugins.

The dependencies are the same as for [in-process tests](./testing#dependencies).

## Add Failsafe {#failsafe}

These tests must run after packaging, so use Maven Failsafe. End the class names with `IT` and add the plugin to `<plugins>`:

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

`mvn test` does not run them; `mvn verify` does. If your JAR is not in the default place, set the system property `ultitools.test.moduleJar` to its path.

## Choose the server <Badge type="info" text="7.19+" /> {#server-version}

Without a setting, the tests run on the newest Paper build that UltiTools supports. Two system properties choose another server and its Java, so the same tests can run on several versions:

```bash
mvn verify -Dultitools.test.paperServer=1.21.8 -Dultitools.test.paperJava=/path/to/jdk-21
```

| `ultitools.test.paperServer` | Server |
|---|---|
| `1.21.8` | The Paper build that UltiTools supports for this Minecraft version |
| `26.3-258` | This Paper build, also of a version that UltiTools does not support |
| `https://host/server.jar#sha256=<64 hex digits>` | Any server based on Paper, such as a Purpur build |
| `servers/paper.jar` | A JAR on your computer. A relative path starts at the project directory |

`ultitools.test.paperJava` is the directory of a Java installation, the one that contains `bin/java`. Minecraft 1.21 servers run on Java 21, and Minecraft 26 servers need Java 25. Without this property, the server uses the Java that runs the tests.

- The tests themselves always need JDK 25. Compile your project for the [oldest Java you test](./minecraft-versions#build).
- The first run with a server downloads it and keeps it for later runs. See [Network](#network).
- Both properties are experimental. A value that cannot be used fails the test with `ULTI-TEST-SERVER-002`, before anything is downloaded.

## Accept the Mojang EULA {#eula}

Without consent to the EULA, all real-server tests are skipped.

Read the [Mojang EULA](https://aka.ms/MinecraftEULA) yourself. Only after you have agreed to it may you set the system property `ultitools.test.acceptMojangEula=true` or the environment variable `ULTITOOLS_ACCEPT_MOJANG_EULA=true`. The agreement is between you and Mojang. The test kit cannot accept it for you.

In CI, also set `ultitools.test.requireServerTests=true`. Then a missing EULA setting makes the tests fail instead of skipping them silently.

## First test {#first-test}

::: code-group

<<< @/../examples/src/test/java/com/example/server/WelcomeServerIT.java [Module]

<<< @/../examples/src/test/java/com/example/server/GreetServerIT.java [External plugin]

:::

Pass the `name` from `plugin.yml` to `assertModuleLoaded`. All tests of a class share one server.

| Method | What it does |
|---|---|
| `assertModuleLoaded(name)` | This module is running |
| `assertExternalPluginConnected()` | Your external plugin is enabled and connected |
| `assertCommandRegistered(command)` | The command is registered |
| `console(command)` | Runs a command as the console and returns the immediate reply |
| `assertNoErrors()` | No error and no exception was logged since startup |

- The result of `console` contains no broadcasts and no output that appears later.
- When you log an exception, pass the exception object to the logger and do not print the stack trace yourself. `assertNoErrors()` can only recognize it reliably then.
- As of v7.19.0, `assertNoErrors()` ignores the three lines about the EULA that older Paper builds log at every start.
- To allow a harmless error, write `@UltiToolsServerTest(allowedErrors = "text from the first line of the error")`.
- The files of each run are in `target/ultitools-server/<class name>/`. The log is `console.log`.

If an external plugin uses `paper-plugin.yml`, declare the dependency like this. An optional dependency is refused:

```yaml
dependencies: {server: {UltiTools: {load: BEFORE, required: true, join-classpath: true}}}
```

The JAR of an external plugin must not be named `UltiTools-API.jar` or `UltiTools-TestProbe.jar`. The test kit uses these names.

## Additional JARs {#extra-jars}

List other modules or plugins you need in `alsoInstall`:

```java
@UltiToolsServerTest(alsoInstall = {
        "com.example:economy-module",         // a JAR from the test dependencies
        "test-dependencies/companion.jar"     // a path relative to the project directory
})
```

- For `groupId:artifactId`, declare the dependency in your build file with scope `test` or `provided`. This only finds JARs that were built with Maven. Use a path for others.
- The descriptor inside the JAR decides whether it is a module or a plugin. The test kit puts it in the right directory.

### From a URL <Badge type="info" text="7.10+" /> {#jar-from-a-url}

For a JAR that is in no Maven repository, give its address and its SHA-256:

```java
@UltiToolsServerTest(alsoInstall = "https://downloads.example.org/helper-2.4.jar"
        + "#sha256=<64 hex digits>")
```

The file is kept after the download, so later runs need no network. If the content does not match the SHA-256, the test fails.

## Start with existing files <Badge type="info" text="7.10+" /> {#start-with-existing-files}

To find out whether the new version still reads the data of an old one, name a directory in `seed`. It is copied to the server directory before startup:

<<< @/../examples/src/test/java/com/example/server/UpgradeIT.java#seed{java}

The directory has the layout of a server: module data in `plugins/UltiTools/`, the data of an external plugin in `plugins/<plugin name>/`, worlds in `world/`. Copy them from a stopped server. The originals do not change.

Do not include data of real players or any credentials. These files are refused, and the test fails with `ULTI-TEST-SERVER-028`:

| File | Reason |
|---|---|
| `.ultikits` at the top level | It contains UltiCloud credentials and pending module changes |
| JARs in `plugins/`, `plugins/update/` or `plugins/UltiTools/plugins/` | They would load next to the JAR under test. Use `alsoInstall` instead |
| `console.log` and `results.jsonl` at the top level | The test kit writes these files itself |

The settings in `server.properties` apply, except `server-ip` and `server-port`, which the test kit sets.

## Restart the server <Badge type="info" text="7.14+" /> {#restart-the-server}

Is the data still there after a crash? Crash the server once to find out:

<<< @/../examples/src/test/java/com/example/server/GuildRestartIT.java

An external plugin uses the same code. Call `assertExternalPluginConnected()` again after each start.

![The six steps of a restart test. Store data, check that there are no errors, crash or stop, start again with the same files, check the data, and check for errors again.](./diagrams/server-restart-test.svg)

| Method | What it does |
|---|---|
| `stop()` | Shuts down normally and disables all plugins |
| `kill()` | Ends the process at once, like a crash. Nothing is saved |
| `start()` | Starts again in the same directory |
| `restart()` | `stop()`, then `start()` |

Leaving out a step can give you a wrong pass:

- `console` does not wait for a command with `@RunAsync`. Wait for its result before you call `kill()`.
- Add a control: a value you deliberately do not save must be gone after the crash.
- Call `assertNoErrors()` before `kill()` too. A crash can lose the last lines of the log.
- To find errors during shutdown, call `stop()` and then `assertNoErrors()`. The log of the automatic shutdown at the end is not checked.
- During shutdown, Paper itself sometimes logs `Accessing poi chunk off-main`, followed by `Error executing task on Server`. `assertNoErrors()` ignores both, unless the stack trace contains code of a plugin.
- Start the server again before a test ends, use different values in each test, and do not run these tests in parallel.
- Players have to `join` again after a restart. A normal shutdown does not fire `PlayerQuitEvent` for players who are online. Code that saves only in this event loses data.

`kill()` is not a power failure: what was already written to a file is still there.

## Test players <Badge type="info" text="7.10+" /> {#test-players}

`server.join` lets a player enter the server, run commands and click:

<<< @/../examples/src/test/java/com/example/server/ShopPlayerIT.java

| Method | What it does |
|---|---|
| `command(command)` | Runs a command as the player and returns when it has run |
| `awaitScreen(title)` | Waits up to 30 seconds for a chest menu with exactly this title |
| `click(slot)` | Left-clicks and returns when the server has handled it |
| `clickAndDisconnect(slot)` | Clicks and leaves in the same tick |
| `disconnect()` | Leaves the server |
| `offersCommand(command)` | Whether the player's command completion contains this command |

- To test "left right after the click", use `clickAndDisconnect`. Separate calls of `click` and `disconnect` are not in the same tick.
- Command completion is updated a little after a permission change. Call `offersCommand` repeatedly until it shows what you expect.
- A normal player who runs about ten commands in a row is kicked for spam. Run `server.console("op Alex")` first.
- The whitelist is off by default. If `server.properties` in your `seed` sets `white-list`, that value applies.

Test players are experimental. They do not use a real network or check an account, do not move, and do not record the chat messages they receive. They cannot show you the screen either. Use a real client for these.

## Settings {#settings}

| System property | Meaning | Default |
|---|---|---|
| `ultitools.test.skipServerTests` | Skip all real-server tests | `false` |
| `ultitools.test.requireServerTests` | Fail instead of skipping without EULA consent | `false` |
| `ultitools.test.moduleJar` | The JAR to test | The build output |
| `ultitools.test.paperServer` <Badge type="info" text="7.19+" /> | [The server to test on](#server-version) | The newest supported Paper |
| `ultitools.test.paperJava` <Badge type="info" text="7.19+" /> | The Java installation that runs the server | The Java of the tests |
| `ultitools.test.paperJvmArgs` | JVM arguments of the server, separated by spaces, for example `-Xmx1g` | None |
| `ultitools.test.paperCacheDirectory` | Where the downloaded Paper is kept | `~/.cache/ultitools-testkit/paper` |
| `ultitools.test.probeTimeoutSeconds` | How long each query waits for the server | 10 seconds |
| `ultitools.test.paperDownloadIdleTimeoutSeconds` | How long a download may receive nothing | 30 seconds |
| `ultitools.test.paperBundleTimeoutSeconds` | Limit for preparing Paper the first time | 180 seconds |
| `ultitools.test.paperCacheLockTimeoutSeconds` | How long to wait for other tests that use the cache | 600 seconds |

The limits for starting and stopping are in the annotation: `startupTimeoutSeconds` (default 180) and `shutdownTimeoutSeconds` (default 30).

## Network {#network}

A CI behind a firewall has to allow these hosts:

| When | Host |
|---|---|
| Preparing Paper the first time | `fill.papermc.io`, `fill-data.papermc.io`, `piston-data.mojang.com` |
| The server is given as a URL, first run | The host in that URL |
| Every run | `maven-central.storage-download.googleapis.com` |

If the Mojang services cannot be reached, the log has one extra error about a public key. Make sure it really is this line before you allow it:

```java
@UltiToolsServerTest(allowedErrors = "Failed to request Minecraft Services public key")
```

If a test fails with a number that begins with `ULTI-TEST-SERVER-`, [Testing](./testing#skipped-tests-and-diagnostics) shows how to look it up.
