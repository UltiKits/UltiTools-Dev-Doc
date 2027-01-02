---
description: "用一行代码找出附近的玩家、实体或区块，按权限筛选，并限制数量。模块和外部插件都能用。"
---

# 玩家、实体与区块选择 <Badge type="info" text="7.6+" />

用一行代码找出附近的玩家、实体或区块：

<<< @/../examples/src/main/java/com/ultikits/docs/market/Crier.java#near

这段代码向 10 格内有权限的玩家发消息，最多 5 人，近的优先。

模块和外部插件都能用，外部插件不用先连接框架。这组 API 还在试验阶段，以后的 7.x 版本可能有调整。

## 可以查什么 {#queries}

| 查询 | 结果 | 顺序 |
|---|---|---|
| `Players.online()` | 在线玩家 | 名字 |
| `Players.withPermission(node)` | 有某个权限的在线玩家 | 名字 |
| `Players.visibleTo(viewer)` <Badge type="info" text="7.10+" /> | `viewer` 能看到的在线玩家，包括自己。看不到隐身的玩家。`viewer` 离线时没有结果，控制台能看到所有人 | 名字 |
| `Players.near(location, radius)` | 附近的在线玩家 | 从近到远 |
| `Entities.near(location, radius)` | 附近已加载的实体，包括玩家 | 从近到远 |
| `Entities.type(type)` | 某种类型的已加载实体 | UUID |
| `Entities.inWorld(world)` | 某个世界里已加载的实体 | UUID |
| `Chunks.inRadius(location, radius)` | 周围一个正方形里已加载的区块，半径以区块计算 | 从近到远 |

距离按球形计算，包括高度。半径是 0 时只找正好在这个位置的玩家和实体，或这个位置所在的区块。查询不会加载区块。

`withPermission` 查的是全服的玩家。只要附近的人时，像上面那样用 `near` 加 `filter`。

::: warning 先写 filter，再写 limit
反过来写，会先取前 5 人，再去掉没有权限的，结果可能更少。
:::

`filter` 里的条件可能被多次调用，顺序也不固定。不要在里面修改数据。

## 线程 {#threads}

只能在服务器线程上查询，否则抛出 `IllegalStateException`。

结果里是真正的玩家和实体对象，在后台线程上不能使用它们。先取出需要的数据，再交给后台：

<<< @/../examples/src/main/java/com/ultikits/docs/market/Crier.java#background

## 保存结果 {#results}

| 写法 | 得到什么 |
|---|---|
| 把 `Players.near(…)` 存进变量 | 每次使用都重新查询 |
| `…snapshot()`、`…toList()` | 这一刻的结果，以后不变 |
| `…first()` | 排在最前的一个，可能没有，用 `toOptional()` 或 `orElse(…)` 取出 |
| `Players.of(uuid)`、`Entities.of(uuid)` | 以后每次使用时再查找这一个。玩家离开后就没有了 |

保存下来的结果里，玩家可能已经离开，实体可能已经消失。

## 旧链接去哪了 {#moved}

打开旧链接时，可以在这里找到原来的内容。

| 现在的页面 | 原来的标题 |
|---|---|
| 本页 | [查询入口](#queries){#查询入口 .moved-anchor}、[线程归属与快照](#threads){#线程归属与快照 .moved-anchor}、[示例](#queries){#示例 .moved-anchor} |
