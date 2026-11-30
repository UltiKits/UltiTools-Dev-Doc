# UltiTools Maven 插件

::: info Maven 插件与 UltiTools-API 7.0
已发布的 Maven 插件 `2.0.0` 是独立构件；它的复制和发布流程尚未在 7.0 模块上验证。
:::

新建 7.0 模块请参阅[快速开始](../quick-start.md)。使用 `@ultikits/cli` 3.0.0 的 `ultikits create` 生成 7.0 项目，或按快速开始手工创建。Maven 插件不生成项目，构建和手动安装模块也不需要它。

## 插件配置

将 [Maven Central 上已发布的构件](https://repo.maven.apache.org/maven2/com/ultikits/ultitools-maven-plugin/2.0.0/)添加到 `pom.xml` 的 `<build><plugins>` 下。只需填写所用目标的配置：

```xml
<plugin>
    <groupId>com.ultikits</groupId>
    <artifactId>ultitools-maven-plugin</artifactId>
    <version>2.0.0</version>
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

构建 UltiTools-API 7.0 模块时，按快速开始使用 `mvn clean package` 构建，停服后手动把 JAR 复制到 `plugins/UltiTools/plugins/`。替换自己的构建时移除旧 JAR，再启动服务器。`/ul reload` 不会加载新 JAR。

在 Maven 插件 2.0.0 中，`mvn clean package ultitools:install` 先打包，再把构建生成的 JAR 复制到 `pluginFolder`，覆盖同名文件。`ultitools:install` 是插件目标，不是 Maven 的 `install` 生命周期阶段。仅声明插件而未配置执行项，不会自动运行这个目标。

### UltiCloud 发布

`mvn clean package ultitools:deploy` 打包项目并将生成的 JAR 上传到 UltiCloud。目标优先读取非空白的 `ULTIKITS_TOKEN` 环境变量，否则读取 `accessKeyFile` 的第一行作为开发者密钥。不要把密钥放进 POM 或提交到版本库。

上传密钥能为已有模块发布版本。若要让目标自动创建不存在的模块，请配置 `name` 并使用管理密钥。对已有模块，目标会尝试同步配置中的 `name` 和 `shortDescription`；若密钥没有管理权限，会跳过资料更新并继续上传。

目标默认拒绝发布 `-SNAPSHOT` 模块版本，可用 `-Dultitools.allowSnapshot=true` 放行。判断的是待发布的模块版本，不是所依赖的 UltiTools-API 版本。用 `-Dultitools.changelog="…"` 传更新说明（最多 5000 个字符）。JAR 上限为 50 MiB。上传成功不代表 JAR 能在 UltiTools 7.0 加载。

### 版本撤回与模块删除

`ultitools:withdraw` 撤回一个已发布版本；`ultitools:delete-module` 删除模块。两者都没有默认生命周期阶段，都需要管理密钥和完全匹配的确认字符串。不要在共享 Maven 配置中填写目标版本和确认字符串；核对目标后在命令行显式传入。

```shell
# 撤回一个已发布版本。
mvn ultitools:withdraw -Dultitools.withdrawVersion=1.2.3 -Dultitools.confirm=example-module@1.2.3

# 删除模块。
mvn ultitools:delete-module -Dultitools.confirm=example-module
```

## 文档与迁移目标 {#docs-and-migration}

自 v7.1.0 起，模块和外部插件的 Maven 项目均可使用 Maven 插件 2.1.0 的文档生成和迁移检查目标。上面的已发布版本 2.0.0 不含这两个目标。正式发布前没有插件 2.1.0 的公开快照；使用 JDK 25 时，先在[插件源码](https://github.com/UltiKits/ultitools-maven-plugin)检出目录运行 `mvn -DskipTests -Dinvoker.skip=true install`，将 `2.1.0-SNAPSHOT` 安装到本地 Maven 仓库。

如果项目使用框架的 `-SNAPSHOT` 版本，请先在 POM 中添加 [Central 快照仓库](./external-plugin-api#命令测试)。在依赖框架的项目中直接调用目标：

```bash
mvn com.ultikits:ultitools-maven-plugin:2.1.0-SNAPSHOT:docs
mvn com.ultikits:ultitools-maven-plugin:2.1.0-SNAPSHOT:check-migration
```

Maven 插件 2.1.0 正式发布后，将 `2.1.0-SNAPSHOT` 换成 `2.1.0`，不必再从源码安装。

在 POM 的 `<execution><goals>` 中声明目标后，`docs` 的默认阶段是 `generate-resources`，`check-migration` 是 `process-sources`。[7.1 脚手架](./ultikits-cli#scaffold-tests)（CLI 3.0.0 不含）将 `docs` 提前绑定到 `initialize`，所以迁移诊断运行时可以指向已经生成的文档。只声明插件、不绑定目标不会自动执行。

| 目标 | POM 参数 | 命令行属性 | 默认值与作用 |
| --- | --- | --- | --- |
| `docs` | `skip` | `ultitools.docs.skip` | `false`；设为 `true` 跳过整个目标 |
| `docs` | `downloadGuide` | `ultitools.docs.downloadGuide` | `true`；设为 `false` 仍解包 JAR 中的文档，但不复制线上全文 |
| `docs` | `docsSiteUrl` | `ultitools.docs.siteUrl` | `https://dev.ultikits.com`；按解析到的框架版本在该站取英文全文 |
| `check-migration` | `skip` | `ultitools.migration.skip` | `false`；设为 `true` 跳过源码检查 |

命令行属性用 `-D属性=值` 传入。两个目标都有名为 `skip` 的 POM 参数；只想跳过一个时，在对应的 `<execution>` 内配置，或使用表中各自的命令行属性。`docs` 写入 `${project.build.directory}/ultitools-docs/`，Maven 离线时只用匹配版本的缓存。全文下载失败不会使构建失败，后续构建在 24 小时内不会重试。已缓存的 `-SNAPSHOT` 全文默认也最多每 24 小时更新一次。使用 `-U` 可立即重试失败的下载或更新快照全文。

`check-migration` 直接从框架 JAR 读取迁移表，不依赖全文下载。它扫描主源码和测试源码中的 Java 类与注解引用；命中已移除项会使构建失败，已弃用项只警告。

UltiTools-API 7.0.0 及更早版本不含文档包和迁移表。使用这些版本时，`docs` 仍可提供 `VERSION` 和线上全文，但 `check-migration` 会跳过扫描。即使日志显示 `Checked 0 Java file(s) against 0 class/annotation migration row(s)`，构建也可能成功。只有文件数和规则数都不为零，才表示确实用迁移规则检查过源码。输出文件及阅读顺序见[编程助手的项目指南](./ai-agents)。
