# 模块加载顺序

你的模块要用另一个模块时，在主类上声明依赖。UltiTools 会先加载对方；对方不在时，也不会让你的模块带着缺失的依赖启动。

本页只适用于模块。外部插件由 Paper 加载，要在自己的 `plugin.yml` 或 `paper-plugin.yml` 里声明依赖。

## 声明依赖 {#声明依赖}

<<< @/../examples/src/main/java/com/ultikits/docs/modules/ShopModule.java

| 属性 | 对方存在时 | 对方不存在时 |
|---|---|---|
| `depends` | 先加载对方 | 你的模块不加载 |
| `softDepends` | 先加载对方 | 照常加载 |
| `loadBefore` | 你的模块先加载 | 照常加载 |

名字写对方主类的类名（不带包名），或者对方 `plugin.yml` 里的 `name:`。写带包名的全名不会生效。

也可以在 `plugin.yml` 里写 `loadAfter:`，效果和 `softDepends` 相同：{#plugin-yml-的-loadafter}

```yaml
loadAfter:
  - ArenaModule
```

调用对方的服务见[共享服务](./sharing-services)。

## 依赖缺失或成环 {#循环依赖与缺失依赖}

![A 必需 B，B 必需 C，D 可选 B。C 没有安装时，B 和 A 都不加载，D 照常加载。](./diagrams/dependency-refusal.svg)

- `depends` 的模块没有安装，或者安装了但没能启动，你的模块就不加载。必需你的模块的其他模块也不加载。
- 只用可选方式提到它的模块照常加载。
- 几个模块互相依赖成了一个环时，环里的模块和必须排在它们后面的模块都不加载。日志用 `Loop: A -> B -> A` 指出这个环。

停服时，后加载的模块先卸载。所以在你的 `onUnregister()` 里，依赖的模块还能用。

## 依赖服务器插件 {#缺少必需的服务器插件}

要用 Vault 这类服务器插件，写在模块的 `plugin.yml` 里：

```yaml
depend: [Vault]
softdepend: [PlaceholderAPI]
```

`depend:` 里的插件没有安装时，你的模块不会加载，日志里会写明缺了哪一个：

```text
[ULTI-6003] What happened: 模块 'Shop' 需要 Vault，但它没有安装或没有启用；该模块未加载。
```

已经安装但还没启用的插件不会提前拒绝，它可能稍后才启用。等你的模块用到它的类却找不到时，才会报同样的错误。

`softdepend:` 里的插件可以没有，用之前先检查它在不在。哪些类可以用，见[其他插件的类](./startup-phases#其他插件的类)。{#服务器插件类的可见性}

## 放进 plugins/ 的模块 <Badge type="info" text="7.19+" /> {#plugins-directory}

[也能放进 `plugins/`](./modules-in-plugins) 的模块保留这些声明。放在那里时，还要在 `paper-plugin.yml` 里写上它用到的插件和模块，互相需要的模块要放在同一个目录里，见[用到的其他模块和插件](./modules-in-plugins#dependencies)。

## 名字重复 {#重复的-plugin-yml-名称}

给模块起一个不会和别人重复的名字。名字重复时，别人的依赖可能连到错误的模块上：

- 两个模块的 `name:` 相同，文件名靠前的那个占用这个名字，日志里有警告。
- 两个模块的主类类名相同，文件名靠后的那个占用这个名字。只有别的模块依赖这个名字时才有警告。

## 关掉依赖排序 {#退回旧版顺序}

服主可以在启动命令里加 `-Dultitools.useLegacyPluginLoading=true`，让所有模块只按文件名顺序加载。你声明的依赖这时不起作用，模块可能初始化失败。

它只适合临时救急。开着它时，每次启动都会有一条 `SEVERE` 日志提醒。收到奇怪的初始化错误时，先看看有没有这条日志。
