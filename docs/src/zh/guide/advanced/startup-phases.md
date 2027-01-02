# 启动阶段与早期钩子

自定义附魔、标签和数据包要在世界加载之前加入游戏，这时你的模块主类还没有运行。要加这三样内容，就写一个早期钩子。其他模块不需要它，可以跳过本页，只看[让服主看懂你的错误](#did-not-start)和[其他插件的类](#其他插件的类)。

外部插件不能用本页的钩子，请用 Paper 自己的 `bootstrapper`。

## 两个阶段 {#两个阶段}

![启动分成两段。引导期在世界加载之前，运行你的早期钩子，只能用自己的类、服务端 API 和 context 里的方法。启用期在世界加载之后，运行 registerSelf，可以用注入、Bukkit 和声明过的其他插件。](./diagrams/startup-phases.svg)

## 写一个早期钩子 {#早期钩子}

在模块的 `plugin.yml` 里用 `bootstrapper:` 指定一个类：

```yaml
name: MyModule
main: com.example.mymodule.MyModule
version: '1.0.0'
api-version: 71800
bootstrapper: com.example.mymodule.FrostBootstrap
```

这个类放在同一个 JAR 里，实现 `ModuleBootstrap`，并有公开的无参构造函数。下面的例子加了三样内容：{#bootstrap-content}

<<< @/../examples/src/main/java/com/ultikits/docs/modules/FrostBootstrap.java

| `context` 的方法 | 用途 |
|---|---|
| `enchantments()` | 添加自定义附魔。不能替换已有的附魔 |
| `tags()` | `addToTag` 往标签里加内容，`setTag` 新建或替换自己的标签。只支持物品和附魔的标签 |
| `datapacks()` | 启用 JAR 里的一个数据包 |
| `logger()` | 写日志，带有模块名 |
| `moduleName()`、`moduleJar()` | 模块的名字和 JAR 的路径 |

- **命名空间**：新附魔和 `setTag` 的键，命名空间要用模块名得出的那一个，例如 `MyModule` 对应 `mymodule`。拿不准时用 `MessageKey.namespaceFor("MyModule")` 查看。`addToTag` 可以用别人的命名空间。
- **数据包**：放在 JAR 的 `datapacks/<包名>/` 下，里面要有 `pack.mcmeta`。包名只能用小写字母、数字、`-` 和 `_`，最多 32 个字符。只放目录不调用 `embedded`，数据包不会启用。
- **附魔的字段**：见 Paper 的 [`EnchantmentRegistryEntry.Builder`](https://jd.papermc.io/paper/26.3/io/papermc/paper/registry/data/EnchantmentRegistryEntry.Builder.html)。

启动日志里会有一行，写明模块加了几个附魔、标签和数据包，可以用来确认钩子生效。`/minecraft:reload` 会重新应用标签和数据包，不会再运行钩子。

::: warning 这些接口是实验性的
它们依赖 Paper 的实验性接口。Paper 改动时，以后的 7.x 版本也可能跟着改。
:::

### 钩子里不能做的事 {#hook-limits}

- 不能用 Bukkit 服务器、注入的服务和世界，也不能用其他插件的类。
- 不要碰静态字段里会用到 Bukkit 的类。它初始化失败后，所有用到它的模块都会出错。
- 不要依赖别的模块的钩子已经运行。钩子的先后没有保证。
- 不要把 `context` 里的通道存起来。钩子一结束，它们就关闭了。

### 数据包里不能有的内容 {#datapack-limits}

数据包里有下面的内容时，整个模块都不会加载，捕获异常也没有用：

- `data/<命名空间>/` 下的 `worldgen/`、`dimension/` 或 `dimension_type/`。
- `pack.mcmeta` 里的 `filter`。要去掉原版配方，请在 `registerSelf()` 里调用 `Bukkit.removeRecipe`。

## 钩子失败时 {#早期钩子失败}

钩子抛出异常，或者这个类不符合上面的要求，你的模块这次就不会加载，日志报告 `ULTI-6013`。其他模块照常加载，必需你的模块的除外。下次启动会再试一次。

这时它声明的内容全部作废。但有几种情况，内容仍会留在游戏里：{#内容声明失败时}

| 情况 | 结果 |
|---|---|
| Paper 写入到一半时出错，例如某个附魔的定义不合法 | 模块不加载，已经写进去的部分留到下次重启 |
| 钩子成功，但模块后来没能启动 | 内容已经加入游戏。以后每次启动都会加入，移走 JAR 才会停 |
| `api-version` 高于服务器上的 UltiTools | 同上。模块被拒绝，报告 `ULTI-6020`，但钩子已经运行过 |

`api-version` 没写、不是整数或低于 `700` 时，钩子不会运行。

一个标签里用了另一个模块的附魔，而那个附魔没能注册，声明标签的模块也不会加载。

::: danger 移除模块会永久失去物品上的附魔
带自定义附魔的模块移除以后，服务器保存区块时，物品上的这些附魔就没了，装回来也不会恢复。请在更新说明里提醒服主先备份世界。
:::

## 让服主看懂你的错误 {#did-not-start}

模块或外部插件没能启动时，服主会用 `/ul list` 查看原因。那里只显示你的异常文字的第一行，最多 1,000 个字符（v7.19.0 以前是 400 个）。所以第一行就要写明缺了什么、该怎么做：

```java
throw new IllegalStateException(
        "shop.yml has no 'currency' entry. Add one, for example currency: gold.");
```

- 在模块里抛出异常，不要[返回 `false`](./ulti-tools-plugin#refuse-to-start)，返回 `false` 时服主看不到原因。
- 不要在异常文字里写密码。UltiTools 只能遮住地址里的登录信息，以及 `password=`、`token:` 这类名称后面的值，其他写法认不出来。

服主那一侧看到的内容，见[模块没有启动](../server/modules#not-started)。

## 其他插件的类 {#其他插件的类}

模块要用别的服务器插件的类，就在 `plugin.yml` 里声明它：

```yaml
depend: [Vault]
softdepend: [PlaceholderAPI]
```

没有声明，有时也能用，因为所有模块共用一个类加载器，别的模块可能声明过它。换一台服务器就可能报错，所以一定要声明。找不到类时，日志里是这样的：

```text
[ULTI-6019] What happened: Class 'com.example.other.SomeClass' is not available to modules.
```

## 换 JAR 要重启 {#已知限制}

有早期钩子的模块只能从模块目录运行，不能放进 [`plugins/`](./modules-in-plugins#limits)。

更换模块的 JAR 以后，必须完整重启服务器。`/ul reload` 只重读配置和消息。不要用 `/reload` 或插件管理器重载 UltiTools，它禁用后不能再启用。

模块目录里有同一个模块的两个 JAR 时，只有文件名靠前的那个会运行钩子，见[同一模块的两个副本](./module-versioning#同一模块的两个副本)。{#重复副本与顺序}

## 旧链接去哪了 {#moved}

| 原来的标题 | 现在的位置 |
|---|---|
| 启动日志与内容台账 | [自定义内容的记录](../server/modules#custom-content){#启动日志与内容台账 .moved-anchor} |
| 运行库 | [首次启动](../server/modules#first-start){#运行库 .moved-anchor} |
