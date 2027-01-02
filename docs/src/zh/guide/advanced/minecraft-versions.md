---
description: "让一个模块或插件的 JAR 能在 Paper 1.21.8 到 26.3 上运行：构建设置、检查服务端有没有某个功能、在几个版本上测试。"
---

# 一个 JAR 支持多个 Minecraft 版本

自 v7.19.0 起，UltiTools 可以在 [Paper 1.21.8 到 26.3](./older-servers#servers) 上运行。本页说明怎样写一个在这些版本上都能用的 JAR，模块和[外部插件](./external-plugin-api)都适用。

## 你的 JAR 能在哪些服务器上运行 {#range}

| 按什么编译 | 能在哪里运行 |
|---|---|
| Paper 26.3 和 Java 25，也就是[快速开始](../quick-start)的写法 | Paper 26.1.2、26.2 和 26.3，除非用到了只有 26.3 才有的内容 |
| Paper 1.21.8 和 Java 21 | 所有支持的版本 |

不打算支持 1.21 时：

- 模块：什么都不用改。给 UltiTools 7.18 或更早版本写的模块，不重新构建也能在 Paper 26.1.2 和 26.2 上用。
- 外部插件：检查描述文件里 Paper 的 `api-version`。`plugin.yml` 里写的比服务端的版本新时，Paper 会拒绝加载插件，`paper-plugin.yml` 里的则不检查。写的是 `'26.3'` 时，改成 `'26.1.2'`，再重新构建 JAR。

1.21 的服务器通常用 Java 21，它加载不了按 Java 25 编译的类。

## 构建设置 {#build}

改构建文件里的这几处，其他的不动：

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

- 1.21.8 的 Paper API 是快照版本。`pom.xml` 里 Paper 仓库写了 `<snapshots><enabled>false</enabled></snapshots>` 时，删掉这一行。
- 代码里可以用 Java 21 的语法和类。测试用 Java 25，因为测试包需要它。
- UltiTools-API 是 7.19.0 或更新时，用 JDK 21 就能编译。使用测试包要用 JDK 25。
- 模块的 `api-version` 不用改。它是 [UltiTools 的版本](./module-versioning#按-api-级别选择版本)，不是 Paper 的。
- 外部插件把描述文件里 Paper 的 `api-version` 写成你支持的最旧版本，例如 `'1.21.8'`。

## 检查有没有某个功能 {#check}

按 1.21.8 编译，就不会误用更新的方法。服务端有更新的功能时想用上它，就检查这个功能本身，不要比较版本号。

| 可能没有的内容 | 怎样检查 |
|---|---|
| 物品或方块 | 服务端没有时，`Material.matchMaterial("copper_torch")` 返回 `null` |
| 类或方法 | 按名字查一次，见下面的例子 |
| 事件 | 用 `Class.forName` 取得它的类，再用 `PluginManager.registerEvent` 注册。模块要在 `onUnregister()` 里取消注册 |

下面的例子在文字里显示玩家头像，Paper 从 1.21.9 起才有这个功能：

<<< @/../examples/src/main/java/com/ultikits/docs/versions/HeadText.java

在 Paper 1.21.8 上，`HeadText.of(...)` 返回空的文字，消息的其他部分不变。

- 想好没有这个功能时玩家看到什么，并且也要测一遍。
- UltiTools 的页面会自己检查。在页面上用 `UiIcon.head(...)` 或物品图标时，你不用再检查，见[旧版本上少了什么](./older-servers#missing)。
- Paper 的新版本也可能去掉一些内容。所以不要只测最旧的版本，最新的也要测。

### 缺少内容的警告 {#warning}

UltiTools 7.19.0 和更新的版本会读取每个运行中模块的类文件。模块用到了服务端或 UltiTools 没有的类、方法或字段时，[服主会看到一条警告](../server/modules#missing-on-server)，模块照常运行。

先检查服务端版本、再直接调用的方法，也会出现在警告里。要避免它，用下面的一种写法：

- 按名字查找那个类、方法或字段，就像 `HeadText` 那样。
- 把这次使用单独放进一个类，并在这个类里捕获错误。缺少方法时抛出 `NoSuchMethodError`，缺少字段时是 `NoSuchFieldError`，缺少类时是 `NoClassDefFoundError`。

| 检查 | 不检查 |
|---|---|
| 主类所在的包（最多取前三段）和它下面的包。主类是 `org.example.shop.core.Main` 时，就是 `org.example.shop` | 你放在其他包里的类，例如 `org.example.common` |
| 代码直接用到的类、方法和字段 | 通过反射使用的名字 |
| | 名为 `lib`、`libs`、`shade`、`shaded`、`relocated` 的包，以及 JAR 里的其他库 |
| | [外部插件](./external-plugin-api) |

模块在 `depend` 或 `softdepend` 里写明的插件，它带来的类不算缺少。模块放在 `plugins/` 里时，看的是 `paper-plugin.yml`。没有警告不能证明模块能用，所以要在你支持的版本上测试。

## 在几个版本上测试 {#test}

[进程内测试](./testing-in-process#older-paper-api)总是模拟支持的最新版本。按 1.21.8 编译时要多加一段设置，而且它不能说明代码在 1.21.8 上能不能用。

要测旧版本，就让[真服务器测试](./testing-real-server#server-version)在每个版本上各跑一次，测试代码不用改：

```bash
mvn verify -Dultitools.test.paperServer=1.21.8 -Dultitools.test.paperJava=/path/to/jdk-21
mvn verify -Dultitools.test.paperServer=26.3 -Dultitools.test.paperJava=/path/to/jdk-25
```

至少测你支持的最旧版本和最新版本。

### GitHub Actions {#ci}

这个工作流同时在三个版本的服务器上运行测试：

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

测试用列表里最后一个，也就是 JDK 25 运行。你要自己[接受 Mojang EULA](./testing-real-server#eula)，例如设置那一页写的环境变量，否则这个工作流会失败。

## 告诉服主 {#announce}

把你测试过的 Minecraft 版本写进 README 和[下载页面](./plugin-sites)。UltiTools 无法从模块的 JAR 里读出这些版本。
