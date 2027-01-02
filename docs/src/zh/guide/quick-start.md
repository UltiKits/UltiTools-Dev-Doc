---
description: "一步步写出第一个 UltiTools 模块：创建工程、构建 JAR、装到 Paper 服务器上，再运行它的命令。"
footer: false
---

# 快速开始

写出第一个模块，装到服务器上，再用 `/hellomodule hello` 看到它的回复。

你要写的是普通的 Paper 插件而不是模块？请从[外部插件 API](/zh/guide/advanced/external-plugin-api)开始。

## 前置条件

- JDK 25，以及 Maven 或 Gradle。
- 一台 Paper 26.3 服务器，从 [Paper 下载页](https://papermc.io/downloads/paper)下载。本指南用 [build 258](https://fill.papermc.io/v3/projects/paper/versions/26.3/builds/258) 验证。自 v7.19.0 起，写好的模块也能在 Paper 26.1.2 和 26.2 上运行。要支持 1.21，见[一个 JAR 支持多个 Minecraft 版本](./advanced/minecraft-versions)。
- UltiTools 7.18.0，从 [GitHub](https://github.com/UltiKits/UltiTools-Reborn/releases/tag/v7.18.0) 或 [Maven Central](https://repo.maven.apache.org/maven2/com/ultikits/UltiTools-API/7.18.0/UltiTools-API-7.18.0.jar) 下载，放进服务器的 `plugins/`。第一次启动要联网下载运行库。

## 项目创建

最快的办法是用 [UltiKits CLI](./advanced/ultikits-cli) 生成工程：

```bash
npm install -g @ultikits/cli@latest
ultikits create
```

工程里已经有命令、消息和测试，接着看[构建与安装](#构建与安装)就行。

想自己写每个文件，就照下面做。

### 初始目录结构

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

### Maven 构建配置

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

`provided` 表示服务器已经有这些库，不打进你的 JAR。只有 `plugin.yml` 会替换 `${…}`，这样消息和配置里的同类文字不会被改动。

### Gradle 构建配置 {#gradle}

用 Gradle 时，不写 `pom.xml`，写这两个文件：

::: details build.gradle.kts 和 settings.gradle.kts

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

外部插件也用这份配置，只是 `plugin.yml` 要按[外部插件的写法](./advanced/external-plugin-api)来写。要写测试，再加上[测试包的依赖](./advanced/testing#项目依赖)。

### 模块描述文件

`src/main/resources/plugin.yml`：

```yaml
name: HelloModule
version: '${project.version}'
main: com.example.hellomodule.HelloModule
api-version: 71800
```

| 字段 | 说明 |
|---|---|
| `name` | 模块名 |
| `version` | 模块的版本，构建时自动填入 |
| `main` | 主类的全名 |
| `api-version` | 支持的最低 UltiTools 版本，`71800` 就是 7.18.0。更旧的 UltiTools 会拒绝加载。它不是 Paper 的版本，写法见[模块版本规范](./advanced/module-versioning#按-api-级别选择版本) |

### 模块主类

`src/main/java/com/example/hellomodule/HelloModule.java`：

<<< @/../examples/src/main/java/com/example/hellomodule/HelloModule.java

类里什么都不用写。UltiTools 会扫描这个包，找到命令、监听器和服务。启动时要做自己的工作，见[模块主类](./advanced/ulti-tools-plugin)。

## 第一个命令

`src/main/java/com/example/hellomodule/HelloCommand.java`：

<<< @/../examples/src/main/java/com/example/hellomodule/HelloCommand.java

`alias` 是命令名，`format` 是后面的子命令，合起来就是 `/hellomodule hello`。`sender` 是执行命令的玩家或控制台。参数和权限见[命令执行器](/zh/guide/essentials/cmd-executor)。

## 玩家可见文本

文字写在语言文件里，每种语言一个。UltiTools 按玩家客户端的语言选择：

::: code-group

<<< @/../examples/src/main/resources/messages/en.yml#hello [messages/en.yml]

<<< @/../examples/src/main/resources/messages/zh.yml#hello [messages/zh.yml]

:::

`<green>` 是颜色，更多写法见[消息与语言](/zh/guide/essentials/messages)。

## 构建与安装

构建，得到 JAR：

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

停止服务器，放好 JAR，再启动。两个 JAR 的位置不一样：

```text
服务器/
└── plugins/
    ├── UltiTools-API-7.18.0.jar          ← UltiTools
    └── UltiTools/
        └── plugins/
            └── HelloModule-1.0.0.jar     ← 你的模块
```

目录还没有就自己创建。以后换新的 JAR，也要停服、删掉旧的，再启动。`/ul reload` 不会加载新的 JAR，也不要用 Bukkit 的 `/reload`。

## 验证安装

1. 在控制台执行 `ul list`，能看到 `HelloModule 1.0.0`。
2. 进游戏执行 `/hellomodule hello`，收到 `HelloModule 向你问好！`。

| 出现的情况 | 原因和改法 |
|---|---|
| `ul list` 里说模块没有启动 | 它下面列出了[原因和改法](./advanced/startup-phases#did-not-start) |
| `ul list` 里没有它 | JAR 放错了目录，对照上面的目录图。还找不到，就看启动日志 |
| 模块在，命令没有 | `HelloCommand` 不在主类所在的包里 |
| 回复的是 `hellomodule:command.hello` | 语言文件没有打进 JAR，检查 `messages/` 的位置 |

下一步：[命令](/zh/guide/essentials/cmd-executor)、[配置文件](/zh/guide/essentials/config-file)、[数据存储](/zh/guide/essentials/data-storage)、[测试](./advanced/testing)。

## 附：Lombok {#lombok}

上面的模块不需要 Lombok。别的页面里，示例导入了 `lombok.*` 时才要配置。Maven 里先加依赖：

```xml
<dependency>
  <groupId>org.projectlombok</groupId>
  <artifactId>lombok</artifactId>
  <version>1.18.48</version>
  <scope>provided</scope>
</dependency>
```

JDK 25 上只加依赖不会生成方法，还要在 `maven-compiler-plugin` 里写明处理器：

```xml
<annotationProcessorPaths>
  <path>
    <groupId>org.projectlombok</groupId>
    <artifactId>lombok</artifactId>
    <version>1.18.48</version>
  </path>
</annotationProcessorPaths>
```

把它放在插件的 `<configuration>` 里。Gradle 里加两行依赖：

```kotlin
compileOnly("org.projectlombok:lombok:1.18.48")
annotationProcessor("org.projectlombok:lombok:1.18.48")
```

## 6.x 文档

本页只适用于 7.x。6.x 见[归档的 6.5.0 快速开始](/zh/v6.5.0/guide/quick-start.html)，升级模块见 [UltiTools 6.x 迁移](/zh/guide/advanced/upgrading-to-7)。
