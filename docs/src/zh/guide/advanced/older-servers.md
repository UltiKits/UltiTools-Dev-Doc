---
description: "UltiTools 支持哪些服务端和 Minecraft 客户端，一个 Minecraft 版本会支持到什么时候，服务器版本更旧时怎么办。"
---

# 支持的服务端和客户端

UltiTools 7.x 只支持 Paper 26.3 和 Java 25，不能在更旧的 Paper 或 Spigot 上运行。

## 客户端 {#clients}

自 v7.19.0 起，每个受支持的服务端版本，都保证能配合它自己版本的原版客户端使用。例如 26.3 的服务器，玩家用 26.3 的客户端。

通过 ViaVersion 或 Geyser，别的客户端也能进服。UltiTools 不保证它们的所有功能都正常，页面的样子也可能不同。这样遇到的问题仍然可以反馈。

## 其他服务端 {#other-servers}

| 服务端 | 支持情况 |
|---|---|
| Purpur 和 Leaf | 自 v7.19.0 起，每次发布前都会在这两种服务端上启动并做简单测试，只测 Minecraft 26.3。完整的测试在 Paper 上做 |
| 其他基于 Paper 的服务端 | 没有测试。遇到问题时，先看在 Paper 上会不会出现 |
| Spigot | 不支持 |
| Folia | 不支持 |

## 支持到什么时候 {#how-long}

UltiTools 支持的 Minecraft 版本没有数量上限。

将来某个新的 UltiTools 版本会停止支持一些 Minecraft 版本。它的发布说明会一次列出全部，而且前一个版本的发布说明会先预告。

你的服务器正好是这样的 Minecraft 版本时，可以继续使用最后一个支持它的 UltiTools 版本。那个版本照样可以下载。

UltiTools 7.19.0 没有停止支持任何版本。

## 比 7.x 支持的更旧的服务器 {#older}

服务器不能升级时，请留在 UltiTools 6.x，并选择支持 6.x 的模块。做法和限制见 [6.5.0 归档指南](/zh/v6.5.0/guide/advanced/older-servers.html)。

- 给 6.x 写模块：用旧版命令行工具生成工程，`npx @ultikits/cli@2.0.1 create`。
- 把 6.x 的模块升级到 7.x：见 [UltiTools 6.x 迁移](./upgrading-to-7)。
