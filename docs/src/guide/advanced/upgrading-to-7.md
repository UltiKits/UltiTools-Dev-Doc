# Migrating from UltiTools 6.x

This is the single guide for moving an UltiTools 6.x module or standalone Paper plugin to 7.x. It targets 7.16.0 and covers the APIs removed in 7.0.0 plus the behavior changes in 7.1.0 through 7.16.0 that can affect existing code.

A 6.x module JAR does not run on 7.x. Migrate its source, rebuild it and install the new JAR. Changing `api-version` in `plugin.yml` alone does not make an old JAR compatible.

## Scope {#scope}

- Any 6.x version to 7.x. The target environment is Paper 26.3 build 258 with Java 25.
- Readers starting from 6.0 through 6.4 must also complete the breaking changes in the 6.3.0, 6.4.0 and 6.5.0 release notes. The `Since` column of the [migration table](#migration-table) names the release that removed or deprecated each entry.
- Both 6.x modules and standalone Paper plugins connected through the [External Plugin API](./external-plugin-api) apply. Both must be rebuilt; module JARs must also declare an integer `api-version`.
- 7.0.0 is the breaking API baseline. 7.1.0 through 7.16.0 stay binary compatible for non-experimental public API, with one exception: a subclass of `AbstractConfigEntity` or `BaseCommandExecutor` does not load on 7.10.0 or later if it already declares [the method that its base class now has](../release-notes/7.10.0#method-names-that-the-framework-now-uses) with the same name, parameters and return type. `@ApiStatus.Experimental` APIs may change or be removed in any 7.x minor release. The `raw()` element added to `@CmdParam` in 7.4.0 is a source incompatibility: existing JARs keep loading, and a class that implements the interface adds `raw()` the next time it is recompiled. 7.10.0 adds `byName()` to `@CmdParam` and `description()` to `@CmdMapping` in the same way, and 7.13.0 adds `bareNumber()` to `@ConfigEntry`.
- An in-place downgrade to 6.x is not supported. To return to 6.x, restore the pre-upgrade backup that matches that version.

## Migration steps {#steps}

| Step | What to do | Details |
| --- | --- | --- |
| 1 | Back up the server, old JARs, configuration, worlds and module data | [Before you upgrade](#before-upgrade) |
| 2 | Move to Java 25 and Paper 26.3, set the build dependencies and integer `api-version` | [Build target and module admission](#build-target) |
| 3 | Replace removed types and members | [Removed public APIs](#removed-public-apis), [Migration Table](#migration-table) |
| 4 | Migrate commands, text, items, scheduling, screens and configuration subsystem by subsystem | The sections below |
| 5 | Check the behavior changes in 7.1 through 7.16 | [Behavior changes in 7.1 through 7.16](#later-changes) |
| 6 | Rebuild, check the artifact, verify on a test server and deploy | [Rebuild and check the artifact](#rebuild-and-check), [Apply and recover on the server](#apply-and-recover) |

## Before you upgrade {#before-upgrade}

1. Back up the server before changing versions. Keep a matching set of the old framework and module JARs, configuration, worlds and module data. Include inventories and serialized item strings in files or databases: [7.0 item writes](#item-migration) cannot be read by 6.x.
2. Let every pending `/upm update` finish one confirming start on the **6.x framework**, before installing 7.x. This applies when an update has been staged but has not yet been confirmed by a start on 6.x. If you carry it across, the new framework may refuse the staged JAR and the update may roll back to the previous 6.x JAR, which is also below the new API floor. Check the old start-up log before you proceed. See the [pending-update limitation in the compatibility policy][module admission].
3. Install Java 25 and Paper 26.3 build 258. Paper resolves the framework's runtime libraries during start-up; the server needs access to Paper’s default Maven Central mirror (`maven-central.storage-download.googleapis.com`), or to the mirror named by Paper's `PAPER_DEFAULT_CENTRAL_REPOSITORY` environment variable, unless those libraries are already cached. A resolution failure can appear as `Error resolving libraries` alone.
4. Prepare a 7.x build of every module still in use. Operator edits in old `lang/` files are not carried over; move them to override files as described in [Legacy language files and configuration comments](#legacy-language-files).
5. Check whether a module wrote data into the framework folder or relied on third-party libraries supplied by the framework. Neither is migrated automatically in 7.x; see [Standalone Paper plugins](#external-paper-plugins) and [Legacy chest pages and confirmation widgets](#chest-and-confirmation).

If you do not want a staged 6.x update, read [Updates and uninstalls in 6.x](./module-versioning#updates-and-uninstalls-in-6-x) first. The 6.x `/upm uninstall` cancels the update **and** unloads the module and deletes its JARs; it is not a revoke-only command.

## Build target and module admission {#build-target}

As of v7.0.0, target Paper 26.3 build 258 with Java 25. Use a Java 25 toolchain and compile for Java 25 against `com.ultikits:UltiTools-API` 7.x and `io.papermc.paper:paper-api:26.3.build.258-stable`. Use Maven `provided` (Gradle `compileOnly`) for the framework and Paper APIs supplied by the server; do not bundle those APIs. Review any other dependency that you previously expected UltiTools to supply. See [Older Servers](./older-servers) if you need to stay on an older target.

Set the UltiTools API level in the module JAR's root `plugin.yml`:

```yaml
api-version: 700
```

As of v7.0.0, admission requires an integer from `700` through the running framework's API level, inclusive. This is not Paper's `api-version: '26.3'`. Changing the old JAR's declaration cannot repair references to removed APIs. UltiTools loads the rebuilt JAR unchanged through its shared parent-first `URLClassLoader`: it no longer adapts bytecode, probes the server API or performs start-up and offline linkage audits, and the internal classes behind those audits are gone. A skipped-container diagnostic reports a missing symbol the framework actually encountered; it does not recover missing capabilities.

With readable metadata and a `main:` entry, the floor and integer checks run before main-class resolution. If `plugin.yml` is unreadable or has no `main:`, fix that first. For API refusals, the start-up log distinguishes these cases:

| Declaration | What to check |
| --- | --- |
| Missing or not an integer | Search the log for `has no valid api-version` (Chinese: `未声明有效的 api-version`). A missing or bare key shows `<missing>` in English or `<缺失>` in Chinese; a string such as `''`, `'26.3'`, `'1.21'` or `'abc'` is shown in quotes. Quoted integers such as `'700'` are accepted. |
| Integer below `700`, such as `630` | The log names the level and the minimum. Search for `below the minimum` (Chinese: `要求的最低级别`). Install a rebuilt JAR. |
| Integer above the running framework's level | The installed framework is too old for the declared level. |

A JAR refused by the integer or minimum check never supplies main or helper classes to another module, and it counts once in `Failed`. Refusing one module does not stop other eligible modules that do not depend on it from loading. For example, if a `630` and a `700` JAR declare the same main class, the `700` copy can supply the classes even if its filename sorts later. The warning still names both copies; neither file is automatically deleted. Among admitted copies, [filename order still matters](./module-versioning#two-copies-of-one-module).

For dependencies on other server plugins, declare the provider under `depend` or `softdepend` in the module descriptor. See [Other plugins' classes](./startup-phases#other-plugins-classes) and [Runtime libraries](./startup-phases#runtime-libraries).

## Removed public APIs {#removed-public-apis}

Use this table to find 6.x calls and types to replace before you rebuild. The left column lists APIs that are no longer available as of v7.0.0, not APIs that are merely deprecated.

| 6.x API removed in 7.0 | 7.x replacement |
| --- | --- |
| `AbstractCommand`, `AbstractTabExecutor`, `AbstractPlayerCommandExecutor`, `AbstractConsoleCommandExecutor` | Extend `BaseCommandExecutor` and use `@CmdTarget` where needed; see [Commands](#command-migration). |
| `i18n(...)`, `MessageUtils`, `Localized`, `Language`, `FrameworkText`, `OfficialLanguageFiles`, and the old language getters | Inject `Messages`; use `LocaleResolver#fallback()` if you specifically need the server fallback locale. |
| `@I18n`, `@UltiToolsModule(i18n = …)` and `supported()` | Remove declarations, overrides and calls; ship `messages/<locale>.yml`. |
| `XVersionUtils`, `Sounds`, `Colors#getCode()` | Use Paper and Adventure APIs; `Colors#getGlassPaneMaterial()` supplies the pane `Material`. See [Native items and sounds](#items-and-sounds). |
| `ItemStackBuilder` | Build an `ItemSpec`, then call `ItemRenderer#render(ItemSpec, Audience)` or build and edit a native `ItemStack` directly. |
| `BaseInventoryPage`, `BasePaginationPage`, `IconWrapper`, `RenderNodeDiffer`, `DiffResult` | Use `DeclarativeGui` with `ItemSpec`; for paging use `State` and `GridView`, or, as of v7.10.0, [`PagedGrid`](/guide/advanced/ui-service#paged-lists). The UI service renders the grid snapshots. |
| `BaseConfirmationPage`, `widgets.Confirm`, `InventoryConfirm`, `ChatConfirm`, `Buttons`, `ViewType`, `DependenceManagers#initInventoryAPI` | Use `ui.Confirm` for a confirmation screen, a module-owned clickable prompt for chat confirmation and `TextButton` for a labelled button. No inventory API initializer or `ViewType` replacement is needed. |
| `Toast`, `NotificationService#sendToastNotification` | No drop-in toast helper. Use a title, action-bar or chat notification. |
| `Hologram` | Spawn and manage a Paper `TextDisplay`. |
| Old `NotificationService` sending method signatures and the no-argument `InMemoryNotificationService` constructor | Inject `NotificationService` and migrate to [its `void` methods](#notifications-migration). |
| Class-name filter methods and audit bridges on `SecurityPolicy` and `ClassLoaderUtils` | Remove these calls. There is no replacement filter or audit. JAR structure checks still exist; they are not a sandbox. |
| `ChatCallbackManager` and the hidden `/ultitools_callback` command | Send a clickable prompt yourself with Adventure's `ClickEvent.callback`; see [Confirmation and chat callbacks](#confirm-migration). |
| Internal loader-audit classes such as `LinkageAudit`, `ServerApiProbe` and `ClassRewriteRule` | Remove calls to them. There is no replacement audit or probe. |

### Other removed members {#other-removed-members}

The table below lists public members that are not in the migration table but still break source or binary compatibility. Most are framework internals; members marked "no module-facing replacement" have no equivalent to look for in new code.

| 6.x member | 7.x note |
| --- | --- |
| `BaseCommandExecutor#onCommand(...)`, `#onTabComplete(...)` | The Bukkit entry points are gone. Keep extending `BaseCommandExecutor` and register commands through annotation mappings or `BrigadierCommand`. |
| `CommandContext#withParsedParams(Map<String, String[]>)` | The parameter is `Map<String, Object>`; `getParsedParams()`, `getParam()` and `getParamValue()` return typed values too. |
| `CommandContext#getCommand()` | Use `getCommandName()`. |
| `TabCompletionContext.of(CommandSender, Command, String[])`, `of(Player, Command, String[])`, `getCommand()` | Use `of(CommandSender, String, String[])` and `getCommandName()`. |
| `ItemDisplay#builder(ItemStack)`, `getDisplayName()`, `getLore()`, `getItemStack()` | Use `builder(ItemSpec)`; `getIcon()` returns an `ItemSpec`. |
| `TextButton#getText()`, `#getLore()`, `#getClickHandler()` | The return types are now `Text`, `List<Text>` and `GridAction`. |
| `RenderNode(SlotKey, int, Icon)`, `getIcon`/`setIcon`, `getClickHandler`/`setClickHandler` | Use `GridItem`, `SlotBinding` and `GridAction`. |
| `GuiRenderer(Gui, Player, ...)`, `getGui()`, `handleClick(...)` | Use `GuiRenderer(Text, int, GuiScheduler, Consumer<Grid>)`; the UI backend dispatches clicks. |
| `GuiScheduler()`, `GuiScheduler(Plugin)`, `GuiScheduler(Plugin, long)` | Use `GuiScheduler(Scheduler, Player)`. |
| `StatefulDeclarativeGui(Player, String, String, int)` | The constructor matches `DeclarativeGui`: `(UiService, Scheduler, Player, String, Text, int)`. |
| `UltiTools#getServerJar()`, the public `UltiTools()` constructor | Both are removed; Paper constructs the framework instance. To locate the server JAR, read the `ProtectionDomain` of `Bukkit.class`. |
| `UltiToolsPlugin#commitLanguageProvenance()` | Framework-internal method; no module-facing replacement. |
| `PluginManager#setModuleScanObserver(...)` | Framework-internal observer; no module-facing replacement. |
| `PluginInstallUtils#uninstallPlugin(...)`, `uninstallPluginReporting(...)` | Framework-internal install transactions; no module-facing replacement. |
| `PluginInstallUtils#installReporting(...)` returning `InstallResult` | Framework-internal method; no module-facing replacement. |
| `ModuleFileTransactions#cancelStagedUpdates`, `forgetDeferredRemoval`, `recordDeferredRemoval`, `flushReports(Logger, Function)` | Framework-internal install transactions; no module-facing replacement. `flushReports` now takes `Messages`. |
| `PluginInitiationUtils#scheduleUnlessDisabling(...)` | Framework-internal scheduling helper; no module-facing replacement. |

## Migration Table {#migration-table}

The columns give the old name, kind, status (removed or deprecated), replacement and the version in which that status took effect (`Since`).

<!-- @include: ../../.framework-bundle/migration.en.inc -->

## Commands {#command-migration}

As of v7.0.0, UltiTools compiles annotation-based commands into Brigadier trees and registers them through Paper's command lifecycle. A format accepted by 6.x can now prevent that module from loading; see [Rejected formats](../essentials/cmd-executor#rejected-formats) for the current rules.

| 6.x API | 7.x replacement |
| --- | --- |
| Bukkit `TabExecutor`, `onCommand`, `onTabComplete`; `matchMethod`, `parseParameters`, `validateParameterCount`, `parseParameterValue` | Typed mappings on `BaseCommandExecutor`; no replacement string matcher. |
| `AbstractCommand`, `AbstractTabExecutor`, `AbstractPlayerCommandExecutor`, `AbstractConsoleCommandExecutor` | `BaseCommandExecutor` with `@CmdTarget`, or `BrigadierCommand`. |
| `suggest(Player, Command, String[])`, `suggest(CommandSender, Command, String[])` | `suggest(CommandSender, String, String[])`. |
| `CommandContext.getCommand()` and builder `command(...)` | `getCommandName()` and `commandName(String)`; `getParsedParams()` returns `Map<String, Object>`, and `getParam` and `getParamValue` return `Object`. |
| `CommandManager.register` taking `Class<? extends CommandExecutor>`; `registerCoreCommand(CommandExecutor)` | `Class<? extends BaseCommandExecutor>`; `registerCoreCommand(BaseCommandExecutor)`. |
| `unregister(String)`; `getPluginByCommand(Command)` | Release commands with the owning module or external plugin; `getPluginByLabel(String)` queries module ownership by primary, alias or namespaced spelling. |
| `CommandTabCompletionDispatch`; `TabCompletionManager.suggest(Player, Command, String[])`, `createContext(Player, Command, String[])`, `suggestFirstArgs` | Brigadier supplies literals; use context-based provider calls. `TabCompletionContext.getCommand()` becomes `getCommandName()`. No candidates means an empty result, including for console or RCON. |
| `WorldParser`, `GameModeParser`, `LocationParser`, `EnchantmentParser`, implicit built-in registry entries | Native argument mappings; register a custom `TypeParser` explicitly only for otherwise unmapped types. As of v7.10.0, a parser declared as a `@Component` needs no registration, and enum types need no parser. |

`getMappings`, `handleHelp`, `getHelpCommand`, `createDefaultValidatorChain`, `executeCommand` and `buildMethodParams` remain. See the framework's [compatibility policy](https://github.com/UltiKits/UltiTools-Reborn/blob/main/COMPATIBILITY.md#command-engine-as-of-700).

Argument input also differs from 6.x in these ways:

| 6.x behavior | 7.x behavior |
| --- | --- |
| Booleans go through `Boolean.parseBoolean`, so input such as `yes` silently becomes `false` | Only `true` and `false` are accepted. |
| A missing player is passed to the parameter as `null` | The invocation is refused; players are resolved by a Paper selector. |
| `Location` is written as `world,x,y,z` | Written as `x y z` in the command source's world, with relative coordinates. |
| `Material` accepts enum spellings such as `DIAMOND` | Accepts a lowercase resource key such as `minecraft:diamond`. |
| An array parameter may be non-greedy | Arrays must use the terminal `<name...>` form; otherwise compilation fails. |
| No candidates falls back to online players or `null` under the Bukkit convention | No candidates means an empty result for every sender. |

`@AsyncCommand(processingMessageKey = ...)` uses a `<namespace>:<path>` message key; an invalid value logs a warning and falls back to the default processing message. Async bodies run on the framework scheduler and unloading waits up to about ten seconds for them; see [Execution threads and unload](../essentials/cmd-executor#execution-threads-and-unload).

## Text and languages {#messages-migration}

As of v7.0.0, `Messages` is the only text system and `messages/<locale>.yml` is the only message catalogue. Ship new catalogues with the module and migrate operator edits by hand.

- Language files: move translations you still need from `lang/` to `src/main/resources/messages/<locale>.yml`, with lowercase dotted keys and MiniMessage values. Only `.yml` is read. The new catalogues do not interpret `§` or `&` color codes or import legacy files. To convert old texts, see [Legacy color codes and placeholders](../essentials/messages#legacy-text). For texts that stay in configuration files, see [Texts in configuration files](../essentials/messages#configuration-texts); as of v7.13.0, a `ConfigText` setting reads `§` and `&` codes.
- Source language: declare `source-language` in the module's `plugin.yml` if the module's own texts are not English; it defaults to `en`.
- Sending text: inject `com.ultikits.ultitools.text.Messages` with `@Autowired`, build keys with `messages.key(path)` and send with `messages.send(...)`, to resolve the recipient's language. This follows the client language by default, subject to the operator's language settings and the fallback rules. Pass player or operator input as `Arg.string`, never as part of a template. Use `messages.shared(Text)` for entity names, text displays and shared boss bars.
- Defaults: new installations ship `language: auto` and `fallback-language: auto`; on a host whose time zone is not a China zone, the console and the fallback are English. See [Language selection](../essentials/messages#language-selection).
- Legacy text APIs: replace `i18n(...)` with `Messages`. If you need the server fallback language, inject `LocaleResolver` and call `fallback()` instead of using `getLanguageCode()` or `getConfiguredLanguage()`.
- Language declarations: remove `supported()` overrides and old language declarations. Ship the supported locales with the module instead.

### Removed text types and entry points {#removed-text-apis}

| 6.x | 7.x |
| --- | --- |
| `i18n("original sentence")` | Inject `Messages` and call `messages.send(sender, messages.key("a.b"), args…)`. |
| `String.format(i18n(k), x)` | Use a named tag such as `<name>` in the template and pass `Arg.string("name", x)`, or `Arg.number` for a number. |
| `getLanguageCode()` | Inject `LocaleResolver` and call `fallback()` for the server's fallback `Locale`. Use `Messages` directly for per-recipient text. |
| `supported()`, `@I18n`, `@UltiToolsModule(i18n = …)` | Remove the override or declaration and ship `messages/<locale>.yml`. |
| `lang/<code>.json`, `.yml` or `.yaml` | Ship `messages/<code>.yml` and replace sentence keys with dotted keys. |
| `MessageUtils.sendMessage(...)` | Use `Messages.send(...)`; use `Text.literal(component)` for an existing Adventure component. |
| `@ConfigEntry(comment = "{k}")` | Define `k` in the module's `messages/<locale>.yml`. If the wording changed, list the old 6.x text in `@ConfigEntry(previousComments = …)` so the framework can replace the old comment. |

- Message calls: `UltiToolsPlugin#i18n(String)`, `UltiToolsPlugin#i18n(String, String)`, `UltiTools#i18n(String)`, `UltiTools#i18n(String, String)`, and `MessageUtils` are removed. Use `Messages` as shown above.
- Language access: `UltiToolsPlugin#getLanguageCode()`, `UltiToolsPlugin#getConfiguredLanguage()`, `UltiToolsPlugin#getLanguage()`, `UltiTools#getLanguage()`, and `Language` are removed. Use `LocaleResolver#fallback()` when you need the server fallback locale, or `Messages` for per-recipient text.
- Language declarations: `Localized` (including `Localized#supported()`), `UltiToolsPlugin#supported()`, `UltiTools#supported()`, `@I18n`, and the `i18n` attribute of `@UltiToolsModule` are removed. Remove the overrides and declarations; ship message catalogues instead.
- Legacy helpers: `UltiToolsPlugin#overrideLostPlaceholders(...)`, `FrameworkText`, and `OfficialLanguageFiles` are removed. Use named template arguments instead of repairing old placeholders, and message catalogues and overrides instead of managing legacy language files.

<span id="existing-language-files"></span>
<span id="declaring-languages-is-deprecated"></span>

### Legacy language files and configuration comments {#legacy-language-files}

7.x no longer loads or extracts legacy `lang/` resources from module JARs. A setting such as `language: zh-myserver` still selects the base language `zh`; it does not load the old custom file.

If legacy directories are found at startup, the framework logs one INFO line. It checks `plugins/UltiTools/lang` and `plugins/UltiTools/pluginConfig/<module>/lang` without recursing, lists up to 20 paths and counts the rest. Copy any revised translations into [override files](../essentials/messages#operator-overrides).

When moving 6.x configuration comment translations from `lang/` to `messages/<locale>.yml`, list the exact old wording in `@ConfigEntry(previousComments = …)` if you change it. This lets the framework recognize the existing `config.yml` comment as its own and replace it. Unrecognized comments, including those that only match a custom 6.x `lang/` file, are preserved as operator content. For example:

```java
@ConfigEntry(comment = "{config.lock.timeout}", previousComments = {"Lock timeout"})
private int lockTimeout = 30;
```

```yaml
# messages/en.yml
config.lock.timeout: "Maximum time to wait for the lock"
```

`previousComments` is current API: it lists comment text the framework wrote before, and matches are replaced with the current translation.

## Native items and sounds {#items-and-sounds}

As of v7.0.0, the framework no longer supplies XSeries or the cross-version material and sound layer. `Colors` remains and gains `getGlassPaneMaterial()`. If you maintain source for both 6.x and 7.x, use native constants such as `Material.CYAN_STAINED_GLASS_PANE` directly.

To turn a material name into an item in 7.x, use `Material.matchMaterial`. It accepts current material names such as `DIAMOND` and namespaced keys such as `minecraft:stone`; there is no legacy-name lookup or fallback item. Reject `null`, block-only and air results before passing the material to `ItemSpec.builder`, as shown in [Item construction and storage](#item-migration).

The following native replacements apply as of v7.0.0. Use `org.bukkit.Material`, `org.bukkit.Sound`, `org.bukkit.enchantments.Enchantment`, `org.bukkit.inventory.ItemFlag` and Adventure's `net.kyori.adventure.text.Component`:

| 6.x approach | Native replacement for 7.x |
| --- | --- |
| XSeries material / `XVersionUtils` item factory | `new ItemStack(Material.STONE)`, or `itemRenderer.render(ItemSpec.builder(Material.STONE).build(), player)` |
| `XVersionUtils.getSound(Sounds.ENTITY_ENDERMAN_TELEPORT)` passed to `playSound` | `player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, volume, pitch)` (keep the caller's existing volume and pitch) |
| XSeries enchantment used for a hidden glow | `ItemSpec.builder(Material.PAPER).glint(true).build()`, then render it (visual glint without adding an enchantment) |
| `XVersionUtils.sendActionBar(player, "Ready")` | `player.sendActionBar(Component.text("Ready"))` |

Call sound and enchantment APIs during gameplay, not in static initializers or enum constructors. For a purely visual glint, use `ItemSpec.Builder#glint(true)`, or `ItemMeta#setEnchantmentGlintOverride(Boolean)` on an existing stack; neither adds an enchantment. For colored glass, use `new ItemStack(Colors.CYAN.getGlassPaneMaterial())`; existing GUI glass colors and button materials remain unchanged.

### `XVersionUtils` replacement table {#xversionutils-replacements}

As of v7.0.0, replace all 15 public methods on the old class as follows on Paper 26.3. Here `color` is a retained `Colors` value, and item constructors are `org.bukkit.inventory.ItemStack`. "No direct equivalent" means no single Paper call preserves the whole helper's behavior; keep the stated checks in your own code.

| Removed 6.x method | Paper 26.3 replacement and behavior to retain |
| --- | --- |
| `getColoredPlaneGlass(Colors color)` | `new ItemStack(color.getGlassPaneMaterial())`; for a fixed color use e.g. `Material.CYAN_STAINED_GLASS_PANE` |
| `getColoredWool(Colors color)` | `new ItemStack(Material.valueOf(color.name() + "_WOOL"))` |
| `getSign()` | `new ItemStack(Material.OAK_SIGN)` |
| `getEndEye()` | `new ItemStack(Material.ENDER_EYE)` |
| `getEmailMaterial(boolean isRead)` | `new ItemStack(isRead ? Material.FILLED_MAP : Material.PAPER)` |
| `getHead(OfflinePlayer player)` | `new ItemStack(player.isOp() ? Material.DRAGON_HEAD : Material.PLAYER_HEAD)`; the old helper only chose the head type and did not set a player's skin |
| `getGrassBlock()` | `new ItemStack(Material.GRASS_BLOCK)` |
| `registerNewObjective(Scoreboard scoreboard, String name, String criteria, String displayName)` | No direct equivalent: first call `scoreboard.getObjective(name)` and return it if present; otherwise call `scoreboard.registerNewObjective(name, Criteria.DUMMY, displayName)`. The old helper ignored `criteria` and always created a dummy objective |
| `getSound(Sounds sound)` | Use `Sound.ENTITY_ENDERMAN_TELEPORT` or another matching native constant; replace the deleted `Sounds` type in callers too |
| `getBed(Colors bedColor)` | `new ItemStack(Material.valueOf(bedColor.name() + "_BED"))` |
| `getItemDurability(ItemStack itemStack)` | No direct equivalent: if `itemStack.getItemMeta()` is `org.bukkit.inventory.meta.Damageable`, return `itemStack.getType().getMaxDurability() - damageable.getDamage()`; otherwise return `0`. `getDamage()` alone is damage taken, not remaining durability |
| `getItemInHand(Player player, boolean isMainHand)` | `isMainHand ? player.getInventory().getItemInMainHand() : player.getInventory().getItemInOffHand()` |
| `sendActionBar(Player player, String message)` | `player.sendActionBar(Component.text(message))` for literal text |
| `sendPlayerList(Player player, String header, String footer)` | `player.setPlayerListHeaderFooter(header, footer)` preserves the string call; for literal Adventure text use `player.sendPlayerListHeaderAndFooter(Component.text(header), Component.text(footer))` |
| `getBlockFace(Block placedBlock)` | No direct equivalent: read `placedBlock.getBlockData()`; if it is `org.bukkit.block.data.Directional`, return `directional.getFacing()`, otherwise return `org.bukkit.block.BlockFace.NORTH` |

A module retaining XSeries must bundle its own dependency and relocate its packages with Maven Shade or Gradle Shadow (shade + relocate). Do not rely on the framework to supply it or declare it only as `provided`/`compileOnly`: Paper's `plugin.yml` `libraries:` mechanism is not available to UltiTools modules loaded by the framework. The [runtime-library instructions in the archived 6.5.0 guide](/v6.5.0/guide/introduction.html) are not a supply guarantee for 7.x.

## Item construction and storage {#item-migration}

As of v7.0.0, `ItemStackBuilder` is removed. Describe the item with `ItemSpec` and use an injected `ItemRenderer` to render it in the viewer's language.

Names and lore move into the module's language files as MiniMessage. A 6.x builder call such as

```java
ItemStack item = ItemStackBuilder.of(Material.DIAMOND).name("&aShop").lore("&7Click to buy").amount(3).glow().build();
```

becomes, with `itemRenderer` injected by `@Autowired`:

```java
ItemSpec spec = ItemSpec.builder(Material.DIAMOND)
        .name(messages.key("shop.name"))
        .addLore(messages.key("shop.click"))
        .amount(3)
        .glint(true)
        .build();
ItemStack item = itemRenderer.render(spec, player);
```

`render(spec, player)` renders in the player's language; when the locale is already known, `render(spec, locale)` renders text directly for that locale. Each call creates a new independent `ItemStack`; the renderer is a framework singleton.

The remaining builder methods map as follows. Here `builder` is an `ItemSpec.Builder`, `stack` is a rendered or existing `ItemStack`, and `key2` and `key3` are `MessageKey`s from the module's language files:

| 6.x call | 7.x replacement |
| --- | --- |
| `.amount(n)` | `builder.amount(n)`; values outside 1 to 99 throw `IllegalArgumentException` instead of being clamped |
| `.lore(...)` / `.addLore(...)` | `builder.lore(List.of(Text.of(key2), Text.of(key3)))` replaces all lines; `builder.addLore(key2)` appends one; fixed components use `Text.literal(component)` |
| `.glow()` | `builder.glint(true)`; no enchantment is added |
| `.enchant(e, lvl)` | `builder.data(DataComponentTypes.ENCHANTMENTS, ItemEnchantments.itemEnchantments().add(e, lvl).build())` |
| `.removeEnchant(e)` | `stack.removeEnchantment(e)` after rendering; to remove the whole component, use `builder.remove(DataComponentTypes.ENCHANTMENTS)` |
| `.hideAttributes()` | `builder.hiddenInTooltip(Set.of(DataComponentTypes.ATTRIBUTE_MODIFIERS))` |
| `.flags(flags)` | `stack.editMeta(meta -> meta.addItemFlags(flags))` after rendering |
| `.hideAll()` | `stack.editMeta(meta -> meta.addItemFlags(ItemFlag.values()))`; like 6.x, the name and lore stay visible. `builder.tooltipHidden(true)` hides the whole tooltip, name and lore included |
| `.unbreakable()` | `builder.data(DataComponentTypes.UNBREAKABLE)` |
| `.customModelData(n)` | `builder.data(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addFloat(n).build())` |
| `.leatherColor(c)` | `builder.data(DataComponentTypes.DYED_COLOR, DyedItemColor.dyedItemColor(c))` |
| `.leatherColor(r, g, b)` | `builder.data(DataComponentTypes.DYED_COLOR, DyedItemColor.dyedItemColor(Color.fromRGB(r, g, b)))` |
| `.skullOwner(player)` | `builder.data(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile(player.getPlayerProfile()))` |
| `.skullOwner(name)` | `builder.data(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile().name(name).build())` |
| `.skullOwner(uuid)` | `builder.data(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile().uuid(uuid).build())` |
| `.meta(consumer)` / `.item(consumer)` | `stack.editMeta(consumer)` / `consumer.accept(stack)` after rendering |
| `ItemStackBuilder.of(existingStack)` | `existingStack.clone()`, then Paper's `setData` and `unsetData` |
| `.build()` / `.buildClone()` | `itemRenderer.render(spec, player)` creates a new stack on every call; `stack.clone()` copies an existing one |
| `ItemStackBuilder.of(String)` | `Material m = Material.matchMaterial(name);` then `m != null && m.isItem() && !m.isAir() ? ItemSpec.builder(m) : null`. For an already valid lowercase namespaced key, `Registry.ITEM.get(Key.key(name))` also works, but an invalid key throws `InvalidKeyException` |

Item names use the `ITEM_NAME` component, not an italic custom name; lore renders in the same locale as the name. Put colors and italics in the text itself rather than relying on a framework default. Lore stays non-italic when italic is unset, and explicit styling is preserved.

`ItemStackUtils` keeps its five methods and can read the Bukkit object streams it wrote in 6.x, so those stored values need no advance conversion. This does not cover module-specific formats. In 7.0 it writes Paper item bytes encoded as Base64, which 6.x cannot read. Back up items and inventories before upgrading, and do not automatically overwrite a failed read with an empty inventory. Restore a backup from the matching version if you roll back. See [Items and Item Storage](../essentials/items).

## Scheduling {#scheduler-and-screens}

As of v7.0.0, scheduling uses a service owned by the module instance. Inject `com.ultikits.ultitools.scheduling.Scheduler` with `@Autowired`; each module instance owns one, and unloading the module cancels its tasks. `@Scheduled` runs on it. See [Scheduler API](./scheduled-tasks#scheduler-api).

- Tasks submitted directly to the Bukkit scheduler in 6.x must go through the injected `Scheduler` so unloading the module cancels them. A failed load also retires the instance's scheduler.
- Literal `@Scheduled(async = true)` periods use wall-clock time (50 ms per configured tick). A lagging server no longer stretches those periods. Config-bound async tasks still use a server-tick trigger.
- A negative literal `@Scheduled(delay = ...)` now refuses the module load; 6.x treated it as zero. Use `delay = 0` for no initial wait.
- Do not submit tasks from `onUnregister()` or `@PreDestroy`: the module scheduler has already retired and rejects submissions with `RejectedExecutionException`. Perform unload cleanup directly.
- As of v7.3.0, repeating entity tasks retain their handle across player death and respawn or dimension changes and skip unavailable runs. The 7.3.0 notes also correct the 7.0–7.2 Javadoc: a one-shot task Paper skips ends `RETIRED`; that behavior is unchanged.

The framework's own work moving onto its scheduler requires no change in module code; its visible effects are listed under [Framework-scheduled work](./scheduled-tasks#framework-scheduled-work).

## Screens {#gui-migration}

As of v7.0.0, modules show screens through the injected `UiService`. It opens notifications, confirmations, selections and forms as Paper dialogs, and chest grids as inventory screens. [Declarative GUI](./declarative-gui) is built on the same service.

### Legacy chest pages and confirmation widgets {#chest-and-confirmation}

As of v7.0.0, there is no compatibility bridge for the old chest pages or confirmation widgets, and `DependenceManagers#initInventoryAPI` is removed. The framework JAR no longer bundles obliviate-invs or UniversalScheduler. If you depended on the framework to supply `mc.obliviate.*` or `com.github.Anon8281.*`, package the libraries yourself or rewrite the code. Packaging them does not bring back removed framework APIs. `Colors` remains.

| 6.x | 7.x |
| --- | --- |
| Extend `BaseInventoryPage`, implement `setupContent`, use `createActionButton` / `addToBottomRow` | Extend `DeclarativeGui`, return a tree of `Container`, `TextButton` and `ItemDisplay` from `build(BuildContext)`, then call `open()` |
| Extend `BasePaginationPage`, implement `provideItems`, call `goToPage(n)` | Keep the current page in a `StatefulWidget`'s `State`, build its data slice with `GridView` and rebuild through `setState`. As of v7.10.0, a list screen outside a declarative GUI can use [`PagedGrid`](/guide/advanced/ui-service#paged-lists) |
| `BaseConfirmationPage`, `InventoryConfirm`, `Confirm.gui(...)` | The UI service's `Confirm` (`com.ultikits.ultitools.ui.Confirm`), shown through `UiService#show`; see [UI: Intents and Sessions](./ui-service#notice-and-confirm) |
| `ChatConfirm`, `Confirm.chat(...)` | The module sends its own clickable chat prompt; see [UI: Intents and Sessions](./ui-service#chat-confirmation) |
| `Buttons`, `ViewType` | No replacement type; use a `TextButton` label or the framework label keys |
| obliviate-invs, UniversalScheduler | No longer bundled. Bundle and relocate them yourself if needed. |

For the 6.x screens, see the [archived v6.5.0 guide](/v6.5.0/guide/advanced/gui.html).

### Declarative GUI constructors and widgets

`DeclarativeGui` no longer inherits obliviate's `Gui`. The constructor takes `UiService ui`, `Scheduler scheduler`, `Player viewer`, `String id`, `Text title` and `int rows` (a fixed count from 1 to 6). `InventoryType` constructors, `getPlayer()` (now `viewer()`) and the Bukkit inventory-event entry points are gone. `ItemDisplay` takes an `ItemSpec`, and clicks use `onClick(GridAction)`. `open()` returns a `GridSession` and must run on the viewer's thread. See [Declarative GUI](./declarative-gui).

`onGuiOpen`, `onGuiClick` and the inventory-event `onClose`/`onGuiClose` are no longer entry points: describe content in `build`, put actions on widgets, and implement `onGuiClose(UiResult<Ack>)` when you need the close result. `ItemDisplay.builder` now takes an `ItemSpec`; `TextButton` text and lore take `Text` and `List<Text>`. `IconWrapper`, `RenderNodeDiffer` and `DiffResult` are removed. Constructor changes for `RenderNode`, `GuiRenderer`, `GuiScheduler` and `StatefulDeclarativeGui` are listed under [Other removed members](#other-removed-members).

### Confirmation and chat callbacks {#confirm-migration}

`Confirm` is the only confirmation screen the framework provides. For a chest confirmation, call `ui.show(player, Confirm.builder(...).build()).result()`; the result is `UiResult.Completed(true/false)` or `UiResult.Closed(reason)`. Chat confirmation is module-owned: `ChatCallbackManager` and its hidden `/ultitools_callback` command are removed. Use Adventure's `ClickEvent.callback`; see [UI: Intents and Sessions](./ui-service#chat-confirmation) for an example.

When writing your own chat callback:

- The callback remains valid for Paper's default lifetime (about 12 hours); clicking after expiry does nothing. In 6.x, pending callbacks did not expire.
- A click does not fire `PlayerCommandPreprocessEvent`, does not produce an `/ultitools_callback` console log line and does not pass through other plugins' command blockers.
- Paper logs exceptions thrown by a button's action without disconnecting the player; the 6.x callback command silently swallowed exceptions.
- Clicking confirm and then cancel runs each action once while both callbacks remain valid; modules that need mutually exclusive actions must enforce that themselves.
- Unloading a module does not revoke its pending callbacks. Until they expire, clicking an old button can still run code from the unloaded module. Record the callbacks and reject them in your unload hook if that matters.

## Notifications, toasts and holograms {#notifications-migration}

As of v7.0.0, the old notification signatures are no longer available. Update the calls and recompile; remove any code that checks their former `boolean` results.

The service renders each `Text` in the recipient's language. It has twelve sending methods: four abstract ones and eight default overloads. The signatures change as follows:

| Before 7.0 | As of v7.0.0 |
| --- | --- |
| `String` message, title, subtitle and action-bar arguments | `com.ultikits.ultitools.text.Text` |
| Boss-bar `int` seconds | A positive `java.time.Duration`; the default stays 25 seconds |
| `org.bukkit.Sound` | Adventure `net.kyori.adventure.sound.Sound`, played with the caller's source, volume and pitch |
| Title fade-in, stay and fade-out as `int` ticks | Adventure `Title.Times`; the defaults stay 500 ms, 2.5 s and 1 s |
| `boolean` return values | `void`; a `null` required argument throws `NullPointerException` naming the parameter, a zero or negative duration throws `IllegalArgumentException` |
| Two overloads taking a caller-owned Bukkit `BossBar` | One full overload taking Adventure `BossBar.Color` and `BossBar.Overlay` |
| `new InMemoryNotificationService()` | `new InMemoryNotificationService(Messages, Scheduler)`, or preferably inject `NotificationService` |
| Bean names `inMemoryNotificationService` and the interface's class-name string | Look up by type: `@Autowired NotificationService` or `getBean(NotificationService.class)` |

A 6.x call such as

```java
notificationService.sendBossBarNotification(player, "Arena closes soon", 10);
```

becomes, with `messages` and `notifications` injected by `@Autowired`:

```java
notifications.sendBossBarNotification(player, Text.of(messages.key("arena.closing")), Duration.ofSeconds(10));
```

Move the text into the module's language file. Pass player or operator input as `Arg.string` with a `<name>` placeholder in the catalogue, never by joining it into the template; use `Text.plain(string)` for fixed text. A second boss-bar notification now replaces the bar's text, color and overlay and restarts its single countdown; in 6.x the text stayed unchanged and overlapping countdowns made the bar disappear early. See [Notifications](../essentials/notifications) for the threads each method uses and the known limitations.

### Toasts and holograms {#display-and-toast}

As of v7.0.0, `Toast`, `NotificationService#sendToastNotification` and `Hologram` are removed.

Toasts: the advancement-based popup depended on deprecated, version-unstable server internals, and message text containing quotes could break its generated JSON. There is no replacement helper. `NotificationService` offers `sendTitleNotification`, `sendSubTitleNotification`, `sendActionBarNotification`, `sendBossBarNotification` and `sendMessageNotification` (a chat message); some overloads also take a `Sound`. Use one of these, or chat, instead.

Holograms: `Hologram` spawned an invisible armor stand for each text line. Use Paper's native `TextDisplay` entity instead; a single display can contain multiple lines. The following example disables entity persistence:

```java
World world = location.getWorld();
if (world == null) {
    throw new IllegalArgumentException("The display location must have a world");
}
TextDisplay display = world.spawn(location, TextDisplay.class, d -> {
    d.text(messages.shared(Text.of(messages.key("hologram.welcome"))));
    d.setBillboard(Display.Billboard.CENTER);
    d.setPersistent(false);
});
// later: display.remove();
```

- Call `World#spawn` on the thread that owns the location. From another thread, switch first with the module's injected `Scheduler`, for example `scheduler.region(location).run(...)`; see [Scheduler API](./scheduled-tasks#scheduler-api).
- `Location#getWorld()` can return `null`, so check it before spawning, as the example does.
- `messages` is the module's injected `com.ultikits.ultitools.text.Messages` service. Its `shared(Text)` method returns text for objects every player sees, such as a text display.

The caller owns the display and removes it with `display.remove()` when it is no longer needed.

## Configuration {#config-migration}

### Saving and flushing {#config-save-and-flush}

`UltiToolsPlugin#saveConfig(path, type)` threw `NullPointerException` in 6.x when the path was not registered for the module. As of v7.0.0 it throws `IllegalStateException` naming the module and path, and writes no file. Register the configuration entity before saving it. If 6.x code caught `NullPointerException` to detect a missing registration, check that `getConfig(path, type)` returns non-null instead. Do not catch `IllegalStateException` for this: `saveConfig` throws the same type when it is called off the server thread. A registered entity of another type still throws `ClassCastException`. See [`save()`](../essentials/config-file#save).

In 6.x a negative `datasource.flushRate` made the JSON store flush once in the background shortly after start-up; later changes reached the table files only at a normal server stop. As of v7.0.0 a negative value starts no periodic flush, so that one background flush no longer happens, and UltiTools logs one warning at start-up. A normal server stop still attempts a final checkpoint, as it did in 6.x. To restore periodic flushes, set a positive number of seconds and restart the server. See [Operating JSON Storage](../essentials/data-storage#operating-json-storage).

### Configuration discovery {#module-config-discovery}

As of v7.2.0, automatic discovery of `@ConfigEntity` and `@ConfigConverterFor` is limited to the module's own JAR or compiled class directory, even when modules share scan packages and a class loader. If your module relied on discovery from another JAR, package the configuration and converter classes in its own JAR under a scanned package. Existing YAML files are not deleted or migrated. `PackageScanUtils` is deprecated without a public replacement; leave discovery to the framework when configuration auto-registration is enabled.

Modules using the legacy connector constructor with configuration auto-registration now discover their own config entities and write their files to the connector's resource folder. Check the newly registered files before upgrading: a validation failure prevents the module from loading.

### Legacy parsers, locations and write order {#legacy-config-data}

7.0 does not provide `@ConfigEntry(parser = ...)`. Remove the attribute; register custom conversion with `@ConfigConverterFor` in a scanned package and use built-in conversion for basic types and plain maps. See [Configuration Converters](./config-converters) for the current extension point.

As of v7.0.0, Paper 26.3 saves a `Location` with `world_key` in `namespace:path` form, not a world name. A value containing only the old `world` name is still readable; no bulk rewrite is needed. If both fields exist, `world_key` wins. When changing worlds by hand, copy `world_key` from a location already saved in the target world instead of guessing it from the name. If the key is invalid or the world is not loaded, Paper does not fall back to `world`; the conversion is treated as a failure. See [Saved locations](../essentials/config-file#saved-locations).

As of v7.3.0, modules and external plugins validate their configuration bindings before writing missing defaults or refreshing comments. A refused binding leaves existing configuration bytes unchanged and does not create missing files. `save()` outside the host's loading scope still writes immediately.

## Standalone Paper plugins {#external-paper-plugins}

As of v7.0.0, a standalone Paper plugin that uses the [External Plugin API](./external-plugin-api) should also rebuild for the new baseline and migrate the UltiTools APIs it calls. Keep its `JavaPlugin` entry point and `UltiToolsAPI.connect(this)` in `onEnable()`, with the Paper plugin dependency on `UltiTools` declared in its descriptor. Install it as a Paper plugin, not as an UltiTools module.

The module JAR's integer `api-version` requirement, module bootstrap descriptor and `/upm` steps do not apply to that plugin. Its descriptor and loading are Paper's responsibility.

### Injection identity and data ownership from 7.1

As of v7.1.0, constructor parameters and `@Autowired` fields of a plugin connected with `UltiToolsAPI.connect(this)` receive that plugin instance for `Plugin`, `PluginBase` and the plugin's own main class, not UltiTools. Tasks and listeners registered with it belong to the plugin; `new NamespacedKey(plugin, key)` uses the plugin's namespace; `getDataFolder()`, `getConfig()`, `saveConfig()` and `saveResource()` use the plugin's own data folder.

Check every use of an injected `Plugin` or `PluginBase` before upgrading, especially keys and file or configuration reads and writes. Old values remain under `ultitools:<key>`, in `plugins/UltiTools/` or in its `config.yml`, and the framework neither deletes nor migrates them. Read the new key first; only when it is absent, read the old key, copy the value to the new key and persist the holder. After stopping the server and backing up, move only your plugin's files and settings; never move the entire `plugins/UltiTools/` folder or replace its `config.yml`.

As of v7.1.0, services first created during the scan also honor `@Transactional` and `@ExceptionCatch`. If an annotated method would be intercepted and its class is `final`, `sealed` or has only private constructors, `connect` fails. Make the class subclassable, the method overridable and provide a non-private constructor, or remove the annotation.

For a plugin moving from 7.0, see the framework's [7.1 compatibility notes](https://github.com/UltiKits/UltiTools-Reborn/blob/main/COMPATIBILITY.md#71) for the data-ownership migration example.

### Injections and services from 7.2

As of v7.2.0, `@ConditionalOnConfig` on external plugins no longer registers by default; it reads the named file relative to the plugin's data folder, so verify that the key is `true` for the components you need. Injecting `UltiTools` by type no longer returns the framework plugin; use `Bukkit.getPluginManager().getPlugin("UltiTools")` when you need it.

External plugin components can inject `UiService` and receive their own `Scheduler`. `@Scheduled` methods and submitted tasks belong to the connection; disconnect ends that connection's UI sessions and retires its tasks before `@PreDestroy`. Reconnecting supplies fresh service instances.

### Disconnect threading from 7.3

As of v7.3.0, `UltiToolsAPI.disconnect(this)` throws `IllegalStateException` off the server thread, before releasing any resources. Call it from `onDisable`, or schedule it with `Bukkit.getScheduler().runTask(this, ...)` while the plugin is enabled. The connection remains visible to `isConnected` until teardown finishes; reconnect only after `disconnect` returns.

## Behavior changes in 7.1 through 7.16 {#later-changes}

7.1.0 through 7.16.0 remove no supported public APIs. After migrating to 7.0, the behavior changes below can still affect existing code. See each release note for the complete record.

### 7.1.0

- The `Plugin`, `PluginBase` and main class injected into an external plugin are now the plugin itself, so keys, data folders and configuration move with it; old data is not migrated automatically. See [Injection identity and data ownership from 7.1](#external-paper-plugins).
- Services first created during the scan now honor `@Transactional` and `@ExceptionCatch`; classes that cannot be proxied make `connect` fail.
- `UltiTools.getInstance()` returns `null` after the framework disables normally; check for `null` in late callbacks, or `getEnv()`, `getPluginVersion()` and similar accessors throw `IllegalStateException`.
- Error codes are split: command declaration failures move from `ULTI-4006` to `ULTI-4009` through `ULTI-4018`, configuration binding failures from `ULTI-5000` to `ULTI-5005` through `ULTI-5025`, module loading uses `ULTI-6005` through `ULTI-6023`, and container assembly uses `ULTI-2008` through `ULTI-2014`. Update logs and tests that match the old codes.

### 7.2.0

- `@ConfigEntity` and `@ConfigConverterFor` are discovered only in the module's own JAR or compiled output, and `PackageScanUtils` is deprecated. See [Configuration discovery](#module-config-discovery).
- External plugin `@ConditionalOnConfig` no longer registers by default; injecting `UltiTools` by type no longer returns the framework plugin; external plugins get their own `Scheduler` and `UiService`. See [Injections and services from 7.2](#external-paper-plugins).
- Unloading a module clears the conventional static `instance` field on the module class; `getInstance()` returns `null` after unload.
- Each host's `@Table` entity ownership is reserved before components are created; a nested `connect` cannot take an entity already claimed by the loading host. Configuration entities and converters are also owned by their host.
- `@Scheduled` methods are registered by method name, then by parameter type list; subclass declarations no longer group ahead of inherited methods. This does not guarantee execution order.
- `@UltiToolsTest` no longer looks for sibling compiler output automatically. Modules that package a sibling output must declare `additionalModuleCodeSources` explicitly.

### 7.3.0

- Repeating entity tasks retain their handle across player death and respawn or dimension changes and skip unavailable runs instead of catching up. The 7.3.0 notes also correct the 7.0–7.2 Javadoc: a one-shot task Paper skips ends `RETIRED`; that behavior is unchanged.
- `UltiToolsAPI.disconnect(this)` throws `IllegalStateException` off the server thread. See [Disconnect threading from 7.3](#external-paper-plugins).
- Configuration validates bindings before writing missing defaults or refreshing comments; a refused binding leaves files unchanged. See [Legacy parsers, locations and write order](#legacy-config-data).
- `UiService.show` ends with `DISCONNECTED` when the viewer is already offline at the call or when the scheduled first-open task runs. `DeclarativeGui.open()` throws `IllegalStateException` if reopened before the close result arrives.
- A boss-bar lifetime rounds up to 250 ms steps; the default is 100 steps (500 ticks, about 25 seconds). Notification methods may be called from any thread; a boss-bar submission after scheduler shutdown throws `RejectedExecutionException`.
- Each container calls `@PreDestroy` in reverse singleton creation order, once per managed instance even when it has aliases.
- At restart, queued uninstalls match a JAR by byte size and SHA-256, not modification time. To keep a module, run `/upm revoke <module>` before restarting.
- Player-link completion and expiry notices use the handler registered at delivery time, not the handler registered when they were queued.

### 7.4.0

- `@CmdParam(value = "name", raw = true)` adds verbatim arguments. Classes that implement `CmdParam` directly must add `raw()` to recompile; existing annotation uses need no change.
- Re-registering an instance already managed by the container no longer reruns bean post-processors, field injection or `@PostConstruct`; registering it again only adds a name. An alias no longer replaces a by-type binding; use `registerType` to replace it.
- Chat, title and subtitle notification sounds play on the player's owning thread, or on the player's next tick. If the player leaves, the sound is skipped and no scheduling exception reaches the caller.
- A full error-report batch no longer consumes the first report outside its drain window; pending reports remain eligible for later batches.
- Completion and expiry callbacks for player links both use the handler registered at delivery time (7.3 covered expiry only); with no handler, an expiry is logged as a warning and dropped.

### 7.5.0

- When a `@Bean` returns a singleton already managed by an ancestor container, the child only adds a local alias and does not rerun post-processors, field injection or `@PostConstruct`. Unloading removes the alias without running that instance's `@PreDestroy`; return a new instance for resources that need their own lifecycle.
- `@Autowired` on a method or constructor logs a warning; the annotation only applies to field injection. Field injection still works; for constructor injection, remove the annotation and keep only the required constructor with parameters.
- `@CmdParam(raw = true)` on a numeric, boolean, `Player`, `GameMode` or greedy parameter has no effect and logs a warning at registration. Remove the option from those parameters; parsing is unchanged.
- Error reports cache module ownership by the JAR that contains the source class, including unmatched results, until the set of loaded modules changes. Move or remove module JARs only while the server is stopped; doing so at runtime leaves ownership stale or missing.

### 7.6.0

- `UltiToolsPlugin#getContext()` and `ExternalPluginAdapter#getContext()` are deprecated for removal. Use `getBeanRegistry()` or `UltiToolsAPI.getBeanRegistry(this)` for manual registration and lookup; both old methods still return the same `SimpleContainer`, but a `-Werror` build fails at every use. 6.5.0 already had `getContext()`, so code migrated from 6.x hits this warning directly.
- Each container serializes first-time singleton creation with one reentrant lock, and initialization callbacks run inside that lock on the calling thread. A lookup of an already published bean does not wait; another thread looking up a singleton that is still being created waits for completion instead of receiving an early reference.
- Container close does not wait for creation. During close, a lookup that would create a singleton or a new registration throws `ContainerException`, including from `@PreDestroy`.
- `SlotContainer.end()` can be deferred until the current storage gesture finishes. If the gesture is committed and an `onChange` listener empties the container before the deferred `end()` runs, that phase completes with `EndOutcome.DRAINED`; the drained items belong to the `drain()` caller, and the container performs no disposal.

### 7.7.0

- An external plugin can obtain its bean registry only after connection completes and before disconnection starts. During disconnection, `UltiToolsAPI.getBeanRegistry(plugin)` throws `IllegalStateException`; resolve beans needed during cleanup before disconnection starts.
- A bean instantiation extension that supplies an unproxied instance for an AOP-annotated bean triggers one warning, and advice still does not run on that instance. Return `null` from `existingInstance` to leave construction to the container, which creates a proxy only if it has a matching AOP advisor. Bean creation refused because the container is closing is logged at `INFO` rather than `SEVERE`.
- UltiTools refuses an entire module if a declared embedded data pack has a root `pack.mcmeta` containing `filter`, even when its value is empty. If the module only needs to remove a vanilla recipe, call `Bukkit.removeRecipe` at runtime instead.
- Scanned executors with composed class-level `@CmdExecutor` and `@CmdTarget` annotations, including inherited declarations, now use the same sender checks as directly annotated executors. A command mapping can narrow the sender type but cannot widen or switch it. If a mapping violates this rule, the scanner refuses to register the entire command class and logs `ULTI-4018`.
- After UltiTools stops, an external caller requesting the event bus or a data operator gets `IllegalStateException` instead of a null-pointer failure.

### 7.7.1

Upgrading from 7.7.0 requires a framework JAR replacement and server restart, not a data migration, configuration rewrite, or API change. See the [7.7.1 release notes](../release-notes/7.7.1) for the complete list of changes.

- Module authors who intentionally register commands, listeners, and `@ConfigEntity` classes by hand can add `@EnableAutoRegister(cmdExecutor = false, eventListener = false, config = false)` to keep manual registration without the new `ULTI-6000` warning. External plugins using `UltiToolsAPI.connect(this)` are unaffected.
- Module and external plugin containers remove all local type bindings to a singleton when its last registered name is rebound to another instance. A remaining name preserves those bindings. Bean creation refused after a lookup in `@PostConstruct` encounters a closing container is logged at `INFO`, even when the lookup uses another container.
- YAML writes refuse to move a standalone comment attached to a block-list item when the list length stays the same. If you need to make such an edit, edit the unchanged file by hand and reload it as appropriate.
- In real-server tests, a tagged status message such as `[Plugin] Error: status` logged below `ERROR` or `SEVERE` no longer opens an error entry. If stack frames immediately follow the log record, the first frame opens the entry and an allow-list item for the status text no longer matches it. Pass the exception object to the logger rather than printing stack frames yourself.

### 7.7.2

When upgrading from 7.7.1, stop the server, replace the framework JAR and start the server again. Module authors do not need to raise `api-version`; external plugins keep the same dependency declaration and connection call. Before upgrading, check the [7.7.2 release notes](../release-notes/7.7.2) for behavior changes that may require changes to storage code, component registration, or use of the experimental `RenderNode` API.

### 7.7.3

To upgrade from 7.7.2, stop the server, replace the framework JAR and start the server again. Module authors can keep their current `api-version`. External plugin developers can keep the same dependency declaration and connection call. See the [7.7.3 release notes](../release-notes/7.7.3) for details.

- Both overloads of `PluginManager.register(...)` identify a module by `getMainClass()`. Only if it returns `"unknown"` or `null` does the framework use the implementation class's fully qualified name. In 7.7.2, instances with the same main class and version could run together. For the same main class, registration now returns `false` and logs `ULTI-6021` when the versions compare equal or either version is `null`. Only a strictly higher version can replace a running module. Give instances distinct main classes if they need to run together. In-process tests that register modules follow the same rules.
- For a mapped Java `String` field, SQLite and MySQL bind a `java.util.UUID` argument as `uuid.toString()` in `update(column, value, id)` and `WhereCondition` comparisons. Upgrading does not retry failed writes or repair damaged rows.
- When a Brigadier alias redirects directly to a module or connected external plugin command, player completion hooks receive the alias without the command slash. If your code matched `/short`, match `short` instead. Aliases declared with `@CmdExecutor(alias = …)` are unaffected.
- The bundled Chinese catalogue now translates the update notice shown to operators on join and 23 UltiCloud replies. Update any automation that matches their previous English wording when Chinese is selected.

### 7.7.4

To upgrade from 7.7.3, stop the server, replace the framework JAR and restart. Modules can keep their current `api-version`. External plugins can keep the same dependency declaration and connection call. See the [7.7.4 release notes](../release-notes/7.7.4).

- Registering a configuration directory again keeps existing instances of the same class and their current values. To read edits, call the entity’s `reload()` or run `/ul reload`. Expand older single-line maps before adding entries and check the file after saving.
- If module activation fails, the framework removes commands, aliases and listeners registered manually through its command and listener managers. Clean up direct Bukkit registrations and temporary listeners yourself. A listener instance shared through `ListenerManager` receives each matching event once.
- With `@Transactional(readOnly = true)`, the framework now skips the unsupported JDBC read-only hint on SQLite without logging a warning. SQLite still allows writes. If `ULTI-3006` leaves a commit outcome unknown, re-read the data or use a conditional write before retrying.
- Update automation that matches English UltiCloud replies. Connection details follow the reply language, and a rejected credential and a server ID mismatch have distinct messages.

### 7.8.0

Review the [7.8.0 upgrade checks](../release-notes/7.8.0#checks-before-upgrading) before stopping the server, replacing the JAR and restarting. Modules that require 7.8.0 should set `api-version: 780`. External plugins should document their minimum framework version separately.

- Look up older numbers and enums in `String` columns by their stored text. Check `BigDecimal` values with exponents on MySQL and numbers rounded by SQLite. Preview matches with `getAll` before `del` or `updateIf`. MySQL now compares numeric arguments as text on these columns. Check `list()` before calling `Query.delete()`.
- Synchronous `OfflinePlayer` and `OfflinePlayer[]` arguments require online or cached names. For arbitrary names, use `@RunAsync` or `@AsyncCommand` and schedule thread-bound work separately. The limit is one lookup per sender and four server-wide. Verify player identity before transfers or bans.
- Custom validators that extend the built-in sender, permission, usage-lock or cooldown validators now [run before player lookup](../release-notes/7.8.0#command-validation-and-completion). Implement `CommandValidator` directly if you need resolved players.
- In strict MySQL mode, when [`insertAll` fails in a transaction](../release-notes/7.8.0#queries-and-writes), the cause of `DataAccessException` may no longer be a `BatchUpdateException`. Read the SQL state and vendor code from the underlying `SQLException`.
- MySQL reads now time out after 30 seconds without data. Increase `mysql.socketTimeout` if needed. If a write or schema change times out, wait for it to finish and verify the result before retrying. For longer connection attempts, raise both `mysql.connectTimeout` and `mysql.connectionTimeout`.
- In SQLite WAL mode, the new default `NORMAL` can lose recent commits on power loss. Set `sqlite.synchronous` to `FULL` for per-commit syncing. Restart after changing these settings.
- Give duplicate `@Bean` methods distinct primary names and update named lookups before upgrading to 7.9.0, which [refuses to start or connect](./ioc-container#factory-method-beans) the affected module or plugin. For modules, replace the deprecated `@EnableAutoRegister.scanPackage` with `@UltiToolsModule(scanBasePackages = {...})` only if components should share the same scan roots. List all scan roots, including the package of the module’s main class if needed.

### 7.9.0

Review the [7.9.0 upgrade checks](../release-notes/7.9.0#checks-before-upgrading) before stopping the server, replacing the JAR and restarting. Modules that require 7.9.0 should set `api-version: 790`. External plugins should document their minimum framework version separately.

- Two `@Bean` methods with the same primary name now stop the module from starting or make `UltiToolsAPI.connect(this)` throw `ULTI-2004`. Remove or [rename the duplicates](../release-notes/7.9.0#duplicate-bean-names) and update lookups by name.
- If a build script or your code removes the dots from a version to get an API level, change it before you upgrade to 7.10.0, whose [level is `71000`](../release-notes/7.9.0#module-api-levels-from-7-10-0). A check such as `UltiTools.getPluginVersion() >= 800` is true on 7.10.0, so compare with `80000` to require 8.0.0. Keep the current `api-version` while the module supports an earlier release.
- Use the module’s identifier in scripts that run `/upm uninstall`, and update scripts that search the stop log for `could not be parsed`. The [new texts](../release-notes/7.9.0#scripts-and-code-that-depend-on-changed-behaviour) are in the release notes.
- `EmailService#getLastError()` no longer contains full addresses. Use the address you passed to the send method.
- If you call `UsageLockValidator` directly, build a new `CommandContext` for each call and release the lock with that context or one derived from it.
- If an earlier version wrote `char` or `Character` fields to a `latin1` table on MySQL, back up the table and [correct the stored values](../release-notes/7.9.0#characters-stored-in-latin1-tables-on-mysql). Upgrading does not repair them.
- Register [sensitive commands](./panel-integration#sensitive-commands) while your module or plugin is enabling. A linked server now stores console lines on its own disk, and start-up lines keep the arguments of commands that are registered later.

### 7.10.0

Review the [7.10.0 upgrade checks](../release-notes/7.10.0#checks-before-upgrading) before stopping the server, replacing the JAR and restarting. Modules that require 7.10.0 should set `api-version: 71000`, not `710` or `7100`. External plugins should document their minimum framework version separately.

- If the server uses MySQL, or its log contains `Data store downgraded` (`数据存储降级` if the console language is Chinese), check the storage settings first. UltiTools [no longer starts](../release-notes/7.10.0#a-data-store-that-cannot-be-used) if it cannot use the store named by `datasource.type`; before, it switched to JSON. An external plugin then gets `NoClassDefFoundError` on its first use of `UltiToolsAPI`.
- Check the `permissions:` section of your module's `plugin.yml`. It was ignored before and [now takes effect](../release-notes/7.10.0#permissions-in-a-module-s-plugin-yml): `default: true` gives a node to every player, and `default: false` withholds it from operators.
- If two command classes of one module or plugin declare the same root command, merge them or rename one root. The class registered second is now [refused with `ULTI-4017`](../release-notes/7.10.0#commands-that-share-a-name). Also rename a literal `[name]` in a command format that has a `<name>` parameter.
- If a configuration class declares `loadWarnings()` or a command executor declares `refuseWhileOff(CommandContext)`, rename your method and recompile. With the [same parameters and return type](../release-notes/7.10.0#method-names-that-the-framework-now-uses) as the new framework method, the class does not load.
- Before you upgrade, look in the log for warnings about enum values in configuration files. A value in another letter case, such as `both` for `BOTH`, [now takes effect](../release-notes/7.10.0#configuration-values-that-were-ignored-before). In a map with enum keys, delete one of two keys that differ only in case.
- If your code reads the arguments of a sensitive command from the server log, read them in the command itself. The log [now shows `***`](../release-notes/7.10.0#secret-commands-in-the-server-log).
- Add a `default` branch to each `switch` over `Arg`. If a recompiled form uses `TextInput.MAX_LENGTH`, which rises from 256 to 8192, pass your own number when your storage holds less or the form has several text inputs.
- Update code that compares the exact class or whole message of a `DataAccessException`, treats a partial `/ul reload` as a failure or checks exact message texts. The [changed texts and types](../release-notes/7.10.0#scripts-and-code-that-depend-on-changed-behaviour) are in the release notes.

### 7.10.1

To upgrade from 7.10.0, check the items below, stop the server, replace the framework JAR and restart. Modules keep their current `api-version`, and external plugins keep the same dependency declaration and connection call. This list is a selection; the [7.10.1 release notes](../release-notes/7.10.1#what-you-may-need-to-change) name everything that can need a change.

- Check that `plugins/UltiTools/config.yml` is valid. UltiTools [no longer starts](../essentials/data-storage#unreadable-config) if the file exists but its settings cannot be read. Edit the file on the server, because the panel can [no longer write it](./panel-integration#remote-file-api-boundary).
- If UltiTools sends email over SSL or STARTTLS, set `email.smtp.host` to a DNS name that the mail server's certificate covers.
- Check computed numbers with `Double.isFinite` before you store them. NaN and infinities are [refused on every storage type](../essentials/data-storage#non-finite-numbers).
- Update code and tests that read the message of a [failed SQL statement](./exception-handling#failed-sql-statements). Check `getErrorCode()` of the first `SQLException` in the `getCause()` chain. The numbers differ between SQLite and MySQL.
- Give each external call in a `@UsageLimit` command body a time limit. The [lock now stays held](../essentials/cmd-executor#cooldown-and-execution-lock) after the player quits, until the body is done.
- Update scripts that match the replies of [`/upm uninstall` and `/upm update`](./module-versioning#upm-names) or the log text of [`ULTI-6011` and `ULTI-6017`](./module-versioning#other-linkage-errors).
- If a tab-completion provider joins the pieces of a quoted argument in the `String[]` array, [remove that code](../essentials/cmd-executor#values-that-contain-spaces).

### 7.11.0

Review the [7.11.0 upgrade checks](../release-notes/7.11.0#checks-before-upgrading) before stopping the server, replacing the JAR and restarting. Modules that require 7.11.0 should set `api-version: 71100`. External plugins should document their minimum framework version separately.

- On a server linked to UltiCloud, check the switches under `ultipanel.capabilities`. `file-write`, `commands` and `monitoring` now [cover more requests](./panel-integration#capabilities-7-11). Banning players and changing worlds have their own switches, which are off by default.
- Check the names of your panel responders. The framework now owns [28 more names](../release-notes/7.11.0#reserved-panel-message-names) and refuses a responder under one of them with `ULTI-7003`.
- Add a `default` branch to each `switch` expression over the enum `Capability` and recompile. It has [two new constants](./panel-integration#capabilities-7-11), and an old build without a `default` throws `MatchException` when it meets one of them.
- If you give something back while a module or plugin unloads, prefer `PlayerData#change`, which [now works there](./player-cache#player-data-unload). `DataOperator#modify` can now run before earlier changes of the player are stored.
- If more than 40 modules and plugins on one server answer panel requests, check the [limit on capability names](./panel-integration#capability-name-limit). It leaves room for fewer of them than before.

### 7.12.0

Review the [7.12.0 upgrade checks](../release-notes/7.12.0#checks-before-upgrading) before stopping the server, replacing the JAR and restarting. Modules that require 7.12.0 should set `api-version: 71200`. External plugins should document their minimum framework version separately.

- On a server linked to UltiCloud, check the switches under `ultipanel.capabilities`. `file-read`, which is on by default, now [covers downloads](./panel-integration#file-transfer), and `file-write` covers uploads. The [scheduled tasks](./server-schedule) of the server have their own switch, which is off by default.
- Check the names of your panel responders. The framework now owns [20 more names](../release-notes/7.12.0#reserved-panel-message-names) and refuses a responder under one of them with `ULTI-7003`.
- Add a `default` branch to each `switch` expression over the enum `Capability` and recompile. It has [one more constant](./panel-integration#capabilities-7-12), `SCHEDULE`.
- If a script or a panel page reads the output of a [sensitive command](./panel-integration#sensitive-command-output), change it. The output now shows `***` for each argument it repeats.
- If your code compares the message `ul.help` exactly, or a message override replaces it, add the two lines for [`/ul schedule`](./server-schedule#commands).
- If a `plugin.yml` repeats large YAML anchors, write the values once. A module whose descriptor holds [more than 100,000 values](../release-notes/7.12.0#plugin-descriptors) when written out is refused.
- If more than 34 modules and plugins on one server answer panel requests, check the [limit on capability names](./panel-integration#capability-name-limit). It leaves room for fewer of them than before.

### 7.12.1

To upgrade from 7.12.0, stop the server, replace the framework JAR and restart. Modules keep their current `api-version`, and external plugins keep the same dependency declaration and connection call. The [7.12.1 release notes](../release-notes/7.12.1#what-you-may-need-to-change) name everything that can need a change.

- If a new version of your module converts stored values, stop the server for the update. During a [replacement at runtime](./player-cache#player-data-replacement) the old copy saves its last values after the new copy has started. This applies to every storage type.
- Do not wait for another `PlayerData` change, or for the server thread, in [`onUpdate` or `onCreate`](./player-cache#player-data-change) of an entity.
- If a validator of yours counts calls or holds a resource, note that `onRefused` also runs when an `executeCommand` override [throws before it calls `super.executeCommand`](../essentials/cmd-executor#cooldown-and-execution-lock).
- If a log filter matches warnings that UltiTools logs before the server starts, update it. These lines now have the [format of the server log](../release-notes/7.12.1#module-loading).

### 7.12.2

To upgrade from 7.12.1, stop the server, replace the framework JAR and restart. Modules keep their current `api-version`, and external plugins keep the same dependency declaration and connection call. The [7.12.2 release notes](../release-notes/7.12.2#what-you-may-need-to-change) name everything that can need a change.

- If you override `executeCommand` and return without calling `super.executeCommand`, a mapping with `@CmdCD` and `@RunAsync` or `@AsyncCommand` now [leaves one cooldown](../essentials/cmd-executor#cooldown-and-execution-lock). Use a `CommandValidator` or throw an exception instead.
- If you extend, wrap or directly call `CooldownValidator`, call or pass on [`onRefused`](../essentials/cmd-executor#cooldown-and-execution-lock) for each call that must leave no cooldown.
- If a command saves settings, show `ConfigWriteRefusedException#getReason()` to the sender. A write that would delete [an entry that could not be read](../essentials/config-file#unread-entries) is now refused.
- If a listener for `InventoryClickEvent` uses `ignoreCancelled = true`, it no longer receives [empty clicks outside a chest screen](./ui-service#icons-and-clicks) of the framework.
- If your module version has a `+`, raise the version number itself for a build that must replace a running one. The text after the `+` is [no longer compared](./module-versioning#differences-from-the-framework-s-version).

### 7.13.0

Review the [7.13.0 upgrade checks](../release-notes/7.13.0#checks-before-upgrading) before stopping the server, replacing the JAR and restarting. Modules that require 7.13.0 should set `api-version: 71300`. External plugins should document their minimum framework version separately. Existing code keeps working, except for some code that switches over `Text`; see the last point. The first point applies to every server, the others only when you use the new features.

- If a script reads the output of `/ul list`, take only [the lines of the loaded modules](./startup-phases#did-not-start). The command now also shows external plugins and what did not start.
- Before a command throws a [`Refusal`](../essentials/cmd-executor#refusals), check its validators. They receive [`onRefused`](../essentials/cmd-executor#validation-cooldown-and-execution-locks) after the method has run, instead of `onComplete`.
- When you change a numeric setting to `Duration`, declare the old unit with [`bareNumber`](../essentials/config-file#bare-numbers). Otherwise the setting ignores the numbers in existing files and runs on its default.
- If you want `@ExceptionCatch` to catch a `Refusal`, [name the class](./exception-handling#refusals) in `value`, beside `Exception.class`.
- Before you change a `String` setting to `ConfigText`, check [what differs](../essentials/config-file#config-texts): existing color codes, tags and `{name}` take effect, an empty key is an empty text instead of `null`, the panel does not show a text with a line break, and `@Size`, `@Pattern` and `@NotEmpty` on it are refused at load.
- If your code has a `switch` over `Text` without a `default` branch, add one and rebuild. `ConfigText` is a new kind of `Text`: the code no longer compiles without it, and a `switch` that is already compiled throws `MatchException` when it receives one.

### 7.13.1

If UltiTools sends email over SSL or STARTTLS and the mail server uses a certificate that Java does not trust, such as a self-signed one, import the certificate into Java's trust store before you upgrade, or start the server with `-Djavax.net.ssl.trustStore`. The store that you name there replaces Java's own, so start from a copy of Java's `cacerts`. See the [7.13.1 release notes](../release-notes/7.13.1#what-you-may-need-to-change), which name everything that can need a change. Then stop the server, replace the framework JAR and restart. Modules keep their current `api-version`, and external plugins keep the same dependency declaration and connection call.

- If your code uses `HttpDownloadUtils` with a server whose certificate Java does not trust, open that connection in your own code with its own certificate settings.
- If your code writes to the inventory of a framework chest screen directly, use `GridSession.update` or the bound `SlotContainer`. The framework now [restores changed slots](./ui-service#redrawing).
- If the log warns that a command format uses a parameter name more than once, [give each placeholder its own name](../essentials/cmd-executor#rejected-formats).
- If your code waits for PlaceholderAPI's `ExpansionsLoadedEvent` after UltiTools downloads an expansion, listen to [`ExpansionRegisterEvent`](./scheduled-tasks#framework-scheduled-work) instead.

### 7.14.0

Nothing has to be changed for this upgrade. Stop the server, replace the framework JAR and restart. Modules keep their current `api-version`, and external plugins keep their dependency declaration and connection call.

- Server owners: [data snapshots](../essentials/data-storage#data-snapshots) are on by default and use about 5 times the size of the SQLite and JSON data. Check the free disk space before the upgrade. The first start copies existing data before it is opened, and can take longer.
- If your code uses the table name `ultitools_player_toggles`, choose another one. The framework creates this table when a [player toggle](./player-toggles) is registered.
- If you replace a PlaceholderAPI expansion with [`@Placeholder`](./placeholders), remove the old expansion in the same release.
- While another module or plugin [holds a player's inventory](./player-holds), `UiService.deliver` and returning containers report the items as undelivered. Code that already handles `Delivery.undelivered()` needs no change.
- Before a downgrade below 7.14.0, end all games that use `PlayerHolds` and stop the server normally. See [Downgrades](./player-holds#downgrades).

### 7.14.1

SQLite and MySQL now read the stored values of column fields renamed with `@SerializedName`. Upgrading cannot recover overwritten values.

Check quit listeners that save or pay out, refresh directory configuration lists after reload and catch `DataAccessException` on SQL conversion failures. Modules that require these fixes declare at least `api-version: 71401`. See the [7.14.1 release notes](../release-notes/7.14.1).

### 7.15.0

From 7.15.0, when recompiling a module or external plugin, replace three-component [`ChoiceOption`](./ui-service#dialog-appearance) patterns with accessors or add `tone`, `icon` and `detail` after `tooltip`. The original constructor still works.

When the entity and `@ConfigEntity` specify the same path, its last component has no dot and it is absent from disk and staged resources, the framework treats it as an empty directory. To generate a [single configuration file](../essentials/config-file), use a name like `settings.yml` or supply the original file before registration. Existing files need no rename.

Upgrading can add an optional pack prompt when players join. If a plugin kicks players on refusal or download failure without checking the pack ID, set [dialog panels](./ui-service#dialog-panel) to `"off"` before upgrading or include the assets in the server pack and select `merged`.

UltiTools uses the defaults on upgrade without adding `dialog-panel` to an existing `plugins/UltiTools/config.yml`. Add this top-level section yourself to disable panels or change the download URL. For a mirror, set `mode` to `auto` and set `url` in the same section to the panel pack URL. Run `/ul reload` after editing the file while the server is running. To disable panels before upgrading, stop the server, add the following settings and then replace the framework JAR.

```yaml
dialog-panel:
  mode: "off"
```

Modules that rely on these behaviors should declare at least `api-version: 71500`. External plugins should document their minimum UltiTools version separately. See the [7.15.0 release notes](../release-notes/7.15.0).

### 7.15.1

The game server serves dialog packs on the game port by default. See the [7.15.1 release notes](../release-notes/7.15.1) to restore the previous download settings.

### 7.15.2

New dialogs and pages requested after a [resource pack offer](./ui-service#pack-reply) may open later. This includes login forms. Modules that rely on these fixes should declare at least `api-version: 71502`. See the [7.15.2 release notes](../release-notes/7.15.2) for the wait time and logging changes.

### 7.16.0 {#upgrade-716}

Modules relying on this behavior need `api-version: 71600` or higher. For a connected plugin, document UltiTools 7.16.0 as a minimum separately. Paper’s `api-version` cannot enforce it.

- If any single string exceeds 65,535 bytes in modified UTF-8, the framework logs a warning and does not send the dialog. Split long text into separate strings. A standalone dialog closes with `UNSUPPORTED`. A failed `UiPage` redraw closes with `INTERRUPTED`. Shorten labels and initial values as well.
- Check `options().isEmpty()` before reading the first value of a choice supplied by another caller. Custom renderers receive index `-1` for the empty list’s exit button.
- Check [confirmation results](./ui-service#notice-and-confirm) with `isCompleted()` before calling `value()`. Escape can close a dangerous confirmation without answering. Use `cancelFirst(false)` to keep Yes first and check the tone when styling buttons.
- Add a `default` branch to switches over `UiIntent<?>`. A switch listing only the old types fails to recompile. Existing bytecode may throw `MatchException` on `Confirm.Mapped`.
- Update [test keys](./testing) and expected page breaks. Existing two-argument `onAsync` handlers still work. Omit `initial(...)` when adding `sensitive()`.
- Update [panel mirrors and merged packs](./layout-settings) before players reconnect.

## Rebuild and check the artifact {#rebuild-and-check}

1. Rebuild from the migrated sources with the build dependencies above. If you raise the module's `api-version`, raise the module's own MAJOR version under the [module versioning rules](./module-versioning#choosing-the-number).
2. Open the built JAR. Check its root `plugin.yml` for the intended `main`, module `version` and integer `api-version`. Check that newly bundled catalogues are under `messages/<locale>.yml` and that required private libraries are packaged without bundling the framework or Paper APIs.
3. Use [Checking an artifact](./module-versioning#checking-an-artifact) to compare bytecode references against the UltiTools version you claim to support, not simply the one you compiled against. The manual tool is not the removed loader audit and does not prove runtime compatibility.
4. On a test server matching the new baseline, exercise commands with both player and console senders where applicable, localized output, screens and confirmations, scheduled tasks and reads of representative saved data. Check the start-up log as well as the features: admission is not proof that every call site works. As of v7.13.0, [`/ul list`](./startup-phases#did-not-start) shows what did not start.

## Apply and recover on the server {#apply-and-recover}

1. After the last confirming 6.x start, stop the server. Replace old module JARs with the rebuilt versions in `plugins/UltiTools/plugins/`, keeping only the intended copy of each. Replace the framework JAR and start the server on the new Paper and Java baseline. A JAR change requires a full restart; `/ul reload` only reloads configuration and applicable message overrides.
2. As of v7.0.0, `/upm install`, `/upm update` and `/upm uninstall` queue changes for the next start. Review them with `/upm pending`, and undo an eligible request with `/upm revoke <module>` before restarting. An uninstall no longer stops the running module immediately. If a module adds custom enchantments, contributes tags or bundles data packs, [declare them in a bootstrap hook](./startup-phases#bootstrap-content) rather than in `registerSelf()`. Back up worlds before removing a module that provided this content and review the uninstall warnings.
3. Let start-up finish. As of v7.0.0, queued file changes are applied during bootstrap; installs and updates are only confirmed when the expected JAR and version load during enable. A failed or interrupted start can cause the framework to remove the unconfirmed install or restore the previous JAR for an unconfirmed update. Read the start-up log and `/upm pending` before retrying; entries requiring operator action are not revocable. See [Application and recovery at start-up](./module-versioning#application-and-recovery-at-start-up).
4. Module JAR recovery does not rewind data. A downgrade in place to 6.x is unsupported; if you need to return to 6.x, restore the matching pre-upgrade backup instead of reusing files written by 7.0.

[module admission]: https://github.com/UltiKits/UltiTools-Reborn/blob/main/COMPATIBILITY.md#module-api-floor-700-and-plain-module-loading-as-of-700
