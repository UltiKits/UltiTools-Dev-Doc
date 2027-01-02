---
description: "IoC 容器的少见情况，例如到哪里查找 Bean。一般的模块用不到，遇到问题时再查。"
---

# 容器细节

本页列出 [IoC 容器](../ioc-container)里少见的情况。一般的模块用不到。

## 查找的范围 {#scope}

每个模块和每个连接的外部插件都有自己的容器，它的上级是框架的容器。查找一个 Bean 时，自己的容器里没有才去上级查找。自己的容器里有几个并列的候选时直接报错，不再去上级查找。

- `getBeansOfType` 和 `getOrderedBeansOfType` 只看自己的容器，也不包含只用 `registerType` 绑定的对象。一个 Bean 有几个名称时，前者每个名称各有一项。
- 注入 Bukkit 的 `CommandExecutor`、`TabExecutor` 或 `TabCompleter` 时，不会得到框架自己的对象。你的容器里没有时就是没有。

## 名称和替换 {#names}

`@Bean(name = {"json", "gson"})` 给同一个对象两个名称。用 `registerSingleton` 再注册一个已有的对象，也只是多一个名称，`@PostConstruct` 不会再运行。

用同一个名称注册另一个对象会替换原来的。原来的对象没有别的名称时，容器不再管它，也不会调用它的 `@PreDestroy`。

用不同名称注册同一个类的两个对象后，按这个类查找得到后注册的那个。按名称可以分别取得。

`@Bean` 方法返回框架容器里的对象时，也只是多一个名称。你的模块卸载时不会清理它。

## 互相需要的 Bean {#cycles}

A 和 B 在字段里互相需要对方时，框架先创建 A，再创建 B，把还没准备好的 A 交给 B。所以 B 的 `@PostConstruct` 里不要调用 A。别的线程也可能在 A 准备好之前就拿到 B。

下面的情况解决不了，会抛出异常：

- 在构造器里互相需要。
- 分别用 `registerSingleton` 注册两个互相需要的对象。

## 线程 {#threads}

查找 Bean 可以在任何线程上进行。查找时如果要创建它，构造器和 `@PostConstruct` 就在这个线程上运行，框架不切换到服务器线程。同一个容器一次只创建一个 Bean，另一个线程要用它时会等到准备好。

Bean 本身是不是线程安全，由你的代码决定。

容器开始关闭后，创建或注册 Bean 会抛出 `ContainerException`。

## 由你提供实例 <Badge type="info" text="7.5+" /> {#extensions}

框架默认自己调用构造器。让别的语言或库的写法也能用时，例如已经有一个现成的单例对象，可以实现 `BeanInstantiationExtension`：

```java
public final class ExistingClock implements BeanInstantiationExtension {
    @Override
    public Object existingInstance(Class<?> type) {
        return type == GameClock.class ? GameClock.INSTANCE : null;
    }
}
```

类和它的无参构造器都要是 `public`。再在 JAR 里放一个文件 `META-INF/services/com.ultikits.ultitools.context.BeanInstantiationExtension`，每行写一个实现类的全名。

- 返回 `null` 表示不处理，由框架创建。返回的对象仍会填入字段并运行 `@PostConstruct`。
- 每次查找都新建的 Bean（原型），每次都要返回新的对象，重复返回时创建失败。
- 重写 `constructorCandidates` 可以排除不该用的构造器。只能返回传入列表的一部分，不能是空的。
- 两个方法抛出异常时，这个 Bean 创建失败。找不到或无法创建实现类时，只有一条警告。
- 它们在创建 Bean 的线程上运行，可能同时被几个线程调用。
- 模块主类、插件主类、`@Configuration`、`@ConfigEntity`、`@ContextEntry` 和 `@Bean` 方法不经过它。

::: danger 你提供的实例没有事务
`@Transactional` 和 `@ExceptionCatch` 在这样的对象上不生效，日志里只有一条警告。需要它们时返回 `null`，让框架创建。
:::

所有模块共用一个类加载器。两个模块带有同名的实现类时，都用文件名排在前面的那个 JAR 里的。请在打包时换掉包名。外部插件没有这个问题。

## 上下文连接器 {#context-entry}

模块主类上的 `@ContextEntry(Connector.class)` 用无参构造器另外创建一个对象，再给模块主类的字段注入一次。这是早期的写法，新模块用 `@Service` 就够了。不要在同一个类上再写 `@Service`，否则会有两个对象。
