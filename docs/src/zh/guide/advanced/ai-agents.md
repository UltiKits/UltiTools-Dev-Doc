# 编程助手的项目指南

编程助手凭记忆写出的代码，常常用错版本。让它先读你所依赖的那个版本的文档。模块和外部插件的做法相同。

## 与依赖匹配的本地文档

UltiTools 的 JAR 里带着自己的文档。用 [CLI](./ultikits-cli) 生成的工程，运行：

```bash
mvn initialize
```

文档就在 `target/ultitools-docs/` 里。先打开其中的 `VERSION`，确认版本没错：

| 路径 | 内容 |
|---|---|
| `README.md`、`index.json` | 从哪里开始读，以及文件清单 |
| `errors/` | 每个错误码的原因和改法 |
| `migration/` | 移除了什么，换成什么 |
| `testkit/` | 测试包自己的文档和错误码，依赖了测试包才有 |
| `guide/llms-full.txt` | 本站同一版本的英文全文，下载成功才有 |

这个目录每次构建都会重新生成，不要把自己的文件放在里面。

- 自己写的 Maven 工程，先加上[文档目标](./maven-plugin#docs-and-migration)。
- 用 Gradle 时，直接打开 UltiTools-API 的 JAR，文档在 `META-INF/ultitools-docs/` 里。

## 项目根目录的 AGENTS.md

CLI 生成的 `AGENTS.md` 写好了怎样读文档、构建和运行测试，多数编程助手会自动读它。

自己的约定写在 `<!-- ultitools:managed:start -->` 和 `<!-- ultitools:managed:end -->` 之外。标记里面的内容，以后可能由 CLI 更新。

::: warning 不要让助手替你同意 EULA
真服务器测试要你本人同意 [Mojang EULA](https://aka.ms/MinecraftEULA) 才能运行。这个设置请自己写，不要交给助手。
:::

## 按版本访问线上全文

助手能上网时，给它这个地址，把版本换成你的依赖版本：

| 语言 | 地址 |
|---|---|
| 中文 | `https://dev.ultikits.com/zh/v7.18.0/llms-full.txt` |
| 英文 | `https://dev.ultikits.com/v7.18.0/llms-full.txt` |

快照版本要写全，例如 `v7.18.1-SNAPSHOT`。

## 检查助手写的代码 {#迁移诊断}

改完以后运行 `mvn verify`。CLI 生成的工程会同时[检查迁移](./maven-plugin#docs-and-migration)：代码用到已移除的类或注解时，构建失败，并指出哪一行、换成什么。
