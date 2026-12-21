# 编程助手的项目指南

自 v7.1.0 起，模块作者和使用 UltiTools 的外部插件开发者都可以让编程助手先读项目所依赖版本的文档。文档包、`AGENTS.md` 和[实验性测试包](./testing)可以分别使用，不要求项目采用脚手架或某种测试流程。

## 与依赖匹配的本地文档

CLI 3.1.0 及以上版本的 [7.1 脚手架](./ultikits-cli#scaffold-tests)已配置 Maven 插件 2.1.0。在 `UltiTools-API version:` 提示处直接按回车即可使用默认值 `7.1.0`；输入 `7.0.0` 则生成 7.0 模板。运行 `mvn initialize`，然后打开 `target/ultitools-docs/VERSION`，核对 Maven 实际解析的框架版本。该目录由构建生成，不要在这里保存项目说明。

| 路径（相对于 `target/ultitools-docs/`） | 用途 |
| --- | --- |
| `README.md`、`index.json`、`index.schema.json` | 文档包入口、本版本实际包含的文件清单及其格式 |
| `errors/`、`migration/` | 按错误码查原因与修法；查阅迁移说明和 `migration/migrations.json` 替换表 |
| `testkit/` | 解析到测试包依赖且其 JAR 携带文档包时，包含测试包自己的索引、错误码与测试参考 |
| `guide/llms-full.txt` | 与 `VERSION` 对应的英文指南全文；只有允许下载且能取得文件或缓存时才有 |

手写 Maven 工程依赖 `com.ultikits:UltiTools-API` 7.1.0 或更高版本时，同样可以调用[文档与迁移目标](./maven-plugin#docs-and-migration)。外部插件仍保留自己的 `JavaPlugin`，在描述文件中声明依赖，并在启用时调用 `UltiToolsAPI.connect(this)`；不需要把它改成模块，也不使用模块的复制或上传目标。不用 Maven 插件时，也可以在这些版本的框架 JAR 的 `META-INF/ultitools-docs/` 中直接读取文档包。UltiTools-API 7.0.0 及更早版本不含文档包和迁移表。

自 v7.7.0 起，框架主 JAR 和源码 JAR 包含相同的文档包，其中包括 `index.json`。可用任一 JAR 中的 `migration/migrations.schema.json` 离线校验随包提供的 `migration/migrations.json`。

## 项目根目录的 AGENTS.md

[7.1 模板](./ultikits-cli#scaffold-tests)（模块和外部插件各一种，CLI 3.0.0 不含）生成的 `AGENTS.md` 列出生成文档、使用 JDK 25 构建和运行进程内测试的命令，也说明如何在本人同意 Mojang EULA 后选用真服务器测试。测试包不验证客户端可见效果；是否使用以及测试什么由作者决定。

`<!-- ultitools:managed:start -->` 和 `<!-- ultitools:managed:end -->` 标出以后 CLI 可能刷新的范围，不表示构建会重写文件。项目约定写在标记之外。你也可以修改或删除整个文件；手写工程可以在自己的说明中指向本地文档或线上全文。

## 按版本访问线上全文

用 `https://dev.ultikits.com/v<version>/llms-full.txt` 访问英文全文，中文在版本前加 `/zh`。例如正式版 `7.0.0` 的中文地址是 `https://dev.ultikits.com/zh/v7.0.0/llms-full.txt`；正式版 `7.1.0` 的英文地址是 `https://dev.ultikits.com/v7.1.0/llms-full.txt`。每个正式版的 `llms.txt` 索引和 `llms-full.txt` 全文会保留在各自的版本地址，即使站点不再保留该版页面。查阅快照版本时，保留 `-SNAPSHOT` 后缀，不要用站点根目录的全文替代项目所用版本。根目录的 `/llms.txt` 列出站点仍保留页面的版本和语言。

## 迁移诊断

更新依赖或应用助手的修改后，如果 POM 已绑定 `check-migration`，运行 `mvn verify` 即可。两种 7.1 模板都会添加这项绑定，CLI 3.0.0 不会。没有绑定时，可以[直接调用迁移检查目标](./maven-plugin#docs-and-migration)。`check-migration` 会扫描项目和测试的 Java 源码：命中迁移表中已移除的类或注解会使构建失败，命中仍存在但已弃用的条目只会警告。诊断会给出文件、行号、替代写法和本地文档位置。可用 `-Dultitools.migration.skip=true` 单独关闭检查；这不会关闭文档生成。
