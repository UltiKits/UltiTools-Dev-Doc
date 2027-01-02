# Startup phases and the early hook

Custom enchantments, tags and data packs have to enter the game before the worlds load, and your module's main class has not run by then. To add any of the three, write an early hook. Other modules do not need one. They can skip this page, except for [Write errors a server owner can act on](#did-not-start) and [Other plugins' classes](#other-plugins-classes).

External plugins cannot use this hook. Use Paper's own `bootstrapper` there.

## The two phases {#the-two-phases}

![Start-up has two parts. The bootstrap phase comes before the worlds load. It runs your early hook, which can use only your own classes, the server API and the methods of the context. The enable phase comes after the worlds load. It runs registerSelf, where injection, Bukkit and the plugins you declared are available.](./diagrams/startup-phases.svg)

## Writing an early hook {#early-hook}

Name a class with `bootstrapper:` in your module's `plugin.yml`:

```yaml
name: MyModule
main: com.example.mymodule.MyModule
version: '1.0.0'
api-version: 71800
bootstrapper: com.example.mymodule.FrostBootstrap
```

The class is in the same JAR, implements `ModuleBootstrap`, and has a public constructor without parameters. This example adds all three kinds of content: {#bootstrap-content}

<<< @/../examples/src/main/java/com/ultikits/docs/modules/FrostBootstrap.java

| Method of `context` | Use |
|---|---|
| `enchantments()` | Add custom enchantments. You cannot replace an existing one |
| `tags()` | `addToTag` adds to a tag, `setTag` creates or replaces a tag of your own. Item and enchantment tags only |
| `datapacks()` | Turn on a data pack inside your JAR |
| `logger()` | Write to the log, with the module name |
| `moduleName()`, `moduleJar()` | The module's name and the path of its JAR |

- **Namespace**: new enchantments and `setTag` keys must use the namespace made from your module name, for example `mymodule` for `MyModule`. If you are not sure, print `MessageKey.namespaceFor("MyModule")`. `addToTag` may use another namespace.
- **Data packs**: put the pack in `datapacks/<pack name>/` of the JAR, with a `pack.mcmeta` inside. Pack names use lowercase letters, digits, `-` and `_`, 32 characters at most. A pack you only ship, without calling `embedded`, is not turned on.
- **Enchantment fields**: see Paper's [`EnchantmentRegistryEntry.Builder`](https://jd.papermc.io/paper/26.3/io/papermc/paper/registry/data/EnchantmentRegistryEntry.Builder.html).

The start-up log has a line that says how many enchantments, tags and data packs the module added. Use it to check that the hook worked. `/minecraft:reload` applies the tags and data packs again and does not run the hook again.

::: warning These APIs are experimental
They build on experimental Paper APIs. When Paper changes those, a later 7.x version may change these too.
:::

### What a hook cannot do {#hook-limits}

- It cannot use the Bukkit server, injected services, worlds, or classes of other plugins.
- Do not touch a class whose static fields use Bukkit. Once its initialization fails, every module that uses the class gets an error.
- Do not rely on another module's hook having run. The order of hooks is not guaranteed.
- Do not keep the channels of `context`. They close when the hook ends.

### What a data pack cannot contain {#datapack-limits}

With any of the following in the pack, the whole module does not load, even if you catch the exception:

- `worldgen/`, `dimension/` or `dimension_type/` under `data/<namespace>/`.
- `filter` in `pack.mcmeta`. To remove a vanilla recipe, call `Bukkit.removeRecipe` in `registerSelf()`.

## When a hook fails {#a-failing-early-hook}

If the hook throws, or the class does not meet the requirements above, your module does not load this time and the log reports `ULTI-6013`. Other modules load as usual, except those that require yours. The next start tries again.

Everything the hook declared is then dropped. In some cases, however, content stays in the game: {#when-a-content-declaration-fails}

| Case | Result |
|---|---|
| Paper fails halfway through writing, for example because an enchantment definition is invalid | The module does not load. What was already written stays until the next restart |
| The hook worked, but the module failed to start later | The content is in the game, and is added at every start until the JAR is removed |
| `api-version` is higher than the UltiTools on the server | The same. The module is refused with `ULTI-6020`, but its hook has already run |

If `api-version` is missing, not an integer, or below `700`, the hook does not run.

If a tag uses another module's enchantment and that enchantment could not be registered, the module that declared the tag does not load either.

::: danger Removing the module destroys its enchantments on items
After a module with custom enchantments is removed, items lose those enchantments when the server saves their chunks. Installing the module again does not bring them back. Tell server owners in your release notes to back up their worlds first.
:::

## Write errors a server owner can act on {#did-not-start}

When a module or external plugin fails to start, the server owner looks at `/ul list` for the reason. It shows only the first line of your exception text, 1,000 characters at most (400 before v7.19.0). So say in the first line what is missing and what to do:

```java
throw new IllegalStateException(
        "shop.yml has no 'currency' entry. Add one, for example currency: gold.");
```

- In a module, throw an exception instead of [returning `false`](./ulti-tools-plugin#refuse-to-start). With `false`, the server owner does not see a reason.
- Do not put passwords in exception text. UltiTools can only hide the login in an address and the value after a name such as `password=` or `token:`. It does not recognize anything else.

[A module did not start](../server/modules#not-started) shows what the server owner sees.

## Other plugins' classes {#other-plugins-classes}

To use the classes of another server plugin in a module, declare the plugin in `plugin.yml`:

```yaml
depend: [Vault]
softdepend: [PlaceholderAPI]
```

It sometimes works without the declaration, because all modules share one class loader and another module may have declared the plugin. On another server the same code can fail, so always declare it. When a class cannot be found, the log says:

```text
[ULTI-6019] What happened: Class 'com.example.other.SomeClass' is not available to modules.
```

## A new JAR needs a restart {#known-limitations}

A module with a hook runs only from the module directory, not from [`plugins/`](./modules-in-plugins#limits).

After you replace a module JAR, restart the whole server. `/ul reload` reads only configuration and messages again. Do not reload UltiTools with `/reload` or a plugin manager. Once disabled, it cannot be enabled again.

When the modules folder holds two JARs of the same module, only the one whose file name sorts first runs its hook; see [Two copies of one module](./module-versioning#two-copies-of-one-module). {#duplicate-copies-and-order}

## Where old links went {#moved}

| Old heading | Now at |
|---|---|
| Start-up log and content record | [The record of custom content](../server/modules#custom-content){#start-up-log-and-content-record .moved-anchor} |
| Runtime libraries | [The first start](../server/modules#first-start){#runtime-libraries .moved-anchor} |
