# UltiTools Maven 插件

`ultitools-maven-plugin` 让 Maven 替你做几件事：把 JAR 复制到测试服务器、发布模块、下载与依赖版本一致的文档、检查代码有没有用到已移除的类。它是可选的，构建和安装都不需要它。

| 你想做什么 | 目标 | 适用于 |
|---|---|---|
| 把 JAR 复制到服务器 | [`install`](#本地-jar-复制) | 模块 |
| 发布到 UltiCloud | [`deploy`](#ulticloud-发布) | 模块 |
| 撤回版本、删除模块 | [`withdraw`、`delete-module`](#版本撤回与模块删除) | 模块 |
| 取得文档、检查迁移 | [`docs`、`check-migration`](#docs-and-migration) | 模块和外部插件 |

## 插件配置

加到 `pom.xml` 的 `<build><plugins>` 里。只填你用到的配置：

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
| `install`、`deploy` | 要处理的 JAR：`outputDirectory`（默认 `${project.build.directory}`）下的 `fileName`（默认 `${project.build.finalName}.jar`） |
| `install` | `pluginFolder`：复制到哪里。没有默认值，不写就不复制 |
| `deploy` | `version`（默认 `${project.version}`）；可选的 `name`、`shortDescription`、`changelog`；`allowSnapshot`（默认 `false`） |
| `deploy`、`withdraw`、`delete-module` | `identifyString`：模块的标识，必填；`accessKeyFile`：存放密钥的文件；`apiUrl`（默认 `https://api.ultikits.com`） |

## 本地 JAR 复制

停服后运行：

```bash
mvn clean package ultitools:install
```

它打包并把 JAR 复制到 `pluginFolder`，覆盖同名文件。旧版本号的 JAR 不会删除，要自己删。这里的 `ultitools:install` 与 Maven 自己的 `mvn install` 不是一回事。

## UltiCloud 发布

也可以用 [`ultikits publish`](./publishing)，效果相同。用 Maven 时运行：

```bash
mvn clean package ultitools:deploy -Dultitools.changelog="修复了传送失败后仍然扣钱的问题"
```

- 开发者密钥放在环境变量 `ULTIKITS_TOKEN` 里，或 `accessKeyFile` 指定的文件的第一行。不要写进 POM，也不要提交到版本库。
- 只能上传的密钥可以给已有的模块发布版本。要让它创建模块，请配置 `name` 并使用管理密钥。
- 模块已经存在时，它还会尝试更新 `name` 和 `shortDescription`。密钥没有管理权限时，这一步会跳过，JAR 照常上传，构建仍然成功。
- 默认不发布 `-SNAPSHOT` 版本。确实要发布时加 `-Dultitools.allowSnapshot=true`。
- 更新说明最多 5000 个字符，JAR 最大 50 MiB。

## 版本撤回与模块删除

```bash
# 撤回一个已发布的版本。
mvn ultitools:withdraw -Dultitools.withdrawVersion=1.2.3 -Dultitools.confirm=example-module@1.2.3

# 删除模块。
mvn ultitools:delete-module -Dultitools.confirm=example-module
```

::: danger 撤回版本不能恢复
删除的模块 30 天内可以用 `ultikits modules restore <标识>` 恢复，撤回的版本不行。
:::

两条命令都需要管理密钥。要撤回的版本和确认文字只能写在命令行里，写在 POM 里无效。

## 文档与迁移目标 {#docs-and-migration}

模块和外部插件都可以用：

```bash
mvn com.ultikits:ultitools-maven-plugin:2.1.0:docs
mvn com.ultikits:ultitools-maven-plugin:2.1.0:check-migration
```

- `docs` 把 UltiTools 和测试包自带的文档解压到 `target/ultitools-docs/`，再下载一份同版本的英文指南。里面有什么，见[编程助手的项目指南](./ai-agents)。
- `check-migration` 检查你的源码和测试。用到已移除的类或注解时，构建失败，并告诉你换成什么；用到已弃用的，只警告。它不检查方法，被移除的方法由编译报错发现。

[CLI](./ultikits-cli#scaffold-tests) 生成的工程每次构建都会运行这两个目标。自己写的工程要加上执行配置，只声明插件不会运行：

```xml
<executions>
    <execution>
        <goals>
            <goal>docs</goal>
            <goal>check-migration</goal>
        </goals>
    </execution>
</executions>
```

::: warning 确认它真的检查过
日志里有一行 `Checked … Java file(s) against … migration row(s)`。两个数字都不是零，才算检查过。数字是零时，构建也会成功。
:::

指南下载失败不影响构建，24 小时内也不会再试。要马上重试，加上 `-U`。

| 目标 | 命令行属性 | 作用 |
|---|---|---|
| `docs` | `-Dultitools.docs.skip=true` | 不运行 |
| `docs` | `-Dultitools.docs.downloadGuide=false` | 只解压 JAR 里的文档，不下载 |
| `docs` | `-Dultitools.docs.siteUrl=<网址>` | 从别的网站下载，默认 `https://dev.ultikits.com` |
| `check-migration` | `-Dultitools.migration.skip=true` | 不运行 |

## 旧链接去哪了 {#moved}

| 原来的小节 | 现在的位置 |
|---|---|
| Maven 目标 | [开头的表格](#ultitools-maven-插件){#maven-目标 .moved-anchor} |
| API 级别检查 | 已发布的插件没有这个目标。自己检查的办法见[二进制兼容](./binary-compatibility){#check-api-version .moved-anchor} |
