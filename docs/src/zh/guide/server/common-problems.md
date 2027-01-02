---
description: "写给服主：UltiTools 的几种日志提示和现象是什么原因，例如经济功能不能用，以及怎样解决。"
---

# 常见问题

本页写给服主，说明几种日志提示和现象的原因。

## 经济功能不可用 {#economy}

启动后，日志里有一条关于经济的说明：

| 日志 | 意思 | 怎么做 |
|---|---|---|
| `Vault not installed` | 没有安装 Vault | 安装 Vault 和一个经济插件 |
| `no economy provider is registered` | 有 Vault，没有经济插件 | 安装支持 Vault 的经济插件，例如 EssentialsX |
| `registered only a VaultUnlocked economy` | 经济插件只支持 VaultUnlocked | 在那个插件里打开对旧版 Vault 的支持 |
| `Hooked into Vault, economy provider: …` | 可以使用 | 不用处理 |

之后如果出现 `Module '<名称>' requested the economy service` 这样的警告，表示有模块要用经济，但现在没有。这不是模块的错误，按上表处理。

装了几个经济插件时，框架用 Vault 里优先级最高的一个，不会合并余额。

## Boss 栏一直不消失 {#stuck-boss-bar}

用插件管理工具停用 UltiTools，或执行 `/reload` 之后，正在显示的 Boss 栏会留在屏幕上。玩家重新进服后就没有了。要更新插件时，请重启服务器。
