# 语言与文字

本页写给服主，说明怎样选择服务器的语言、怎样修改 UltiTools 和模块的文字。

## 选择语言 {#language}

设置在 `plugins/UltiTools/config.yml` 里，改完执行 `/ul reload`：

```yaml
language: "auto"
fallback-language: "auto"
```

| 设置 | 作用 |
|---|---|
| `language` | 玩家看到的语言。`auto` 是每个玩家用自己客户端的语言，写 `zh` 或 `en` 就让所有人用同一种 |
| `fallback-language` | 控制台和日志的语言，也用在没有玩家那种语言的时候 |

常见的需要：

- **控制台想用中文**：写 `fallback-language: zh`。云主机和容器常用 UTC 时区，`auto` 会选英文。
- **所有人都用中文**：写 `language: zh`。
- **所有人用你自己的一套文字**：写 `language: zh`，再把文字写进 [`zh.yml`](#overrides)。旧配置里 `zh-myserver` 这样的名称等同于 `zh`。

`fallback-language` 是 `auto` 时这样决定：`language` 是具体的语言，就用它。`language` 也是 `auto`，就看服务器的时区：中国大陆、香港和澳门的时区用中文，其他都用英文，包括新加坡和 `Etc/GMT-8`。启动日志里的 `Fallback language` 一行写着选了什么和原因。

少数日志固定是英文。

## 修改文字 {#overrides}

1. 找到原来的文字。UltiTools 启动时把它们抄到 `messages/reference/` 里，供你参考。改这里的文件没有用。
2. 在上一层目录里新建同名的文件，只写要改的键：

   | 哪里的文字 | 文件 |
   |---|---|
   | UltiTools | `plugins/UltiTools/messages/<语言>.yml` |
   | 模块 | `plugins/UltiTools/pluginConfig/<模块名>/messages/<语言>.yml` |
   | 连接到 UltiTools 的插件 | `plugins/<插件名>/messages/<语言>.yml` |

3. 执行 `/ul reload`。只更新一个模块或插件时，用 `/ul reload <名称>`。

例如，把模块的一句话改成金色：

```yaml
home:
  limit_reached: "<gold>最多 <max> 个家，赞助可以增加。"
```

- 文件名必须以 `.yml` 结尾，用 UTF-8 编码。
- 颜色写成 `<gold>` 这样的标签。`&6` 会原样显示，有 `§6` 时整句都不起作用。
- `<max>` 这类是程序填入的内容，要照原样保留。
- 用新的语言名，例如 `ja.yml`，就增加一种语言。

文件格式写错时，日志写着文件名和位置，并改用原来的文字。UltiTools 不会改动你的文件。

## 更换 JAR 之前先停服 {#replacing-jars}

`/ul reload` 会从 JAR 里重新读取文字。服务器运行时替换或删除 UltiTools、模块或插件的 JAR，可能让文字变成键名，直到重启。请停服以后再更换。
