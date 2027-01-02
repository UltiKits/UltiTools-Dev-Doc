---
description: "Write one module or plugin JAR that runs on Paper 1.21.8 to 26.3: build settings, checking for a feature, and testing on several servers."
---

# One JAR for Several Minecraft Versions

As of v7.19.0, UltiTools runs on [Paper 1.21.8 to 26.3](./older-servers#servers). This page shows how to write a JAR that works on all of them. It applies to modules and [external plugins](./external-plugin-api).

## Which Servers Your JAR Runs On {#range}

| Compiled for | Runs on |
|---|---|
| Paper 26.3 and Java 25, as in [Quick Start](../quick-start) | Paper 26.1.2, 26.2 and 26.3, unless it uses something that only 26.3 has |
| Paper 1.21.8 and Java 21 | Every supported version |

If you do not want to support 1.21:

- Module: you have nothing to change. A module for UltiTools 7.18 or older needs no new build for Paper 26.1.2 and 26.2 either.
- External plugin: check the Paper `api-version` in the descriptor. If it is newer than the server in `plugin.yml`, Paper refuses the plugin. It does not check this in `paper-plugin.yml`. If yours is `'26.3'`, change it to `'26.1.2'` and build the JAR again.

Servers on 1.21 usually run Java 21, which cannot load a class that was compiled for Java 25.

## Build Settings {#build}

Change these parts of your build file. Keep the rest as it is:

::: code-group

```xml [pom.xml]
<properties>
  <maven.compiler.release>21</maven.compiler.release>
  <maven.compiler.testRelease>25</maven.compiler.testRelease>
</properties>

<dependency>
  <groupId>io.papermc.paper</groupId>
  <artifactId>paper-api</artifactId>
  <version>1.21.8-R0.1-SNAPSHOT</version>
  <scope>provided</scope>
</dependency>
```

```kotlin [build.gradle.kts]
dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.8-R0.1-SNAPSHOT")
}

tasks.compileJava {
    options.release = 21
}
```

:::

- The Paper API for 1.21.8 is a snapshot. If your Paper repository in `pom.xml` contains `<snapshots><enabled>false</enabled></snapshots>`, delete that line.
- Your code can use the language and the classes of Java 21. The tests use Java 25, because the test kit needs it.
- With UltiTools-API 7.19.0 or newer, JDK 21 is enough to compile. To use the test kit, you need JDK 25.
- In a module, `api-version` can stay as it is. It is the [version of UltiTools](./module-versioning#version-selection-by-api-level), not of Paper.
- In an external plugin, set the Paper `api-version` in the descriptor to the oldest version you support, such as `'1.21.8'`.

## Checking for a Feature {#check}

Compiling against 1.21.8 stops you from calling a newer method by mistake. To use something newer where the server has it, ask for that feature. Do not compare version numbers.

| What may be missing | How to check |
|---|---|
| An item or block | `Material.matchMaterial("copper_torch")` returns `null` if the server does not have it |
| A class or a method | Look it up once by its name, as below |
| An event | Get its class with `Class.forName` and register it with `PluginManager.registerEvent`. In a module, unregister it in `onUnregister()` |

This example puts a player's head into text. Paper can do this from 1.21.9:

<<< @/../examples/src/main/java/com/ultikits/docs/versions/HeadText.java

On Paper 1.21.8, `HeadText.of(...)` returns an empty text, and the rest of the message looks the same.

- Decide what the player gets without the feature, and test that too.
- Pages of UltiTools check by themselves. If you use `UiIcon.head(...)` or an item icon on a page, you need no check. See [what older versions lack](./older-servers#missing).
- Paper can also remove something in a new version. So test on the newest version too, not only on the oldest.

### The warning about missing names {#warning}

UltiTools 7.19.0 and newer read the class files of every running module. If the module uses a class, method or field that the server or UltiTools does not have, the [server owner gets a warning](../server/modules#missing-on-server). The module still runs.

The warning also names a method that you call only after checking the server version. To avoid that, write the use in one of these ways:

- Look up the class, method or field by its name, as `HeadText` does.
- Put the use into a class of its own, and catch the error there. A missing method throws `NoSuchMethodError`, a missing field `NoSuchFieldError`, and a missing class `NoClassDefFoundError`.

| Checked | Not checked |
|---|---|
| The package of your main class, up to its first three parts, and the packages below it. For `org.example.shop.core.Main` that is `org.example.shop` | Your classes in other packages, such as `org.example.common` |
| Classes, methods and fields that your code uses directly | Names used through reflection |
| | Packages named `lib`, `libs`, `shade`, `shaded` or `relocated`, and other libraries in the JAR |
| | [External plugins](./external-plugin-api) |

A class from a plugin that your module lists under `depend` or `softdepend` does not count as missing. For a module in `plugins/`, UltiTools reads `paper-plugin.yml` instead. No warning does not prove that the module works, so test it on the versions you support.

## Testing on Several Servers {#test}

An [in-process test](./testing-in-process#older-paper-api) always simulates the newest supported version. It needs one more setting when you compile against 1.21.8, and it does not show whether your code works on 1.21.8.

For that, run your [real-server tests](./testing-real-server#server-version) once for each version, without changing them:

```bash
mvn verify -Dultitools.test.paperServer=1.21.8 -Dultitools.test.paperJava=/path/to/jdk-21
mvn verify -Dultitools.test.paperServer=26.3 -Dultitools.test.paperJava=/path/to/jdk-25
```

Test at least the oldest and the newest version you support.

### GitHub Actions {#ci}

This workflow runs the tests on three servers at the same time:

```yaml
name: Server tests

on: [push, pull_request]

permissions:
  contents: read

jobs:
  paper:
    runs-on: ubuntu-latest
    strategy:
      matrix:
        include:
          - { server: '1.21.8', java: JAVA_HOME_21_X64 }
          - { server: '1.21.11', java: JAVA_HOME_21_X64 }
          - { server: '26.3', java: JAVA_HOME_25_X64 }
    steps:
      - uses: actions/checkout@v7
      - uses: actions/setup-java@v6
        with:
          distribution: temurin
          java-version: |
            21
            25
      - name: Test on one server
        env:
          SERVER: ${{ matrix.server }}
          JAVA_VARIABLE: ${{ matrix.java }}
        run: >
          mvn -B verify
          -Dultitools.test.requireServerTests=true
          "-Dultitools.test.paperServer=$SERVER"
          "-Dultitools.test.paperJava=${!JAVA_VARIABLE}"
```

The tests run on JDK 25, the last one in the list. The workflow fails until you [accept the Mojang EULA](./testing-real-server#eula) yourself, for example with the environment variable on that page.

## Telling Server Owners {#announce}

Write the Minecraft versions you tested into your README and on the [download page](./plugin-sites). UltiTools cannot read them from the JAR of a module.
