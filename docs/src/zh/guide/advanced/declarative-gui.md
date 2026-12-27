# 声明式 GUI

::: warning 实验性功能——渲染接缝已在 v6.3.0 修复
[issue #200](https://github.com/UltiKits/UltiTools-Reborn/issues/200) 跟踪的重绘、点击派发与 `GridView` 定位三处接缝，已在 v6.3.0 修复：`build(BuildContext)` 现在会在每次状态变化时重新执行，点击 GUI 自己物品栏之外的位置无法触发处理器，任意组件类型都能在 `GridView` 内正确定位。
`@ApiStatus.Experimental` 标记至少还会保留一个版本，等待运行这些被重写机制的真实服务器给出反馈。
:::

## 7.0 的变化 {#_7-0-的变化}

::: info 自 v7.0.0 起
每次构建都会产生整个界面的不可变 `Grid` 快照，并交给注入的 `UiService`，由它负责显示、点击分发和关闭结果。该包仍标记为 `@ApiStatus.Experimental`。
:::

在模块或[已连接外部插件](./external-plugin-api#plugin-injection)的托管 Bean 中注入 `UiService` 和 `Scheduler`。每个连接都有独立的这两项服务。

`DeclarativeGui` 是箱子页面基类。分页用保存页码的 `State` 加显示当前切片的 `GridView` 完成；确认改用[界面服务](/zh/guide/advanced/ui-service#notice-and-confirm)的 `Confirm`。

**构造。** 传入注入的 `UiService`、[`Scheduler`](/zh/guide/advanced/scheduled-tasks#调度器-api) 和 `Text` 标题；行数固定为 1 到 6：

```java
public class ShopPage extends DeclarativeGui {
    public ShopPage(UiService ui, Scheduler scheduler, Player player) {
        super(ui, scheduler, player, "shop", Text.plain("Item Shop"), 6);
    }

    @Override
    public Widget build(BuildContext context) {
        return Container.builder()
            .child(TextButton.builder()
                .text(Text.plain("Close"))
                .color("RED")
                .slot(49)
                .onClick(click -> click.session().close())
                .build())
            .build();
    }
}
```

**打开。** `open()` 同步构建第一帧，通过 `UiService` 显示，并返回 `GridSession`。它必须在观看者所属线程上调用，否则抛出 `IllegalStateException`；页面已打开时再次调用会返回同一个会话。标题和行数在构造后不能更改，要改标题请打开新的页面实例。自 v7.3.0 起，前一个会话已选定关闭原因但还未交付结果时，再次调用 `open()` 会抛出 `IllegalStateException`，而不是返回已结束的会话。请在结果交付后回到观看者所属线程重新打开。

**组件。** `ItemDisplay.builder` 接收 `ItemSpec`（见[物品与物品存储](/zh/guide/essentials/items)）；`TextButton` 的名称和说明使用 `Text`。`onClick(GridAction)` 收到 `GridClick`（观看者、槽位、点击类型和会话），`onClick(Runnable)` 仍可用。在 `build` 中描述内容，把动作放在组件上；需要关闭结果时实现 `onGuiClose(UiResult<Ack>)`，观看者通过 `viewer()` 取得。`ItemSlotArea` 把已有容器的下标绑定到网格：默认只读（`VIEW`），允许移动物品必须显式 `.mode(BindingMode.EDITABLE)`。

**重新渲染。** `setState(Runnable)` 先在调用线程上立即执行你的动作，然后请求在观看者的实体上下文中重建。重建开始前收到的多个请求合并为一帧。构建过程中发出的请求会等到后续 tick 才执行。处理后台线程返回的结果时，请先用 `scheduler.entity(player).run(...)` 切回观看者线程，再修改状态。

自 v7.8.0 起，点击处理器调用 `setState` 时，从点击到服务器更新箱子物品栏的间隔由 3 个 tick 缩短到 1 个。处理器返回后才开始重建。会话可以在处理器运行的同一个 tick 内把完整网格交给后端。关闭会话会丢弃待处理的帧。需要单独等一个 tick 的操作请显式调度。

**错误处理。** 构建抛出异常时不会到达会话，观看者仍看到上一幅画面。延迟帧中的异常以 WARNING 记录（`Error executing GUI frame task`）；JVM `Error` 以 SEVERE 记录并重新抛出。组件树嵌套超过 64 层会抛出 `RenderDepthExceededException`，并同时上报给错误收集器。槽位在网格之外的节点会被跳过，重复占用同一容器下标的节点会被跳过；第二个占用同一槽位的节点会替换第一个；每种情况每个槽位只记录一次警告。自 v7.13.0 起，点击处理器可以抛出 [`Refusal`](./ui-service#icons-and-clicks)：观看者在聊天栏看到这句话，页面不关闭。`initState` 不断请求重建又抛出异常的页面，只要还开着就每 tick 重试一次；请在组件内捕获失败并构建错误状态。会话结束时，引擎先释放组件树再调用 `onGuiClose`；两者中的异常都会以 WARNING 记录，并写明界面和模块名。

## 1. 简介 (Introduction)

传统的 Bukkit GUI 开发通常是命令式的：你需要手动创建 `Inventory`，手动设置每一个 `ItemStack`，并监听 `InventoryClickEvent` 来处理交互。随着界面复杂度的增加，这种方式会导致代码难以维护，状态管理变得异常痛苦。

UltiTools 的声明式 GUI 框架引入了 UI = f(State) 的理念：
*   声明式 (Declarative): 你只需要描述“当前状态下界面应该长什么样”，框架会自动处理如何从旧界面过渡到新界面。
*   组件化 (Component-Based): 界面由一个个独立的组件组合而成，易于复用和维护。
*   响应式 (Reactive): 当数据（状态）发生变化时，界面会自动更新。

### 核心优势
*   自动更新: 你不需要自己写槽位。自 v7.0.0 起，引擎发送完整的网格快照，由界面后端决定重写哪些槽位。
*   状态管理: 内置类似 React/Flutter 的状态管理机制，轻松处理分页、多选、动态刷新等逻辑。
*   无需手动监听: 点击事件直接绑定在组件上，无需在全局 Listener 中通过槽位 判断逻辑。

## 2. 核心概念 (Core Concepts)

### 2.1 Widget (组件)
`Widget` 是用户界面的不可变描述。它们是轻量级的配置对象。
*   StatelessWidget: 无状态组件。一旦创建，其表现形式就固定了（除非父组件重建它）。适用于纯展示内容，如标题、背景板。
*   StatefulWidget: 有状态组件。它持有状态（State），当状态改变时，可以触发界面刷新。适用于计数器、分页列表、开关等。

### 2.2 State (状态)
`State` 对象包含了 `StatefulWidget` 在生命周期中可变的数据。
*   `setState(() -> { ... })`: 当你需要修改数据并刷新界面时，必须在 `setState` 中进行。这会标记当前组件为“脏”，并在下一帧触发 `build` 重建。

### 2.3 BuildContext (构建上下文)
`BuildContext` 是组件在组件树中的句柄。它提供了访问树中其他部分（如父级数据、导航器）的能力。

## 3. 快速开始 (Getting Started)

### 3.1 创建一个简单的 GUI
继承 `DeclarativeGui`，并将注入的 `UiService` 和 `Scheduler` 传给页面构造器。

<<< @/../examples/src/main/java/com/ultikits/docs/declarative/MyFirstGui.java

```java
// 在观看者所属线程上调用
GridSession session = new MyFirstGui(ui, scheduler, player).open();
```

## 4. 常用组件详解 (Widget Reference)

### 4.1 Container (容器)
::: tip 背景槽位
`Container.Builder` 不提供设置背景的方法。为每个需要填充的空槽位加一个指定 `slot` 的 `ItemDisplay`，并复用同一个 `ItemSpec`，例如灰色玻璃板。
:::

最基础的容器组件，用于包裹其他组件。

```java
Container.builder()
    .child(widget1) // 添加单个子组件
    .children(listWidgets) // 添加多个子组件
    .build();
```

### 4.2 TextButton (文本按钮)
一个带有背景颜色（玻璃板）和文字的按钮，是交互的基础。

```java
TextButton.builder()
    .text(Text.plain("Confirm"))
    .color("LIME") // 使用 UltiTools Colors 定义的颜色名
    .slot(22)
    .lore(List.of(Text.plain("Click to confirm"), Text.plain("Action cannot be undone")))
    .onClick(() -> {
        // 处理点击
    })
    .build();
```

自 v7.4.0 起，在构建器上调用 `repeatable()` 可[让该按钮响应快速左键连点](./ui-service.md)。
自 v7.5.0 起，可以把布尔值传给 `repeatable(boolean)`。复用构建器时，传入 `false` 可恢复默认的连点间隔限制。

### 4.3 ItemDisplay (物品展示)
使用 `ItemSpec` 描述要展示的物品。在物品描述上设置名称与说明，并在组件上设置槽位与点击操作。

```java
ItemSpec sword = ItemSpec.builder(Material.IRON_SWORD)
    .name(Text.plain("My Sword"))
    .addLore(Text.plain("A sample display item"))
    .build();
ItemDisplay.builder(sword)
    .slot(10)
    .onClick(click -> click.viewer().sendMessage("Sword selected"))
    .build();
```

自 v7.4.0 起，在构建器上调用 `repeatable()` 可[让该图标响应快速左键连点](./ui-service.md)。
自 v7.5.0 起，可以把布尔值传给 `repeatable(boolean)`。`repeatable(true)` 与 `repeatable()` 等效。

### 4.4 GridView (网格布局)
::: tip 任意组件类型都能正确定位 <Badge type="tip" text="v6.3.0+" />
`GridView` 在渲染时为子组件计算槽位，对任意组件类型都适用。
子组件在 `GridView` 内显式声明的 `.slot(...)` 会被覆盖，并发出一条 `WARNING`，写明该子组件的序号和前后两个槽位；没有显式槽位、或合法声明在槽位 `0` 的子组件，不会产生警告。
:::

将当前页的 `List<ItemSpec> pageItems` 传给 `.items(...)`。网格为每个物品组件分配槽位，不需要在组件上另写 `.slot(...)`。

```java
GridView.<ItemSpec>builder()
    .startSlot(10)
    .columns(7)
    .items(pageItems, item -> ItemDisplay.builder(item).build())
    .build();
```

::: tip 行数限制
`GridView` 不限制行数。需要限制行数时，在传给 `.items(...)` 之前截取当前页的数据。
:::

## 5. 状态管理与交互 (State Management)

用 `StatefulWidget` 保存可独立重建的组件状态。

自 v7.7.2 起，如果一次已调度的构建失败，对仍挂载的组件再次调用 `setState` 会请求构建新一帧。构建失败本身不会触发重试。

### 示例：简单的计数器

<<< @/../examples/src/main/java/com/ultikits/docs/declarative/CounterWidget.java

<<< @/../examples/src/main/java/com/ultikits/docs/declarative/CounterState.java

原理解析:
1.  用户点击按钮。
2.  `setState` 更新 `count` 变量。
3.  框架标记 `CounterWidget` 需要更新。
4.  框架重新调用 `build()` 方法。
5.  `TextButton` 被重新创建，文本变为 "Count: 1"。
6.  引擎提交新的完整网格。只有槽位 13 的物品显示发生变化，由界面后端比较快照。

## 6. 进阶技巧 (Advanced Topics)

### 6.1 SlotKey 的重要性
在动态列表中为每项指定唯一且稳定的 `SlotKey`。列表重排时，框架会按键匹配子组件，使其保留原有的 `State`。

::: tip 现在真正能在重排序后保留状态 <Badge type="tip" text="v6.3.0+" />
v6.3.0 之前，`ContainerElement` 与 `GridViewElement` 只按列表位置配对子组件，`SlotKey` 因此不起作用，重排序一个带 key 的列表仍然会丢失每一项的 `State`。
自 v6.3.0 起，两个类都会优先按 `SlotKey` 做协调，只有没有 key 的子组件才回退到按位置配对。
:::

```java
ItemDisplay.builder(shopItem.display())
    .key(SlotKey.of(shopItem.id()))
    .build();
```

自 v7.7.2 起，有键的 `RenderNode` 按键比较，无键节点按槽位比较。有键节点与无键节点不相等。需要比较位置时，请直接比较 `getSlotIndex()`。调用 `removeChild` 时请传入实际的子节点实例；传入相等的另一实例不会移除它。

自 v7.7.2 起，不能再次添加已有父节点的节点，即使父节点不变。调用 `addChild` 前，请先将它从原父节点移除。清空父节点的子节点也会解除它们的关联。

### 6.2 导航与路由 (Navigation)
::: tip 压入路由会调度重绘 <Badge type="tip" text="v6.3.0+" />
v6.3.0 之前，`push(String)` 通过 `setState` 生效，只会标脏而从不调度构建，因此路由被压进了 history，已打开的界面却仍停在原页面。
压入路由会通过 `setState` 调度重绘，可见页面在构建完成后更新。
:::

::: warning Navigator.of(context) 可能返回 null
`Navigator.of(context)` 带有 `@Nullable`，当前 Element 上方没有 `Navigator` 时会返回 `null`，链式调用因此会抛出 `NullPointerException`。
调用 `.push(...)`/`.pop()`/`.pushReplacement(...)` 之前，先判断结果是否为 `null`。
:::

框架提供了 `Navigator` 组件用于在同一个 GUI 窗口内切换“页面”（实际上是切换组件树）。

```java
// 在根 build 方法中
Map<String, RouteBuilder> routes = new HashMap<>();
routes.put("home", (context) -> new HomePageWidget());
routes.put("settings", (context) -> new SettingsPageWidget());
return new Navigator("home", routes);

// 在子组件中跳转
NavigatorState navigator = Navigator.of(context);
if (navigator != null) {
    navigator.push("settings");
}
```

### 6.3 性能优化
*   避免在 build 中做耗时操作: `build` 方法可能会被频繁调用，不要在里面读写数据库或进行复杂计算。
*   提取常量组件: 如果一个组件（如背景板）永远不会变，可以将其定义为 `static final` 字段，直接复用。
*   让每个 `build()` 都保持轻量。`StatefulWidget` 可以独立保存状态，但 `setState` 请求的帧会重建整个页面，并运行所有已挂载的 `State.build()`，包括兄弟组件。

### 6.4 树深度上限

组件树嵌套超过 64 层时，框架会抛出 `RenderDepthExceededException`。如果遇到这个异常，请检查递归构建逻辑是否缺少终止条件。

---

## 7. 完整示例：商店页面

- 布局：用 `Container` 组合装饰、组件和 `GridView`。商品网格每页最多 4 行，每行 7 项。
- 分页和单选：当前页与选中商品是页面状态。用 `setState` 更新状态，翻页时清除选中项。
- 操作：选中商品时显示购买按钮。关闭按钮通过 `GridSession` 结束会话。

每个 `ShopItem` 要有唯一 ID，用作组件键。购买按钮只发送一条示例消息，不扣款也不发放物品。

<<< @/../examples/src/main/java/com/ultikits/docs/declarative/ExampleShopPage.java
