# Module loading order

When your module uses another module, declare the dependency on your main class. UltiTools loads the other module first, and does not start yours when something it requires is missing.

This page is for modules only. Paper loads external plugins, so they declare dependencies in their own `plugin.yml` or `paper-plugin.yml`.

## Declaring dependencies {#declaring-dependencies}

<<< @/../examples/src/main/java/com/ultikits/docs/modules/ShopModule.java

| Attribute | When the other module is there | When it is not |
|---|---|---|
| `depends` | It loads first | Your module does not load |
| `softDepends` | It loads first | Your module loads anyway |
| `loadBefore` | Your module loads first | Your module loads anyway |

Use the class name of the other module's main class, without the package, or the `name:` in its `plugin.yml`. A full name with the package has no effect.

You can also write `loadAfter:` in `plugin.yml`. It works like `softDepends`: {#plugin-yml-s-loadafter}

```yaml
loadAfter:
  - ArenaModule
```

To call the other module's services, see [Sharing services](./sharing-services).

## Missing dependencies and cycles {#cycles-and-missing-dependencies}

![A requires B, B requires C, and D optionally uses B. When C is not installed, B and A do not load, and D loads.](./diagrams/dependency-refusal.svg)

- If a module in `depends` is not installed, or is installed but fails to start, your module does not load. Modules that require yours do not load either.
- Modules that only mention it in an optional way load as usual.
- If modules depend on each other in a cycle, the modules in the cycle and the modules that have to come after them do not load. The log shows the cycle as `Loop: A -> B -> A`.

At shutdown, modules unload in the reverse order. So in your `onUnregister()` the modules you depend on still work.

## Depending on server plugins {#a-required-server-plugin-is-missing}

To use a server plugin such as Vault, declare it in your module's `plugin.yml`:

```yaml
depend: [Vault]
softdepend: [PlaceholderAPI]
```

If a plugin in `depend:` is not installed, your module does not load, and the log names the missing plugin:

```text
[ULTI-6003] What happened: Module 'Shop' requires Vault, which is not installed or not enabled; the module is not loaded.
```

A plugin that is installed but not enabled yet is not refused at this point, because it may be enabled later. You get the same error when your module then needs a class of that plugin and cannot find it.

A plugin in `softdepend:` may be absent. Check that it is there before you use it. [Other plugins' classes](./startup-phases#other-plugins-classes) says which classes you can use. {#class-visibility-of-server-plugins}

## Modules in plugins/ <Badge type="info" text="7.19+" /> {#plugins-directory}

A module that [also works in `plugins/`](./modules-in-plugins) keeps these declarations. There it also has to list the plugins and modules it uses in its `paper-plugin.yml`, and modules that need each other have to be in the same directory. See [Other Modules and Plugins](./modules-in-plugins#dependencies).

## Duplicate names {#duplicate-plugin-yml-names}

Give your module a name nobody else uses. With a duplicate name, another module's dependency can point at the wrong module:

- Two modules with the same `name:`: the one whose file name sorts first gets the name, and the log has a warning.
- Two main classes with the same class name: the one whose file name sorts last gets the name. There is a warning only when another module depends on that name.

## Turning dependency ordering off {#falling-back-to-the-legacy-order}

A server owner can add `-Dultitools.useLegacyPluginLoading=true` to the start command. All modules then load in file-name order only. The dependencies you declared have no effect, and modules may fail to initialize.

It is a stopgap for emergencies. While it is on, every start logs a `SEVERE` line about it. When you get a strange initialization error from a server, look for that line first.
