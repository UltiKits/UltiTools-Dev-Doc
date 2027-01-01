# 旧新 API 对照

从 6.x 搬到 7.x，编译报错时在本页查替代写法。没有报错但行为变了的地方，见 [UltiTools 6.x 迁移](./upgrading-to-7)。

本页按主题分。只知道类名时，也可以在[迁移对照表](./upgrading-to-7#migration-table)里搜索。

## 文本与语言 {#text}

| 6.x | 7.x |
|---|---|
| `i18n("original sentence")` | 注入 `Messages`，调用 `messages.send(sender, messages.key("a.b"), args…)`。 |
| `String.format(i18n(k), x)` | 在消息模板中写 `<name>` 等命名标签，传入 `Arg.string("name", x)`；数值用 `Arg.number`。 |
| `getLanguageCode()` | 需要服务器后备语言时注入 `LocaleResolver` 并调用 `fallback()`；给收件人发消息时直接用 `Messages`。 |
| `supported()`、`@I18n`、`@UltiToolsModule(i18n = …)` | 移除覆盖或声明，随模块打包 `messages/<语言>.yml`。 |
| `lang/<语言>.json`、`.yml`、`.yaml` | 随包提供 `messages/<语言>.yml`，用点分键替代句子键。 |
| `MessageUtils.sendMessage(...)` | 改用 `Messages.send(...)`；已有的 Adventure 组件用 `Text.literal(component)`。 |
| `@ConfigEntry(comment = "{k}")` | 在模块的 `messages/<语言>.yml` 中定义 `k`。若措辞有变，把 6.x 的旧文字列入 `@ConfigEntry(previousComments = …)`，框架才能识别并替换旧注释。 |

## 命令 {#commands}

| 6.x | 7.x |
|---|---|
| Bukkit `TabExecutor`、`onCommand`、`onTabComplete`；`matchMethod`、`parseParameters`、`validateParameterCount`、`parseParameterValue` | 使用 `BaseCommandExecutor` 的类型化映射；没有替代的字符串匹配器。 |
| `AbstractCommand`、`AbstractTabExecutor`、`AbstractPlayerCommandExecutor`、`AbstractConsoleCommandExecutor` | 使用带 `@CmdTarget` 的 `BaseCommandExecutor` 或 `BrigadierCommand`。 |
| `suggest(Player, Command, String[])`、`suggest(CommandSender, Command, String[])` | `suggest(CommandSender, String, String[])`。 |
| `CommandContext.getCommand()` 及构建器的 `command(...)` | `getCommandName()` 与 `commandName(String)`；`getParsedParams()` 返回 `Map<String, Object>`，`getParam` 与 `getParamValue` 返回 `Object`。 |
| 接收 `Class<? extends CommandExecutor>` 的 `CommandManager.register`；`registerCoreCommand(CommandExecutor)` | `Class<? extends BaseCommandExecutor>`；`registerCoreCommand(BaseCommandExecutor)`。 |
| `unregister(String)`；`getPluginByCommand(Command)` | 随模块或外部插件注销命令；`getPluginByLabel(String)` 通过主标签、别名或带命名空间的标签查询所属模块。 |
| `CommandTabCompletionDispatch`；`TabCompletionManager.suggest(Player, Command, String[])`、`createContext(Player, Command, String[])`、`suggestFirstArgs` | Brigadier 补全字面量；使用基于上下文的提供者入口。`TabCompletionContext.getCommand()` 改为 `getCommandName()`。无候选即返回空结果，控制台与 RCON 也一样。 |
| `WorldParser`、`GameModeParser`、`LocationParser`、`EnchantmentParser` 与隐式内置注册项 | 原生参数映射；只对未映射的类型显式注册自定义 `TypeParser`。从 7.10.0 起，写成 `@Component` 的解析器无需注册，枚举类型无需解析器。 |

`BaseCommandExecutor` 里的 `handleHelp`、`getHelpCommand`、`executeCommand` 和 `buildMethodParams` 都还在。

## 物品 {#items}

`ItemStackBuilder` 换成 `ItemSpec`，再用 `itemRenderer.render(spec, player)` 得到物品。下表里 `builder` 是 `ItemSpec.Builder`，`stack` 是得到的 `ItemStack`，`key2`、`key3` 是消息的键：

| 6.x | 7.x |
|---|---|
| `.amount(n)` | `builder.amount(n)`；超出 1 到 99 时抛出 `IllegalArgumentException`，不再截断 |
| `.lore(...)` / `.addLore(...)` | `builder.lore(List.of(Text.of(key2), Text.of(key3)))` 替换全部说明行；`builder.addLore(key2)` 追加一行；固定组件用 `Text.literal(component)` |
| `.glow()` | `builder.glint(true)`；不添加附魔 |
| `.enchant(e, lvl)` | `builder.data(DataComponentTypes.ENCHANTMENTS, ItemEnchantments.itemEnchantments().add(e, lvl).build())` |
| `.removeEnchant(e)` | 渲染后调用 `stack.removeEnchantment(e)`；要移除整组附魔，用 `builder.remove(DataComponentTypes.ENCHANTMENTS)` |
| `.hideAttributes()` | `builder.hiddenInTooltip(Set.of(DataComponentTypes.ATTRIBUTE_MODIFIERS))` |
| `.flags(flags)` | 渲染后调用 `stack.editMeta(meta -> meta.addItemFlags(flags))` |
| `.hideAll()` | `stack.editMeta(meta -> meta.addItemFlags(ItemFlag.values()))`；与 6.x 一样，名字和说明行仍然显示。`builder.tooltipHidden(true)` 会隐藏整个提示框，包括名字和说明行 |
| `.unbreakable()` | `builder.data(DataComponentTypes.UNBREAKABLE)` |
| `.customModelData(n)` | `builder.data(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addFloat(n).build())` |
| `.leatherColor(c)` | `builder.data(DataComponentTypes.DYED_COLOR, DyedItemColor.dyedItemColor(c))` |
| `.leatherColor(r, g, b)` | `builder.data(DataComponentTypes.DYED_COLOR, DyedItemColor.dyedItemColor(Color.fromRGB(r, g, b)))` |
| `.skullOwner(player)` | `builder.data(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile(player.getPlayerProfile()))` |
| `.skullOwner(name)` | `builder.data(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile().name(name).build())` |
| `.skullOwner(uuid)` | `builder.data(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile().uuid(uuid).build())` |
| `.meta(consumer)` / `.item(consumer)` | 渲染后调用 `stack.editMeta(consumer)` / `consumer.accept(stack)` |
| `ItemStackBuilder.of(existingStack)` | `existingStack.clone()`，再调用 Paper 的 `setData` 和 `unsetData` |
| `.build()` / `.buildClone()` | `itemRenderer.render(spec, player)` 每次调用都创建新物品栈；复制已有物品栈用 `stack.clone()` |
| `ItemStackBuilder.of(String)` | `Material m = Material.matchMaterial(name);`，再 `m != null && m.isItem() && !m.isAir() ? ItemSpec.builder(m) : null`。已确认小写带命名空间的 key 也可用 `Registry.ITEM.get(Key.key(name))`，但非法 key 会抛 `InvalidKeyException` |

### XVersionUtils {#xversionutils}

表里的 `color` 是仍然保留的 `Colors` 枚举：

| 6.x | 7.x |
|---|---|
| `getColoredPlaneGlass(Colors color)` | `new ItemStack(color.getGlassPaneMaterial())`；固定颜色可直接使用如 `Material.CYAN_STAINED_GLASS_PANE` |
| `getColoredWool(Colors color)` | `new ItemStack(Material.valueOf(color.name() + "_WOOL"))` |
| `getSign()` | `new ItemStack(Material.OAK_SIGN)` |
| `getEndEye()` | `new ItemStack(Material.ENDER_EYE)` |
| `getEmailMaterial(boolean isRead)` | `new ItemStack(isRead ? Material.FILLED_MAP : Material.PAPER)` |
| `getHead(OfflinePlayer player)` | `new ItemStack(player.isOp() ? Material.DRAGON_HEAD : Material.PLAYER_HEAD)`；旧辅助方法仅选择头颅类型，不设置玩家皮肤 |
| `getGrassBlock()` | `new ItemStack(Material.GRASS_BLOCK)` |
| `registerNewObjective(Scoreboard scoreboard, String name, String criteria, String displayName)` | 没有直接等价物：先调用 `scoreboard.getObjective(name)`，存在就返回；不存在时调用 `scoreboard.registerNewObjective(name, Criteria.DUMMY, displayName)`。旧辅助方法忽略 `criteria`，始终创建 dummy 类型的计分项 |
| `getSound(Sounds sound)` | 使用 `Sound.ENTITY_ENDERMAN_TELEPORT` 或其他对应的原生音效常量；调用方也要替换已删除的 `Sounds` 类型 |
| `getBed(Colors bedColor)` | `new ItemStack(Material.valueOf(bedColor.name() + "_BED"))` |
| `getItemDurability(ItemStack itemStack)` | 没有直接等价物：若 `itemStack.getItemMeta()` 是 `org.bukkit.inventory.meta.Damageable`，返回 `itemStack.getType().getMaxDurability() - damageable.getDamage()`，否则返回 `0`。单独的 `getDamage()` 是已损耗值，不是剩余耐久 |
| `getItemInHand(Player player, boolean isMainHand)` | `isMainHand ? player.getInventory().getItemInMainHand() : player.getInventory().getItemInOffHand()` |
| `sendActionBar(Player player, String message)` | 纯文本使用 `player.sendActionBar(Component.text(message))` |
| `sendPlayerList(Player player, String header, String footer)` | `player.setPlayerListHeaderFooter(header, footer)` 保留字符串调用；Adventure 纯文本可用 `player.sendPlayerListHeaderAndFooter(Component.text(header), Component.text(footer))` |
| `getBlockFace(Block placedBlock)` | 没有直接等价物：读取 `placedBlock.getBlockData()`；若它是 `org.bukkit.block.data.Directional`，返回 `directional.getFacing()`，否则返回 `org.bukkit.block.BlockFace.NORTH` |

隐藏附魔做出来的发光效果，改用 `ItemSpec.builder(Material.PAPER).glint(true).build()`。

## 界面 {#gui}

`DeclarativeGui` 的构造参数现在是 `(UiService, Scheduler, Player, String id, Text title, int rows)`，行数是 1 到 6。`open()` 要在玩家所在的线程调用。

| 6.x | 7.x |
|---|---|
| `BaseConfirmationPage`、`Confirm.gui(...)`、`InventoryConfirm` | [`Confirm`](./ui-service#notice-and-confirm)，用 `UiService#show` 显示 |
| `Buttons`、`ViewType` | 没有替代。带文字的按钮用 `TextButton` |
| `getPlayer()` | `viewer()` |
| `InventoryType` 构造函数 | 没有替代，只支持 1 到 6 行的箱子 |
| `onGuiOpen`、`onGuiClick` | 内容写在 `build()` 里，点击绑在组件上 |
| `onClose`、旧的 `onGuiClose` | `onGuiClose(UiResult<Ack>)` |
| `IconWrapper`、`RenderNodeDiffer`、`DiffResult`、`DependenceManagers#initInventoryAPI` | 直接删除 |
| `ItemDisplay#builder(ItemStack)`、`getDisplayName()`、`getLore()`、`getItemStack()` | 改用 `builder(ItemSpec)`；`getIcon()` 返回 `ItemSpec`。 |
| `TextButton#getText()`、`#getLore()`、`#getClickHandler()` | 返回类型分别改为 `Text`、`List<Text>` 和 `GridAction`。 |
| `RenderNode(SlotKey, int, Icon)`、`getIcon`/`setIcon`、`getClickHandler`/`setClickHandler` | 改用 `GridItem`、`SlotBinding` 和 `GridAction`。 |
| `GuiRenderer(Gui, Player, ...)`、`getGui()`、`handleClick(...)` | 改用 `GuiRenderer(Text, int, GuiScheduler, Consumer<Grid>)`；点击由界面后端分派。 |
| `GuiScheduler()`、`GuiScheduler(Plugin)`、`GuiScheduler(Plugin, long)` | 改用 `GuiScheduler(Scheduler, Player)`。 |
| `StatefulDeclarativeGui(Player, String, String, int)` | 构造器与 `DeclarativeGui` 一致：`(UiService, Scheduler, Player, String, Text, int)`。 |

### 聊天回调 {#chat-callback}

`ChatCallbackManager` 删除了，改用 Adventure 的 `ClickEvent.callback`，例子见[聊天确认](./ui-service#chat-confirmation)。有三点和以前不同：

- 回调大约 12 小时后失效，以前不会过期。
- 点了「确认」以后还能再点「取消」，两边都会执行。只想执行一次，要自己记录。
- 模块卸载以后，旧按钮仍然能点，会执行已卸载的代码。请在 `onUnregister()` 里做标记，在回调里检查。

## 通知 {#notifications}

| 6.x | 7.x |
|---|---|
| 消息、标题、副标题和动作栏的 `String` 参数 | `com.ultikits.ultitools.text.Text` |
| Boss 栏 `int` 秒数 | 正的 `java.time.Duration`；默认仍为 25 秒 |
| `org.bukkit.Sound` | Adventure 的 `net.kyori.adventure.sound.Sound`，按调用方给出的来源、音量和音调播放 |
| 标题淡入、停留、淡出的 `int` tick | Adventure 的 `Title.Times`；默认仍为 500 毫秒、2.5 秒、1 秒 |
| `boolean` 返回值 | `void`；必需参数为 `null` 时抛出以参数名为消息的 `NullPointerException`，时长为零或负数时抛出 `IllegalArgumentException` |
| 两个接收调用方 Bukkit `BossBar` 的重载 | 一个接收 Adventure `BossBar.Color` 和 `BossBar.Overlay` 的完整重载 |
| `new InMemoryNotificationService()` | `new InMemoryNotificationService(Messages, Scheduler)`，更推荐注入 `NotificationService` |
| Bean 名称 `inMemoryNotificationService` 和接口全限定类名字符串 | 按类型查找：`@Autowired NotificationService` 或 `getBean(NotificationService.class)` |

## 其他成员 {#members}

| 6.x | 7.x |
|---|---|
| `CommandContext#withParsedParams(Map<String, String[]>)` | 参数改为 `Map<String, Object>`；`getParsedParams()`、`getParam()`、`getParamValue()` 也返回类型化值。 |
| `TabCompletionContext.of(CommandSender, Command, String[])`、`of(Player, Command, String[])`、`getCommand()` | 改用 `of(CommandSender, String, String[])` 和 `getCommandName()`。 |
| `UltiTools#getServerJar()`、`UltiTools()` 公开构造器 | 已删除；框架实例由 Paper 构造。需要定位服务器 JAR 时，读取 `Bukkit.class` 的 `ProtectionDomain`。 |
| `UltiToolsPlugin#getContext()` | `getBeanRegistry()`。旧方法已弃用，以后会移除 |
| `SecurityPolicy`、`ClassLoaderUtils` 上的类名过滤 | 直接删除，没有替代 |
