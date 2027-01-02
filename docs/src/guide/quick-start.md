---
description: "Write your first UltiTools module step by step: create the project, build the JAR, install it on a Paper server and run its command."
footer: false
---

# Quick Start

Write your first module, install it on a server, and see its answer to `/hellomodule hello`.

Are you writing an ordinary Paper plugin and not a module? Start with the [External plugin API](/guide/advanced/external-plugin-api).

## Prerequisites

- JDK 25, and Maven or Gradle.
- A Paper 26.3 server from the [Paper download page](https://papermc.io/downloads/paper). This guide was checked with [build 258](https://fill.papermc.io/v3/projects/paper/versions/26.3/builds/258). As of v7.19.0, the module also runs on Paper 26.1.2 and 26.2. For 1.21, see [One JAR for Several Minecraft Versions](./advanced/minecraft-versions).
- UltiTools 7.18.0 from [GitHub](https://github.com/UltiKits/UltiTools-Reborn/releases/tag/v7.18.0) or [Maven Central](https://repo.maven.apache.org/maven2/com/ultikits/UltiTools-API/7.18.0/UltiTools-API-7.18.0.jar), placed in the server's `plugins/`. The first start downloads libraries, so it needs network access.

## Project Setup

The fastest way is to generate the project with the [UltiKits CLI](./advanced/ultikits-cli):

```bash
npm install -g @ultikits/cli@latest
ultikits create
```

The project already has a command, messages and tests. Continue with [Build and Installation](#build-and-installation).

If you want to write every file yourself, follow the steps below.

### Initial Project Layout

```text
HelloModule/
├── pom.xml
└── src/main/
    ├── java/com/example/hellomodule/
    │   ├── HelloModule.java
    │   └── HelloCommand.java
    └── resources/
        ├── plugin.yml
        └── messages/
            ├── en.yml
            └── zh.yml
```

### Maven Build

```xml
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
  <groupId>com.example.hellomodule</groupId>
  <artifactId>HelloModule</artifactId>
  <version>1.0.0</version>
  <properties>
    <maven.compiler.release>25</maven.compiler.release>
    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
    <ultitools.version>7.18.0</ultitools.version>
  </properties>
  <repositories>
    <repository>
      <id>papermc</id>
      <url>https://repo.papermc.io/repository/maven-public/</url>
    </repository>
  </repositories>
  <dependencies>
    <dependency>
      <groupId>io.papermc.paper</groupId>
      <artifactId>paper-api</artifactId>
      <version>26.3.build.258-stable</version>
      <scope>provided</scope>
    </dependency>
    <dependency>
      <groupId>com.ultikits</groupId>
      <artifactId>UltiTools-API</artifactId>
      <version>${ultitools.version}</version>
      <scope>provided</scope>
    </dependency>
  </dependencies>
  <build>
    <resources>
      <resource>
        <directory>src/main/resources</directory>
        <filtering>true</filtering>
        <includes><include>plugin.yml</include></includes>
      </resource>
      <resource>
        <directory>src/main/resources</directory>
        <filtering>false</filtering>
        <excludes><exclude>plugin.yml</exclude></excludes>
      </resource>
    </resources>
    <plugins>
      <plugin>
        <groupId>org.apache.maven.plugins</groupId>
        <artifactId>maven-compiler-plugin</artifactId>
        <version>3.16.0</version>
      </plugin>
    </plugins>
  </build>
</project>
```

`provided` means that the server already has these libraries, so they do not go into your JAR. Maven fills in `${…}` only in `plugin.yml`, which leaves similar text in your messages and configuration alone.

### Gradle Build {#gradle}

With Gradle, write these two files instead of `pom.xml`:

::: details build.gradle.kts and settings.gradle.kts

```kotlin
// build.gradle.kts
plugins {
    java
}

group = "com.example.hellomodule"
version = "1.0.0"

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("com.ultikits:UltiTools-API:7.18.0")
    compileOnly("io.papermc.paper:paper-api:26.3.build.258-stable")
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

// Fills in the version in plugin.yml only.
tasks.processResources {
    val values = mapOf("project" to mapOf("version" to version))
    inputs.properties("version" to version)
    filesMatching("plugin.yml") { expand(values) }
}
```

```kotlin
// settings.gradle.kts
rootProject.name = "HelloModule"
```

:::

An external plugin uses the same build, but its `plugin.yml` is [written differently](./advanced/external-plugin-api). To write tests, add the [dependencies of the test kit](./advanced/testing#dependencies).

### Module Descriptor

`src/main/resources/plugin.yml`:

```yaml
name: HelloModule
version: '${project.version}'
main: com.example.hellomodule.HelloModule
api-version: 71800
```

| Field | Meaning |
|---|---|
| `name` | The name of the module |
| `version` | The version of the module, filled in by the build |
| `main` | The full name of the main class |
| `api-version` | The oldest UltiTools version you support; `71800` is 7.18.0. An older UltiTools refuses to load the module. It is not the Paper version. [Module versioning](./advanced/module-versioning#version-selection-by-api-level) shows how to write it |

### Module Entry Point

`src/main/java/com/example/hellomodule/HelloModule.java`:

<<< @/../examples/src/main/java/com/example/hellomodule/HelloModule.java

The class can stay empty. UltiTools scans this package and finds your commands, listeners and services. If you have work to do at startup, see [Module main class](./advanced/ulti-tools-plugin).

## First Command

`src/main/java/com/example/hellomodule/HelloCommand.java`:

<<< @/../examples/src/main/java/com/example/hellomodule/HelloCommand.java

`alias` is the command and `format` the part after it, which together make `/hellomodule hello`. `sender` is the player or console that ran it. [Command executor](/guide/essentials/cmd-executor) covers arguments and permissions.

## Player-Facing Text

Text goes into language files, one per language. UltiTools picks the language of the player's client:

::: code-group

<<< @/../examples/src/main/resources/messages/en.yml#hello [messages/en.yml]

<<< @/../examples/src/main/resources/messages/zh.yml#hello [messages/zh.yml]

:::

`<green>` is a color. See [Messages and languages](/guide/essentials/messages) for more.

## Build and Installation

Build the JAR:

::: code-group

```bash [Maven]
mvn clean package
# target/HelloModule-1.0.0.jar
```

```bash [Gradle]
gradle build
# build/libs/HelloModule-1.0.0.jar
```

:::

Stop the server, put the JAR in place and start it again. The two JARs go to different directories:

```text
server/
└── plugins/
    ├── UltiTools-API-7.18.0.jar          ← UltiTools
    └── UltiTools/
        └── plugins/
            └── HelloModule-1.0.0.jar     ← your module
```

Create the directory if it does not exist. To replace the JAR later, stop the server, delete the old one and start again. `/ul reload` does not load a new JAR, and do not use Bukkit's `/reload`.

## Verify Installation

1. Run `ul list` in the console. It shows `HelloModule 1.0.0`.
2. Run `/hellomodule hello` in the game. The answer is `Hello from HelloModule!`.

| What you see | Cause and fix |
|---|---|
| `ul list` says that the module did not start | It also shows the [cause and the fix](./advanced/startup-phases#did-not-start) |
| `ul list` does not show it | The JAR is in the wrong directory; compare the tree above. If that is right, read the startup log |
| The module is there, but not the command | `HelloCommand` is not in the package of the main class |
| The answer is `hellomodule:command.hello` | The language files are not in the JAR; check where `messages/` is |

Next: [commands](/guide/essentials/cmd-executor), [configuration files](/guide/essentials/config-file), [data storage](/guide/essentials/data-storage), [testing](./advanced/testing).

## Appendix: Lombok {#lombok}

The module above does not need Lombok. Set it up only if an example on another page imports `lombok.*`. In Maven, add the dependency:

```xml
<dependency>
  <groupId>org.projectlombok</groupId>
  <artifactId>lombok</artifactId>
  <version>1.18.48</version>
  <scope>provided</scope>
</dependency>
```

On JDK 25 the dependency alone generates no methods. Also name the processor for `maven-compiler-plugin`:

```xml
<annotationProcessorPaths>
  <path>
    <groupId>org.projectlombok</groupId>
    <artifactId>lombok</artifactId>
    <version>1.18.48</version>
  </path>
</annotationProcessorPaths>
```

Put this inside the plugin's `<configuration>`. In Gradle, add two dependencies:

```kotlin
compileOnly("org.projectlombok:lombok:1.18.48")
annotationProcessor("org.projectlombok:lombok:1.18.48")
```

## 6.x Documentation

This page is for 7.x. For 6.x, see the [archived 6.5.0 quick start](/v6.5.0/guide/quick-start.html). To upgrade a module, see [Migrating from UltiTools 6.x](/guide/advanced/upgrading-to-7).
