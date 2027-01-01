# 设置的类型

字段声明成什么类型，服主就按什么格式填写。类型选得准，写错时框架能指出是哪个键，你也不用自己解析文字。模块和外部插件都能用。

## 选择类型 {#choosing}

| 要存的内容 | 字段类型 | 文件里的写法 |
|---|---|---|
| 开关 | `boolean` | `true` |
| 数量、概率 | `int`、`long`、`double` | `3`、`0.5` |
| 多长时间 | [`Duration`](#durations) <Badge type="info" text="7.13+" /> | `1h30m` |
| 发给玩家的文字 | [`ConfigText`](#config-texts) <Badge type="info" text="7.13+" /> | `'&a欢迎 {player}'` |
| 命令、网址等其他文字 | `String` | `"spawn"` |
| 几种选择之一 | [你的枚举](#enums) | `both` |
| 材料、粒子 | [`Material`、`Particle`](#enums) | `DIAMOND` |
| 声音、药水效果、附魔 | [`Sound` 等注册表类型](#registry-values) <Badge type="info" text="7.10+" /> | `minecraft:block.chest.open` |
| 多个同类的值 | [`List`、`Set`、`Map`](#collections) | 见下文 |
| 一组有固定字段的值 | [record](./records) <Badge type="info" text="7.10+" /> | 见 record 页 |
| 一个位置 | [`Location`](#saved-locations) | 由命令写入 |
| 物品 | [`String`](#items) | 由命令写入 |
| 你自己的类 | [转换器](../../advanced/config-converters) | 由你决定 |

框架不认识的类型会让模块不加载，外部插件的连接失败，配置文件不会被改动。

## 写错时怎么处理 {#wrong-values}

- 整个设置读不出来时，用字段的默认值，并警告一次。文件不改。
- 列表或映射里有一条读不出来时，跳过这一条并警告，其余照常使用。
- 警告里写明文件、键、需要的类型和原来的文字。键的名字看起来像密码或令牌时，不显示原来的文字。

::: info 文字要加引号
没加引号的 `12:00` 会被 YAML 读成 `720`，`0123` 读成 `83`，`1.10` 读成 `1.1`。声明为 `String` 或 `ConfigText` 的设置遇到这种情况会警告。请在设置的注释里提醒服主加引号。
:::

## 时长 <Badge type="info" text="7.13+" /> {#durations}

用 `java.time.Duration`，服主自己写单位：

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/TypesConfig.java#duration

```yaml
warmup: 5s
```

- 单位有 `w`（周）、`d`（天）、`h`（小时）、`m`（分钟）、`s`（秒）、`ms`（毫秒），只用小写。
- 从大到小写，每个单位最多一次，中间不加空格，例如 `1h30m`。`0` 不用写单位。
- 不能是负数。程序写入的时长要是整毫秒，计算出来的值先用 `truncatedTo(ChronoUnit.MILLIS)`。
- 允许不填时，把默认值写成 `null`。
- 模块要声明 `api-version: 71300`。外部插件需要服务器上的 UltiTools 是 7.13.0 或更高。

限制长短不能用 `@Range`，要[重写 `check`](../../advanced/config-validation#check)。用作[任务间隔](../../advanced/scheduled-tasks)或[命令冷却](../command/guards#cooldown-from-config)时，必须是整秒。

### 没写单位的旧数字 {#bare-numbers}

把以秒计数的 `int` 改成 `Duration` 后，旧文件里还是 `30`。框架不知道它的单位，会改用默认值。用 `bareNumber` 说明原来的单位，旧文件就能继续用：

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/TypesConfig.java#bare-number

可以填 `MILLISECONDS`、`TICKS`、`SECONDS`、`MINUTES`、`HOURS`、`DAYS`。文件里的 `30` 保持不变，服主也可以改成 `1m`。

::: warning 列表、映射和 record 里的旧数字会被跳过
`bareNumber` 只对字段本身有效。这些地方的 `30` 会让那一条被跳过，在 record 里会让整个 record 读不出来。请在发布说明里告诉服主补上单位。
:::

`bareNumber` 不能和你自己的 `Duration` 转换器一起用。

## 带颜色和占位符的文字 <Badge type="info" text="7.13+" /> {#config-texts}

服主写、玩家看的文字用 `ConfigText`：

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/TypesConfig.java#text

```yaml
join-message: '{player} 进入了服务器'
rules:
- '&7友善待人'
- '<gold>不要破坏别人的建筑'
```

怎样传入 `{player}` 并发送，以及服主能用哪些颜色和标签，见[服主书写的文字](../messages#config-text)。

- 提醒服主每段文字都用单引号括起来。文字里的单引号要写两个：`'It''s {player}'`。
- 没有值的键（`join-message:`）是空文字，不是 `null`。
- 多行文字用 `List<ConfigText>`，一项一行。[面板](../../advanced/panel-integration#module-configuration)不显示含换行的文字。
- 单个 `ConfigText` 不能加 `@Size`、`@Pattern`、`@NotEmpty`。
- 模块要声明 `api-version: 71300`。

### 从 `String` 改过来 {#string-to-config-text}

旧文件不用改，但有三点不同：

- 文件里的颜色码、标签和 `{名称}` 现在会生效。删掉你自己的替换代码，改用 `with` 传值。
- 没有值的键以前是 `null`，现在是空文字。
- 列表里只写了 `-` 的空项以前会被跳过，现在是空文字。

## 枚举 {#enums}

你自己的枚举和 `Material`、`Particle` 等 Bukkit 枚举，都按常量名保存。读取时不分大小写，忽略首尾空格，所以 `both` 和 `BOTH` 相同。写错时，警告会列出可用的名称，最多 20 个。

## 声音、药水效果等注册表类型 <Badge type="info" text="7.10+" /> {#registry-values}

直接声明成 Bukkit 的类型，不用自己查找：

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/TypesConfig.java#registry

服主可以写 `minecraft:block.chest.open`，省略 `minecraft:`，或写 `BLOCK_CHEST_OPEN` 这样的常量名，不分大小写。改过名的旧常量读不出来，例如 `SLOW` 要写成 `slowness`。

支持的类型：

- `Sound`、`PotionEffectType`、`Enchantment`、`Attribute`、`Biome`、`DamageType`、`GameEvent`、`Fluid`。
- `Structure`、`StructureType`、`Art`、`MusicInstrument`、`JukeboxSong`、`PatternType`、`TrimMaterial`、`TrimPattern`。
- `Villager.Profession`、`Villager.Type`、`Cat.Type`，以及 `Chicken`、`Cow`、`Frog`、`Pig`、`Wolf` 的 `Variant`。

资源包里自己加的声音不在服务器的注册表里，用 `String` 保存它的键。面板不能编辑注册表类型的设置。

## 数字 {#numbers}

- 整数设置不接受 `3.5`，也不接受超出范围的数。带引号的 `'30'` 可以读成整数。
- `float` 只接受位数少的小数，例如 `0.03`。`0.123456789` 会被拒绝，需要更多位数时用 `double`。
- 金额不要用 `double` 计算，见[金额](../data/entities#money)。
- 没有值的键在 `int` 上用默认值，在 `Integer` 上是 `null`。

## 列表与映射 {#collections}

- 写出元素的类型，例如 `List<String>`、`Map<Material, Double>`。框架会检查每一项。
- 映射的键可以是 `String`、数字、枚举和 `UUID`。`UUID` 要写满 36 个字符。
- 映射里的键是一个整体，键里的 `.` 不表示层级。
- `null` 的列表项会被跳过。映射里的 `null` 值会保留，你的代码要能处理。
- 设置在文件里只写了名字、没有内容（`prices:`）时，字段是 `null`，不是空映射。可以让读取方法返回 `prices == null ? Map.of() : prices`，在 `check` 里也通过它读取。

## 保存的位置 {#saved-locations}

`Location` 用 `world_key` 记录世界，例如 `minecraft:the_nether`，而不是世界的文件夹名：

- 要手工换到另一个世界，就改 `world_key`。只改 `world` 不起作用。正确的值可以从那个世界里另一个已保存的位置复制。
- 6.x 保存的位置只有 `world`，仍然能读。
- 那个世界没有加载时，位置读不出来，设置用默认值，列表和映射里的这一条被跳过。加载世界后要重载。

单独的 `World` 字段存的是世界名。

## 物品 {#items}

字段声明成 `String`，存 `ItemStackUtils` 生成的文字：

```java
config.changeAndSave("reward", ItemStackUtils.serializeItemOrThrow(item));
ItemStack reward =
        ItemStackUtils.deserializeItemOrThrow(config.getReward());
```

名称、说明行和自定义数据都会保留。转换失败时，这两个方法 <Badge type="info" text="7.10+" /> 抛出 `ItemSerializationException`。礼包这类由服主创建的文件，见[代管服主的文件](./operator-files#items)。
