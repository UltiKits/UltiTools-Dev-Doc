---
description: "Why a plugin throws NoSuchMethodError after an UltiTools upgrade although its code did not change, how to fix it, and how to find it before a release."
---

# Binary Compatibility {#binary-compatibility}

You changed nothing in your code, and after a server owner upgrades UltiTools it can still throw `NoSuchMethodError`. This page explains how to fix errors like this and how to find them before a release. It applies to modules and external plugins.

The reason is that a JAR records the name, parameter types and return type of every method it uses. At run time all of them must match exactly.

::: warning A successful compile does not mean compatible
It only shows that the source is fine. It says nothing about what is recorded in a JAR you have already published.
:::

## Choosing the fix from the error {#errors}

| What happened | Usual error | What to do |
|---|---|---|
| The method or class is gone {#removed} | `NoSuchMethodError`, `NoSuchFieldError`, `NoClassDefFoundError` | Change the code to the new way, then release |
| The name is still there, but a parameter or return type changed {#changed} | `NoSuchMethodError` | Move the dependency to the new version, recompile, then release |
| Your method has the name of a new `final` method of the framework | `IncompatibleClassChangeError` | Rename your method, recompile, then release |
| You used a method that only a newer version has | `NoSuchMethodError` | Raise [`api-version`](./module-versioning#version-selection-by-api-level), or stop using the method |

If you cannot tell which one it is, set the `UltiTools-API` dependency to the version on the server and compile once. If it does not compile, change the code. If it does, releasing the new build is enough.

A recompiled JAR fits the new version and may not work on the old one any more. So raise `api-version` to the level it really needs.

If the main class of a module cannot be used, the module is not loaded and the log has `ULTI-6011`. The text after `Cause:` is one of the errors above:

```text
[ULTI-6011] What happened: Module 'Shop-1.0.0.jar' (version 1.0.0, api-version 710) declares main: 'com.example.Shop', but it is not compatible with the installed UltiTools-API version -- refusing to load. …
```

## Checking a JAR before a release {#check}

The docs repository has a script that lists the methods and classes your JAR uses and a given version of UltiTools does not have. It needs Python 3 and a JDK:

```bash
git clone https://github.com/UltiKits/UltiTools-Dev-Doc.git
python3 UltiTools-Dev-Doc/scripts/symcheck.py MyModule-1.0.0.jar UltiTools-API-7.10.0.jar
```

The second file is the version your `api-version` stands for, not the version you compile with. You can download it from [Maven Central](https://central.sonatype.com/artifact/com.ultikits/UltiTools-API).

Exit code `0` only means that no method or class is missing. It does not prove that the JAR works. With `1` it lists what is missing. Raise `api-version`, or stop using those methods.

### What the script cannot find {#annotations}

The script only checks whether methods and classes exist. So also run the JAR once on that UltiTools version before you release it, for example in a [real-server test](./testing-real-server). These cases are known to be missed, and there may be others:

| Case | What happens at run time |
|---|---|
| Your method has the same name as a new `final` method of the framework | `IncompatibleClassChangeError` |
| A framework class you extend became `final` | `IncompatibleClassChangeError` |
| A framework interface you implement got another method | `AbstractMethodError` |
| A method became static, or is no longer public | `IncompatibleClassChangeError`, `IllegalAccessError` |
| A [`switch` without `default`](./upgrading-within-7#recompile) meets a new member | `MatchException` |
| A method you look up by name through reflection is gone | `NoSuchMethodException` |
| Your class extends a class of another plugin or library | Listed under "inconclusive" without changing the exit code; check it yourself |
| An annotation attribute the older version does not know | **No error**, and the setting has no effect |

The last case currently applies to:

| Code | Works from |
|---|---|
| `@Scheduled(enabledKey = …)` | 7.10.0 |
| `@ConfigEntry(bareNumber = …)` | 7.13.0 |

If you use one, raise `api-version` to that version.

## What 7.x promises {#promise}

- From 7.0.0 on, public interfaces of 7.x do not change without notice. One that will be removed is first marked `@Deprecated(forRemoval = true)` and stays for at least one more minor version. The plan is in the [deprecation list](https://github.com/UltiKits/UltiTools-Reborn/blob/main/compatibility/DEPRECATIONS.md).
- Interfaces marked `@ApiStatus.Experimental` are not covered. They can change in any minor version.
- New versions add members to `Arg`, `Text`, `Capability` and `UiIntent`. A `switch` without `default` throws an error when it meets one. See [a switch without default](./upgrading-within-7#recompile).
- 7.10.0 added `final` methods to two base classes. If your method has the same name, the class fails to load. A subclass of `AbstractConfigEntity` can no longer have its own `loadWarnings()`, and a subclass of `BaseCommandExecutor` can no longer have its own `refuseWhileOff(CommandContext)`.

Compile with `-Xlint:removal` to see which interfaces you use that are going to be removed.

::: tip External plugins
Paper's `api-version` does not check the version of UltiTools. [Check it yourself](./module-versioning#runtime-check) when the plugin starts.
:::

## Supporting several versions {#several-versions}

The easiest way is to support only the new version: raise `api-version`, and older servers stay on the older JAR.

If you must support both, compile with the oldest version, put the new feature into a class of its own, and touch that class only when the version is high enough:

```java
if (UltiTools.getPluginVersion() >= 71000) {
    NewFeature.enable();
}
```

On an older server the code in `NewFeature` then never runs. That class has to be compiled with the newer version, so it usually goes into a separate Maven submodule.
