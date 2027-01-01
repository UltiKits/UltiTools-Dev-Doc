# 注册配方

<Badge type="info" text="7.10+" /> 用 `RecipeService` 添加合成配方。模块卸载或外部插件断开时，框架会去掉它们。服主执行 `/minecraft:reload` 以后，框架会重新加上。

## 添加配方 {#register}

<<< @/../examples/src/main/java/com/ultikits/docs/items/CompassRecipe.java

这个类是一个 [Bean](../../advanced/ioc-container)，模块加载时就会创建。外部插件也可以在 `onEnable()` 里取得服务并注册：

```java
UltiToolsAPI.connect(this);
RecipeService recipes = UltiToolsAPI.getBeanRegistry(this).getBean(RecipeService.class);
```

- 所有方法都在服务器线程上调用。
- 熔炉、切石机等其他 Bukkit 配方也可以注册。
- 注册以后不要再改配方对象，重新加载时还要用它。
- 尽量在加载时注册。有玩家在线时，每次添加或去掉配方，服务器都要保存全部在线玩家，并重新发送数据。

`recipes.unregister(key)` 去掉自己添加的配方。要替换一个配方，先去掉旧的，再注册新的。

## 注册失败 {#failures}

| 异常 | 原因 |
|---|---|
| `IllegalStateException` | 键已经被占用、所有者已经卸载，或不在服务器线程上 |
| `IllegalArgumentException` | 配方没有键，或服务器不接受这个配方 |

没有处理的异常会让模块加载失败，或让外部插件连接失败。

数据包也可能用了同一个键。服务器启动时数据包先加载，你的注册就会失败。没有这个配方也能工作时，请捕获 `IllegalStateException`。如果是重新加载时才出现同一个键，保留数据包的配方，并记一条警告；键空出来以后，你的配方会恢复。

## 自动合成器 {#crafters}

自动合成器会记住上一次的结果。去掉或替换配方以后：

- 配方换成了书本复制这类特殊配方时，合成器会停下，避免毁掉原料。
- 添加配方之前已经试过的原料，合成器仍然认为不能合成。

请服主执行 `/minecraft:reload`。这个命令也会去掉别的插件直接用 Bukkit 添加的配方，那些插件不会自己补上时，要重启服务器。玩家正开着工作台时，要重新摆一次原料才能看到变化。

## 直接使用 Bukkit 时 {#bukkit}

改用 `RecipeService` 后，要删掉自己写的重新加载监听器，否则同一个键会注册两次。

如果仍然直接调用 `Bukkit.addRecipe` 或 `removeRecipe`，有玩家在线时请先调用 `Bukkit.savePlayers()`，否则玩家最近的进度可能丢失。停服过程中不要去掉配方。`/minecraft:reload` 也会去掉这样添加的配方，框架不会帮你加回来。
