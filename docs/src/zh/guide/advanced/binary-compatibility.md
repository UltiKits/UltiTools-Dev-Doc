---
description: "代码没改，升级 UltiTools 后却报 NoSuchMethodError：说明原因、修复方法，以及怎样在发布前发现这类错误。"
---

# 二进制兼容 {#binary-compatibility}

你的代码一行没改，服主升级 UltiTools 以后，它也可能报 `NoSuchMethodError`。本页说明这类错误怎么修，以及怎样在发布前查出来。模块和外部插件都适用。

原因是 JAR 里记着它用到的每个方法的名字、参数类型和返回类型，运行时要一模一样才能找到。

::: warning 编译成功不等于兼容
编译只说明源码没问题。已经发布的旧 JAR 里记的是什么，编译时看不出来。
:::

## 错误和修法 {#errors}

| 情况 | 常见的错误 | 怎么做 |
|---|---|---|
| 方法或类已经没有了 {#removed} | `NoSuchMethodError`、`NoSuchFieldError`、`NoClassDefFoundError` | 改代码，换成新的用法，再发布 |
| 名字还在，参数或返回类型变了 {#changed} | `NoSuchMethodError` | 把依赖换成新版本，重新编译，再发布 |
| 你的方法和框架新加的 `final` 方法重名 | `IncompatibleClassChangeError` | 给你的方法改名，重新编译，再发布 |
| 你用了更新版本才有的方法 | `NoSuchMethodError` | 提高 [`api-version`](./module-versioning#按-api-级别选择版本)，或者不用这个方法 |

分不清是哪一种，就把 `UltiTools-API` 依赖换成服务器上的版本编译一次。编译不过，就改代码。编译通过，重新发布就行。

重新编译出来的 JAR 只适合新版本，不一定还能装回旧版本。所以要同时把 `api-version` 提到它真正需要的级别。

模块主类用不了时，模块不会加载，日志里是 `ULTI-6011`，`Cause:` 后面就是上表里的错误：

```text
[ULTI-6011] What happened: Module 'Shop-1.0.0.jar' (version 1.0.0, api-version 710) declares main: 'com.example.Shop', but it is not compatible with the installed UltiTools-API version -- refusing to load. …
```

## 发布前检查 JAR {#check}

文档仓库里有一个脚本，能列出 JAR 用到、但某个版本的 UltiTools 没有的方法和类。它需要 Python 3 和 JDK：

```bash
git clone https://github.com/UltiKits/UltiTools-Dev-Doc.git
python3 UltiTools-Dev-Doc/scripts/symcheck.py MyModule-1.0.0.jar UltiTools-API-7.10.0.jar
```

第二个文件要用 `api-version` 对应的版本，不是你编译用的版本。它可以从 [Maven Central](https://central.sonatype.com/artifact/com.ultikits/UltiTools-API) 下载。

退出码 `0` 只表示没有缺少的方法和类，不保证 JAR 能用。是 `1` 时会列出缺的内容，你要提高 `api-version`，或者不用它们。

### 脚本查不出来的问题 {#annotations}

脚本只看方法和类在不在。所以发布前还要在那个版本的 UltiTools 上真正运行一次，例如用[真服务器测试](./testing-real-server)。已知查不出来的有这些，可能还有别的：

| 情况 | 运行时的结果 |
|---|---|
| 你的方法和框架新加的 `final` 方法重名 | `IncompatibleClassChangeError` |
| 你继承的框架类变成了 `final` | `IncompatibleClassChangeError` |
| 你实现的框架接口多了一个方法 | `AbstractMethodError` |
| 方法改成了静态的，或者不再公开 | `IncompatibleClassChangeError`、`IllegalAccessError` |
| [`switch` 没有 `default`](./upgrading-within-7#recompile)，框架加了新成员 | `MatchException` |
| 用反射按名字找的方法没有了 | `NoSuchMethodException` |
| 你的类继承了别的插件或库的类 | 列在「无法判定」下面，不影响退出码，要自己核对 |
| 旧版本不认识的注解属性 | **不报错**，这项设置不起作用 |

最后一种目前有：

| 写法 | 从哪个版本起有用 |
|---|---|
| `@Scheduled(enabledKey = …)` | 7.10.0 |
| `@ConfigEntry(bareNumber = …)` | 7.13.0 |

用到了，就要把 `api-version` 提到那个版本。

## 7.x 的兼容承诺 {#promise}

- 从 7.0.0 起，7.x 的公开接口不会无故改掉。要移除的接口会先标上 `@Deprecated(forRemoval = true)`，至少再过一个次版本才移除。计划见[废弃清单](https://github.com/UltiKits/UltiTools-Reborn/blob/main/compatibility/DEPRECATIONS.md)。
- 标有 `@ApiStatus.Experimental` 的接口不在承诺之内，每个次版本都可能变。
- 新版本会给 `Arg`、`Text`、`Capability` 和 `UiIntent` 加新成员。没有 `default` 的 `switch` 遇到它们会抛错，见[没有 default 的 switch](./upgrading-within-7#recompile)。
- 7.10.0 给两个基类加了 `final` 方法，和你的方法重名时类会加载失败。`AbstractConfigEntity` 的子类不能再有自己的 `loadWarnings()`，`BaseCommandExecutor` 的子类不能再有自己的 `refuseWhileOff(CommandContext)`。

编译时打开 `-Xlint:removal`，会提示你用到了哪些将要移除的接口。

::: tip 外部插件的做法
Paper 的 `api-version` 不检查 UltiTools 的版本。请在启动时[自己检查](./module-versioning#runtime-check)。
:::

## 同时支持几个版本 {#several-versions}

最省事的办法是只支持新版本：提高 `api-version`，旧服务器继续用旧的 JAR。

一定要同时支持时，对着最低的版本编译，把新功能放进单独的类，只在版本够高时才用到它：

```java
if (UltiTools.getPluginVersion() >= 71000) {
    NewFeature.enable();
}
```

`NewFeature` 里用到新方法的代码，在旧服务器上就不会运行。这个类要对着新版本编译，所以通常要放进单独的 Maven 子模块。
