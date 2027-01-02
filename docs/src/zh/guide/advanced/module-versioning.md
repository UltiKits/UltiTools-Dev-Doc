# 模块版本规范

你的模块在 `plugin.yml` 里有两个数字要定：`version` 告诉服主这次更新要不要多做什么，`api-version` 决定模块能装在哪些版本的 UltiTools 上。

本页写给模块作者。外部插件只需要看[在代码里检查版本](#runtime-check)。服主怎样安装和更新模块，见[安装、更新和排查模块](../server/modules)。

## 版本号的选择 {#版本号的选择}

看服主换上新的 JAR 以后，还要不要做别的事：

| | 服主要做什么 | 例子 |
|---|---|---|
| MAJOR，`1.4.2` → `2.0.0` | 要动手：改配置、迁移数据、先升级 UltiTools | 改了权限节点的名字，原来授予的权限都失效 |
| MINOR，`1.4.2` → `1.5.0` | 只换 JAR，多了新功能 | 加了一条命令 |
| PATCH，`1.4.2` → `1.4.3` | 只换 JAR | 修缺陷，或者重写了内部代码 |

### 检查清单 {#检查清单}

- [ ] 服主要手动改配置文件吗？→ MAJOR
- [ ] 旧数据要迁移吗？→ MAJOR
- [ ] 删除或改名了命令、权限节点吗？→ MAJOR
- [ ] 提高了 `api-version` 吗？旧版 UltiTools 的服主要先升级。→ MAJOR
- [ ] 别的开发者编译时依赖你的模块，而你删改了公开方法？→ MAJOR
- [ ] 以上都不是，有新功能？→ MINOR
- [ ] 以上都不是，也没有新功能？→ PATCH

每次发布都要换版本号，JAR 里 `plugin.yml` 的版本要和发布的版本相同。

### 版本号的比较 {#comparing}

UltiTools 用版本号判断有没有更新。它按 `.` 和 `-` 分段，一段一段地比：

- 数字按大小比，所以 `1.10.0` 大于 `1.9.0`。
- `1.0.0-alpha`、`1.0.0-beta`、`1.0.0-rc`、`1.0.0-SNAPSHOT` 依次变大，都小于 `1.0.0`。
- `+` 以及后面的内容不参与比较，`1.2.1+a` 和 `1.2.1+b` 算同一个版本。

::: warning 版本号只能往上走
不要中途换编号方式，例如从 `2026.1` 改成 `1.0`。否则服主收不到更新提示，或者被提示装一个更旧的版本。
:::

## api-version 的写法 {#按-api-级别选择版本}

`api-version` 写你支持的最低 UltiTools 版本的 API 级别。它不是 Paper 的版本，也不是模块的版本。

| UltiTools-API | API 级别 | 算法 |
|---|---|---|
| 7.0.0、7.9.0 | `700`、`790` | 7.10.0 之前：去掉版本号里的点 |
| 7.10.0、7.10.1 | `71000`、`71001` | 7.10.0 起：主版本 × 10000 + 次版本 × 100 + 补丁版本 |
| 7.18.0、8.0.0 | `71800`、`80000` | 同上 |

加载模块和用 `/upm` 安装时，UltiTools 都会检查它：必须是整数，不低于 `700`，也不高于服务器上 UltiTools 的级别。不符合的模块不会加载，也不会安装。

::: warning 7.10.0 是 71000，不是 710
`710` 是 7.1.0。写成 `710`，7.1 到 7.9 的服务器也会加载你的模块，用到新功能时才出错。
:::

发布到 UltiCloud 的 JAR 必须写 `api-version`。服主只会看到自己的 UltiTools 能装的版本。

### 依赖版本和 api-version {#pin-与-api-version}

`pom.xml` 里 `UltiTools-API` 的版本只在编译时有用，它不会进入 JAR，服务器也看不到。服务器检查的只有 `api-version`。

![你用 7.13.0 编译，api-version 写 700，服主装的是 7.5.0。加载时只比较 api-version，所以允许加载，运行到 7.10 才有的方法时抛出 NoSuchMethodError。api-version 写成 71000，就会在加载时拒绝。](./diagrams/two-versions.svg)

- 用了某个版本才有的功能，就把 `api-version` 提高到那个版本。文档里的「7.10+」小标记就是提醒这件事。
- 最稳妥的做法是编译也用你支持的最低版本。用了它没有的方法，编译时就会报错。{#对-ultitools-api-的-pin}
- 不用追最新版，用到新功能时再提高。
- 框架升级后，已经发布的 JAR 也可能出错，见[二进制兼容](./binary-compatibility)。

### 在代码里检查版本 {#runtime-check}

`UltiTools.getPluginVersion()` 返回服务器上 UltiTools 的 API 级别。外部插件没有地方声明要求的 UltiTools 版本，可以在启动时自己检查：

```java
if (UltiTools.getPluginVersion() < 71000) {
    throw new IllegalStateException("This plugin needs UltiTools 7.10.0 or newer.");
}
```

放在 `onEnable()` 里，`UltiToolsAPI.connect(this)` 之前。

## 让 /upm 正确识别模块 {#upm-rules}

- 在 `plugin.yml` 里写一个独有的 `identify-string`。没有它，同名的模块可能被认错。
- 云端登记的版本要和 JAR 里的 `version` 一样，否则下载会被拒绝。
- 服主用 `/upm` 更新后，新版本如果没能启动，UltiTools 会自动换回旧的 JAR。已经开始[转换数据](../essentials/data/upgrades#upgrade-steps)时，服主[要多做一步](../server/modules#restart)。

## 框架的版本号 {#与框架版本号的区别}

`UltiTools-API` 自己的版本号不是严格的语义化版本，小版本也可能移除接口。每个版本改了什么，见[发布说明](../release-notes/7.18.0)和 [`COMPATIBILITY.md`](https://github.com/UltiKits/UltiTools-Reborn/blob/main/COMPATIBILITY.md)。

## 同一模块的两个副本 {#同一模块的两个副本}

服主更新时忘了删旧 JAR，模块目录里就会有两份。UltiTools 只加载文件名靠前的那一份，**不看版本号**：`MyModule-1.0.0.jar` 会压过 `MyModule-1.1.0.jar`，新版本不生效。

启动日志会用 `ULTI-6021` 列出所有副本和实际加载的那一个。收到「更新了没有变化」的反馈时，先请服主查这条日志。

`api-version` 不符合要求的副本不参与。

自 v7.19.0 起，模块也可以放在 `plugins/` 里。两个目录里都有时，运行模块目录里的那一份，见[放进 plugins 目录的模块](./modules-in-plugins#limits)。

## 旧链接去哪了 {#moved}

| 现在的页面 | 原来的标题 |
|---|---|
| 二进制兼容 | [框架引起的兼容性中断](./binary-compatibility){#框架引起的兼容性中断 .moved-anchor}、[API 被移除](./binary-compatibility#removed){#api-被移除 .moved-anchor}、[描述符变更](./binary-compatibility#changed){#描述符变更 .moved-anchor}、[双向影响](./binary-compatibility#changed){#双向影响 .moved-anchor}、[需要执行的操作](./binary-compatibility#changed){#需要执行的操作 .moved-anchor}、[检查产物](./binary-compatibility#check){#检查产物 .moved-anchor}、[输出的判读](./binary-compatibility#check){#输出的判读 .moved-anchor}、[同时支持两个框架版本](./binary-compatibility#several-versions){#同时支持两个框架版本 .moved-anchor}、[其它链接错误](./binary-compatibility#errors){#其它链接错误 .moved-anchor}、[新增的注解属性](./binary-compatibility#annotations){#新增的注解属性 .moved-anchor} |
| 安装、更新和排查模块 | [在服务器上更新和卸载](../server/modules#upm){#在服务器上更新和卸载 .moved-anchor}、[命令与待生效清单](../server/modules#upm){#命令与待生效清单 .moved-anchor}、[/upm 接受的名称](../server/modules#upm-names){#upm-names .moved-anchor}、[启动时应用与恢复](../server/modules#restart){#启动时应用与恢复 .moved-anchor}、[已知限制](../server/modules#restart){#已知限制 .moved-anchor} |
| UltiTools 6.x 迁移 | [7.0 的 API 基线](./upgrading-to-7){#modules-6x-to-7 .moved-anchor}、[7.0 原生物品与音效 API](./upgrading-to-7#items-and-sounds){#_7-0-原生物品与音效-api .moved-anchor}、[箱子界面的移除](./upgrading-to-7#chest-and-confirmation){#legacy-chest-removal .moved-anchor} |
| 6.5.0 的文档 | [6.x 的更新与卸载](/zh/v6.5.0/guide/advanced/module-versioning.html){#_6-x-的更新与卸载 .moved-anchor} |
