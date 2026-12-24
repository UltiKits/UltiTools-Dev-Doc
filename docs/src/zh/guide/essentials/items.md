# 物品与物品存储

自 v7.0.0 起，模块或已连接外部插件用 `ItemSpec` 描述物品，再由框架的 `ItemRenderer` 按观看者的语言生成 `ItemStack`。两者都在 `com.ultikits.ultitools.item` 包中，基于 Paper 的数据组件（data component）。`ItemStackUtils` 仍把物品数组存成字符串；它写入 Base64 编码的 Paper 物品字节，并继续读取旧版 Bukkit 对象流。

## 描述物品

`ItemSpec` 只描述物品，不创建物品栈，也不固定语言。从 `Material` 或物品键开始构建，设置需要的属性后调用 `build()`：

```java
ItemSpec spec = ItemSpec.builder(Material.DIAMOND)
        .amount(3)
        .name(messages.key("shop.diamond.name"))
        .addLore(messages.key("shop.diamond.price"), Arg.string("price", "100"))
        .glint(true)
        .build();
```

`messages` 是模块或已连接外部插件注入的 `Messages` 服务，见[消息与语言](/zh/guide/essentials/messages)。

构建器提供以下属性：

| 构建器方法 | 作用 |
|---|---|
| `amount(int)` | 数量，1 到 99；默认为 1 |
| `name(MessageKey, Arg...)`、`name(Text)` | 物品名字；传 `null` 清除 |
| `addLore(MessageKey, Arg...)`、`addLore(Text)` | 追加一行说明 |
| `lore(List<? extends Text>)` | 替换全部说明行 |
| `model(Key)` | `ITEM_MODEL` 组件；传 `null` 清除 |
| `glint(Boolean)` | 强制打开或关闭附魔光效，不添加附魔；传 `null` 保持物品默认 |
| `tooltipHidden(boolean)` | 隐藏整个提示框，名字和说明也一起隐藏 |
| `hiddenInTooltip(Set<? extends DataComponentType>)` | 隐藏这些组件在提示框中的行，例如 `DataComponentTypes.ATTRIBUTE_MODIFIERS` |
| `data(type, value)`、`data(type)` | 设置其他任意数据组件，带值或标志型均可 |
| `remove(type)` | 移除物品类型默认带有的组件 |
| `marker(NamespacedKey, PersistentDataType, value)` | 向物品的持久数据容器写入一个值；同键的第二个标记在原位置替换第一个 |

`data` 和 `remove` 拒绝五个有专门方法的组件（`item_name`、`lore`、`item_model`、`enchantment_glint_override` 和 `tooltip_display`），抛出 `IllegalArgumentException`。传给 `data` 的值原样应用，不翻译；请传不可变的值，Paper 自带的组件值都是不可变的。

构建出的 `ItemSpec` 不可变，可在线程间共享；属性相同的两个描述相等。`toBuilder()` 返回复制了全部属性的构建器。构建器本身不是线程安全的。

`ItemSpec.builder(Key)` 配合数量、文本、模型、光效、`tooltipHidden` 和标记属性时，不需要运行中的服务器。`ItemSpec.builder(Material)` 和任何 `DataComponentType` 参数需要 Paper 的注册表。

## 名字与说明行

名字和说明行都是 `Text`：模块语言文件中的键加参数，或者固定文本，例如 `Text.literal(component)`。语言文件中的值和其他消息一样用 MiniMessage 编写，不解释 `&` 颜色码。

渲染器通常把名字写入 `ITEM_NAME` 组件，不追加样式。自 v7.3.0 起，带有 `PROFILE` 的 `PLAYER_HEAD` 改用关闭斜体的 `CUSTOM_NAME`，让指定的名字优先于档案所有者的名字。发给玩家时，这件物品按带自定义名字的物品处理。显式设置的 `CUSTOM_NAME` 组件仍然优先。

说明行未设置斜体时显示为正体，这与原版默认斜体的说明行不同。说明行里明确写出的样式保持原样，包括整行或一行中部分文字的 `<i>`，颜色也不会被改动。颜色请在文本中给出，框架不替你选择。

## 渲染

像其他 Bean 一样注入渲染器：

```java
@Service
public class ShopItems {
    @Autowired
    private ItemRenderer itemRenderer;
    @Autowired
    private UiService ui;

    public void give(Player player, ItemSpec spec) {
        ui.deliver(player, List.of(itemRenderer.render(spec, player))).thenAccept(delivery -> {
            if (!delivery.undelivered().isEmpty()) {
                keepForLater(player.getUniqueId(), delivery.undelivered()); // 你自己的存储
            }
        });
    }
}
```

物品栏已满时，`deliver` 把放不下的物品掉落在玩家脚下。`undelivered()` 列出既没有放入也没有掉落的物品，例如玩家已经离开时。如果改用 Paper 的 `Inventory#addItem`，请处理它返回的 Map：其中是放不下的物品，忽略返回值会丢失这些物品。

模块和已连接外部插件都可以注入同一个框架单例 `ItemRenderer`。它有两个方法：

- `render(spec, viewer)` 接收 Adventure 的 `Audience`，按与 `Messages` 相同的方式选择语言：对玩家，`config.yml` 设置了强制的 `language` 时用它，否则用玩家客户端语言；控制台和其他非玩家对象使用后备语言。见[语言选择](/zh/guide/essentials/messages#language-selection)。
- `render(spec, locale)` 使用给定的 `Locale`。

每段文本随后按通常的[查找顺序](/zh/guide/essentials/messages#查找顺序)查找。渲染出的物品栈只包含这一种语言的文本，因为 Paper 不会按客户端翻译物品文本。观看者语言不同时，请为其重新渲染描述。

每次调用都创建一个新的、独立的 `ItemStack`。渲染器先写入有专门方法的属性，再按添加顺序应用 `data` 和 `remove` 的修改，最后写入标记。只有隐藏整个提示框，或至少隐藏一个组件时，才写入 `TOOLTIP_DISPLAY`。渲染后要修改物品栈，直接调用 Paper 的 `setData`、`unsetData` 或 `editMeta`。

数量原样交给 Paper，不会被降到该物品类型的最大堆叠数，所以最多堆叠 16 个的物品设为 99 时仍是 99。

渲染器是线程安全的，需要运行中的 Paper 服务器。

## 渲染失败

| 情况 | 结果 |
|---|---|
| 用空气或不是物品的 `Material` 调用 `ItemSpec.builder` | 创建构建器时抛出 `IllegalArgumentException` |
| `amount` 超出 1 到 99 | `amount` 抛出 `IllegalArgumentException` |
| 键不在运行中服务器的物品注册表里，例如未知键或纯方块键 | `render` 抛出 `IllegalArgumentException` |
| Paper 拒绝的组件值，例如说明行数超过 Paper 的上限 | `render` 抛出 Paper 的 `IllegalArgumentException`；框架不另存一份 Paper 的上限 |
| 文本键在所有语言文件中都不存在 | 与其他消息一样，显示键本身并记录一条警告 |

## 存储物品

使用 `OperatorFiles` 写入并重启读回的实测见 [YAML 中的 ItemStack 持久化](./config-file#itemstack-yaml-round-trip)。

`com.ultikits.ultitools.utils.ItemStackUtils` 保留五个静态方法。输入缺失或转换失败时返回 `null`，每次失败都以 `SEVERE` 级别记录日志。

| 方法 | 返回 |
|---|---|
| `serializeItems(ItemStack[])` | Base64 字符串；数组为 `null` 或失败时返回 `null` |
| `deserializeItems(String)` | 物品数组；字符串为 `null`、为空或失败时返回 `null` |
| `serializeItem(ItemStack)` | 把该物品存成单元素数组；物品为 `null` 或失败时返回 `null` |
| `deserializeItem(String)` | 数组的第一个槽位；失败、空数组或第一个槽位为空时返回 `null` |
| `isValidSerialized(String)` | `deserializeItems` 能否读出该字符串 |

自 v7.0.0 起，写入使用 Paper 的物品字节格式（`ItemStack.serializeItemsAsBytes`），再以 Base64 编码。读取接受带换行的 Base64。数组可以包含 `null` 槽位；读取时空物品还原为 `null` 槽位，数组长度和空位位置不变。

自 v7.10.0 起，`ItemStackUtils.toSlots(items, size)` 把这样的数组转成[存储容器](/zh/guide/advanced/ui-service)需要的列表：恰好 `size` 个槽位，空的或缺少的槽位为 `ItemStack.empty()`。如果有物品位于 `size` 之外，它抛出 `IllegalArgumentException`，不会丢掉该物品。请先检查数组是否为 `null`，因为这表示存储的物品读不出来。反方向使用 `container.contents().toArray(ItemStack[]::new)`。

读取同样接受旧版 `ItemStackUtils` 写出的 Bukkit 对象流：解码后的字节以 `0xAC 0xED` 开头时，按对象流读取。当前写入端不再产生这种格式。模块自己定义的物品格式不在读取范围内。

### 数据损坏与未存储 {#or-throw}

自 v7.10.0 起，四个转换方法各有一个对应的方法，失败时抛出受检异常 `ItemSerializationException`，而不是记录日志并返回 `null`：`serializeItemsOrThrow`、`deserializeItemsOrThrow`、`serializeItemOrThrow` 和 `deserializeItemOrThrow`。模块作者和外部插件开发者都可以调用。原有方法的行为不变。

用存储的物品替换背包时，请使用这些方法。先读取，读取成功后再改动背包。以下示例用于外部插件（`JavaPlugin`）：

```java
try {
    ItemStack[] items = ItemStackUtils.deserializeItemsOrThrow(stored);
    if (items == null) {
        player.sendMessage(Component.text("Nothing is stored."));
        return;
    }
    player.getInventory().setContents(items);
} catch (ItemSerializationException e) {
    // 背包没有改动。保留存储的字符串：它是这些物品唯一的副本。
    getLogger().log(Level.SEVERE, "Could not restore the kit of " + player.getName(), e);
}
```

在模块中，主类的 `getLogger()` 返回框架的 `PluginLogger`，改用它记录失败：

```java
getLogger().error(e, "Could not restore the kit of " + player.getName());
```

- 返回 `null` 不表示失败。数组方法只在数组为 `null`、字符串为 `null` 或为空时返回 `null`。第一个槽位为空或数组没有槽位时，`deserializeItemOrThrow` 也返回 `null`。
- 异常消息会写明槽位，`getSlot()` 返回它的下标，从 0 开始。失败与某个槽位无关时下标为空，例如字符串不是合法的 Base64。
- `deserializeItemsOrThrow` 能读的格式与 `deserializeItems` 相同，但还会报告原有方法可能接受的损坏：既不是 Base64 也不是空白的字符、最后一个槽位之后多出的数据，以及字节与校验和不符或不含物品的槽位。旧版对象流格式没有校验和，因此其中仍能解码的改动不会被发现。
- 由更高版本 Minecraft 写入的数据同样报告为无法读取。

调用这些方法的模块必须把 `api-version` 声明为至少 [`71000`](../advanced/module-versioning)。外部插件需要服务器安装 UltiTools 7.10.0 或更高版本。

## 物品存储的限制

- 正常读出的空物品和读取失败，`deserializeItem` 都返回 `null`。需要区分时，自 v7.10.0 起使用 [`deserializeItemOrThrow`](#or-throw)；更早的版本请查看日志，或使用 `deserializeItems` 返回的数组。
- `ItemStackUtils` 只用于服务器自己先前保存的可信数据。不要把玩家上传、聊天输入或外部 Java 对象流交给它。它的读取器不是安全边界：损坏或恶意的输入可能耗尽内存，旧格式读取器没有类允许列表。

## 注册配方

自 v7.10.0 起，模块和已连接外部插件可以注入 `com.ultikits.ultitools.services` 中的 `RecipeService`，注册归自己所有的配方：

```java
@Service
public class ShopRecipes {
    private static final NamespacedKey COMPASS = new NamespacedKey("shop", "cheap_compass");

    public ShopRecipes(RecipeService recipes) {
        recipes.register(new ShapelessRecipe(COMPASS, ItemStack.of(Material.COMPASS))
                .addIngredient(Material.IRON_INGOT)
                .addIngredient(Material.REDSTONE));
    }
}
```

模块卸载或被新版本替换时，以及外部插件断开连接时，UltiTools 会移除这些配方。`/minecraft:reload` 会丢掉所有在运行期间添加的配方；重载之后，UltiTools 会把已注册的配方重新加回去。用 `Bukkit.addRecipe` 添加的配方没有这两项处理。把它们改为通过 `RecipeService` 注册时，请同时删除自己为它们编写的 `ServerResourcesReloadedEvent` 监听器，因为同一个键添加两次会失败。

| 方法 | 行为 |
|---|---|
| `register(Recipe)` | 添加任意带有键的配方类型。键已被占用或所有者已卸载时抛出 `IllegalStateException`，配方没有键时抛出 `IllegalArgumentException` |
| `unregister(NamespacedKey)` | 移除该所有者注册的配方并返回 `true`；其他键返回 `false`，对应的配方保持不变 |

两个方法都要在服务器线程上调用，在其他线程上调用会抛出 `IllegalStateException`。需要替换配方时，例如配置重载之后，先注销它的键。每次数据重载后都会再次使用同一个配方对象，因此注册之后不要再修改它。

重载时如果数据包带来了同一个键的配方，则保留数据包的配方，UltiTools 会记录一条写明键和所有者的警告。之后首次重载发现该键空闲时，已注册的配方会恢复。

服务器启动时，或模块的新版本加载时，这样的数据包已经占用了该键。此时 `register` 会抛出 `IllegalStateException`；如果不捕获，模块会加载失败，外部插件会连接失败。没有这个配方也能工作时，请捕获该异常。

固定不变的一组配方也可以作为数据包发布。
