# Old and New APIs

Use this page when code moved from 6.x to 7.x does not compile. For things that compile but behave differently, see [Migrating from UltiTools 6.x](./upgrading-to-7).

The page goes by topic. If you only know a class name, you can also search the [migration table](./upgrading-to-7#migration-table).

## Text and languages {#text}

| 6.x | 7.x |
|---|---|
| `i18n("original sentence")` | Inject `Messages` and call `messages.send(sender, messages.key("a.b"), args…)`. |
| `String.format(i18n(k), x)` | Use a named tag such as `<name>` in the template and pass `Arg.string("name", x)`, or `Arg.number` for a number. |
| `getLanguageCode()` | Inject `LocaleResolver` and call `fallback()` for the server's fallback `Locale`. Use `Messages` directly for per-recipient text. |
| `supported()`, `@I18n`, `@UltiToolsModule(i18n = …)` | Remove the override or declaration and ship `messages/<locale>.yml`. |
| `lang/<code>.json`, `.yml` or `.yaml` | Ship `messages/<code>.yml` and replace sentence keys with dotted keys. |
| `MessageUtils.sendMessage(...)` | Use `Messages.send(...)`; use `Text.literal(component)` for an existing Adventure component. |
| `@ConfigEntry(comment = "{k}")` | Define `k` in the module's `messages/<locale>.yml`. If the wording changed, list the old 6.x text in `@ConfigEntry(previousComments = …)` so the framework can replace the old comment. |

## Commands {#commands}

| 6.x | 7.x |
|---|---|
| Bukkit `TabExecutor`, `onCommand`, `onTabComplete`; `matchMethod`, `parseParameters`, `validateParameterCount`, `parseParameterValue` | Typed mappings on `BaseCommandExecutor`; no replacement string matcher. |
| `AbstractCommand`, `AbstractTabExecutor`, `AbstractPlayerCommandExecutor`, `AbstractConsoleCommandExecutor` | `BaseCommandExecutor` with `@CmdTarget`, or `BrigadierCommand`. |
| `suggest(Player, Command, String[])`, `suggest(CommandSender, Command, String[])` | `suggest(CommandSender, String, String[])`. |
| `CommandContext.getCommand()` and builder `command(...)` | `getCommandName()` and `commandName(String)`; `getParsedParams()` returns `Map<String, Object>`, and `getParam` and `getParamValue` return `Object`. |
| `CommandManager.register` taking `Class<? extends CommandExecutor>`; `registerCoreCommand(CommandExecutor)` | `Class<? extends BaseCommandExecutor>`; `registerCoreCommand(BaseCommandExecutor)`. |
| `unregister(String)`; `getPluginByCommand(Command)` | Release commands with the owning module or external plugin; `getPluginByLabel(String)` queries module ownership by primary, alias or namespaced spelling. |
| `CommandTabCompletionDispatch`; `TabCompletionManager.suggest(Player, Command, String[])`, `createContext(Player, Command, String[])`, `suggestFirstArgs` | Brigadier supplies literals; use context-based provider calls. `TabCompletionContext.getCommand()` becomes `getCommandName()`. No candidates means an empty result, including for console or RCON. |
| `WorldParser`, `GameModeParser`, `LocationParser`, `EnchantmentParser`, implicit built-in registry entries | Native argument mappings; register a custom `TypeParser` explicitly only for otherwise unmapped types. From 7.10.0, a parser declared as a `@Component` needs no registration, and enum types need no parser. |

`handleHelp`, `getHelpCommand`, `executeCommand` and `buildMethodParams` of `BaseCommandExecutor` are still there.

## Items {#items}

`ItemStackBuilder` becomes `ItemSpec`, and `itemRenderer.render(spec, player)` makes the item. In the table, `builder` is an `ItemSpec.Builder`, `stack` is the finished `ItemStack`, and `key2` and `key3` are message keys:

| 6.x | 7.x |
|---|---|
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

### XVersionUtils {#xversionutils}

`color` in the table is the `Colors` enum, which is still there:

| 6.x | 7.x |
|---|---|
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

For a glow made with a hidden enchantment, use `ItemSpec.builder(Material.PAPER).glint(true).build()`.

## Screens {#gui}

The constructor of `DeclarativeGui` is now `(UiService, Scheduler, Player, String id, Text title, int rows)`, with 1 to 6 rows. Call `open()` on the player's thread.

| 6.x | 7.x |
|---|---|
| `BaseConfirmationPage`, `Confirm.gui(...)`, `InventoryConfirm` | [`Confirm`](./ui-service#notice-and-confirm), shown with `UiService#show` |
| `Buttons`, `ViewType` | No replacement. Use `TextButton` for a button with text |
| `getPlayer()` | `viewer()` |
| Constructors with `InventoryType` | No replacement. Only chests with 1 to 6 rows |
| `onGuiOpen`, `onGuiClick` | Put content into `build()` and clicks on the widgets |
| `onClose`, the old `onGuiClose` | `onGuiClose(UiResult<Ack>)` |
| `IconWrapper`, `RenderNodeDiffer`, `DiffResult`, `DependenceManagers#initInventoryAPI` | Delete them |
| `ItemDisplay#builder(ItemStack)`, `getDisplayName()`, `getLore()`, `getItemStack()` | Use `builder(ItemSpec)`; `getIcon()` returns an `ItemSpec`. |
| `TextButton#getText()`, `#getLore()`, `#getClickHandler()` | The return types are now `Text`, `List<Text>` and `GridAction`. |
| `RenderNode(SlotKey, int, Icon)`, `getIcon`/`setIcon`, `getClickHandler`/`setClickHandler` | Use `GridItem`, `SlotBinding` and `GridAction`. |
| `GuiRenderer(Gui, Player, ...)`, `getGui()`, `handleClick(...)` | Use `GuiRenderer(Text, int, GuiScheduler, Consumer<Grid>)`; the UI backend dispatches clicks. |
| `GuiScheduler()`, `GuiScheduler(Plugin)`, `GuiScheduler(Plugin, long)` | Use `GuiScheduler(Scheduler, Player)`. |
| `StatefulDeclarativeGui(Player, String, String, int)` | The constructor matches `DeclarativeGui`: `(UiService, Scheduler, Player, String, Text, int)`. |

### Chat callbacks {#chat-callback}

`ChatCallbackManager` is gone. Use Adventure's `ClickEvent.callback`, as in [chat confirmation](./ui-service#chat-confirmation). Three things are different:

- A callback stops working after about 12 hours. Before, it never expired.
- After clicking “Confirm” a player can still click “Cancel”, and both run. If only one may run, keep track of it yourself.
- Old buttons still work after the module is unloaded, and run code of the unloaded module. Set a flag in `onUnregister()` and check it in the callback.

## Notifications {#notifications}

| 6.x | 7.x |
|---|---|
| `String` message, title, subtitle and action-bar arguments | `com.ultikits.ultitools.text.Text` |
| Boss-bar `int` seconds | A positive `java.time.Duration`; the default stays 25 seconds |
| `org.bukkit.Sound` | Adventure `net.kyori.adventure.sound.Sound`, played with the caller's source, volume and pitch |
| Title fade-in, stay and fade-out as `int` ticks | Adventure `Title.Times`; the defaults stay 500 ms, 2.5 s and 1 s |
| `boolean` return values | `void`; a `null` required argument throws `NullPointerException` naming the parameter, a zero or negative duration throws `IllegalArgumentException` |
| Two overloads taking a caller-owned Bukkit `BossBar` | One full overload taking Adventure `BossBar.Color` and `BossBar.Overlay` |
| `new InMemoryNotificationService()` | `new InMemoryNotificationService(Messages, Scheduler)`, or preferably inject `NotificationService` |
| Bean names `inMemoryNotificationService` and the interface's class-name string | Look up by type: `@Autowired NotificationService` or `getBean(NotificationService.class)` |

## Other members {#members}

| 6.x | 7.x |
|---|---|
| `CommandContext#withParsedParams(Map<String, String[]>)` | The parameter is `Map<String, Object>`; `getParsedParams()`, `getParam()` and `getParamValue()` return typed values too. |
| `TabCompletionContext.of(CommandSender, Command, String[])`, `of(Player, Command, String[])`, `getCommand()` | Use `of(CommandSender, String, String[])` and `getCommandName()`. |
| `UltiTools#getServerJar()`, the public `UltiTools()` constructor | Both are removed; Paper constructs the framework instance. To locate the server JAR, read the `ProtectionDomain` of `Bukkit.class`. |
| `UltiToolsPlugin#getContext()` | `getBeanRegistry()`. The old method is deprecated and will be removed |
| Class name filters on `SecurityPolicy` and `ClassLoaderUtils` | Delete them. There is no replacement |
