# 共享服务

服务是由一个模块或插件提供、供其他模块或插件调用的对象。共享服务使用 Bukkit API 的 `ServicesManager`。它在 UltiTools 模块与外部插件之间双向可用，不需要 UltiTools 专用的注册方式。

如果只是通知某件事已经发生，不需要返回结果，请改用[模块事件总线](./module-eventbus)发布事件。

## 服务接口 {#service-interface}

以接口发布服务，把实现留在提供服务的模块或插件里。提供方和使用方必须加载同一个接口类。接口放在哪里取决于谁使用它：

| 提供方 | 使用方 | 接口所在的 JAR |
|---|---|---|
| 模块 | 模块 | 提供方模块。所有模块共用一个类加载器。 |
| 外部插件 | 模块 | 外部插件。模块在自己的 `plugin.yml` 中用 `depend:` 或 `softdepend:` 列出该插件。 |
| 模块 | 外部插件 | 外部插件，或双方都声明依赖的另一个插件。模块在自己的 `plugin.yml` 中用 `depend:` 或 `softdepend:` 列出包含接口的插件。外部插件不能加载模块 JAR 中的类。 |
| 外部插件 | 外部插件 | 提供方插件。使用方把它声明为依赖。 |

在使用方的构建中以 `provided` 作用域引入包含接口的 JAR，不要把接口打包进使用方。对服务器来说，另一份副本可能是不同的类，此时查找返回 `null`。

## 提供服务

提供游戏内邮件的模块可在实现 `GameMailService` 的 Bean 中调用 `Bukkit.getServicesManager().register(GameMailService.class, this, UltiTools.getInstance(), ServicePriority.Normal)`，卸载时注销同一实例。其他模块和外部插件调用 `Bukkit.getServicesManager().load(GameMailService.class)`，确认结果不为 `null` 后再调用 `isAvailable()`。注入得到的始终是框架的后备实现，即使已安装邮件模块，`isAvailable()` 也返回 `false`。

在 Bean 就绪时注册服务，在 Bean 销毁时注销同一个对象：

```java
package com.example.quotes;

public interface Quotes {
    String quoteOfTheDay();
}
```

```java
@Service
public class QuoteService implements Quotes {
    @PostConstruct
    public void offer() {
        Bukkit.getServicesManager().register(Quotes.class, this, UltiTools.getInstance(), ServicePriority.Normal);
    }

    @PreDestroy
    public void withdraw() {
        Bukkit.getServicesManager().unregister(Quotes.class, this);
    }

    @Override
    public String quoteOfTheDay() {
        return "Measure twice, cut once.";
    }
}
```

`register` 需要一个 Bukkit 插件作为所有者。模块不是 Bukkit 插件，因此传入 `UltiTools.getInstance()`。外部插件传入自身：在服务中注入 `Plugin`，见[插件注入类型](./external-plugin-api#plugin-injection)。

Bukkit 只在所有者被禁用时移除注册。模块服务的所有者是 UltiTools，因此仅卸载该模块时，Bukkit 不会移除服务。模块中必须保留 `@PreDestroy` 方法。模块卸载时框架会调用它，模块在启动后续步骤中失败时也会调用。在外部插件中，它会在插件与 UltiTools 断开连接时撤下服务。

每次注册都会触发服务器事件，因此请在服务器主线程上调用 `register` 和 `unregister`。模块启动时创建的单例服务满足这一要求。

## 使用服务

每次需要时再查找服务，并处理服务不存在的情况。把引用接口的代码放在单独的类中：

```java
/** The only class in the consumer that refers to Quotes. */
final class QuoteClient {
    private QuoteClient() {
    }

    static String quoteOrNull() {
        Quotes quotes = Bukkit.getServicesManager().load(Quotes.class);
        return quotes == null ? null : quotes.quoteOfTheDay();
    }
}
```

调用这个类之前，先按名称检查服务是否已提供：

```java
boolean offered = Bukkit.getServicesManager().getKnownServices().stream()
        .anyMatch(type -> type.getName().equals("com.example.quotes.Quotes"));
String quote = offered ? QuoteClient.quoteOrNull() : null;
player.sendMessage(quote == null ? "No quote is available." : quote);
```

没有人注册服务，以及可选的提供方没有安装，这两种情况下该示例都能正常运行。两者的区别是：只有接口类能够加载时，`load` 才会返回 `null`。如果接口位于提供方的 JAR 中，而提供方没有安装，`load(Quotes.class)` 会在判断 `null` 之前抛出 `NoClassDefFoundError`。按名称检查不会加载接口。

如果提供方是必需依赖，接口始终存在，可以不按名称检查，直接调用 `QuoteClient`。

不要把返回的对象保存在字段中。提供方模块卸载后，该对象仍然存在，但模块已不再运行；保存的引用还会让你用不到替换后的服务。多个提供方注册同一个接口时，`load` 返回 `ServicePriority` 最高的一个。

`ServicesManager` 不保证提供方的启动顺序。模块之间请用 `@PluginDependency` 声明提供方，使它先加载，见[模块加载顺序](./module-dependencies)。依赖 UltiTools 的外部插件在所有模块加载之后才启用，因此模块在 `registerSelf()` 或 `@PostConstruct` 中找不到它们的服务。请在命令或事件需要时再查找。
