# 用 record 保存一组值 <Badge type="info" text="7.10+" />

一条自动回复有关键词、回答和概率，一个按钮有物品、位置和权限。把这样的一组值写成 Java 的 record，就能直接当作设置的类型，不需要转换器。模块和外部插件都能用。

## 基本用法 {#basic-usage}

先写 record，每个组件是一个键：

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/AutoReply.java

再把它用作字段、列表元素或映射的值：

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/AutoReplyConfig.java#replies

文件里是这样：

```yaml
replies:
  ip:
    keywords:
    - ip
    - address
    answer: play.example.com
    chance: 100
```

`permission` 是 `null`，所以没有写进文件。让管理员用命令增删条目，见[修改映射里的一条](./saving#map-entries)。

::: danger 以后新增的组件要标 @Nullable
旧文件里没有新的键。不标 `@Nullable` 时，服主已有的条目会全部读不出来。标上以后，新组件是 `null`，由你的代码决定默认值。
:::

## 读取规则 {#rules}

| 情况 | 结果 |
|---|---|
| 键的名字 | 和组件名完全相同。要换一个名字，在组件上写 `@ConfigEntry(path = "click-commands")`，只能是一层，不能有 `.` |
| 缺少一个键，或键后面没有值 | 整个 record 读不出来。标了 `@Nullable` 的组件是 `null`，`ConfigText` 是空文字 |
| 类型不对，例如 `int` 写成 `2.5` | 整个 record 读不出来 |
| 里面的列表或映射有一项读不出来 | 整个 record 读不出来，不会只跳过这一项 |
| 服主多写了别的键 | 警告，但不影响读取。程序写入这个 record 时也会保留它们 |

- 读不出来的列表项或映射条目会被跳过，其余照常使用。设置本身就是一个 record 时，改用默认值。日志写明文件、条目和组件，文件不改。
- 读不出来的条目仍在文件里，命令写入时有一些限制，见[读不出来的条目](./saving#unread-entries)。
- 任何包里的 `@Nullable` 都可以。`int` 这样的基本类型不能标，要用 `Integer`。
- record 里可以再放 record，也可以放[设置能用的其他类型](./types)。它不能作映射的键。
- 程序写入时，没标 `@Nullable` 的组件不能是 `null`。
- 组件上不能写 `comment`。把说明写在整个设置的注释里。

## 检查组件 {#validation}

[校验注解](../../advanced/config-validation)可以直接写在组件上，例如上面的 `@Range`。写错时默认拒绝整个文件；设为 `USE_DEFAULT` 时，整个设置改用默认值，不是只换这一个组件。

自己的规则写在 record 的构造函数里：

```java
public record Reward(String name, int amount) {
    public Reward {
        if (amount <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
    }
}
```

不符合的条目按读不出来处理，异常里的文字会显示在日志里，所以要写得让服主看得懂。

## 修改 record 里的值 {#changing}

record 不能修改，要新建一个再写入：

```java
AutoReply old = config.getReplies().get(name);
AutoReply changed = new AutoReply(
        old.keywords(), newAnswer, old.chance(), old.permission());
config.putOperatorEntry("replies", name, changed,
        EntryPresence.MUST_BE_PRESENT);
```

## 何时不用 record {#when-not}

- 文件里想写成一行文字，例如 `10,64,-20`，用[转换器](../../advanced/config-converters)。
- 类型是普通的类，不是 record，也要用转换器。能改成 record 时，优先改。
- 每一条都需要自己的注释，或由服主各自管理时，用[一个目录放多个文件](../config-file#directory)。
