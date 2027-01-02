---
description: "用 Layout 在 Minecraft 对话框里排出自己的整页界面：摆放文字、按钮和图片，并在点击后更新页面。"
---

# 整页组件界面

<Badge type="info" text="7.15+" /> `Layout` 让你自己排版整个对话框，把文字、按钮和图片放在一起。模块和[外部插件](./external-plugin-api)的用法相同。

只想问一句话、选一项或填几项内容时，用[对话框与菜单](./ui-service)，代码更少，加载了资源包的玩家也会看到同样风格的面板。

本页和下面几页的类还是实验性的，以后的 7.x 版本可能修改。

## 第一个页面

每点一次按钮，标题里的数字加 1：

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Counter.java#counter

![加一按钮上方显示计数 0](./layout/count.webp)

页面自己不会变化。玩家点击以后，`on` 给出新的状态，框架用新的状态再调用一次 `view`：

![状态 0 交给 view 生成页面，玩家看到 Count 0，点击 Add 得到 1，on 返回新状态 1，再交给 view。](./layout/page-loop.svg)

- 按钮的第二个参数是点击后交给 `on` 的值。
- `UiPage.next(状态)` 显示新页面，`UiPage.end()` 关闭。
- 等待数据库、超时和出错时的做法，与[连续页面](./ui/pages)相同。

`UiService` 怎样取得，见[获取服务](./ui-service#obtaining-the-service)。示例里的 `plain` 是 `Text.plain`，`text`、`row`、`column` 是 `Node` 的静态方法，用静态导入引入。

## 没有资源包的玩家 {#普通对话框}

只有使用 Java 版 26.3（自 v7.19.0 起也包括 26.4 和 26.4.1）、并且加载了 UltiTools 资源包的玩家能看到上图的样子。其他玩家看到普通对话框，里面是同样的文字和按钮，但没有颜色、图标和排版。

- 每页最多 8 段文字和 8 个按钮，更多的内容自动分页。
- 想自己决定普通对话框的内容时，把一个动作值相同的 `Choice` 传给 `fallback(...)`。
- 页面太大、放不下或绘制出错时，也显示普通对话框，日志里有警告。大小的上限见[页面大小](./layout-parts#page-size)。

自己测试时，重新进服并接受资源包，再打开页面。

## 直接显示

只需要玩家点一次时，不用 `UiPage`：

```java
Layout<String> page = Layout.<String>builder(plain("Order"))
        .root(Controls.button(plain("Save"), "save", Tone.SUCCESS))
        .build();
UiSession<String> session = ui.show(player, page);
```

`session.result()` 得到 `"save"`，用法见[会话怎样结束](./ui-service#how-a-session-ends)。

## 连续点击 {#page-clicks}

换页后的 0.3 秒内，点击不生效，避免误点新页面上的按钮。「加一」这样的按钮需要连点时，给它一个键：

```java
Controls.button(plain("Add"), 1).key("add")
```

- 键在一页里不能重复。按钮的含义变了，例如换成另一件商品，就要换一个键。
- 键和位置都没有变，连点才有效。标题变成两行这样的变化也会让按钮移动。具体条件见[连续点击的条件](./layout-parts#clicks)。
- 翻页器、步进器和数量条自己会生成键。一页里有两个同类控件时，给它们不同的键。
- 动作需要等待时，连点只执行一次。
- 每个 tick 只处理一次点击，服务器卡顿时会少算。需要准确的数量时，用[表单](./layout-forms)里的输入框。

购买这类操作仍然要按订单编号去重。

## 显示很长的文字 {#paged-body}

<Badge type="info" text="7.16+" /> `PagedBody` 按页面的实际宽度换行，把长文字分成几页：

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Reader.java#reader

- 状态是这一页从第几个字符开始。只能使用 0 和 `nextStart()` 给出的值，其他数字可能抛出 `IllegalArgumentException`。
- 要能返回上一页，把经过的起点也存进状态。
- 示例给文字留了 100 像素高，下面放「下一页」按钮。
- 文字里的链接和悬停提示会丢掉，请另外放一个按钮。

## 客户端的限制 {#vanilla-limits}

- 打开页面后，玩家按两次 Tab 再按回车，会点中页面里第一个可以点击的控件。不要把删除和付款放在第一个。
- 输入框不能遮住密码，也不能边输入边检查或筛选。
- 拖动滑块时，服务器收不到数值，所以别的内容不能跟着变。要跟着变，用 `Controls.quantityBar`。
- 滑块的范围很大而步长很小时，玩家可能选不到某个值。例如宽 110 像素、范围 0 到 100，步长可以是 1。需要更细时，用输入框。
- 斜体、下划线和删除线无法绘制，整页会改用普通对话框。
- 客户端自己翻译的文字（例如直接使用物品的翻译键）可能显示成键名。请先在服务器上按玩家的语言翻译好。自 v7.17.0 起，物品名可以用 [`ItemNames`](../essentials/items#item-names) 取得。
- 按钮上的文字要短。普通对话框的按钮只有一行，太长会滚动。
- 页面上重新绘制表单时，玩家正在输入的最后几个字可能丢失。

## 各页内容 {#pages}

| 页面 | 回答的问题 |
|---|---|
| [页面排版](./layout-guide) | 怎样把内容摆到想要的位置 |
| [组件](./layout-components) | 有哪些现成的按钮、列表和图表，怎样写 |
| [表单排版](./layout-forms) | 怎样给表单加页头、按钮和自己的样式 |
| [自定义组件](./layout-custom) | 怎样改颜色和主题，怎样自己写组件 |
| [发布自己的组件库](./layout-library) | 怎样把自己的组件交给别人用 |
| [图片与动画](./layout-images) | 怎样把自己的图片放进页面 |
| [部件与限制](./layout-parts) | 部件的名称，大小和数量的上限 |

服主怎样打开、关闭面板，见[界面与物品运维](../server/ui-and-items)。

## 旧链接去哪了 {#moved}

从旧链接点进来，页面会自动跳到新的位置。没有自动跳转时，从这里点过去：

| 原来的小节 | 现在的位置 |
|---|---|
| 状态与动作 | [第一个页面](#第一个页面){#状态与动作 .moved-anchor} |
| 第一版的已知限制 | [表单的尺寸](./layout-parts#forms){#framework-limits .moved-anchor} |
| 显示限制 | [客户端的限制](#vanilla-limits){#display-limits .moved-anchor} |
