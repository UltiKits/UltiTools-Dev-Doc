# 声明式界面 {#声明式-gui}

声明式界面也是箱子界面。你写「现在应该显示什么」，数据变了就重新生成，不用自己找要更新的槽位。

- 内容固定，或者只是翻页：用[箱子界面](./ui/chest)，代码更少。
- 界面里有好几个部分，各自会变化，或者想在几个界面里重复使用：用本页的写法。

模块和[外部插件](./external-plugin-api)的用法相同。本页的类还是实验性的，以后的 7.x 版本可能修改。

## 第一个界面 {#first}

<<< @/../examples/src/main/java/com/ultikits/docs/declarative/MyFirstGui.java

```java
// 在服务器线程上调用
GridSession session = new MyFirstGui(ui, scheduler, player).open();
```

- `UiService` 和 `Scheduler` 都可以注入，见[获取服务](./ui-service#obtaining-the-service)。
- 行数是 1 到 6。标题和行数创建后不能改。
- 不在服务器线程上调用 `open()`，抛出 `IllegalStateException`。已经打开时再调用，返回同一个会话。
- 需要知道界面什么时候关闭时，重写 `onGuiClose(result)`。要再次打开，等它运行之后。

## 每个组件都要写槽位 {#slots}

`Container` 不会替你排列。没有写 `.slot(...)` 的组件都落在槽位 0，后面的盖住前面的，日志里只有一条警告：

![没有写槽位的 A、B、C 三个组件。放在 Container 里，都落在槽位 0，只剩下 C。放在 GridView 里，依次排开。](./declarative/slots.svg)

槽位从 0 开始，从左到右、从上到下数。第 2 行第 1 格是 9。

列表用 `GridView`，它给每一项分配槽位：

```java
GridView.<ItemSpec>builder()
        .startSlot(10)
        .columns(7)
        .items(pageItems, item -> ItemDisplay.builder(item).build())
        .build()
```

- 每一项只有一个槽位。一项里放了几个图标时，它们挤在同一个槽位上。
- 在每一项上再写 `.slot(...)` 没有用，会被覆盖，日志里有一条警告。
- 超出箱子的部分不显示，只有警告。请先截取当前页的数据。

## 组件 {#widgets}

| 组件 | 用途 | 常用的设置 |
|---|---|---|
| `Container` | 把几个组件放在一起 | `child`、`children` |
| `TextButton` | 彩色玻璃板按钮 | `text`、`color`、`slot`、`lore`、`onClick` |
| `ItemDisplay` | 显示一个物品，也可以点击 | `builder(ItemSpec)`、`slot`、`onClick` |
| `GridView` | 排列一个列表 | `startSlot`、`columns`、`items` |
| `ItemSlotArea` | 显示容器里的真实物品 | `startSlot`、`count`、`mode` |
| `Navigator` | 在几个页面之间切换 | 见[切换页面](#navigation) |

- `color` 是 `WHITE`、`ORANGE`、`MAGENTA`、`LIGHT_BLUE`、`YELLOW`、`LIME`、`PINK`、`GRAY`、`LIGHT_GRAY`、`CYAN`、`PURPLE`、`BLUE`、`BROWN`、`GREEN`、`RED`、`BLACK` 之一。写错时显示普通玻璃板，不报错。
- `onClick` 可以接收 `click`，里面的内容和[箱子界面](./ui/chest#menu)相同，也可以抛出 `Refusal`。
- 需要连续点击的按钮加上 `repeatable()`，见[连续点击](./ui/chest#rapid-clicks)。
- 没有设置背景的方法。给每个空格加一个 `ItemDisplay`，用同一个 `ItemSpec`。

### 真实物品 {#real-items}

`ItemSlotArea` 默认只能看。要让玩家放入和取出，必须写 `mode(BindingMode.EDITABLE)`：

```java
ItemSlotArea.builder(container)
        .startSlot(0)
        .count(27)
        .mode(BindingMode.EDITABLE)
        .build()
```

不要把它放进 `GridView` 的一项里。容器怎样创建、关闭后物品归谁，见[存放真实物品](./ui/containers)。

## 让内容变化 {#state}

组件自己的数据放在 `State` 里。用 `setState` 修改，框架随后重新调用 `build`：

<<< @/../examples/src/main/java/com/ultikits/docs/declarative/CounterWidget.java

<<< @/../examples/src/main/java/com/ultikits/docs/declarative/CounterState.java

只有一个页面用到的数据，可以直接写成页面类的字段，也用 `setState` 修改。

- `setState` 里的代码立即运行，画面稍后更新。在别的线程上得到数据时，先切换到服务器线程：

  ```java
  scheduler.entity(player).run(() -> setState(() -> homes = loaded));
  ```

- 一次 `setState` 会重新生成整个页面。`build` 里不要查询数据库，也不要做耗时的计算。

### 给列表项加键 {#keys}

列表里的每一项有自己的 `State`，而列表会增减或重新排序时，给每一项一个不变的键：

```java
ItemDisplay.builder(shopItem.display())
        .key(shopItem.id())
        .build()
```

不写键时按位置对应，重新排序后，状态会跑到别的项上，也不报错。

## 切换页面 {#navigation}

`Navigator` 在同一个箱子里切换页面：

```java
Map<String, RouteBuilder> routes = new HashMap<>();
routes.put("home", context -> new HomePageWidget());
routes.put("settings", context -> new SettingsPageWidget());
return new Navigator("home", routes);
```

在页面里跳转：

```java
NavigatorState navigator = Navigator.of(context);
if (navigator != null) {
    navigator.push("settings");
}
```

- `pop()` 返回上一页，只剩一页时没有效果。`pushReplacement(名称)` 换掉当前页。
- 页面名称不存在时，抛出 `IllegalArgumentException`。
- 当前组件不在 `Navigator` 里面时，`Navigator.of(context)` 返回 `null`。

## 完整例子：商店 {#shop}

商品分页显示，每页最多 4 行，每行 7 个。点击商品选中它，再点击购买。这里的购买只发送一条消息，不扣款，也不发放物品。

::: details 查看代码
<<< @/../examples/src/main/java/com/ultikits/docs/declarative/ExampleShopPage.java
:::

购买前想让玩家确认时，用 [`click.session().ask(...)`](./ui/chest#ask) <Badge type="info" text="7.10+" />。

## 排错 {#troubleshooting}

| 现象 | 原因 |
|---|---|
| 只显示一个组件 | 其他组件没有写槽位。见[每个组件都要写槽位](#slots) |
| 画面停在旧内容 | `build` 抛出了异常，日志里有 `Error executing GUI frame task`。或者改了数据而没有用 `setState` |
| `RenderDepthExceededException` | 组件嵌套超过 64 层，多半是组件在自己的 `build` 里又创建了自己 |
| 按钮是普通玻璃板 | `color` 的名称写错了 |

## 旧链接去哪了 {#moved}

从旧链接点进来，页面会自动跳到新的位置。没有自动跳转时，从这里点过去：

| 原来的小节 | 现在的位置 |
|---|---|
| 7.0 的变化 | [第一个界面](#first){#_7-0-的变化 .moved-anchor} |
| 1. 简介 | [声明式界面](#声明式-gui){#_1-简介-introduction .moved-anchor} |
| 核心优势 | [声明式界面](#声明式-gui){#核心优势 .moved-anchor} |
| 2. 核心概念 | [让内容变化](#state){#_2-核心概念-core-concepts .moved-anchor} |
| 2.1 Widget | [组件](#widgets){#_2-1-widget-组件 .moved-anchor} |
| 2.2 State | [让内容变化](#state){#_2-2-state-状态 .moved-anchor} |
| 2.3 BuildContext | [切换页面](#navigation){#_2-3-buildcontext-构建上下文 .moved-anchor} |
| 3. 快速开始 | [第一个界面](#first){#_3-快速开始-getting-started .moved-anchor} |
| 3.1 创建一个简单的 GUI | [第一个界面](#first){#_3-1-创建一个简单的-gui .moved-anchor} |
| 4. 常用组件详解 | [组件](#widgets){#_4-常用组件详解-widget-reference .moved-anchor} |
| 4.1 Container | [组件](#widgets){#_4-1-container-容器 .moved-anchor} |
| 4.2 TextButton | [组件](#widgets){#_4-2-textbutton-文本按钮 .moved-anchor} |
| 4.3 ItemDisplay | [组件](#widgets){#_4-3-itemdisplay-物品展示 .moved-anchor} |
| 4.4 GridView | [每个组件都要写槽位](#slots){#_4-4-gridview-网格布局 .moved-anchor} |
| 5. 状态管理与交互 | [让内容变化](#state){#_5-状态管理与交互-state-management .moved-anchor} |
| 示例：简单的计数器 | [让内容变化](#state){#示例-简单的计数器 .moved-anchor} |
| 6. 进阶技巧 | [给列表项加键](#keys){#_6-进阶技巧-advanced-topics .moved-anchor} |
| 6.1 SlotKey 的重要性 | [给列表项加键](#keys){#_6-1-slotkey-的重要性 .moved-anchor} |
| 6.2 导航与路由 | [切换页面](#navigation){#_6-2-导航与路由-navigation .moved-anchor} |
| 6.3 性能优化 | [让内容变化](#state){#_6-3-性能优化 .moved-anchor} |
| 6.4 树深度上限 | [排错](#troubleshooting){#_6-4-树深度上限 .moved-anchor} |
| 7. 完整示例：商店页面 | [完整例子：商店](#shop){#_7-完整示例-商店页面 .moved-anchor} |
