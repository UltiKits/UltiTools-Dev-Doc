---
footer: false
---

# Quick Start

This guide builds a module for UltiTools-API 7.12 and verifies it with `/hellomodule hello`.

If you are building a regular Paper `JavaPlugin` instead of a module, start with the [External Plugin API](/guide/advanced/external-plugin-api).

## Prerequisites

As of v7.0.0, use JDK 25 and Maven to build the module. Test it on a server running UltiTools 7.12 in the [framework's target environment](/guide/introduction#runtime-requirements). Put the UltiTools framework JAR in the server's `plugins/` directory; the module JAR goes in a different directory, described below. The [Paper downloads page](https://papermc.io/downloads/paper) offers the latest builds; to reproduce the exact Paper 26.3 build 258 target, use its [official build record](https://fill.papermc.io/v3/projects/paper/versions/26.3/builds/258) and follow the JAR URL in `downloads.server:default.url`. Starting the framework requires network access to resolve its runtime libraries unless they are already cached.

Download the framework JAR from the [v7.12.2 release on GitHub](https://github.com/UltiKits/UltiTools-Reborn/releases/tag/v7.12.2) or from [Maven Central](https://repo.maven.apache.org/maven2/com/ultikits/UltiTools-API/7.12.2/UltiTools-API-7.12.2.jar). This JAR is the Paper plugin. A module that declares API level `770` requires UltiTools 7.7.0 or later.

## Project Setup

Create the files below in a new `HelloModule` directory. [UltiKits CLI 3.1.0 or later](./advanced/ultikits-cli) scaffolds projects for 7.0 and 7.1. You can also set up 7.12 manually as shown below.

For later 7.x releases, use this temporary workaround with CLI 3.1.0 or later. Accept `7.1.0`, then set both `ultitools.version` and `ultitools.testkit.version` in the generated `pom.xml` to the target release (for example `7.12.2`). For a module, raise `api-version` in `plugin.yml` only if you use API added after 7.1. Set it to the oldest API level you need.

### Initial Project Layout

```text
pom.xml
src/main/
├── java/com/example/hellomodule/
│   └── HelloModule.java
└── resources/
    ├── plugin.yml
    └── messages/
        ├── en.yml
        └── zh.yml
```

### Maven Build

Use this `pom.xml` to build against UltiTools-API 7.12.2. The `provided` dependencies are not bundled in the module JAR; UltiTools and Paper supply their APIs on the server.

```xml
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
  <groupId>com.example.hellomodule</groupId>
  <artifactId>HelloModule</artifactId>
  <version>1.0.0</version>
  <properties>
    <java.version>25</java.version>
    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
    <ultitools.version>7.12.2</ultitools.version>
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
        <configuration><release>${java.version}</release></configuration>
      </plugin>
    </plugins>
  </build>
</project>
```

Filter only `plugin.yml` so Maven expands its version but leaves `${…}` and `@…@` in messages and configuration untouched.

### Lombok

HelloModule needs no Lombok. For module or external plugin examples that import `lombok.*`, add this dependency inside `<dependencies>`.

```xml
<dependency>
  <groupId>org.projectlombok</groupId>
  <artifactId>lombok</artifactId>
  <version>1.18.48</version>
  <scope>provided</scope>
</dependency>
```

On JDK 25 the dependency alone does not generate methods. Add this processor path inside the `maven-compiler-plugin` configuration alongside `<release>`. If you already have `annotationProcessorPaths`, append just the `path` entry.

```xml
<annotationProcessorPaths>
  <path>
    <groupId>org.projectlombok</groupId>
    <artifactId>lombok</artifactId>
    <version>1.18.48</version>
  </path>
</annotationProcessorPaths>
```

### Module Descriptor

Place `plugin.yml` in `src/main/resources/` so Maven puts it at the JAR root. Set `name` to the module name and `main` to the fully qualified name of its concrete `UltiToolsPlugin` subclass. Set `version` to the module's own version; Maven resource filtering replaces `${project.version}` in this example. `source-language` is optional and defaults to `en`.

```yaml
name: HelloModule
version: '${project.version}'
main: com.example.hellomodule.HelloModule
api-version: 770
source-language: en
```

As of v7.0.0, `api-version` is required. It is the minimum UltiTools API level the module supports, not the Paper version or the module's own version. The framework accepts integer levels from `700` through its own level, inclusive. UltiTools `7.10.0` has API level `71000`; this example keeps `770` to support `7.7.0` as well. From 7.10.0 on the number is built differently; see the table in [Module Versioning](./advanced/module-versioning#version-selection-by-api-level).

### Module Entry Point

Write `src/main/java/com/example/hellomodule/HelloModule.java`. `@UltiToolsModule` enables automatic registration of supported components in the scanned package. Implement `registerSelf()` and return `true` to accept startup. `onReload()` and `onUnregister()` are optional hooks for custom reload and cleanup work.

As of v7.2.0, UltiTools reserves entity ownership, builds the container and [validates player caches](./advanced/player-cache) before calling `registerSelf()`. Framework-managed tasks, caches, event handlers, commands and listeners are registered after that hook succeeds. If loading fails, UltiTools rolls back its own registrations and retains the original failure, with any cleanup failures attached as suppressed exceptions. Undo side effects created by your own code explicitly.

On unload, UltiTools waits for in-flight framework async commands within the [command wait allowance](./essentials/cmd-executor#execution-threads-and-unload), stops the module's UI sessions and tasks, and removes cache registrations before `onUnregister()`. It closes the container after the hook.

As of v7.2.0, unloading also clears the module's data scope. If the static `instance` field still points to this module, UltiTools clears it too: a `getInstance()` accessor backed by that field returns `null` after unload. A same-name replacement keeps its own instance and data scope.

```java
package com.example.hellomodule;

import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.UltiToolsModule;

@UltiToolsModule(scanBasePackages = "com.example.hellomodule")
public class HelloModule extends UltiToolsPlugin {
    @Override
    public boolean registerSelf() {
        return true;
    }
}
```

## First Command

As of v7.0.0, UltiTools turns `@CmdExecutor` and `@CmdMapping` into a Brigadier command tree and registers it through Paper. Add `src/main/java/com/example/hellomodule/HelloCommand.java` in the scanned package. `@CmdSender` supplies the player or console sender, and `BaseCommandExecutor` requires a `handleHelp` override (optional as of v7.10.0; see [Generated help](/guide/essentials/cmd-executor#generated-help)). See [Command Executor](/guide/essentials/cmd-executor) for arguments and permissions.

```java
package com.example.hellomodule;

import com.ultikits.ultitools.abstracts.command.BaseCommandExecutor;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.command.CmdExecutor;
import com.ultikits.ultitools.annotations.command.CmdMapping;
import com.ultikits.ultitools.annotations.command.CmdSender;
import com.ultikits.ultitools.text.Messages;
import org.bukkit.command.CommandSender;

@CmdExecutor(alias = {"hellomodule"})
public class HelloCommand extends BaseCommandExecutor {
    @Autowired
    private Messages messages;

    @CmdMapping(format = "hello")
    public void hello(@CmdSender CommandSender sender) {
        messages.send(sender, messages.key("command.hello"));
    }

    @Override
    protected void handleHelp(CommandSender sender) {
        messages.send(sender, messages.key("command.help"));
    }
}
```

## Player-Facing Text

As of v7.0.0, `Messages` and `messages/<locale>.yml` are the only text system. Put these UTF-8 catalogues under `src/main/resources/`. `messages.key("command.hello")` refers to the module's own key; the catalogue value uses MiniMessage to colour the greeting. By default (`language: auto`), a player sees the greeting in their client language if the module has a matching catalogue; otherwise UltiTools tries the fallback language. See [Messages and Languages](/guide/essentials/messages).

```yaml
# src/main/resources/messages/en.yml
command:
  hello: '<green>Hello from HelloModule!</green>'
  help: 'Usage: /hellomodule hello'
```

```yaml
# src/main/resources/messages/zh.yml
command:
  hello: '<green>HelloModule 向你问好！</green>'
  help: '用法：/hellomodule hello'
```

## Build and Installation

From the module project directory, run:

```bash
mvn clean package
```

Maven writes `target/HelloModule-1.0.0.jar`. For a local build, stop the server, place the JAR in `plugins/UltiTools/plugins/` (create it if needed), and start the server again. When replacing your own build, remove the old copy while the server is stopped.

As of v7.0.0, `/upm install <module>`, `/upm update <module>` and `/upm uninstall <module>` queue changes for the next restart; they do not change the running modules. Use `/upm install` for a compatible module in the UltiCloud catalogue, not for the local JAR you just built. See [Module Versioning](/guide/advanced/module-versioning#updating-and-uninstalling-on-a-server) for the queue and `/upm pending`.

As of v7.0.0, Bukkit `/reload` is not supported, and `/ul reload` does not load new JARs or apply queued changes. Restart the server fully after changing a JAR.

## Verify Installation

After startup, run `ul list` in the server console (or `/ul list` as an operator in game). The output should include `HelloModule 1.0.0`. In game, run `/hellomodule hello`; the reply is `Hello from HelloModule!` in English or `HelloModule 向你问好！` in Chinese. As of v7.13.0, a module that did not start appears below the loaded ones, with [the reason and how to fix it](./advanced/startup-phases#did-not-start). On earlier versions, or if the reason is not enough, check the server startup log. If the module is loaded but the command is missing, verify that `HelloCommand` is in the scanned package.

## 6.x Documentation

For a project targeting 6.x, use the [archived v6.5.0 quick start](/v6.5.0/guide/quick-start.html) and the [older-server guide](/guide/advanced/older-servers). To move an existing 6.x module, see [Migrating from UltiTools 6.x](/guide/advanced/upgrading-to-7).
