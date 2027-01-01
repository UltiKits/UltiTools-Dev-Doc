# 共享服务

共享服务让别的模块或插件调用你的对象，并拿到返回值。它用的是 Bukkit 的 `ServicesManager`，模块和外部插件之间都可以用。只想通知「某件事发生了」时，用[模块事件总线](./module-eventbus)。

## 接口放在哪里 {#service-interface}

把对外的方法写成一个接口。双方必须用同一个接口类，所以它只能放在一个 JAR 里：

| 谁提供 | 谁使用 | 接口放在 |
|---|---|---|
| 模块 | 模块 | 提供的模块里 |
| 外部插件 | 模块 | 外部插件里，模块在 `plugin.yml` 里用 `depend:` 或 `softdepend:` 写上它 |
| 模块 | 外部插件 | 外部插件里，或双方都依赖的另一个插件里。模块同样要写 `depend:` 或 `softdepend:` |
| 外部插件 | 外部插件 | 提供的插件里，使用的插件依赖它 |

外部插件不能使用模块 JAR 里的类。

::: danger 不要把接口打包进使用方的 JAR
两份接口是两个不同的类，查找会得到 `null`，没有其他提示。在构建文件里把依赖写成 `provided`。
:::

## 提供服务 {#providing}

<<< @/../examples/src/main/java/com/ultikits/docs/market/Quotes.java

<<< @/../examples/src/main/java/com/ultikits/docs/market/QuoteService.java

- 模块传入 `UltiTools.getInstance()`，因为模块不是 Bukkit 插件。外部插件传入自己。
- 模块一定要写 `@PreDestroy`。不写的话，模块卸载后别人还能查到旧的对象。
- `register` 和 `unregister` 要在服务器线程上调用。启动时创建的 [Bean](./ioc-container) 满足这一点。

## 使用服务 {#using}

把用到接口的代码单独放在一个类里：

<<< @/../examples/src/main/java/com/ultikits/docs/market/QuoteClient.java

提供方不一定安装了时，先按名称检查，再用这个类：

<<< @/../examples/src/main/java/com/ultikits/docs/market/QuoteBoard.java#use

::: warning 直接调用 load 不够
没有安装提供方时，接口类也不存在，`load(Quotes.class)` 会抛出 `NoClassDefFoundError`，而不是返回 `null`。提供方是必需的依赖时，不用按名称检查。
:::

- 每次用的时候再查找，不要把对象存进字段。提供方卸载或换了新的以后，存下来的还是旧的。
- 有几个提供方时，得到 `ServicePriority` 最高的。
- 启动时可能还查不到。模块之间用 [`@PluginDependency`](./module-dependencies) 让提供方先加载。外部插件在所有模块之后才启动，所以模块要等到执行命令或收到事件时再查找。

## 游戏内邮件 <Badge type="info" text="7.15+" /> {#game-mail}

框架定义了邮件的接口 `GameMailService`。可以直接注入它，不用自己查找，每次调用都会找到当前的邮件服务：

```java
if (!mail.isAvailable()) {
    return false; // 没有安装提供邮件的模块或插件
}
MailResult result = mail.sendMailTo(null, "Market", playerId,
        "Your order", "Thank you!", item);
return result == MailResult.SENT;
```

只有 `SENT` 表示对方收下了。其他结果都要把物品还给玩家。在服务器线程上调用。

提供邮件时，实现这个接口，用 `GameMailService.class` 像上面那样注册和注销。请重写 `sendMailTo`，按 UUID 保存。默认的实现只知道玩家的名字，查不到时返回 `UNKNOWN_RECEIVER`。不确定有没有保存时要抛出异常，不要返回结果，因为对方会把物品还给玩家。

## 旧链接去哪了 {#moved}

打开旧链接时，可以在这里找到原来的内容。

| 现在的页面 | 原来的标题 |
|---|---|
| 本页 | [提供服务](#providing){#提供服务 .moved-anchor}、[使用服务](#using){#使用服务 .moved-anchor} |
