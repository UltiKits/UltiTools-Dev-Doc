# 模块加载顺序

::: info 排序自 v6.3.0 起生效
6.2.x 中 `@PluginDependency` 已参与模块排序，但依赖环或缺失的 `depends` 只记录错误，并按未排序的顺序加载全部模块。自 v6.3.0 起，`plugin.yml` 的 `name:` 与 `loadAfter` 也参与排序，缺失依赖或依赖环会拒绝相关模块。
:::

## 声明依赖

在继承 `UltiToolsPlugin` 的类上添加 `@PluginDependency`：

```java
@UltiToolsModule(scanBasePackages = {"com.example.myplugin"})
@PluginDependency(
    depends = {"CorePlugin", "UtilsPlugin"},
    softDepends = {"OptionalPlugin"}
)
public class MyPlugin extends UltiToolsPlugin {
    // ...
}
```

| 属性 | 含义 |
|---|---|
| `depends` | 必需依赖。加载时缺失会拒绝本模块。 |
| `softDepends` | 可选依赖。若存在，本模块会在它们之后加载；缺失不影响本模块加载。 |
| `loadBefore` | 反向声明：指明哪些模块应在本模块之后加载。 |

## `plugin.yml` 的 `loadAfter`

`plugin.yml` 自身的 `loadAfter:` 列表会被读入与 `@PluginDependency` 相同的依赖图，按模块名解析：

```yaml
# plugin.yml
loadAfter:
  - CorePlugin
```

`@PluginDependency` 本身没有新增 `loadAfter` 属性。两种机制被有意分开：`plugin.yml` 已经有 `loadAfter`，`@PluginDependency` 已经有 `depends`/`softDepends`/`loadBefore`，声明顺序约束时用两者中已经能表达它的那一个即可。

## 循环依赖与缺失依赖

自 v6.3.0 起，`depends` 中声明了一个未安装的模块时，声明它的模块，以及所有通过 `depends`（直接或传递）要求它的模块，都会被拒绝加载。只在 `softDepends`、`loadBefore` 或 `plugin.yml` 的 `loadAfter` 中提到被拒绝模块的模块仍会加载，顺序按其余声明确定。依赖环会拒绝环成员以及排在它们之后的模块（v6.3.0 之前，依赖环只会退回未排序顺序并加载全部模块）。其余模块照常加载。

自 v7.13.0 起，[`/ul list`](./startup-phases#did-not-start) 会列出这些模块，并分别写明各自的原因。

控制台会把整个环按路径打印出来，形如 `A -> B -> C -> A`，并指出应联系哪个模块的作者。这与 Paper 自身报告插件加载环的方式一致。

自 v6.3.0 起，一个模块同时声明了多个缺失的 `depends` 目标时，控制台会在一行里把它们全部列出，而不是只报告第一个——不再需要修一个、重启、再发现下一个。

自 v6.3.0 起，同一次启动中既有缺失的依赖，又有互不相干的依赖环时，被拒绝的模块包括：声明缺失依赖的模块、通过 `depends` 要求它的模块、环成员，以及排在它们之后的所有模块。控制台会指出缺失的依赖、以 `Loop:` 开头给出每个环的路径，并在 `Not loaded:` 一行列出所有未加载的模块。没有缺失依赖的单纯依赖环，处理方式与以往相同。

自 v7.7.2 起，如果必需模块注册失败，框架也会跳过直接或传递硬依赖它的模块。正常停服时，框架按注册顺序的逆序注销模块。使用默认加载器时，被依赖的模块会保持可用，直到依赖方执行完注销钩子和托管销毁回调。

## 缺少必需的服务器插件

自 v7.5.0 起，从类目录注册模块时，依赖预检与随包资源提取使用同一份 `plugin.yml`。编译类旁的描述符优先；若没有，类路径中须有且仅有一份位于资源目录、其 `main:` 指向该模块类的描述符。每个资源输出目录只放一个模块，因为提取器会从选定的整个目录复制符合条件的默认文件。它跳过符号链接，遇到无法读取的条目时可能停止复制。此注册方式适用于模块，不适用于普通 Paper 插件。

自 v7.5.0 起，即使模块的 `plugin.yml` 选自单独的资源目录，UltiTools 仍只从编译类目录读取随包提供的 `messages/`。

如果模块 `plugin.yml` 的 `depend:` 中列出的服务器插件未安装，即使模块没用到它的类，框架也会在构造模块、释放资源或扫描类之前拒载。第一行使用框架配置的语言，后两行始终为英文。例如：

```text
[ULTI-6003] What happened: 模块 'Shop' 需要 Vault，但它没有安装或没有启用；该模块未加载。
How to fix: Install and enable a compatible version of the named dependency, or correct the module's dependency declaration if its name or requirement is wrong.
Where to read: META-INF/ultitools-docs/errors/ULTI-6003.md in the UltiTools-API JAR
```

所需插件已安装但尚未启用时不会被提前拒载，因为它仍可能在 UltiTools 之后启用。这种情况下，只有当加载因该插件的类缺失而失败时，模块才会被拒载，输出同样的诊断。其他任何加载失败，包括 `depend:` 中的插件都在时发生的失败，仍然输出 `Cannot initialize plugin for …` 那一行及其堆栈（[issue #554](https://github.com/UltiKits/UltiTools-Reborn/issues/554)）。

## 重复的 `plugin.yml` 名称

自 v6.3.0 起：依赖解析既可以按模块的简单类名查找，也可以按其 `plugin.yml` `name:` 值查找。如果两个已安装的模块声明了相同的 `name:`，依赖图里只能有一个模块占用这个名字——发现顺序在前的那个胜出，控制台会记录一条 WARNING，指出两个模块和这个共用的名字，因此这不是静默发生的。哪个模块胜出取决于发现顺序，自 v6.3.0 起即文件名顺序，因此同一个模块目录在任何文件系统上结果都相同；主类简单类名恰为该名字的模块优先占用它。即便如此，仍应把这条 WARNING 当作"该给某个模块的 `plugin.yml` `name:` 改名了"的信号，而不要依赖这个结果。

## 服务器插件类的可见性

自 v7.0.0 起，模块可以使用它在 `plugin.yml` 的 `depend:` 或 `softdepend:` 中列出的服务器插件的类；未声明的插件不保证可见，`softdepend:` 中的插件未安装也不会阻止模块加载。详见[启动阶段与早期钩子](/zh/guide/advanced/startup-phases#其他插件的类)。

## 退回旧版顺序

`-Dultitools.useLegacyPluginLoading=true` 会恢复 6.3.0 之前的行为：所有模块按文件名顺序加载，完全不做依赖解析，也不检测循环依赖。这是一个 JVM 系统属性，只在服务器启动时读取一次，不是可热重载的配置项，与 Paper 自身的 `-Dpaper.useLegacyPluginLoading=true` 是同一种设计。

::: warning 旧版开关的代价
依赖解析被完全跳过后，依赖加载顺序的模块可能初始化失败，且是不可预测的，也不会有错误指出原因。这个开关只应作为修复潜在循环依赖或缺失依赖之前的临时手段。
:::
