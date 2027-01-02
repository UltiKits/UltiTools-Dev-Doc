---
description: "不打开 Minecraft 客户端就能测试模块或 Paper 插件：选择单元测试、进程内测试或真服务器测试，并写出第一个测试。"
---

# 测试

测试包 `com.ultikits:ultitools-testkit` 可以在不打开 Minecraft 客户端的情况下运行你的代码。模块和外部插件都能用。它是可选的，目前是实验性工具，接口以后可能调整。

## 选择测试方式 {#choose}

![选择测试方式的流程。代码不靠 UltiTools 运行，写单元测试。靠 UltiTools 运行，但不查 JAR、重启和真 Paper，写进程内测试。要查这些，写真服务器测试。](./diagrams/choose-a-test.svg)

| 你要测什么 | 用哪种 |
|---|---|
| 一个服务的计算、存取和付款，对象由测试创建 | [单元测试](./testing-units) |
| 各语言文件的键和参数是否一致 | [单元测试](./testing-units#message-files) |
| 命令、消息、日志、定时任务、界面、配置、存储失败 | [进程内测试](./testing-in-process) |
| 打好的 JAR 能不能加载、重启或崩溃后数据还在不在 | [真服务器测试](./testing-real-server) |

三种测试都看不到玩家客户端的画面。发布前请用真实客户端看一遍界面。

先从下面的进程内测试写起，大多数测试都属于这一种。

## 项目依赖

写测试和运行测试都用 JDK 25，不管测的是哪个服务端。只有真服务器测试里的服务器可以[用别的 Java](./testing-real-server#server-version) <Badge type="info" text="7.19+" />。把下面的内容合并到你的构建文件：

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

- 测试包和 UltiTools-API 的前两段版本号必须相同，例如都是 7.18。不同时，测试直接失败。最后一段可以不同，没有同号的测试包就用这条版本线上最新的。
- Paper API 要自己声明，测试包不会带上它。按更旧的版本编译时，要[给测试换上最新版](./testing-in-process#older-paper-api)。
- 如果你还直接依赖 MockBukkit，把测试包写在它前面。
- Maven 请固定 Surefire 的版本。很旧的 Surefire 不运行 JUnit 5 以后的测试，构建却显示成功。`failIfNoTests` 让「一个测试都没运行」变成失败。

用 [CLI](./ultikits-cli) 新建的工程已经配好了这些。

## 模块进程内测试

下面的测试启动真正的 UltiTools 和你的模块，让一名玩家执行 `/welcome`，再检查收到的消息：

<<< @/../examples/src/test/java/com/example/welcome/WelcomeCommandTest.java#example

`WelcomeModule` 是你的[模块主类](./ulti-tools-plugin)。把测试类放在 `src/test/java`，运行 `mvn test` 或 `gradle test`。

- 测试类里可以用 `@Autowired` 注入模块的服务。
- `ServerMock` 是模拟的服务器，写成测试方法的参数就能拿到。
- 一个测试类共用一台服务器，不同的类互不影响。服务器由测试包启动和关闭。
- 依赖别的模块时，把它们都列出来，被依赖的写在前面：`@UltiToolsTest({BaseModule.class, WelcomeModule.class})`。只有 JAR、没有源码的依赖模块不能这样测，要用[真服务器测试](./testing-real-server#extra-jars)。

## 外部插件进程内测试

外部插件写在 `externalPlugins` 里。下面测的是[外部插件 API](./external-plugin-api) 那一页的插件：

<<< @/../examples/src/test/java/com/example/greet/GreetCommandTest.java

- 主类不能是 `final`，要有一个 `public` 的无参构造函数（不写构造函数就有）。
- `plugin.yml` 要声明 `depend: [UltiTools]`。用 `paper-plugin.yml` 时，写法见[添加依赖](./external-plugin-api)。
- 插件自己在 `onEnable()` 里调用 `UltiToolsAPI.connect(this)`，测试包不会替你连接。

测试类不能注入外部插件的服务。需要时从插件取：

<<< @/../examples/src/test/java/com/example/greet/GreetingServiceTest.java#bean{java}

有两项功能也只支持模块：[替换服务](./testing-in-process#replace-a-service)和[修改配置](./testing-in-process#change-a-setting)。

## 跳过的测试与错误诊断

**被跳过的测试不算失败，但它什么也没检查。** 你的代码调用了 MockBukkit 还没实现的 Bukkit 方法时，测试会被跳过。在 CI 里加上这个属性，让它改为失败：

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

定时任务里调用了没实现的方法时，测试包发现不了。请检查任务的结果，不要只检查「没有报错」。

测试包的错误都有编号，例如 `ULTI-TEST-INPROC-002`。错误信息里写了原因和改法。更详细的英文说明在测试包的 JAR 里，可以用 [Maven 插件的 `docs` 目标](./maven-plugin#docs-and-migration)解压出来查看。

| 现象 | 原因和改法 |
|---|---|
| 消息显示成 `welcomemodule:welcome.greeting` 这样的键名 | 语言文件不在类目录里。Gradle 请加上上面的 `setResourcesDir` |
| `NoClassDefFoundError: org/bukkit/Server` | 没有声明 Paper API |
| 有 `plugin.yml` 却找不到描述符 | `main:` 与测试里写的类不一致，或 Gradle 没有加 `setResourcesDir` |
| 整个测试类被跳过，编号是 `ULTI-TEST-INPROC-004` | 模块声明了[引导期内容](./startup-phases)，只能用真服务器测试 |

## 旧链接去哪了 {#moved}

这一页原来的内容拆成了四页。

| 原来的小节 | 现在的位置 |
|---|---|
| 消息与定时任务 | [消息](./testing-in-process#messages){#消息与定时任务 .moved-anchor}、[时间](./testing-in-process#time) |
| 时钟 | [时间](./testing-in-process#clock){#clock .moved-anchor} |
| 对话框测试 | [对话框](./testing-in-process#dialogs){#对话框测试 .moved-anchor} |
| 语言文件核对 | [语言文件](./testing-units#message-files){#语言文件核对 .moved-anchor} |
| 模块 Bean 替换 | [替换服务](./testing-in-process#replace-a-service){#模块-bean-替换 .moved-anchor} |
| 模块配置覆盖 | [修改配置](./testing-in-process#change-a-setting){#模块配置覆盖 .moved-anchor} |
| SQLite 数据、存储失败 | [存储](./testing-in-process#storage){#sqlite-数据 .moved-anchor}、[存储失败](./testing-in-process#storage-failures){#存储失败 .moved-anchor} |
| 不启动 UltiTools 的单元测试 | [单元测试](./testing-units){#不启动-ultitools-的单元测试 .moved-anchor} |
| 付款、定时任务 | [付款](./testing-units#payments){#付款 .moved-anchor}、[定时任务](./testing-units#scheduled-tasks){#定时任务 .moved-anchor} |
| 与真服务器的差异 | [与真服务器的差异](./testing-in-process#differences){#与真服务器的差异 .moved-anchor} |
| 更严格的检查、行为差异 | [更严格的检查](./testing-in-process#differences){#更严格的检查 .moved-anchor}、[行为差异](./testing-in-process#differences){#行为差异 .moved-anchor} |
| 进程内不支持的功能 | [不支持的功能](./testing-in-process#differences){#进程内不支持的功能 .moved-anchor} |
| 模块的附加类目录 | [附加类目录](./testing-in-process#extra-class-directories){#模块的附加类目录 .moved-anchor} |
| 无客户端的 Paper 测试 | [真服务器测试](./testing-real-server){#无客户端的-paper-测试 .moved-anchor} |
| 附加 JAR、从 URL 安装 JAR | [附加 JAR](./testing-real-server#extra-jars){#附加-jar .moved-anchor}、[从 URL 安装](./testing-real-server#jar-from-a-url){#jar-from-a-url .moved-anchor} |
| 使用已有文件启动 | [使用已有文件启动](./testing-real-server#start-with-existing-files){#start-with-existing-files .moved-anchor} |
| 重启服务器 | [重启服务器](./testing-real-server#restart-the-server){#restart-the-server .moved-anchor} |
| 测试玩家 | [测试玩家](./testing-real-server#test-players){#测试玩家 .moved-anchor} |
| Paper JVM 与缓存、网络访问与超时 | [设置](./testing-real-server#settings){#paper-jvm-与缓存 .moved-anchor}、[网络](./testing-real-server#network){#网络访问与超时 .moved-anchor} |
