---
description: "UltiTools 支持哪些服务端和 Minecraft 客户端，旧版本上少了什么，一个 Minecraft 版本会支持到什么时候。"
---

# 支持的服务端和客户端

自 v7.19.0 起，同一个 UltiTools JAR 可以在下表的每个 Paper 版本上运行。UltiTools 7.0 到 7.18 只能在 Paper 26.3（build 258）和 Java 25 上运行。

## Paper 版本 {#servers}

| Paper | 服务器的 Java | Minecraft 客户端 |
|---|---|---|
| 1.21.8 | 21 或更新 | 1.21.8 |
| 1.21.10 | 21 或更新 | 1.21.10 |
| 1.21.11 | 21 或更新 | 1.21.11 |
| 26.1.2 | 25 | 26.1.2 |
| 26.2 | 25 | 26.2 |
| 26.3 | 25 | 26.3 |

每个版本测试用的是哪个 build，见[支持表](https://github.com/UltiKits/UltiTools-Reborn/blob/main/COMPATIBILITY.md#support-matrix)。同一版本更新的 build 一般也能用。不在表里的版本不作保证。

模块和插件有自己的要求。服务器是 Paper 1.21.8 到 1.21.11 时，只安装作者写明支持你这个版本的模块和插件。

### Paper 26.4 {#paper-26-4}

Paper 26.4.1 还是测试版。我们尽量让 UltiTools 能在上面运行，每次改代码都会在它上面启动并做简单测试。它不在支持表里，可能会遇到问题。

## 客户端 {#clients}

自 v7.19.0 起，每个受支持的服务端版本，都保证能配合它自己版本的原版客户端使用。例如 26.3 的服务器，玩家用 26.3 的客户端。

通过 ViaVersion 或 Geyser，别的客户端也能进服。UltiTools 不保证它们的所有功能都正常，页面的样子也可能不同。这样遇到的问题仍然可以反馈。

## 旧版本上少了什么 {#missing}

有些功能看服务端的版本，有些看玩家客户端的版本。命令、数据、配置和对话框在所有版本上都能用。

| 版本 | 有什么不同 | 玩家或服主看到什么 |
|---|---|---|
| 26.3、26.4、26.4.1 以外的客户端 | 没有[组件页面](./layout-pages)和[对话框面板](../server/ui-and-items#panel) | Minecraft 的普通对话框，文字和按钮相同，没有颜色、图标和排版 |
| 26.4 和 26.4.1 的客户端 | [较长的表单](./layout-forms#long-forms)样子不同 | 从窗口顶部铺到底部的面板，不是卡片 |
| 1.21.9 以前的服务端 | 文字里没有物品图标和玩家头像 | 页面省掉它们 |
| 1.21.11 以前的服务端 | 游戏规则用旧的名字 | 面板显示和接受的是 `keepInventory`，不是 `minecraft:keep_inventory` |

服务器装了 ViaVersion 时，看玩家自己客户端的版本。

要写一个能在这几个版本上用的模块或插件，见[一个 JAR 支持多个 Minecraft 版本](./minecraft-versions)。

## 其他服务端 {#other-servers}

| 服务端 | 支持情况 |
|---|---|
| Purpur 和 Leaf | 自 v7.19.0 起，每次改代码都会在这两种服务端上启动并做简单测试，只测 Minecraft 26.3。完整的测试在 Paper 上做 |
| 其他基于 Paper 的服务端 | 没有测试。遇到问题时，先看在 Paper 上会不会出现 |
| Spigot | 不支持 |
| Folia | 不支持 |

## 支持到什么时候 {#how-long}

UltiTools 支持的 Minecraft 版本没有数量上限。

将来某个新的 UltiTools 版本会停止支持一些 Minecraft 版本。它的发布说明会一次列出全部，而且前一个版本的发布说明会先预告。

你的服务器正好是这样的 Minecraft 版本时，可以继续使用最后一个支持它的 UltiTools 版本。那个版本照样可以下载。

UltiTools 7.19.0 没有停止支持任何版本。

## 比 1.21.8 更旧的服务器 {#older}

服务器不能升级时，请留在 UltiTools 6.x，并选择支持 6.x 的模块。做法和限制见 [6.5.0 归档指南](/zh/v6.5.0/guide/advanced/older-servers.html)。

- 给 6.x 写模块：用旧版命令行工具生成工程，`npx @ultikits/cli@2.0.1 create`。
- 把 6.x 的模块升级到 7.x：见 [UltiTools 6.x 迁移](./upgrading-to-7)。
