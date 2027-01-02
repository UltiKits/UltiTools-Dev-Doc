---
description: "Let server owners put your UltiTools module into plugins/ like an ordinary plugin: one empty class, one paper-plugin.yml, and the limits."
---

# Modules in the plugins Directory <Badge type="info" text="7.19+" />

A module normally goes into `plugins/UltiTools/plugins/`. As of v7.19.0, you can prepare it so that the same JAR also works in `plugins/`, like an ordinary plugin. Server owners then install it as they are used to, and you can offer it on [plugin sites](./plugin-sites).

This page is for module authors. An [external plugin](./external-plugin-api) is in `plugins/` anyway.

::: warning This interface is experimental
`ModulePlugin` can still change in a later 7.x version. Read the release notes before you move to a newer UltiTools-API.
:::

## Two Files {#files}

Depend on `UltiTools-API` 7.19.0 or newer and add these two files. Everything else in the module stays the same.

An empty class:

```java
package com.example.shop.plugin;

import com.ultikits.ultitools.api.ModulePlugin;

public final class ShopPlugin extends ModulePlugin {
}
```

- Keep it empty. In the module directory nobody runs this class, so code in it would work in one place only.
- Put it into a package that the module does [not scan](./ioc-container). If the module scans `com.example.shop.module`, `com.example.shop.plugin` is fine. Otherwise UltiTools versions before 7.19.0 log a warning with a stack trace about the class.

And `src/main/resources/paper-plugin.yml`, next to the `plugin.yml` of the module:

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

- `name` and `version` are the same as in `plugin.yml`. If they differ, the log has a warning.
- `main` is the empty class. In `plugin.yml`, `main` stays the main class of the module.
- `api-version` is the oldest Paper version you support, not the API level of UltiTools.

The [example module](https://github.com/UltiKits/UltiTools-Reborn/tree/main/examples/demo-module) has both files.

## Other Modules and Plugins {#dependencies}

List every plugin and module that yours uses under `dependencies.server` too. The declarations in `plugin.yml` and [`@PluginDependency`](./module-dependencies) stay as they are:

```yaml
dependencies:
  server:
    UltiTools: {load: BEFORE, required: true, join-classpath: true}
    Economy: {load: BEFORE, required: false, join-classpath: true}
    Vault: {load: BEFORE, required: true, join-classpath: true}
```

- For a module, write the `name` from its `paper-plugin.yml`, with `required: false`. If it is missing, UltiTools says which module that is and what to do. With `required: true`, Paper stops first and only reports a missing plugin.
- Modules that need each other have to be in the same directory. If one is in `plugins/` and the other in the module directory, the one that needs the other does not start, and the message names both the module and its file.
- If an installed plugin is listed in `plugin.yml` but not in `paper-plugin.yml`, the log has a warning. The module may then not find the classes of that plugin.

## Limits {#limits}

| Case | What happens |
|---|---|
| UltiTools before 7.19.0 | The JAR works only in the module directory |
| The module has a [`bootstrapper`](./startup-phases) | It runs only from the module directory. In `plugins/` it does not start, and the message says where to move it |
| The same module is in both directories | The one in the module directory runs, whatever the versions. See [for server owners](../server/modules#folders) |
| The server owner disables the plugin | The whole module ends |
| `/upm` | It does not change files in `plugins/` |

Two JARs are the same module if their main class, their `name` or their `identify-string` is the same. Upper and lower case do not matter in the name.

[`symcheck.py`](./binary-compatibility#check) lists `ModulePlugin` as missing if you compare with an UltiTools before 7.19.0. This is expected and does no harm in the module directory.

## Testing Both Directories {#test}

A [real-server test](./testing-real-server) installs your module in the module directory. To test it in `plugins/`, write a second class that treats the JAR as an ordinary plugin:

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
