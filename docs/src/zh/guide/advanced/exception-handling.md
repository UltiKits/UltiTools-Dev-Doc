# 异常与拒绝

本页说明两件事：方法出错时怎样返回一个后备值，以及怎样告诉玩家「不行」。

| 情况 | 做法 |
|---|---|
| 读文件失败，用空列表代替就行 | 在方法上写 [`@ExceptionCatch`](#basic-usage) |
| 玩家的家已经满了 | 抛出 [`Refusal`](#refusals) |
| 数据库断开，没有合适的后备值 | 不处理，让异常抛出去 |

## 返回后备值 {#basic-usage}

<<< @/../examples/src/main/java/com/ultikits/docs/market/PriceFiles.java#read

文件读不了时，调用方得到空列表，日志里有一条警告。编译器不知道这件事，所以仍然要写 `throws IOException`。

方法要写在由框架创建的类里，例如 `@Service` 类。

| 属性 | 默认值 | 作用 |
|---|---|---|
| `value` | `Exception.class` | 捕获哪些异常，包括它们的子类 |
| `defaultValue` | 空 | 返回什么，见[后备值](#default-values) |
| `handler` | 空 | 由[另一个 Bean](#handler) 决定返回什么 |
| `silent` | `false` | `true` 表示不在日志里警告 |

- 尽量写出具体的异常。默认会把程序错误，例如 `NullPointerException`，也变成后备值。
- 只看抛出的异常，不看它的原因。写了 `IOException.class` 时，包着 `IOException` 的 `RuntimeException` 不会被捕获。
- `Error` 不在默认范围内。
- `silent = true` 只去掉日志里的警告。服主开启了错误上报时，异常仍会上报。

::: danger 和 @Transactional 写在同一个方法上时，出错也会提交
异常已经变成后备值，事务看到的是正常返回，之前的写入会保存下来。需要撤销时，不要在这个方法上写 `@ExceptionCatch`，在调用它的地方捕获异常。
:::

### 后备值 {#default-values}

| `defaultValue` | 返回 |
|---|---|
| 不写 | 对象是 `null`，数字是 0，`boolean` 是 `false` |
| `"empty"` | 空的 `String`、数组、`List`、`Set`、`Map`、`Collection` 或 `Optional` |
| `"true"`、`"false"`、`"null"` | 对应的值 |
| 数字，例如 `"10"` | `int`、`long`、`float`、`double` 和它们的包装类型。写错时返回不写时的值 |
| 其他文字 | 方法返回 `String` 时原样返回 |

::: warning 返回 String 的方法不能用 "true"、"false"
它们总是变成布尔值，不分大小写，和 `String` 对不上，调用时会抛出异常。`LinkedList` 这类具体的集合类也不能用 `"empty"`。
:::

### 自己决定返回什么 {#handler}

写一个实现 `ExceptionHandler` 的 Bean，用它的名称引用：

<<< @/../examples/src/main/java/com/ultikits/docs/market/DefaultPrices.java

<<< @/../examples/src/main/java/com/ultikits/docs/market/PriceFiles.java#handler

它返回什么，调用方就得到什么，`defaultValue` 不再使用。返回值的类型要和方法一致。方法返回 `int` 这类基本类型时不能返回 `null`。它抛出的异常会传给调用方。名称写错时，日志里有警告，返回 `defaultValue`。

`supports` 和 `getOrder` 在这里没有作用。

### 不生效的情况 {#not-applied}

| 情况 | 结果 |
|---|---|
| 对象是你自己 `new` 的 | 异常照常抛出，没有提示。用 [`registerSingleton`](./ioc-container#manual) 注册它时抛出异常 |
| `private`、`static` 或 `final` 方法 | 异常照常抛出，日志里有警告 |
| 类是 `final` 或 `sealed` | 模块不加载 |
| 只写在接口的方法上 | 异常照常抛出，日志里有警告。写到实现类的方法上 |

写在类上时，对这个类里声明的方法都有效。方法上另外写了就用方法上的。子类没有重写的方法，仍按父类的注解处理。

## 拒绝 <Badge type="info" text="7.13+" /> {#refusals}

答案是「不行」时，在服务里抛出 `Refusal`，里面是给玩家看的一句话：

<<< @/../examples/src/main/java/com/ultikits/docs/town/HomeService.java#refuse

它不是故障。真的出错时，例如数据库断开，让原来的异常抛出去。

| 抛出的位置 | `Refusal` | 其他异常 |
|---|---|---|
| 命令方法，或它调用的服务 | 发送者看到这句话，没有错误日志，冷却不开始 | 发送者看到报错，记录日志，冷却开始 |
| 箱子界面图标的动作 | 玩家在聊天栏看到这句话，界面不关闭 | 只记录日志 |
| [`@Transactional`](./declarative-transactions#rollback-rules) 方法 | 撤销，除非 `noRollbackFor` 写了它 | 按规则撤销 |
| `@ExceptionCatch` 方法 | 传给调用方，除非 `value` 写了它 | 符合 `value` 时捕获 |

拒绝时如果又出了故障，例如事务撤销失败，那个故障会记录在日志里。

在命令里怎样用，见[检查权限和条件](../essentials/command/guards#refusals)。

### 要自己发送的地方 {#uncaught-refusals}

定时任务、事件监听器、[`UiSession#result()`](./ui-service#threads) 的回调和 `SlotContainer` 的回调里，`Refusal` 只是普通异常，玩家看不到。在那里捕获它：

```java
try {
    homes.save(player, name);
} catch (Refusal refusal) {
    messages.send(player, refusal.getText());
}
```

::: danger 在 future 的回调里抛出，会完全消失
`thenAccept` 这类回调里抛出的 `Refusal`，玩家看不到，日志里也没有。请在回调里直接发送这句话。
:::

在[异步命令](../essentials/command/async)里也可以对 future 调用 `join()`，这时 `Refusal` 会传给命令，照常显示。只把 future 返回没有用。

### 自己的 catch 会接住它 {#own-catch}

`catch (Exception e)` 也会接住 `Refusal`。要让它继续传出去，在前面加一段：

```java
} catch (Refusal refusal) {
    throw refusal;
} catch (Exception e) {
```

要用 `@ExceptionCatch` 捕获它，把两个类都写出来，因为 `value` 会替换默认值：

```java
@ExceptionCatch(value = {Exception.class, Refusal.class},
        defaultValue = "false")
```

## 旧链接去哪了 {#moved}

打开旧链接时，可以在这里找到原来的内容。

| 现在的页面 | 原来的标题 |
|---|---|
| 本页 | [基本用法](#basic-usage){#基本用法 .moved-anchor}、[注解属性](#basic-usage){#注解属性 .moved-anchor}、[捕获特定异常](#basic-usage){#捕获特定异常 .moved-anchor}、[静默模式](#basic-usage){#静默模式 .moved-anchor}、[错误上报](#basic-usage){#错误上报 .moved-anchor}、[默认返回值](#default-values){#默认返回值 .moved-anchor}、[自定义异常处理器](#handler){#自定义异常处理器 .moved-anchor}、[方法要求](#not-applied){#方法要求 .moved-anchor}、[完整示例](#basic-usage){#完整示例 .moved-anchor}、[相关文章](#basic-usage){#相关文章 .moved-anchor} |
| 数据库出错时 | [SQL 语句失败](../essentials/data/errors#sql-cause){#failed-sql-statements .moved-anchor} |
