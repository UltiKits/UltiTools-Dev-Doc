# UltiTools Maven 插件

::: info Maven 插件与 UltiTools-API 7.x
Maven 插件是独立构件；它的复制和发布流程尚未在 7.x 模块上验证。
:::

新建 7.x 模块请参阅[快速开始](../quick-start.md)。使用 `@ultikits/cli` 3.0.0 及以上版本（7.1 模板需要 3.1.0 及以上）的 `ultikits create` 生成项目，或按快速开始手工创建。Maven 插件不生成项目，构建和手动安装模块也不需要它。

使用 CLI 3.1.0 及以上版本为后续 7.x 版本生成项目时，可暂用以下办法。先接受默认值 `7.1.0`，再将生成的 `pom.xml` 中的 `ultitools.version` 和 `ultitools.testkit.version` 都改为目标版本（例如 `7.12.1`）。模块只有在使用 7.1 之后新增的 API 时才需要提高 `plugin.yml` 中的 `api-version`，填入所需的最低 API 级别。

## 插件配置

将 [Maven Central 上已发布的构件](https://repo.maven.apache.org/maven2/com/ultikits/ultitools-maven-plugin/2.1.0/)添加到 `pom.xml` 的 `<build><plugins>` 下。只需填写所用目标的配置：

```xml
<plugin>
    <groupId>com.ultikits</groupId>
    <artifactId>ultitools-maven-plugin</artifactId>
    <version>2.1.0</version>
    <configuration>
        <pluginFolder>/path/to/server/plugins/UltiTools/plugins</pluginFolder>
        <identifyString>example-module</identifyString>
    </configuration>
</plugin>
```

| 目标 | 参数与默认值 |
|---|---|
| `install`、`deploy` | 从 `outputDirectory`（默认 `${project.build.directory}`）读取 `fileName`（默认 `${project.build.finalName}.jar`）。 |
| `install` | `pluginFolder` 是复制目标目录，无默认值。未设置时，此目标不执行复制。 |
| `deploy` | `version` 默认是 `${project.version}`。`name`、`shortDescription` 和 `changelog` 可选，无配置默认值。`allowSnapshot` 默认是 `false`。 |
| `deploy`、`withdraw`、`delete-module` | `identifyString` 必填，填写模块的 UltiCloud 标识。`accessKeyFile` 无默认值，相对路径以 `baseDir`（默认 `${basedir}`）为准。`apiUrl` 默认是 `https://api.ultikits.com`，可用 `-Dultitools.apiUrl` 设置。 |

## Maven 目标

### 本地 JAR 复制

构建 UltiTools-API 7.x 模块时，按快速开始使用 `mvn clean package` 构建，停服后手动把 JAR 复制到 `plugins/UltiTools/plugins/`。替换自己的构建时移除旧 JAR，再启动服务器。`/ul reload` 不会加载新 JAR。

在 Maven 插件 2.1.0 中，`mvn clean package ultitools:install` 先打包，再把构建生成的 JAR 复制到 `pluginFolder`，覆盖同名文件。`ultitools:install` 是插件目标，不是 Maven 的 `install` 生命周期阶段。仅声明插件而未配置执行项，不会自动运行这个目标。

### UltiCloud 发布

`mvn clean package ultitools:deploy` 打包项目并将生成的 JAR 上传到 UltiCloud。目标优先读取非空白的 `ULTIKITS_TOKEN` 环境变量，否则读取 `accessKeyFile` 的第一行作为开发者密钥。不要把密钥放进 POM 或提交到版本库。

上传密钥能为已有模块发布版本。若要让目标自动创建不存在的模块，请配置 `name` 并使用管理密钥。对已有模块，目标会尝试同步配置中的 `name` 和 `shortDescription`；若密钥没有管理权限，会跳过资料更新并继续上传。

目标默认拒绝发布 `-SNAPSHOT` 模块版本，可用 `-Dultitools.allowSnapshot=true` 放行。判断的是待发布的模块版本，不是所依赖的 UltiTools-API 版本。用 `-Dultitools.changelog="…"` 传发布说明（最多 5000 个字符）。JAR 上限为 50 MiB。上传成功不代表 JAR 能在 UltiTools 7.0 加载。

2.1.0 之后的下一个 Maven 插件版本会针对下表中的三种 UltiCloud 错误给出具体提示。该版本尚未发布，2.1.0 不提供这些提示。

| 错误码 | 检查事项 |
|---|---|
| `version_format_invalid` | 检查模块版本号是否符合 UltiCloud 的格式要求。 |
| `payload_too_large` | 检查提交的数据或 JAR 文件大小。 |
| `origin_rejected` | 请管理员检查允许的请求来源。 |

### 版本撤回与模块删除

`ultitools:withdraw` 撤回一个已发布版本；`ultitools:delete-module` 删除模块。两者都没有默认生命周期阶段，都需要管理密钥和完全匹配的确认字符串。不要在共享 Maven 配置中填写目标版本和确认字符串；核对目标后在命令行显式传入。

已撤回的版本不能恢复。模块删除后 30 天内，可用 `ultikits modules restore <identifier>` 恢复。

```shell
# 撤回一个已发布版本。
mvn ultitools:withdraw -Dultitools.withdrawVersion=1.2.3 -Dultitools.confirm=example-module@1.2.3

# 删除模块。
mvn ultitools:delete-module -Dultitools.confirm=example-module
```

## 文档与迁移目标 {#docs-and-migration}

自 v7.1.0 起，模块和外部插件的 Maven 项目均可使用 Maven 插件 2.1.0 的文档生成和迁移检查目标。在依赖框架的项目中运行：

```bash
mvn com.ultikits:ultitools-maven-plugin:2.1.0:docs
mvn com.ultikits:ultitools-maven-plugin:2.1.0:check-migration
```

在 POM 的 `<execution><goals>` 中声明目标后，`docs` 的默认阶段是 `generate-resources`，`check-migration` 是 `process-sources`。[7.1 脚手架](./ultikits-cli#scaffold-tests)（CLI 3.1.0 起提供）将 `docs` 提前绑定到 `initialize`，所以迁移诊断运行时可以指向已经生成的文档。只声明插件、不绑定目标不会自动执行。

| 目标 | POM 参数 | 命令行属性 | 默认值与作用 |
| --- | --- | --- | --- |
| `docs` | `skip` | `ultitools.docs.skip` | `false`；设为 `true` 跳过整个目标 |
| `docs` | `downloadGuide` | `ultitools.docs.downloadGuide` | `true`；设为 `false` 仍解包 JAR 中的文档，但不复制线上全文 |
| `docs` | `docsSiteUrl` | `ultitools.docs.siteUrl` | `https://dev.ultikits.com`；按解析到的框架版本在该站取英文全文 |
| `check-migration` | `skip` | `ultitools.migration.skip` | `false`；设为 `true` 跳过源码检查 |

命令行属性用 `-D属性=值` 传入。两个目标都有名为 `skip` 的 POM 参数；只想跳过一个时，在对应的 `<execution>` 内配置，或使用表中各自的命令行属性。`docs` 写入 `${project.build.directory}/ultitools-docs/`，Maven 离线时只用匹配版本的缓存。全文下载失败不会使构建失败，后续构建在 24 小时内不会重试。已缓存的 `-SNAPSHOT` 全文默认也最多每 24 小时更新一次。使用 `-U` 可立即重试失败的下载或更新快照全文。

`check-migration` 直接从框架 JAR 读取迁移表，不依赖全文下载。它扫描主源码和测试源码中的 Java 类与注解引用；命中已移除项会使构建失败，已弃用项只警告。

全文下载、文档包校验和迁移检查将在 2.1.0 之后的下一个 Maven 插件版本中调整。该版本尚未发布，2.1.0 不包含这些改动。新版本的 `docs` 只接受 `text/*` 类型的全文响应。连续 15 秒未收到正文数据，或下载总耗时达到 5 分钟时，下载会停止。单次读取超时仍然有效，可能更早结束停滞的下载。刷新全文时，`docs` 会清理该版本缓存目录中超过一小时未修改的 `guide-*.tmp` 文件。离线时如果缺少缓存，每个 Maven 会话只警告一次（2.1.0 每次执行都会警告）。

在新版本中，如果文档包中的路径与 `VERSION`、`guide/` 或 `testkit/` 冲突、使用 Windows 保留名，或忽略大小写后与其他路径重复，`docs` 会跳过该文档包。文档包声明的框架版本与解析出的依赖基础版本不一致时，`docs` 会记录警告，但仍会复制文档包。2.1.0 不比较这两个版本。对模块作者和外部插件开发者，文档和迁移检查目标均为可选。

该版本还允许 `check-migration` 在 Maven 并行构建（`mvn -T 2`）中运行。如果类或注解记录的简单名称与限定名的最后一段不一致，插件会将迁移表视为无效，记录警告并跳过扫描，构建不会因此失败。

UltiTools-API 7.0.0 及更早版本不含文档包和迁移表。使用这些版本时，`docs` 仍可提供 `VERSION` 和线上全文，但 `check-migration` 会跳过扫描。即使日志显示 `Checked 0 Java file(s) against 0 class/annotation migration row(s)`，构建也可能成功。只有文件数和规则数都不为零，才表示确实用迁移规则检查过源码。输出文件及阅读顺序见[编程助手的项目指南](./ai-agents)。

## API 级别检查 {#check-api-version}

2.1.0 之后的下一个 Maven 插件版本将新增 `check-api-version`。该版本尚未发布，2.1.0 没有这个目标。它需要 Maven 3.1 或更高版本。

这个目标把编译出的类与你声明的级别所对应的 UltiTools-API 已发布版本作比较。如果那个版本缺少你使用的方法、构造器、字段、类型、注解或注解属性，或者缺少你覆盖的框架方法，构建就会失败。如果你把某个方法留给框架实现，而那个版本没有实现它，构建同样会失败：`UltiToolsPlugin` 从 7.3.0 起才实现 `registerSelf()`。错误信息会给出全部具备的最低版本：

```text
[ERROR] Not in UltiTools-API 7.0.0: com.example.Api#added(): void | used by example.App.run(App.java:6)
api-version: 700 is too low: UltiTools-API 7.0.0 lacks 1 framework member(s) this project uses; see the errors above. The lowest version that has them all is 7.6.0: declare api-version: 760
```

编译后运行，或写进 `<execution><goals>`，默认阶段是 `process-classes`：

```bash
mvn compile ultitools:check-api-version
```

- 模块作者不需要配置：目标读取构建输出中 `plugin.yml` 的整数 `api-version`。
- 外部插件开发者声明的是 Paper 的 `api-version`，不是 UltiTools 级别。请把 `apiVersion` 设为你支持的最旧 UltiTools 版本的级别，例如 `-Dultitools.apiVersion=760`。UltiTools 不会在运行时检查这个数字。

| POM 参数 | 命令行属性 | 默认值与作用 |
| --- | --- | --- |
| `apiVersion` | `ultitools.apiVersion` | 读取 `plugin.yml`；要检查的级别 |
| `ignoredMembers` | `ultitools.apiVersion.ignoredMembers` | 无；允许缺少的成员，写作 `包名.类型` 或 `包名.类型#成员` |
| `skip` | `ultitools.apiVersion.skip` | `false`；设为 `true` 跳过检查 |

`ignoredMembers` 用于只在你自己判断过版本之后才执行的代码，以及在旧服务器上不被调用也没关系的钩子。如果调用位于 `try` 块内，且该块捕获 `NoSuchMethodError` 或相关的链接错误，则不会报告。

检查通过表示声明的版本具备每一个成员，也实现了你留给框架的每一个方法，不表示旧版本的行为相同，也不覆盖反射和从其他模块打包进来的类。首次运行会下载旧版框架 JAR。如果 Maven 无法解析它（例如离线时），构建会失败。
