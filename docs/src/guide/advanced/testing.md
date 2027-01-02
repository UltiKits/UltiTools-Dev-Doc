---
description: "Test a module or Paper plugin without a Minecraft client. Choose between unit, in-process and real-server tests, and write the first one."
---

# Testing

The test kit `com.ultikits:ultitools-testkit` runs your code without a Minecraft client. It works for modules and external plugins. It is optional and still experimental, so its API may change.

## Choose a kind of test {#choose}

![How to choose a test. Code that does not need UltiTools gets a unit test. Code that needs UltiTools, but not the JAR, a restart or real Paper, gets an in-process test. For those, write a real-server test.](./diagrams/choose-a-test.svg)

| What you want to test | Kind of test |
|---|---|
| The calculations, storage and payments of one service that the test creates itself | [Unit test](./testing-units) |
| Whether your language files have the same keys and arguments | [Unit test](./testing-units#message-files) |
| Commands, messages, logs, scheduled tasks, UI, configuration, storage failures | [In-process test](./testing-in-process) |
| Whether the packaged JAR loads, and whether data survives a restart or a crash | [Real-server test](./testing-real-server) |

None of them shows what a player sees. Look at your UI in a real client before a release.

Start with the in-process test below. Most tests are of this kind.

## Dependencies

Use JDK 25 to write and run tests, whichever server you test. Only the server of a real-server test can [use another Java](./testing-real-server#server-version) <Badge type="info" text="7.19+" />. Merge this into your build file:

::: code-group

```xml [pom.xml]
<properties>
  <maven.compiler.release>25</maven.compiler.release>
  <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
  <ultitools.version>7.18.0</ultitools.version>
  <ultitools.testkit.version>7.18.0</ultitools.testkit.version>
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

```kotlin [build.gradle.kts]
plugins {
    java
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

val paperApi = "io.papermc.paper:paper-api:26.3.build.258-stable"
val ultiToolsApi = "com.ultikits:UltiTools-API:7.18.0"

dependencies {
    compileOnly(ultiToolsApi)
    compileOnly(paperApi)
    testImplementation("com.ultikits:ultitools-testkit:7.18.0")
    testImplementation(ultiToolsApi)
    testImplementation(paperApi)
    testImplementation("org.junit.jupiter:junit-jupiter:6.1.3")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:6.1.3")
}

// The test kit reads the descriptor and messages/ from the class directory.
sourceSets.main {
    output.setResourcesDir(java.classesDirectory)
}

tasks.test {
    useJUnitPlatform()
}
```

:::

- The first two parts of the test kit version and the UltiTools-API version must be the same, for example 7.18 for both. Otherwise the tests fail at once. The last part may differ: if there is no test kit with the same number, use the newest one of that line.
- Declare the Paper API yourself. The test kit does not bring it. If you compile against an older version than here, [give the tests the newest one](./testing-in-process#older-paper-api).
- If you also depend on MockBukkit directly, put the test kit before it.
- In Maven, pin the version of Surefire. A very old Surefire does not run JUnit 5 and later, and the build still succeeds. With `failIfNoTests`, a build that runs no tests fails.

A project created with the [CLI](./ultikits-cli) already has all of this.

## In-process module tests

This test starts the real UltiTools and your module, lets a player run `/welcome` and checks the message:

<<< @/../examples/src/test/java/com/example/welcome/WelcomeCommandTest.java#example

`WelcomeModule` is your [module main class](./ulti-tools-plugin). Put the test class in `src/test/java` and run `mvn test` or `gradle test`.

- A test class can inject the services of the module with `@Autowired`.
- `ServerMock` is the simulated server. Declare it as a parameter of a test method to get it.
- One test class uses one server, and classes do not affect each other. The test kit starts and stops the server.
- If your module depends on others, list them all, the ones it needs first: `@UltiToolsTest({BaseModule.class, WelcomeModule.class})`. A module that you only have as a JAR cannot be tested this way; use a [real-server test](./testing-real-server#extra-jars).

## In-process external plugin tests

List an external plugin in `externalPlugins`. This test is for the plugin of the [External plugin API](./external-plugin-api) page:

<<< @/../examples/src/test/java/com/example/greet/GreetCommandTest.java

- The main class must not be `final` and needs a `public` constructor without parameters. A class without a constructor has one.
- `plugin.yml` must declare `depend: [UltiTools]`. For `paper-plugin.yml`, see [the dependency in the descriptor](./external-plugin-api).
- Your plugin calls `UltiToolsAPI.connect(this)` in `onEnable()` itself. The test kit does not connect it for you.

A test class cannot inject the services of an external plugin. Get them from the plugin:

<<< @/../examples/src/test/java/com/example/greet/GreetingServiceTest.java#bean{java}

Two more features work for modules only: [replacing a service](./testing-in-process#replace-a-service) and [changing a setting](./testing-in-process#change-a-setting).

## Skipped tests and diagnostics

**A skipped test does not count as failed, but it checked nothing.** If your code calls a Bukkit method that MockBukkit does not implement yet, the test is skipped. Set this property in CI to make it fail instead:

::: code-group

```bash [Maven]
mvn test -Dultitools.test.failOnSkip=true
```

```kotlin [build.gradle.kts]
tasks.test {
    useJUnitPlatform()
    systemProperty("ultitools.test.failOnSkip", "true")
}
```

:::

The test kit cannot see an unimplemented method that a scheduled task calls. Check the result of the task, not only that nothing failed.

Every error of the test kit has a number, such as `ULTI-TEST-INPROC-002`, and says what to do. The JAR of the test kit contains longer explanations. Unpack them with the [`docs` goal of the Maven plugin](./maven-plugin#docs-and-migration).

| What you see | Cause and fix |
|---|---|
| A message shows a key such as `welcomemodule:welcome.greeting` | The language files are not in the class directory. In Gradle, add `setResourcesDir` as above |
| `NoClassDefFoundError: org/bukkit/Server` | The Paper API is not declared |
| There is a `plugin.yml`, but the descriptor is not found | `main:` differs from the class in the test, or Gradle lacks `setResourcesDir` |
| The whole test class is skipped with `ULTI-TEST-INPROC-004` | The module declares [bootstrap content](./startup-phases), which needs a real-server test |

## Where old links went {#moved}

This page was split into four.

| Old section | Now at |
|---|---|
| Messages and scheduled work | [Messages](./testing-in-process#messages){#messages-and-scheduled-work .moved-anchor}, [Time](./testing-in-process#time) |
| Clock | [Time](./testing-in-process#clock){#clock .moved-anchor} |
| Dialog tests | [Dialogs](./testing-in-process#dialogs){#dialog-tests .moved-anchor} |
| Message files | [Language files](./testing-units#message-files){#message-files .moved-anchor} |
| Module bean replacements | [Replace a service](./testing-in-process#replace-a-service){#module-bean-replacements .moved-anchor} |
| Module configuration overrides | [Change a setting](./testing-in-process#change-a-setting){#module-configuration-overrides .moved-anchor} |
| SQLite data, Storage failures | [Storage](./testing-in-process#storage){#sqlite-data .moved-anchor}, [Storage failures](./testing-in-process#storage-failures){#storage-failures .moved-anchor} |
| Unit tests without UltiTools | [Unit tests](./testing-units){#unit-tests-without-ultitools .moved-anchor} |
| Payments, Scheduled work | [Payments](./testing-units#payments){#payments .moved-anchor}, [Scheduled tasks](./testing-units#scheduled-tasks){#scheduled-work .moved-anchor} |
| Differences from a real server | [Differences from a real server](./testing-in-process#differences){#differences-from-a-real-server .moved-anchor} |
| Stricter checks, Differences in behavior | [Stricter checks](./testing-in-process#differences){#stricter-checks .moved-anchor}, [Behavior](./testing-in-process#differences){#differences-in-behavior .moved-anchor} |
| Features unsupported in process | [Unsupported features](./testing-in-process#differences){#features-unsupported-in-process .moved-anchor} |
| Additional module class directories | [Several class directories](./testing-in-process#extra-class-directories){#additional-module-class-directories .moved-anchor} |
| Headless Paper tests | [Real-server tests](./testing-real-server){#headless-paper-tests .moved-anchor} |
| Additional JARs, JAR from a URL | [Additional JARs](./testing-real-server#extra-jars){#additional-jars .moved-anchor}, [From a URL](./testing-real-server#jar-from-a-url){#jar-from-a-url .moved-anchor} |
| Start with existing files | [Start with existing files](./testing-real-server#start-with-existing-files){#start-with-existing-files .moved-anchor} |
| Restart the server | [Restart the server](./testing-real-server#restart-the-server){#restart-the-server .moved-anchor} |
| Test players | [Test players](./testing-real-server#test-players){#test-players .moved-anchor} |
| Paper JVM and cache, Network access and timeouts | [Settings](./testing-real-server#settings){#paper-jvm-and-cache .moved-anchor}, [Network](./testing-real-server#network){#network-access-and-timeouts .moved-anchor} |
