---
description: "让服主可以把你的 UltiTools 模块像普通插件一样放进 plugins/：加一个空类和一个 paper-plugin.yml，以及有哪些限制。"
---

# 放进 plugins 目录的模块 <Badge type="info" text="7.19+" />

模块一般放在 `plugins/UltiTools/plugins/`。自 v7.19.0 起，你可以让同一个 JAR 也能像普通插件一样放进 `plugins/`。服主按习惯的方式安装，你也可以把它放到[插件站](./plugin-sites)上。

本页写给模块作者。[外部插件](./external-plugin-api)本来就放在 `plugins/` 里。

::: warning 这个接口还是实验性的
`ModulePlugin` 在以后的 7.x 版本里还可能改变。换用更新的 UltiTools-API 之前，先看发布说明。
:::

## 两个文件 {#files}

依赖 7.19.0 或更新的 `UltiTools-API`，再加下面两个文件。模块的其他内容都不用改。

一个空的类：

```java
package com.example.shop.plugin;

import com.ultikits.ultitools.api.ModulePlugin;

public final class ShopPlugin extends ModulePlugin {
}
```

- 保持它是空的。模块放在模块目录时不会运行这个类，写在里面的代码只在一个位置有效。
- 放在模块[不扫描](./ioc-container)的包里。例如模块扫描 `com.example.shop.module`，就放在 `com.example.shop.plugin`。否则 7.19.0 以前的 UltiTools 会为这个类记录一条带调用栈的警告。

还有 `src/main/resources/paper-plugin.yml`，和模块的 `plugin.yml` 放在一起：

```yaml
name: Shop
version: '1.0.0'
main: com.example.shop.plugin.ShopPlugin
api-version: '1.21.8'
dependencies:
  server:
    UltiTools:
      load: BEFORE
      required: true
      join-classpath: true
```

- `name` 和 `version` 与 `plugin.yml` 里的相同。不同时日志有警告。
- `main` 是上面的空类。`plugin.yml` 里的 `main` 仍然是模块主类。
- `api-version` 是你支持的最旧的 Paper 版本，不是 UltiTools 的 API 级别。

[示例模块](https://github.com/UltiKits/UltiTools-Reborn/tree/main/examples/demo-module)里有这两个文件。

## 用到的其他模块和插件 {#dependencies}

你的模块用到的每个插件和模块，也要写在 `dependencies.server` 下面。`plugin.yml` 里的声明和 [`@PluginDependency`](./module-dependencies) 保持不变：

```yaml
dependencies:
  server:
    UltiTools: {load: BEFORE, required: true, join-classpath: true}
    Economy: {load: BEFORE, required: false, join-classpath: true}
    Vault: {load: BEFORE, required: true, join-classpath: true}
```

- 用到别的模块时，写它的 `paper-plugin.yml` 里的 `name`，并写 `required: false`。缺少它时，UltiTools 会说明缺哪个模块、该怎么办。写成 `required: true`，Paper 会先拦下，只报告缺少插件。
- 互相需要的模块要放在同一个目录里。一个在 `plugins/`、另一个在模块目录时，需要对方的那个不启动，提示里会写明是哪个模块、在哪个文件里。
- 已安装的插件写在 `plugin.yml` 里，却没有写进 `paper-plugin.yml` 时，日志有警告。模块可能找不到那个插件的类。

## 限制 {#limits}

| 情况 | 结果 |
|---|---|
| UltiTools 是 7.19.0 以前的版本 | JAR 只能放在模块目录 |
| 模块有 [`bootstrapper`](./startup-phases) | 只能从模块目录运行。放在 `plugins/` 里不启动，提示会写明该移到哪里 |
| 两个目录里都有同一个模块 | 运行模块目录里的那一份，不看版本号，见[给服主的说明](../server/modules#folders) |
| 服主停用了这个插件 | 整个模块停止运行 |
| `/upm` | 不改动 `plugins/` 里的文件 |

两个 JAR 的主类、`name` 或 `identify-string` 有一样相同，就是同一个模块。名称不分大小写。

用 [`symcheck.py`](./binary-compatibility#check) 和 7.19.0 以前的 UltiTools 比较时，它会报告缺少 `ModulePlugin`。这是正常的，不影响放在模块目录里使用。

## 两个目录都测试 {#test}

[真服务器测试](./testing-real-server)把你的模块装进模块目录。要测放在 `plugins/` 的情况，再写一个测试类，把这个 JAR 当作普通插件：

```java
@UltiToolsServerTest(projectKind = UltiToolsServerTest.ProjectKind.EXTERNAL_PLUGIN)
class ShopInPluginsIT {
    @Test
    void runsFromThePluginsFolder(RealServer server) {
        assertTrue(server.console("ul list").contains("Shop 1.0.0 (plugins folder: "));
        server.assertNoErrors();
    }
}
```
