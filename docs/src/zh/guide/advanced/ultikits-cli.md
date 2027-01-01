# UltiKits CLI

`ultikits` 是一个命令行工具。它能生成模块或外部插件的工程，也能把模块[发布到 UltiCloud](./publishing)。

本页以 4.1.1 为准。

## 安装

先装好 Node.js 18 或更高版本，再运行：

```bash
npm install -g @ultikits/cli@latest
ultikits --version
```

构建生成的工程还需要 JDK 25 和 Maven。

## 创建工程 {#创建新模块}

```bash
ultikits create
```

按提示填写，就会在当前目录下生成工程。目录已经存在时不会覆盖。

### 模板选择

| 你要写什么 | 命令 |
|---|---|
| UltiTools 模块 | `ultikits create` |
| 自己的 Paper 插件，使用 UltiTools 的功能 | `ultikits create --template external-plugin` |

不知道选哪个，见[写模块还是外部插件](./external-plugin-api#模块专属功能)。

### 提示和参数 {#交互提示}

每个提示都能用参数代替。五个都给出时不再提问，可以用在脚本里：

| 问什么 | 参数 | 默认值 |
|---|---|---|
| 模块名或插件名，大写字母开头，例如 `UltiHome` | `--name` | 无 |
| Java 包名 | `--package-name` | `com.example.<小写的名字>` |
| 一句话简介 | `--description` | 无 |
| 作者 | `--author` | `git config user.name` |
| UltiTools-API 版本 | `--api-version` | 最新的 7.x 正式版，直接按回车 |

```bash
ultikits create --name MyModule --package-name com.example.mymodule \
  --description "Example module" --author "Example Team" --api-version 7.18.0
```

::: tip 离线时写明版本
连不上 Maven Central 时也能生成工程，但推荐的版本会退回 `7.12.1`。请用 `--api-version` 写明你要的版本。
:::

### 生成的工程

```text
UltiHome/
├── pom.xml
├── AGENTS.md
├── README.md
└── src/
    ├── main/
    │   ├── java/com/example/ultihome/
    │   │   ├── UltiHome.java
    │   │   └── commands/ScaffoldExampleCommand.java
    │   └── resources/
    │       ├── plugin.yml
    │       └── messages/
    │           ├── en.yml
    │           └── zh.yml
    └── test/java/com/example/ultihome/
        ├── UltiHomeScaffoldTest.java
        └── UltiHomeServerIT.java
```

`plugin.yml` 里的 `api-version` 是你选的版本线的第一个版本，例如选 7.16.3 会写 `71600`。用到了某个补丁版本才有的功能，要自己[调高它](./module-versioning#按-api-级别选择版本)。外部插件的 `plugin.yml` 里没有这一项，里面的 `api-version` 是 Paper 的版本。

### 示例与测试 {#scaffold-tests}

工程里有一条示例命令、一个[进程内测试](./testing-in-process)和一个[真服务器测试](./testing-real-server)，都可以修改或删除。`AGENTS.md` 是写给[编程助手](./ai-agents)的说明。

`pom.xml` 里的 `ultitools.version` 是编译用的 UltiTools，`ultitools.testkit.version` 是测试包。生成时看到关于测试包版本的警告，就先核对第二个，再构建。

真服务器测试默认不运行。只有你本人阅读并同意 [Mojang EULA](https://aka.ms/MinecraftEULA) 之后，才能这样运行它：

```bash
mvn verify -Dultitools.test.acceptMojangEula=true -DskipITs=false
```

CLI 和生成的工程都不会替你同意。

### 构建与测试

```bash
cd UltiHome
mvn package
```

这会编译代码、运行进程内测试，并把 JAR 放进 `target/`。模块装到服务器的步骤见[快速开始](/zh/guide/quick-start#构建与安装)，外部插件直接放进 `plugins/`。

## 登录 {#身份验证}

发布和管理模块之前要登录。只生成工程不用。

### 浏览器登录 {#浏览器登录-设备授权}

```bash
ultikits login
```

CLI 显示一个代码并打开浏览器，在浏览器里确认代码就完成了。凭据保存在 `~/.ultikits/credentials.json`。

### 开发者密钥

没有浏览器的机器用开发者密钥登录：

1. 打开 [panel.ultikits.com/developer](https://panel.ultikits.com/developer)，复制以 `ucd_` 开头的密钥。
2. 运行 `ultikits login --token`，在提示时粘贴。

不要把密钥直接写在命令后面，它会留在命令行的历史记录里。在 CI 里用[环境变量](./publishing#ci)。

### 查看和退出登录 {#其他验证命令}

```bash
ultikits whoami     # 现在用的是哪个账号
ultikits logout     # 删除保存的凭据
```

## 旧链接去哪了 {#moved}

发布部分移到了[发布模块](./publishing)。手写模拟对象的测试示例由[测试包](./testing)代替。

| 原来的小节 | 现在的位置 |
|---|---|
| 联网情况 | [提示和参数](#交互提示){#network-access .moved-anchor} |
| 命令行参数 | [提示和参数](#交互提示){#命令行参数 .moved-anchor} |
| 环境变量 | [在 CI 里发布](./publishing#ci){#环境变量 .moved-anchor} |
| 项目配置、分类 | [准备 ultikits.json](./publishing#init){#项目配置 .moved-anchor}、[初始化](./publishing#init){#初始化项目配置 .moved-anchor}、[分类](./publishing#init){#分类 .moved-anchor} |
| 发布 | [发布一个版本](./publishing#publish){#发布 .moved-anchor}、[基本用法](./publishing#publish){#基本用法 .moved-anchor}、[参数](./publishing#options){#带参数发布 .moved-anchor}、[非交互模式](./publishing#options){#非交互模式 .moved-anchor} |
| `target/` 中有多个 JAR | [常见错误](./publishing#troubleshooting){#several-jars-in-target .moved-anchor} |
| 元数据优先级 | [参数](./publishing#options){#元数据优先级 .moved-anchor} |
| 上传失败与重试 | [版本的三种状态](./publishing#states){#上传失败与重试 .moved-anchor} |
| 模块的 API 级别 | [发布前检查](./publishing#before){#模块的-api-级别 .moved-anchor} |
| 模块管理 | [管理模块](./publishing#modules){#模块管理 .moved-anchor}、[列出](./publishing#modules){#列出模块 .moved-anchor}、[详情](./publishing#modules){#模块详情 .moved-anchor}、[删除](./publishing#delete){#删除模块 .moved-anchor}、[其他命令](./publishing#modules){#其他模块命令 .moved-anchor} |
| 版本管理 | [管理版本](./publishing#versions){#版本管理 .moved-anchor}、[列出](./publishing#versions){#列出版本 .moved-anchor}、[撤回](./publishing#withdraw){#撤回版本 .moved-anchor} |
| CI/CD | [在 CI 里发布](./publishing#ci){#ci-cd-github-actions .moved-anchor}、[配置步骤](./publishing#ci){#配置步骤 .moved-anchor}、[发布新版本](./publishing#ci){#发布新版本 .moved-anchor} |
| 常见问题 | [常见错误](./publishing#troubleshooting){#常见问题 .moved-anchor}、[未登录](./publishing#troubleshooting){#not-logged-in-错误 .moved-anchor}、[找不到 JAR](./publishing#troubleshooting){#no-jar-file-specified-and-none-found-in-target .moved-anchor}、[多个 JAR](./publishing#troubleshooting){#multiple-jars-in-target .moved-anchor}、[缺少字段](./publishing#troubleshooting){#缺少必填字段 .moved-anchor}、[凭据无效](./publishing#troubleshooting){#发布时凭据无效 .moved-anchor}、[API 级别](./publishing#troubleshooting){#因-api-级别被拒绝上传 .moved-anchor} |
| 不启动服务器的模块测试 | [单元测试](./testing-units){#serverless-module-tests .moved-anchor} |
| 消息目录 | [语言文件](./testing-units#message-files){#消息目录 .moved-anchor} |
| 表单与箱子回调 | [对话框](./testing-in-process#dialogs){#表单与箱子回调 .moved-anchor} |
| 配置绑定的调度 | [时间](./testing-in-process#time){#配置绑定的调度 .moved-anchor} |
| 配置校验 | [修改配置](./testing-in-process#change-a-setting){#配置校验 .moved-anchor} |
| 数据实体 | [存储](./testing-in-process#storage){#数据实体 .moved-anchor} |
| 引导期内容 | [真服务器测试](./testing-real-server){#引导期内容 .moved-anchor} |
