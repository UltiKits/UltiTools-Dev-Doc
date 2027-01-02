---
description: "Hangar、Modrinth 和 MineBBS 各接受什么样的插件，上传前要准备什么，怎样写明插件需要 UltiTools。"
---

# 在插件站上架

本页写给[外部插件](./external-plugin-api)的作者，也就是 JAR 放在 `plugins/` 里的插件。自 v7.19.0 起，也适用于[能放进 `plugins/`](./modules-in-plugins) 的模块。其他模块不要传到这些站点，因为 Paper 不能从那里加载它们。要让模块出现在 `/upm` 市场里，见[发布模块](./publishing)。

各站的规则核对于 2027 年 1 月 2 日。规则会变，上传前请打开下面的链接再看一遍。

| 站点 | 规则 | 我们能读到的 |
|---|---|---|
| Hangar | [Resource Guidelines](https://hangar.papermc.io/guidelines)，2025 年 12 月 30 日更新 | 全部 |
| Modrinth | [Content Rules](https://modrinth.com/legal/rules)，2026 年 8 月 13 日修改 | 全部 |
| MineBBS | [条款和规则](https://www.minebbs.com/help/terms/)，以及[服务端插件区](https://www.minebbs.com/forums/mcjeplugin/)置顶的版规 | 只有条款 |

## 要准备的东西 {#prepare}

- 测试过的 JAR。每个站都上传同一个文件，不要重新构建。
- 名称里不带版本、平台和宣传语。Hangar 不接受 `Warps-1.19`、`Warps-Paper` 这样的名称。
- 一段介绍，写清插件做什么、为什么值得下载、下载前必须知道什么。Modrinth 要求写这三项，而且要有英文，只面向一种语言的项目除外。
- 你测试过的服务端版本和 Java 版本。
- 许可证，以及你用到的代码和图片来自哪些项目。
- 要放截图时，用真实的截图。

## 写明依赖 UltiTools {#dependency}

没有 UltiTools，你的插件就不能启动。在三个地方写明：

1. JAR 里的描述文件，写 [`depend` 或 `dependencies.server`](./external-plugin-api#_2-插件描述文件中的依赖)。
2. 站点的依赖设置。Modrinth 要求把所有依赖写进每个版本的 `Dependencies`。Hangar 可以选 Hangar 上的项目，也可以填别处的链接。
3. 介绍的开头，写上最低需要哪个 UltiTools 版本，并附[下载地址](https://github.com/UltiKits/UltiTools-Reborn/releases)。Paper 只检查有没有 UltiTools，不检查版本。

上架的是模块时，介绍里还要写明：放进 `plugins/` 需要 UltiTools 7.19.0 或更新，而且 `/upm` 不会更新放在那里的文件。

用 Hangar 的 [Gradle 发布插件](https://docs.papermc.io/misc/hangar-publishing/)时，在 `register(Platforms.PAPER)` 里这样写依赖：

```kotlin
dependencies {
    url("UltiTools", "https://github.com/UltiKits/UltiTools-Reborn") {
        required.set(true)
    }
}
```

## Hangar {#hangar}

- 文件放进所选平台的插件目录后必须能加载。可以要求先装好依赖、写好配置。
- 不接受混淆过的代码。
- 功能不能要付费或要你发的许可密钥才能用。可以放捐赠和付费支持的链接。
- 尽量直接上传文件。用下载链接时，要直接指向这个版本的文件，不能要账号、密码，也不能经过广告。
- 改自别人的项目时，要有明显的改动，或者是接手已经停更的项目，并写明原项目和作者。
- 插件不能给你自己或你指定的人特殊待遇，例如专属的显示名或管理员（OP）权限。
- 不要宣传用于绕过正版账号的服务器。

## Modrinth {#modrinth}

- 标题只写名称。简介要短，不带格式，不重复标题。
- 介绍只看纯文字也要能读懂。不要用标题样式写普通的句子。
- `Additional files` 只放源码 JAR 之类的文件。功能不同的插件要另建项目。
- 上传的所有内容，你都要有权分发。上传别人的作品，要有对方的许可，或者许可证允许。
- 符合哪一项[内容披露](https://support.modrinth.com/en/articles/16567675-content-disclosures)就勾选哪一项，例如插件有付费功能，或者会发送使用数据。

### 用 AI 制作的内容 {#modrinth-ai}

Modrinth 自 2026 年 8 月 13 日起对生成式 AI 有专门的规则。有下面任何一种情况，就必须加上 `Contains AI-generated content` 这项披露：

- 代码有相当一部分是 AI 产出的。
- 有图片或别的素材主要或全部是 AI 产出的。
- 项目的设计或功能依赖生成式 AI。
- 项目页面的某个部分（例如介绍）或发布过程依赖生成式 AI。

下面两种情况，披露了也不允许：

- 项目页面的任何位置使用 AI 制作的图片，包括图标。
- 公开发布主要或全部由 AI 产出的项目。

怎样算「相当一部分」，见 Modrinth 的[说明](https://support.modrinth.com/en/articles/16551575-disclosure-and-usage-of-ai)。检查语法、审查代码、重构几个函数通常不算。整个类、翻译或 AI 写的介绍都算。

## MineBBS {#minebbs}

MineBBS 是中文论坛。它的条款不允许上传带病毒或后门的内容，管理团队可以编辑、移动或删除任何资源。

插件的发布规则在[服务端插件区](https://www.minebbs.com/forums/mcjeplugin/)的置顶帖《【版规】Java版多人游戏-服务端插件区资源发布规范（2024/8/04）》里。没有账号时我们打不开这个帖子，所以本页不转述。上传前请登录后阅读。

## 提交前检查 {#before}

下面每一项都至少违反一个站的规则：

| 问题 | 站点 |
|---|---|
| JAR 放进 `plugins/` 后不能加载 | Hangar |
| 名称里有版本、平台或宣传语 | Hangar、Modrinth |
| 版本的依赖里没有写 UltiTools | Modrinth |
| 介绍没有说明插件做什么，或者没有英文 | Modrinth |
| 代码混淆过，或者功能需要许可密钥 | Hangar |
| 下载链接需要账号或密码 | Hangar |
| 照搬别人的项目，或者改自别人的项目却没有写明 | Hangar、Modrinth |
| 用了 AI 却没有披露，或者图标是 AI 制作的 | Modrinth |
