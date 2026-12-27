---
footer: false
---

# 快速开始

本指南以 UltiTools-API 7.12 为目标构建模块，并用 `/hellomodule hello` 验证安装。

如果你编写的是普通 Paper `JavaPlugin` 而不是模块，请从[外部插件 API](/zh/guide/advanced/external-plugin-api)开始。

## 前置条件

自 v7.0.0 起，使用 JDK 25 和 Maven 构建模块。在符合[框架目标环境](/zh/guide/introduction#运行环境)的服务器上运行 UltiTools 7.12 来测试模块。将 UltiTools 框架 JAR 放在服务器的 `plugins/` 目录；模块 JAR 的安装目录不同，见下文。[Paper 下载页](https://papermc.io/downloads/paper)提供最新构建；如需复现 Paper 26.3 build 258 环境，请打开[官方构建记录](https://fill.papermc.io/v3/projects/paper/versions/26.3/builds/258)，按 `downloads.server:default.url` 下载 JAR。启动框架时需要联网解析运行库，除非这些库已缓存。

从 [GitHub 的 v7.12.2 发布页](https://github.com/UltiKits/UltiTools-Reborn/releases/tag/v7.12.2)或 [Maven Central](https://repo.maven.apache.org/maven2/com/ultikits/UltiTools-API/7.12.2/UltiTools-API-7.12.2.jar)下载框架 JAR。这个 JAR 是 Paper 插件。声明 API 级别 `770` 的模块需要 UltiTools 7.7.0 或更高版本。

## 项目创建

新建 `HelloModule` 目录，并在其中创建下列文件。[UltiKits CLI 3.1.0 及以上版本](./advanced/ultikits-cli)可生成 7.0 和 7.1 的项目；构建 7.12 项目也可以按下文手动创建。

使用 CLI 3.1.0 及以上版本为后续 7.x 版本生成项目时，可暂用以下办法。先接受默认值 `7.1.0`，再将生成的 `pom.xml` 中的 `ultitools.version` 和 `ultitools.testkit.version` 都改为目标版本（例如 `7.12.2`）。模块只有在使用 7.1 之后新增的 API 时才需要提高 `plugin.yml` 中的 `api-version`，填入所需的最低 API 级别。

### 初始目录结构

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

### Maven 构建配置

使用下面的 `pom.xml` 对 UltiTools-API 7.12.2 构建模块。`provided` 依赖不打入模块 JAR，运行时由 UltiTools 和 Paper 提供各自的 API。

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

只过滤 `plugin.yml`，让 Maven 填入版本号，同时原样保留消息和配置中的 `${…}` 与 `@…@`。

### Lombok

HelloModule 无需 Lombok。模块或外部插件示例若导入了 `lombok.*`，请在 `<dependencies>` 中添加以下依赖。

```xml
<dependency>
  <groupId>org.projectlombok</groupId>
  <artifactId>lombok</artifactId>
  <version>1.18.48</version>
  <scope>provided</scope>
</dependency>
```

在 JDK 25 上，仅添加依赖不会生成方法。请在 `maven-compiler-plugin` 的 `<configuration>` 中，与 `<release>` 并列添加以下注解处理器路径。若已有 `annotationProcessorPaths`，只追加 `path` 条目。

```xml
<annotationProcessorPaths>
  <path>
    <groupId>org.projectlombok</groupId>
    <artifactId>lombok</artifactId>
    <version>1.18.48</version>
  </path>
</annotationProcessorPaths>
```

### 模块描述文件

将 `plugin.yml` 放在 `src/main/resources/`，Maven 会将它打包到 JAR 根目录。`name` 填模块名，`main` 填具体 `UltiToolsPlugin` 子类的完整类名。`version` 填模块自身的版本；本例由 Maven 资源过滤替换 `${project.version}`。`source-language` 可省略，默认值为 `en`。

```yaml
name: HelloModule
version: '${project.version}'
main: com.example.hellomodule.HelloModule
api-version: 770
source-language: en
```

自 v7.0.0 起，`api-version` 是必填项。它是模块支持的最低 UltiTools API 级别，不是 Paper 版本，也不是模块自身的版本。框架接受 `700` 至自身 API 级别之间的整数，含两端。UltiTools `7.10.0` 的 API 级别为 `71000`；本示例保留 `770`，以兼容 `7.7.0`。从 7.10.0 起换算方式不同，见[模块版本规范](./advanced/module-versioning#按-api-级别选择版本)中的表格。

### 模块主类

编写 `src/main/java/com/example/hellomodule/HelloModule.java`。`@UltiToolsModule` 启用扫描包内受支持组件的自动注册。实现 `registerSelf()` 并返回 `true`，允许模块启动。`onReload()` 和 `onUnregister()` 是可选钩子，用于自定义重载与清理。

自 v7.2.0 起，UltiTools 在调用 `registerSelf()` 前预留实体归属、组装容器并[校验玩家缓存](./advanced/player-cache)。钩子成功后，框架再注册托管任务、缓存、事件处理器、命令和监听器。如果加载失败，UltiTools 撤销框架自身的注册并保留原始失败，清理失败作为被抑制的异常保留。你自己的代码产生的副作用需要自行撤销。

卸载时，UltiTools 先在[命令等待限额](./essentials/cmd-executor#执行线程与卸载)内等待框架已开始执行的异步命令，再结束模块的界面会话、取消任务并移除缓存注册，然后调用 `onUnregister()`。钩子结束后关闭容器。

自 v7.2.0 起，卸载时还会清空模块的数据作用域。如果静态字段 `instance` 仍指向这个模块，框架也会清空它；通过该字段获取实例的 `getInstance()` 在卸载后返回 `null`。同名替代模块保留自己的实例和数据作用域。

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

## 第一个命令

自 v7.0.0 起，UltiTools 将 `@CmdExecutor` 和 `@CmdMapping` 编译成 Brigadier 命令树，通过 Paper 注册。在扫描包中添加 `src/main/java/com/example/hellomodule/HelloCommand.java`。`@CmdSender` 注入命令发送者，支持玩家或控制台；继承 `BaseCommandExecutor` 需要重写 `handleHelp`（自 v7.10.0 起可省略，见[自动生成的帮助](/zh/guide/essentials/cmd-executor#generated-help)）。命令参数和权限见[命令执行器](/zh/guide/essentials/cmd-executor)。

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

## 玩家可见文本

自 v7.0.0 起，`Messages` 和 `messages/<语言>.yml` 是唯一的文本系统。将下面的消息目录以 UTF-8 编码保存在 `src/main/resources/` 下。`messages.key("command.hello")` 引用当前模块的消息键；消息值使用 MiniMessage 为问候文字着色。默认配置 `language: auto` 下，模块有匹配的消息目录时，玩家会收到客户端语言的问候；否则框架会尝试后备语言。见[消息与语言](/zh/guide/essentials/messages)。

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

## 构建与安装

在模块项目目录执行：

```bash
mvn clean package
```

Maven 生成 `target/HelloModule-1.0.0.jar`。安装本地构建时，先停止服务器，把 JAR 放进 `plugins/UltiTools/plugins/`（如无此目录则创建），再启动服务器。替换自己的构建时，在停服期间移除旧副本。

自 v7.0.0 起，`/upm install <模块名>`、`/upm update <模块名>` 和 `/upm uninstall <模块名>` 将变更排队到下次重启，不会改变正在运行的模块。`/upm install` 用于安装 UltiCloud 目录中的兼容模块，不用于安装刚构建的本地 JAR。关于待生效清单与 `/upm pending`，见[模块版本规范](/zh/guide/advanced/module-versioning#在服务器上更新和卸载)。

自 v7.0.0 起，不支持 Bukkit `/reload`；`/ul reload` 不加载新的 JAR，也不应用排队的变更。JAR 发生变更后，请完整重启服务器。

## 验证安装

启动后，在服务器控制台执行 `ul list`，或以管理员（OP）身份在游戏中执行 `/ul list`。输出应包含 `HelloModule 1.0.0`。在游戏中执行 `/hellomodule hello`，英文回复为 `Hello from HelloModule!`，中文回复为 `HelloModule 向你问好！`。自 v7.13.0 起，没有启动的模块会列在已加载的模块下面，并附上[原因和修复方法](./advanced/startup-phases#did-not-start)。更早的版本，或原因不够清楚时，请检查服务器启动日志。如果模块已加载但没有命令，请确认 `HelloCommand` 位于扫描包内。

## 6.x 文档

面向 6.x 的项目请参阅[归档的 v6.5.0 快速开始](/zh/v6.5.0/guide/quick-start.html)和[旧服务器指南](/zh/guide/advanced/older-servers)。已有 6.x 模块的迁移步骤见[UltiTools 6.x 迁移](/zh/guide/advanced/upgrading-to-7)。
