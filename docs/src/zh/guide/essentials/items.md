# 物品 {#物品与物品存储}

用 `ItemSpec` 描述一件物品，再用 `ItemRenderer` 按玩家的语言生成 `ItemStack`。菜单图标也用 `ItemSpec`。

模块和[外部插件](../advanced/external-plugin-api)的用法相同。

## 描述物品

<<< @/../examples/src/main/java/com/ultikits/docs/items/ShopItems.java#describe

`ItemSpec` 创建以后不会变，可以放在常量里，也可以在线程之间共用。要改一份，调用 `toBuilder()`。

构建器的方法：

| 方法 | 作用 |
|---|---|
| `amount(int)` | 数量，1 到 99，默认 1 |
| `name(...)` | 名字 |
| `addLore(...)` | 加一行说明 |
| `lore(List)` | 换掉全部说明行 |
| `model(Key)` | 物品模型 |
| `glint(Boolean)` | 打开或关闭附魔光效，不加附魔 |
| `tooltipHidden(true)` | 隐藏整个提示框，包括名字和说明 |
| `hiddenInTooltip(Set)` | 只隐藏提示框里的某些行，例如属性 |
| `data(类型, 值)`、`remove(类型)` | 设置或去掉 Paper 的其他数据组件 |
| `marker(键, 类型, 值)` | 写入持久数据，以后用来认出这件物品 |

`name`、`model` 和 `glint` 传 `null` 时恢复默认。`data` 的值不翻译，请传不会再改的对象。名字、说明、模型、光效和提示框有自己的方法，不能用 `data` 设置。

## 名字与说明行

名字和说明行都是 `Text`，和[消息](./messages)用同一套写法：

```java
.name(messages.key("shop.diamond.name"))
.addLore(messages.key("shop.diamond.price"), Arg.number("price", 100))
```

- 语言文件里用 MiniMessage，不能用 `&` 颜色码。服主在配置文件里写的文字要支持 `&`，请用 [`ConfigText`](./messages#config-text)。
- 说明行默认是正体。要斜体就在文字里写 `<i>`。
- 找不到文本键时显示键名，并记一条警告。
- 带玩家档案的头颅也能改名，你设置的名字优先于档案里的名字。

## 渲染

注入 `ItemRenderer`，生成物品并交给玩家：

<<< @/../examples/src/main/java/com/ultikits/docs/items/ShopItems.java#give

- 生成的物品只有一种语言。给语言不同的玩家，要重新渲染一次。
- `render(spec, locale)` 可以直接指定语言。
- 每次得到新的 `ItemStack`，可以接着修改。
- 数量不会降到堆叠上限。最多堆 16 个的物品写 99，就是 99 个。
- 渲染需要运行中的 Paper 服务器，可以在任意线程调用。

示例用 [`OwedItems`](./item/owed-items) 发放，玩家离线或背包满了也不会丢。直接用 `inventory.addItem(...)` 时要处理它的返回值，那里面是放不下的物品，忽略它就丢了。

### 渲染失败 {#渲染失败}

用 `ItemSpec.builder(Key)` 写了不存在的物品键，要到 `render` 时才抛出 `IllegalArgumentException`。组件的值超出 Paper 的限制时也是这样，例如说明行太多。如果物品来自服主的配置，请在读取配置时先渲染一次。

## 显示物品名 {#item-names}

自 v7.17.0 起，`ItemNames` 按玩家的语言给出 Minecraft 自带的物品名。模块和外部插件的写法相同。这个接口还在试验阶段。

```java
// 整页界面：写在 build 方法里，Action 是这一页的操作类型
Node.<Action>text(ItemNames.of(item, scope)).overflow(Node.Overflow.ELLIPSIS)

// 其他地方，例如对话框的文字
Component name = ItemNames.of(item, player);
```

- 玩家或插件起过名字的物品，保留那个名字的文字、颜色和粗体，斜体等其他格式会去掉。名字里有面板字体画不出的字（例如阿拉伯文）时，整页会改用普通对话框。
- 附魔书、唱片、山羊角、旗帜图案和锻造模板只有统称，例如「附魔书」。客户端资源包改过的物品名不会跟着变。
- 服主固定了 `language` 时，物品名用那种语言。
- 第一次用到某种语言时，服务器在后台[下载译名](../server/ui-and-items#item-names)，方法不会等待。下载完成前、下载失败或服主关闭下载时，名字是英文。已经打开的页面不会更新，重新打开才显示译名。
- 阿拉伯语、泰语等面板字体大多画不出的语言，一直用英文。
- 译名可能比英文长。请留出位置，或像上面那样用省略号。

## 各页内容 {#pages}

| 页面 | 回答的问题 |
|---|---|
| [补发物品](./item/owed-items) | 玩家不在线或背包满了怎么办 |
| [存储物品](./item/storage) | 怎样把物品存进数据库，读不出来怎么办 |
| [注册配方](./item/recipes) | 怎样添加合成配方，卸载时自动去掉 |
| [存放真实物品](../advanced/ui/containers) | 怎样让玩家在界面里放入和取出物品 |

## 版本标记 {#version-marks}

`7.10+` 这样的标记表示这项功能从哪个版本开始有。没有标记的，7.0 起都可以用。用到带标记的功能时，模块的 `api-version` 要写成对应的版本，例如 7.10.0 写 `71000`。

## 旧链接去哪了 {#moved}

从旧链接点进来，页面会自动跳到新的位置。没有自动跳转时，从这里点过去：

| 原来的小节 | 现在的位置 |
|---|---|
| 欠玩家的物品 | [补发物品](./item/owed-items){#owed-items .moved-anchor} |
| 崩溃与多台服务器 | [崩溃和多台服务器](./item/owed-items#crashes){#owed-items-crashes .moved-anchor} |
| 记录保存在哪里 | [欠玩家的物品](../server/ui-and-items#owed-items){#owed-items-storage .moved-anchor} |
| 存储物品 | [存储物品](./item/storage){#存储物品 .moved-anchor} |
| 数据损坏 | [读取失败](./item/storage#damaged){#or-throw .moved-anchor} |
| 物品存储的限制 | [限制](./item/storage#limits){#物品存储的限制 .moved-anchor} |
| 注册配方 | [注册配方](./item/recipes){#注册配方 .moved-anchor} |
