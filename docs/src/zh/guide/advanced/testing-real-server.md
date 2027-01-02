# 真服务器测试

真服务器测试把你打好的 JAR 装进一台真正的 Paper，再检查它有没有加载、命令有没有注册、数据在重启后还在不在。测试包会自己下载和启动 Paper，不需要 Minecraft 客户端。模块和外部插件都能用。

依赖与[进程内测试](./testing#项目依赖)相同。

## 添加 Failsafe {#failsafe}

这种测试要在打包之后运行，所以用 Maven Failsafe。类名以 `IT` 结尾，把插件加进 `<plugins>`：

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

`mvn test` 不运行它们，`mvn verify` 才运行。JAR 不在默认位置时，用系统属性 `ultitools.test.moduleJar` 写明路径。

## 选择服务器版本 <Badge type="info" text="7.19+" /> {#server-version}

不设置时，测试在 UltiTools 支持的最新 Paper 上运行。用两个系统属性可以换一种服务器和它的 Java，同一批测试就能在几个版本上运行：

```bash
mvn verify -Dultitools.test.paperServer=1.21.8 -Dultitools.test.paperJava=/path/to/jdk-21
```

| `ultitools.test.paperServer` | 服务器 |
|---|---|
| `1.21.8` | UltiTools 为这个 Minecraft 版本支持的 Paper build |
| `26.3-258` | 指定的 Paper build，UltiTools 不支持的版本也可以 |
| `https://host/server.jar#sha256=<64 位十六进制>` | 任何基于 Paper 的服务端，例如某个 Purpur build |
| `servers/paper.jar` | 你电脑上的 JAR。相对路径从项目目录算起 |

`ultitools.test.paperJava` 是 Java 的安装目录，也就是里面有 `bin/java` 的那个目录。Minecraft 1.21 的服务器用 Java 21，Minecraft 26 的服务器需要 Java 25。不写时，服务器用运行测试的那个 Java。

- 测试本身总是需要 JDK 25。项目要按[你要测的最旧的 Java](./minecraft-versions#build) 编译。
- 第一次用某个服务器时会下载它，并保存下来给以后用，见[网络](#network)。
- 这两个属性都是实验性的。写的值用不了时，测试以 `ULTI-TEST-SERVER-002` 失败，这时还没有下载任何东西。

## 接受 Mojang EULA {#eula}

没有同意 EULA 时，真服务器测试会全部跳过。

请自行阅读 [Mojang EULA](https://aka.ms/MinecraftEULA)。只有你本人同意后，才可以自行设置系统属性 `ultitools.test.acceptMojangEula=true` 或环境变量 `ULTITOOLS_ACCEPT_MOJANG_EULA=true`。协议存在于你与 Mojang 之间，测试包不能替你同意。

在 CI 里再设置 `ultitools.test.requireServerTests=true`。这样忘记设置 EULA 时，测试会失败，不会悄悄跳过。

## 第一个测试 {#first-test}

::: code-group

<<< @/../examples/src/test/java/com/example/server/WelcomeServerIT.java [模块]

<<< @/../examples/src/test/java/com/example/server/GreetServerIT.java [外部插件]

:::

`assertModuleLoaded` 里写 `plugin.yml` 的 `name`。整个测试类共用一台服务器。

| 方法 | 作用 |
|---|---|
| `assertModuleLoaded(名字)` | 这个模块正在运行 |
| `assertExternalPluginConnected()` | 你的外部插件已启用，而且已连接 |
| `assertCommandRegistered(命令)` | 命令已注册 |
| `console(命令)` | 用控制台执行命令，返回立刻得到的回复 |
| `assertNoErrors()` | 启动以来没有错误日志和异常 |

- `console` 的返回值不包括广播，也不包括之后才出现的异步输出。
- 记录异常时，把异常对象交给日志记录器，不要自己打印堆栈。这样 `assertNoErrors()` 才能正确识别。
- 自 v7.19.0 起，`assertNoErrors()` 会忽略旧版 Paper 每次启动都打印的三行 EULA 提示。
- 已知无害的错误可以放行：`@UltiToolsServerTest(allowedErrors = "错误第一行里的一段文字")`。
- 每次运行的文件都在 `target/ultitools-server/<类名>/`，日志是其中的 `console.log`。

外部插件用 `paper-plugin.yml` 时，要这样声明依赖，写成可选依赖会被拒绝：

```yaml
dependencies: {server: {UltiTools: {load: BEFORE, required: true, join-classpath: true}}}
```

外部插件的 JAR 不能叫 `UltiTools-API.jar` 或 `UltiTools-TestProbe.jar`，测试包要用这两个名字。

## 附加 JAR {#extra-jars}

还需要别的模块或插件时，写进 `alsoInstall`：

```java
@UltiToolsServerTest(alsoInstall = {
        "com.example:economy-module",         // 测试依赖里的 JAR
        "test-dependencies/companion.jar"     // 相对于项目目录的路径
})
```

- 用 `groupId:artifactId` 时，先在构建文件里以 `test` 或 `provided` 声明这个依赖。由 Maven 打的 JAR 才能这样找到，其他的用路径。
- 它是模块还是插件，由它自己的描述文件决定，测试包会放到对应的目录。

### 从 URL 安装 <Badge type="info" text="7.10+" /> {#jar-from-a-url}

不在 Maven 仓库里的 JAR，写下载地址和它的 SHA-256：

```java
@UltiToolsServerTest(alsoInstall = "https://downloads.example.org/helper-2.4.jar"
        + "#sha256=<64 位十六进制>")
```

下载后会保存下来，以后运行不再联网。内容与 SHA-256 不一致时，测试失败。

## 使用已有文件启动 <Badge type="info" text="7.10+" /> {#start-with-existing-files}

想知道旧版本存下的数据新版本还能不能读，就用 `seed` 指定一个目录。启动前，它会复制到服务器目录：

<<< @/../examples/src/test/java/com/example/server/UpgradeIT.java#seed{java}

目录的结构与服务器相同：模块的数据在 `plugins/UltiTools/`，外部插件的在 `plugins/<插件名>/`，世界在 `world/`。从已经停止的服务器复制。原文件不会改变。

不要放进真实玩家的数据和任何凭据。下面这些文件会被拒绝，测试以 `ULTI-TEST-SERVER-028` 失败：

| 文件 | 原因 |
|---|---|
| 根目录的 `.ultikits` | 里面有 UltiCloud 凭据和待生效的模块变更 |
| `plugins/`、`plugins/update/`、`plugins/UltiTools/plugins/` 里的 JAR | 会和要测的 JAR 一起加载。改用 `alsoInstall` |
| 根目录的 `console.log`、`results.jsonl` | 测试包自己要写这两个文件 |

`server.properties` 里的设置会生效，只有 `server-ip` 和 `server-port` 由测试包决定。

## 重启服务器 <Badge type="info" text="7.14+" /> {#restart-the-server}

数据在崩溃之后还在吗？让服务器崩溃一次就知道：

<<< @/../examples/src/test/java/com/example/server/GuildRestartIT.java

外部插件也这样写，每次启动后再调用一次 `assertExternalPluginConnected()`。

![测试重启的六个步骤。存入数据，检查没有错误，崩溃或停服，用同一批文件重新启动，检查数据，再检查没有错误。](./diagrams/server-restart-test.svg)

| 方法 | 作用 |
|---|---|
| `stop()` | 正常停服，停用所有插件 |
| `kill()` | 立刻结束进程，等于崩溃，什么都不保存 |
| `start()` | 在同一个目录里重新启动 |
| `restart()` | 先 `stop()`，再 `start()` |

少做一步就可能得到错误的「通过」：

- `console` 不等带 `@RunAsync` 的命令。先等到它的结果，再调用 `kill()`。
- 加一个对照：故意不保存的值，崩溃后必须消失。
- 在 `kill()` 之前也调用 `assertNoErrors()`，崩溃时最后几行日志可能丢失。
- 要查停服时的错误，先 `stop()`，再 `assertNoErrors()`。测试结束时自动停服，那时的日志不会再检查。
- 停服时，Paper 自己有时会报 `Accessing poi chunk off-main`，后面跟着 `Error executing task on Server`。`assertNoErrors()` 会忽略它们。堆栈里有插件的代码时不会忽略。
- 测试结束前把服务器启动回来，每个测试用不同的值，不要并行运行。
- 重启后玩家要重新 `join`。正常停服时，在线玩家不会触发 `PlayerQuitEvent`，只在这个事件里存数据的代码会丢数据。

`kill()` 不等于断电：已经写进文件的内容还在。

## 测试玩家 <Badge type="info" text="7.10+" /> {#test-players}

`server.join` 让一名玩家进入服务器，可以执行命令、点界面：

<<< @/../examples/src/test/java/com/example/server/ShopPlayerIT.java

| 方法 | 作用 |
|---|---|
| `command(命令)` | 以玩家身份执行命令，执行完才返回 |
| `awaitScreen(标题)` | 等标题完全相同的箱子界面打开，最多 30 秒 |
| `click(槽位)` | 左键点击，服务器处理完才返回 |
| `clickAndDisconnect(槽位)` | 点击和退出发生在同一个 tick |
| `disconnect()` | 退出服务器 |
| `offersCommand(命令)` | 玩家的命令补全里有没有这条命令 |

- 要测「刚点完就退出」，用 `clickAndDisconnect`。分开调用 `click` 和 `disconnect` 时，它们不在同一个 tick。
- 改权限之后，命令补全过一会儿才更新。重复调用 `offersCommand`，直到变成预期的样子。
- 普通玩家连续执行约十条命令会因刷屏被踢。先运行 `server.console("op Alex")`。
- 白名单默认关闭。`seed` 里的 `server.properties` 设置了 `white-list` 时，按它的值。

测试玩家是实验性功能。它不经过真实网络，也不验证账号，不会移动，收不到可以检查的聊天消息，也看不到画面。这些请用真实客户端测。

## 设置 {#settings}

| 系统属性 | 作用 | 默认 |
|---|---|---|
| `ultitools.test.skipServerTests` | 跳过全部真服务器测试 | `false` |
| `ultitools.test.requireServerTests` | 没同意 EULA 时失败，不跳过 | `false` |
| `ultitools.test.moduleJar` | 要测的 JAR | 构建产物 |
| `ultitools.test.paperServer` <Badge type="info" text="7.19+" /> | [在哪个服务器上测](#server-version) | 支持的最新 Paper |
| `ultitools.test.paperJava` <Badge type="info" text="7.19+" /> | 运行服务器的 Java 安装目录 | 运行测试的 Java |
| `ultitools.test.paperJvmArgs` | 服务器的 JVM 参数，用空格分开，例如 `-Xmx1g` | 无 |
| `ultitools.test.paperCacheDirectory` | Paper 下载后放在哪里 | `~/.cache/ultitools-testkit/paper` |
| `ultitools.test.probeTimeoutSeconds` | 每次查询等服务器多久 | 10 秒 |
| `ultitools.test.paperDownloadIdleTimeoutSeconds` | 下载时多久没有数据算失败 | 30 秒 |
| `ultitools.test.paperBundleTimeoutSeconds` | 第一次准备 Paper 最多多久 | 180 秒 |
| `ultitools.test.paperCacheLockTimeoutSeconds` | 等别的测试用完缓存最多多久 | 600 秒 |

启动和停服的时限写在注解里：`startupTimeoutSeconds`（默认 180）和 `shutdownTimeoutSeconds`（默认 30）。

## 网络 {#network}

有防火墙的 CI 需要放行这些主机：

| 什么时候 | 主机 |
|---|---|
| 第一次准备 Paper | `fill.papermc.io`、`fill-data.papermc.io`、`piston-data.mojang.com` |
| 用 URL 指定服务器，第一次运行 | 那个 URL 的主机 |
| 每次运行 | `maven-central.storage-download.googleapis.com` |

连不上 Mojang 的服务时，日志里会多一条获取公钥的错误。确认日志里确实是这一条，再放行它：

```java
@UltiToolsServerTest(allowedErrors = "Failed to request Minecraft Services public key")
```

测试以 `ULTI-TEST-SERVER-` 开头的编号失败时，到[测试](./testing#跳过的测试与错误诊断)看怎样查编号。
