# 配置文件

本页介绍 UltiTools-API 7.x 的配置。使用 6.x 时，请参阅[归档的 v6.5.0 配置指南](/zh/v6.5.0/guide/essentials/config-file.html)。

## 创建 YAML 配置文件

在 Java 配置类里声明键、默认值和注释。框架读取 `plugins/UltiTools/pluginConfig/<模块名>/` 下的配置，目录名来自模块根 `plugin.yml` 的 `name`。例如，`@ConfigEntity("config/config.yml")` 配合接收路径的构造器，会使用 `plugins/UltiTools/pluginConfig/<模块名>/config/config.yml`。首次初始化时，如果文件不存在，框架按声明的默认值和注释生成文件；已有文件则只在能安全写入时补缺项。这里不需要在 JAR 中放一份同名 YAML。如果 JAR 的 `config/` 下确实带了一份（例如 `src/main/resources/config/config.yml`），只要模块配置目录里还没有这个文件，框架会在初始化配置实体之前把它复制过去；配置实体随后以这份自带文件为起点，只补入其中缺少的设置，而不是按 Java 里的默认值和注释生成文件。

自 v7.2.0 起，[外部插件](/zh/guide/advanced/external-plugin-api#typed-configuration)也能使用相同的实体注解。外部插件的路径相对于 `plugins/<插件名>/`，UltiTools 不为它们复制随包 YAML。上文的模块路径和资源复制规则不适用于外部插件。

## 操作配置文件

### 创建配置文件对象

根据你的配置文件的键值对结构，创建一个类，继承 `AbstractConfigEntity` 类。

<<< @/../examples/src/main/java/com/ultikits/docs/config/SomeConfig.java

下面是一个完整的 7.14 单文件配置类。`@ConfigEntry` 指定 YAML 键和注释，字段初始值就是默认值。示例直接声明访问方法，不需要 Lombok。

```java
package com.example.mymodule.config;

import com.ultikits.ultitools.abstracts.AbstractConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntry;

@ConfigEntity("config/config.yml")
public class ExampleConfig extends AbstractConfigEntity {
    @ConfigEntry(path = "features.chat", comment = "Enable chat features")
    private boolean chatEnabled = true;

    public ExampleConfig(String configFilePath) {
        super(configFilePath);
    }

    public boolean isChatEnabled() {
        return chatEnabled;
    }

    public void setChatEnabled(boolean chatEnabled) {
        this.chatEnabled = chatEnabled;
    }
}
```

::: warning 构造函数要求
构造函数保持廉价、无副作用；验证和保存准备可能构造临时实例。
:::

#### @ConfigEntity

`value` 指定模块配置目录下的相对路径。扫描注册单文件时优先调用 `public MyConfig(String configFilePath)`；没有这个构造器才尝试公开无参构造器，此时 `super("config/config.yml")` 里的路径应与注解一致。

自 v7.8.0 起，扫描注册失败时，错误消息会指出配置类是否缺少这两种构造器，或选中的构造器是否不可访问。如果构造器抛出了异常，消息会显示异常类型。如果类中声明了 `(String)` 构造器，请将它设为公开并修复它抛出的异常。仅添加无参构造器不会改变框架的选择。

自 v7.15.0 起，如果配置实体与 `@ConfigEntity` 指向同一路径，末段不含点，且启动时磁盘和暂存资源中都没有该路径，框架按空目录处理，并在 INFO 日志中列出所有者和路径。已有文件仍可加载。要生成单文件，请使用 `settings.yml` 这样的名称，或在注册前放好无扩展名的文件。服主可以恢复目录和其中的 `.yml` 文件，再执行 `/ul reload`。请保留名称含点的目录，以免重启时被创建为文件。

框架仅扫描直属的 `.yml` 文件，不递归，每个文件用同一个配置类的 `(String)` 构造器实例化。要让新服务器上也有这个目录，把其中的文件放在 JAR 的 `config/` 下，例如 `src/main/resources/config/warps/spawn.yml`：`config/` 下自带的文件会在注册之前复制出来，注册时目录已经存在：

```java
@ConfigEntity("config/warps")
public class WarpConfig extends AbstractConfigEntity {
    @ConfigEntry(path = "enabled")
    private boolean enabled = true;

    public WarpConfig(String path) {
        super(path);
    }
}
```

```java
List<WarpConfig> warps = module.getConfigs(WarpConfig.class);
WarpConfig spawn = module.getConfig("config/warps/spawn.yml", WarpConfig.class);
```

`module` 是当前 `UltiToolsPlugin` 实例。按路径找不到已注册的实体时，`getConfig` 返回 `null`。

自 v7.14.1 起，`/ul reload` 会从已注册目录的列表中移除已删除的文件，读入新增的 `.yml` 文件。部分重载的回复列出已删除和新增但未能读入的文件，控制台列出成功新增的文件。新增文件读入失败时，控制台会注明所属模块或插件和失败原因。修正文件后再次运行 `/ul reload` 即可，无需重启。启动时无法读取的文件仍有使用默认值的条目，`isPresentInFile` 返回 `false`。

删除模块随附的文件后，框架会在下次启动时重新生成该文件。如需长期停用，请使用模块自身的开关或联系作者。外部插件不受影响。

模块可以在 `onReload` 或 `@OnConfigChange` 中调用 `getConfigs` 重新获取列表。仅增删文件也会触发变更钩子。将新列表与重载前的副本比较即可找出新增项。对于已移除的路径，`getConfig(path, type)` 返回 `null`，`saveConfig(path, type)` 抛出 `IllegalStateException`。旧列表不会自动更新。已移除的对象不再接收重载和变更通知，但保留原值，保存它可能重新创建文件。恢复文件后框架会创建新对象，注入的引用和时间绑定在重启前仍使用旧对象。外部插件没有公开 API 列出条目或按路径取得新对象。

在 7.7.3 中，再次注册目录会重建实例并重新读取已修改的文件。自 v7.7.4 起，框架会保留同一配置类的已有实例及其当前值，不再重读这些文件。如果模块原先用 `register` 读取文件改动，请改为调用 `spawn.reload()` 或运行 `/ul reload`。两种方式都会将文件中的改动读入原来的 `spawn` 实例。[#1768](https://github.com/UltiKits/UltiTools-Reborn/pull/1768)

如果在 `spawn.yml` 缺失时再次注册，查询会返回 `null`，重建文件后再注册会加载新实例。如果在两次注册之间删除又重建同名文件，框架会把它当作普通编辑。请调用 `spawn.reload()` 读取新内容。

#### @ConfigEntry

`@ConfigEntry` 把字段绑定到 YAML。`path` 和 `comment` 默认是空字符串，`previousComments` 默认为空数组。省略 `path` 时使用字段名。

YAML 中的文字值请加引号，例如 `"12:00"`、`"0123"`、`"1.10"`、`"yes"` 和 `"&a欢迎大家"`。自 v7.14.1 起，YAML 改变未加引号的 `String` 或 `ConfigText` 值时，框架会警告并保留解析结果。仅此警告不会导致部分重载，重载只提示新增或变化的读法。UUID 须写满 36 个字符。无效 UUID 使用默认值，或跳过对应列表项或映射条目。

旧的单值妨碍创建新配置节时，启动日志会分别提示对应的 `@RemovedKey` 和无法写入的默认值，并在安全时补齐其他默认值。请移除旧键后重启。

`path = "features.chat"` 可对应嵌套写法或 `features.chat: false` 这样的扁平键；多层路径也可以混合两种写法，如 `a.b:` 下的 `c: 1` 对应 `a.b.c`。`@ConditionalOnConfig` 和 `isPresentInFile` 使用同样的查找规则。启动补缺和写入不会再创建同一设置的第二份；同一设置写成多种形式时，即使值相同也会拒绝加载或重载。映射内部的键则是完整的键，例如 `g.m` 不会被拆开。

配置文件成功解析并通过初始化校验后，框架会列出最多 10 个没有声明的最小键子树，并在有更多时报告剩余数量。继承的声明也算；声明的映射、集合、数组或转换器管理的值拥有其子树。普通重载和保存不重复报告。未声明的键可能仍由模块手工读取，不要仅凭警告删除它。日志原文不受语言设置影响，不含值：

```text
Module 'MyModule', file 'config/config.yml', key 'obsolete': no @ConfigEntry declaration for this key/subtree; left unchanged
Module 'MyModule', file 'config/config.yml': 2 more keys have no @ConfigEntry declaration (not listed); left unchanged
```

自 v7.10.0 起，可以在配置类上用 `@RemovedKey` 告诉服主已删除的设置去了哪里，`now` 可以省略：

```java
@ConfigEntity("config/config.yml")
@RemovedKey(path = "messages.prefix", now = "messages/<locale>.yml")
@RemovedKey(path = "legacy-mode")
public class ChatConfig extends AbstractConfigEntity {
```

文件中仍有该键时，同一条警告会附上说明：

```text
Module 'MyModule', file 'config/config.yml', key 'messages.prefix': no @ConfigEntry declaration for this key/subtree; removed, now: messages/<locale>.yml; left unchanged
Module 'MyModule', file 'config/config.yml', key 'legacy-mode': no @ConfigEntry declaration for this key/subtree; removed, no replacement; left unchanged
```

该注解只补充说明文字，不迁移旧值，也不改动文件。一条路径同时覆盖它下面未声明的键。已删除的键排在其他未声明的键之前。模块和已连接的外部插件都可以使用。

::: info 配置注释令牌（自 v7.0.0 起）
形如 `{config.lock.timeout}` 的注释由模块的 `messages/` 消息目录按服务器后备语言解析。
:::

字面 `comment` 在插入该键时写入。去除首尾空白后恰好是一个令牌的注释，按[注解文本规则](/zh/guide/essentials/messages#module-annotation-text)取纯文本，查找时也可回退到模块的源语言。找不到时保留令牌，每次配置加载对该字段最多告警一次。自 v7.1.0 起，警告首行例如：`[ULTI-5023] What happened: Module 'MyModule', file 'config/config.yml', key 'lock.timeout': missing comment catalogue key 'config.lock.timeout'`。写入 YAML 注释前会清理换行和控制字符。

启动和 `/ul reload` 只刷新框架能识别为自己写过的令牌注释。自 v7.3.0 起，配置项注释块中任意位置的连续几行，只要逐字匹配随包译文、当前解析文字、原样令牌或 `previousComments` 中注册的文字，就会刷新。同一块中匹配到的每一处都会刷新，与配置项之间隔着空行也一样。其他行保持原样；如果手写文字恰好匹配，也会被当作框架注释。保存、服主命令写入和面板编辑不刷新注释。

自 v7.0.0 起，不再从 `lang/` 读取译文；将旧注释键移至 `messages/<语言>.yml`。如果已落盘的出厂译文与新译文不同，在 `previousComments` 中列出旧文字：

```java
@ConfigEntry(path = "lock.timeout", comment = "{config.lock.timeout}",
        previousComments = {"Lock timeout in seconds"})
private int lockTimeout = 30;
```

在模块的 `src/main/resources/messages/en.yml` 中定义该键：

```yaml
config.lock.timeout: "Maximum time to wait for the lock"
```

更换覆盖译文或后备语言后，原注释如果不再匹配已知文字，会作为服主内容保留。若想恢复当前生成的注释，只删除附在该设置上的旧注释，不删键，也不要留下裸 `#`；如果该设置已没有附带注释，下次成功且可写的启动或重载会补回。自定义字段类型见[配置转换器](/zh/guide/advanced/config-converters)。

#### 数值字段

基本类型和包装类型使用相同数值转换规则。面板 JSON 中 long 范围内的整数使用 `Long`，超出 long 范围的整数以 `BigInteger` 精确保留；小数使用 `Double`。整数收窄必须值精确且在范围内，`'30'` 等数值文字可以绑定整数。小数绑定 `float`/`Float` 时，读出的 float 最短可打印十进制必须与原十进制数值相同：`0.03`、`1.50` 可用，`0.100000001` 不可用。字段值无效时，框架使用声明的默认值，并在警告中指出位置。如需更高的十进制精度，请使用 `double`。通过校验不代表 `float` 能用二进制精确表示该值。

`int`、`long`、`Integer`、`Long`，以及自 v7.13.0 起整秒的 [`Duration`](#durations)，还可以驱动任务间隔和命令冷却，见[配置绑定时间](/zh/guide/advanced/scheduled-tasks#绑定到配置项的时间)与[配置绑定冷却](/zh/guide/essentials/cmd-executor#配置项绑定的冷却时间)。配置必须恰好注册一次，目录实体不能绑定。避免同时使用 [`@Range`](/zh/guide/advanced/config-validation)，绑定已有范围检查。

#### 时长（`Duration`） {#durations}

自 v7.13.0 起，配置项可以声明为 `java.time.Duration`，由服主在文件中写明单位。列表元素、映射的值和 [record](/zh/guide/advanced/config-converters#records) 的组件也可以是 `Duration`。模块和已连接的外部插件都适用。使用它的模块必须声明 `api-version: 71300`；外部插件要求服务器安装 UltiTools 7.13.0 或更高版本。

```java
@ConfigEntry(path = "teleport.warmup", comment = "Time to stand still before a teleport, such as 5s or 1m30s")
private Duration warmup = Duration.ofSeconds(5);
```

```yaml
teleport:
  warmup: 5s
```

单位为小写的 `w`（周）、`d`（天）、`h`（小时）、`m`（分钟）、`s`（秒）和 `ms`（毫秒），从大到小排列，每个单位最多用一次，中间不加空格，例如 `1h30m`。`0` 不需要单位。你的代码修改该设置时，框架以天和更小的单位写回，因此一周会写成 `7d`。

如果文字不是时长，或键没有值（`warmup:`），该设置使用声明的默认值，并有一条警告说明正确写法。无法使用的列表元素或映射条目会被跳过。文件不会改变。要让设置可以不填，请把默认值声明为 `null`，这时没有值的键得到 `null`。

时长不能为负，且必须是整毫秒。计算得出的时长，请先用 `length.truncatedTo(ChronoUnit.MILLIS)` 截断再赋值。否则 `save()` 和该文件的重载会以 `ULTI-5009` 失败，文件不会改变。

[`@Range`](/zh/guide/advanced/config-validation#range) 不适用于 `Duration`。要限制长短，请[重写 `check`](/zh/guide/advanced/config-validation#检查设置之间的关系)。

#### 不带单位的数字 {#bare-numbers}

如果某个设置原来是以秒计数的 `int`，改为 `Duration` 后，已有文件中仍是 `30` 这样的数字。框架不知道它的单位，因此默认使用声明的默认值，并记录一条警告。请用 `bareNumber` 写明这个数字原来的单位：

```java
@ConfigEntry(path = "teleport.cooldown", bareNumber = BareNumber.SECONDS)
private Duration cooldown = Duration.ofSeconds(30);
```

`cooldown: 30` 仍表示 30 秒，服主现在也可以写 `1m`。在该设置被修改之前，文件中的数字保持原样。可用的单位有 `MILLISECONDS`、`TICKS`（每个 50 毫秒）、`SECONDS`、`MINUTES`、`HOURS` 和 `DAYS`。

以下旧值的读取结果与以前不同：

- 声明了 `bareNumber` 时，`30.5` 这样的小数是一段时长，而 `int` 设置会使用声明的默认值。[绑定](/zh/guide/advanced/scheduled-tasks#绑定到配置项的时间)到任务或冷却的设置只接受整秒，因此模块或插件会在加载时被拒绝，消息中写明键和值。
- 没有值的键使用声明的默认值并记录警告，与 `int` 相同。`Integer` 或 `Long` 设置在这种情况下是 `null`；要保持这一点，请把默认值声明为 `null`。

`bareNumber` 只能写在本身声明为 `Duration` 的设置上，不能用于列表、映射或 record 组件，也不能与[你自己的 `Duration` 转换器](/zh/guide/advanced/config-converters#注册与查找)同时使用。这两种情况都会在加载时被拒绝。

列表、映射和 record 中的旧数字无法通过声明继续使用，因此请告诉服主在文件中补上单位。补上之前，`30` 这样的列表元素或映射的值会被跳过。record 中只要有一个这样的数字，整个 record 就不会被采用：设置使用声明的默认值，列表或映射中的 record 会被跳过。

#### 带颜色和占位符的文字（`ConfigText`） {#config-texts}

自 v7.13.0 起，保存服主文字的设置可以声明为 `com.ultikits.ultitools.text.ConfigText`。列表元素、映射的值和 [record](/zh/guide/advanced/config-converters#records) 的组件也可以是 `ConfigText`。模块和已连接的外部插件都适用。使用它的模块必须声明 `api-version: 71300`；外部插件要求服务器安装 UltiTools 7.13.0 或更高版本。

```java
@ConfigEntry(path = "join-message", comment = "You can use {player}")
private ConfigText joinMessage = ConfigText.of("&aWelcome {player}!");

@ConfigEntry(path = "rules", comment = "One line of chat for each item")
private List<ConfigText> rules = List.of(ConfigText.of("&7Be kind"), ConfigText.of("<gold>No griefing"));
```

```yaml
join-message: '{player} joined'
rules:
- '&7Be kind'
- '<gold>No griefing'
```

文件中保存的是普通文字。发送方法，以及服主可以使用的颜色、标签和占位符，见[服主书写的文字](/zh/guide/essentials/messages#config-text)。

- 请告诉服主，每段文字都用单引号括起来。这类文字中常见的 `{`、`&`、`[` 和 `:` 等许多字符在 YAML 中另有含义。文字里的单引号要写成两个（`'It''s {player}'`），标签里也可以改用双引号（`'<price:"#,##0.00"> coins'`）。
- 没有值的键（`join-message:`）是空文字，不会是 `null`。见[留空的文字](/zh/guide/essentials/messages#config-text-empty)。
- 多行文字请声明为 `List<ConfigText>`，每个元素一行。[面板](/zh/guide/advanced/panel-integration#module-configuration)不显示含有换行的文字。
- 单个 `ConfigText` 不能声明 [`@Size`、`@Pattern` 和 `@NotEmpty`](/zh/guide/advanced/config-validation#size)。

把 `String` 设置改为 `ConfigText` 时，已有文件不需要改动。与 `String` 有以下不同：

- 已有文件中的颜色码、标签和 `{name}` 会在发送时生效。请删除你自己的替换代码，改用 `with` 传入值。
- 没有值的键是空文字，而 `String` 设置是 `null`。声明的默认值为 `null` 的设置同样从空文字开始，新文件中写为 `''`。
- 列表中的空项（只写了 `-` 的一行）是空文字。在 `List<String>` 中它会被跳过，而且[会删除它的服主命令会被拒绝](#unread-entries)。
- 面板不显示含有换行的 `ConfigText`，但会显示这样的 `String`。用 `|` 书写的文字即使只有一行也含有换行。

#### 枚举与注册表值

自 v7.10.0 起，匹配文件中的枚举名时忽略大小写和首尾空格，例如 `both` 绑定到 `BOTH`。完全相同的名称优先。没有匹配的常量时，字段使用声明的默认值，警告最多列出 20 个可用值。

自 v7.10.0 起，字段可以直接声明为 `Sound` 等 Bukkit 注册表类型，不必保存文字再自行解析：

```java
@ConfigEntry(path = "sound.open")
private Sound open = Sound.BLOCK_CHEST_OPEN;
```

```yaml
sound:
  open: minecraft:block.chest.open
```

值以命名空间键保存。读取时，框架忽略大小写和首尾空格，`minecraft:` 前缀可以省略。如果常量名只是把现行键中的点换成下划线，例如 `BLOCK_CHEST_OPEN`，框架也能识别。改过名的常量无法识别，例如 `SLOW` 现在是 `minecraft:slowness`。现有文件可能含有这类名称时，请注册[自己的转换器](/zh/guide/advanced/config-converters)，或请服主修改文件。在代码修改该设置之前，框架不会改写服主的写法。名称未知时使用声明的默认值，并在警告中指出键名。

支持的类型有 `Sound`、`PotionEffectType`、`Enchantment`、`Attribute`、`Biome`、`DamageType`、`Structure`、`StructureType`、`GameEvent`、`Fluid`、`Art`、`MusicInstrument`、`JukeboxSong`、`PatternType`、`TrimMaterial`、`TrimPattern`、`Villager.Profession`、`Villager.Type`、`Cat.Type`，以及 `Chicken`、`Cow`、`Frog`、`Pig`、`Wolf` 的 `Variant` 类型。`Material`、`Particle` 等 Bukkit 枚举按常量名保存。只存在于资源包中的声音不在服务器注册表里，请用 `String` 保存它的键。面板的设置编辑器不列出这些注册表类型的设置。

#### 集合与 null

转换列表、集合、队列、映射、数组和枚举时，框架会解析从父类继承的完整泛型信息。框架跳过无效的集合元素或映射条目并记录警告。如果整个字段的结构无效，框架使用最初声明的默认值。警告指出文件、键、位置和类型，并对形似密钥的值脱敏。自 v6.3.2 起，跳过值的警告把原始值和原因显示在同一条日志行中；形似密钥的值仍会隐藏，绑定不会修复磁盘上的原值。如果框架无法识别声明的类型，就会在读写任何配置文件之前拒绝加载模块。请为自定义类注册转换器，框架不会把原始映射直接传入该类。自 v7.10.0 起，[record](/zh/guide/advanced/config-converters#records) 不需要转换器。

整个 null 字段和映射中的 null 值仍可往返，基本类型 null 无效。类型化集合（包括 `List<Object>`）和引用数组（包括 `Object[]`）写入时省略 null 元素，每个字段记录一条定位警告。读取时，文件中类型化集合里的 null 元素同样被跳过并给出定位警告；声明为 `Object` 的普通数据槽保持普通数据。自 v7.13.0 起，声明类型为 [`ConfigText`](#config-texts) 时，null 是空文字，在类型化集合中也一样。UUID 和枚举使用普通文字，注册的 Bukkit `ConfigurationSerializable` 使用别名映射。读进 `Object` 槽的 Bukkit 对象仍是普通映射。未知运行时 Java 对象拒绝保存，不触碰文件。

#### 保存的位置（`Location`） {#saved-locations}

自 v7.0.0 起，Paper 26.3 保存 `Location` 时用 `world_key`，格式为 `命名空间:路径`，不是世界名。只有旧 `world`（世界名）的 6.x 数据仍可读，无需批量改写。如果两者都有，`world_key` 优先。手动换世界时，从目标世界已保存的位置复制 `world_key`，不要根据世界名猜；若保留旧 `world`，也将它改成同一个世界的名称。只改 `world` 不会生效。

键无效，或对应世界不存在、尚未加载时，Paper 不会回退到 `world`。Paper 记录 `unknown world`，其序列化层返回 `null`；UltiTools 把它当成转换失败（例如原因 `Alias <alias> did not produce org.bukkit.Location`），而不是成功读出空值。整个字段无效时绑定使用声明默认值；类型化集合或映射中的无效项跳过。重载仍按本页下方的三方比较与校验规则处理；框架不会因此修复磁盘上的原值。单独声明为 Bukkit `World` 的字段仍使用世界名，不是 `world_key`。

#### @Getter 和 @Setter

要用 `@Getter` 和 `@Setter` 生成访问方法，请先[配置 Lombok](../quick-start#lombok)。基本类型 `boolean` 的读取方法以 `is` 开头。

### 获取配置文件对象

继承了 `UltiToolsPlugin` 的主类中，有一个 `getConfig` 方法，用于获取配置文件对象。 

你需要获取模块主类的实例，然后调用 `getConfig` 方法。

```java
SomeConfig someConfig = module.getConfig(SomeConfig.class);
```

然后，你就可以使用 `getter` 和 `setter` 方法来操作配置文件了。

```java
boolean something = someConfig.isSomething();
```

::: tip 设置与保存
服务器关闭时不会保存任何配置。代码做出需要写入文件的改动时，请调用 `save()`。
:::

服务器关闭、模块卸载或模块被替换时都不写任何配置。从未保存的模块改动以一条警告列出（只列文件和键，不列值；自 v7.1.0 起代码为 `ULTI-5025`），随后丢弃；`ConfigManager#saveAll()` 不再写入并已标记弃用。服务器运行期间服主对文件所做的修改不会因关闭而被改动。上次加载时无法读取或解析的文件改为提示一次。自 v7.9.0 起，如果文件有效，但启动时未能写入缺少的键或注释，框架会单独提示，请服主检查文件及其所在文件夹的写入权限；更早的版本会误报为无法解析。面板只确认触及的字段，无关的未保存字段仍未保存。

自 v7.3.0 起，框架先读取既有配置和模块自带的默认配置，再校验配置绑定，通过校验后才写入文件。如果绑定校验拒绝加载模块，既有配置文件保持原样，缺失文件不会创建。进程内测试包采用同样的加载流程；在框架加载流程之外直接构造模块，仍会立即初始化配置文件。

模块在加载期间对自身配置调用 `save()`（例如在 `@PostConstruct` 中调用）时，也要等到绑定校验通过后才写入；校验拒绝时丢弃这些变更。加载完成后，`save()` 仍立即写入。默认值在 `registerSelf()` 执行前写入，因此该方法返回 `false` 或抛出异常不会撤销已写入的文件。

自 v7.7.2 起，未绑定配置实体的模块内置文件在构造服务时已经可以从磁盘读取。绑定配置实体的默认值仍需通过校验后才写入。如果启动在校验完成前失败，框架会移除本次创建且未修改的未绑定文件副本。校验通过后，如果 `registerSelf()` 返回 `false` 或抛出异常，已提交的文件会留在磁盘上。外部插件需要内置模板时，仍应在 `UltiToolsAPI.connect(this)` 前调用 `saveResource`。

服务器运行时，初始化、重载和 `ConfigManager` 注册表操作必须在服务器线程执行。自 v7.1.0 起，从其他线程调用会报告 `ULTI-5014`。框架会记录警告并跳过返回 `void` 的异步操作。注册表 getter 和 JSON 读写会记录警告并抛出 `IllegalStateException`。框架将面板更新、上传和重连的整个回调排到服务器线程，执行后才回复。实体监视器只保证持久化操作串行执行，无法保护模块异步修改的字段。请在服务器线程修改和重载配置。

`UltiToolsPlugin#getConfig(Class<T>)` 返回配置实体；它不是 Bukkit 的可变 YAML 对象。`isPresentInFile("entry.path")` 查上次加载读到的键而非字段当前值，显式 `null` 和未声明的键也算存在。遇到无法读取或解析的文件时，不能用它认定键存在。自 v7.10.0 起，如果文件已正常读取，只是启动时无法写入缺少的键或注释，它仍会如实报告读到的键；此前的版本在成功重载之前对所有键都返回 `false`。修改声明字段后，用实体的 `save()` 或模块的 `saveConfig(String path, Class<T> type)` 显式保存；两者都声明 `throws IOException`。

::: tip 由谁写入配置
配置是给服主读取和编辑的。只在服主要求某项改动时写入，优先使用 `saveOperatorChange` 或 `saveOperatorMapEntry`（见[保存配置文件](#保存配置文件)）。
如果你的插件需要自行持久化数据，请改用[数据存储](/zh/guide/essentials/data-storage)。
:::

## 注册配置文件

### 自动注册

在模块主类启用 `@UltiToolsModule`，并将带 `@ConfigEntity` 的类放在扫描包中。`config` 默认是 `true`；直接使用 `@EnableAutoRegister` 时也是如此。自 v7.2.0 起，框架只从模块自己的 JAR 或编译输出目录自动发现配置实体和转换器。参阅[自动注册](/zh/guide/advanced/auto-register)。

### 手动注册

关闭自动配置注册后，框架从 `getAllConfigs()` 取实体；配置类仍须有 `@ConfigEntity`。

```java
@Override
public List<AbstractConfigEntity> getAllConfigs() {
    return List.of(new SomeConfig("some/path/to/config.yml"));
}
```

不要把这两种方式混用。自动注册开启时，框架仍会调用 `getAllConfigs()` 来核对覆盖实现，不会再用它注册实体。与扫描结果重复的条目不重复注册；如果覆盖实现要求注册某个扫描未找到的实体，模块会被拒绝加载。

## 配置校验

UltiTools 提供了校验注解来防止无效的配置值。详情请参阅[配置校验](/zh/guide/advanced/config-validation)指南。

<<< @/../examples/src/main/java/com/ultikits/docs/config/MyConfig.java

可用的校验注解：`@Range`、`@NotEmpty`、`@Size`、`@Pattern`（来自 `com.ultikits.ultitools.annotations.config` 包）。

`validateProposedProperties` 或 `updateProperties` 的校验拒绝会给出声明的配置键（例如 `allowed-commands`，而不是 Java 字段 `allowedCommands`），并说明编辑未应用。文件和运行值保持不变；修正提议值后重新编辑即可，无需重启。加载和重载校验仍使用各自的诊断。

## 保存配置文件

### 写入约定

框架绝不覆盖服主写的配置，除非服主要求了这项改动。代码可以写什么，取决于文件归谁所有：

| 文件 | 代码可以写入 |
|---|---|
| 模块自带的配置文件（`config.yml`、`spawn.yml`） | 文件不存在时首次创建；补入文件缺少的声明键和框架自己的注释，只插入；服主通过命令、面板或 GUI 明确要求修改的那一项 |
| 服主自己创建的文件（礼包、菜单） | 服主执行创建操作时创建文件；编辑时只写编辑的部分 |

除此之外一律不写：不在关闭、卸载或替换时保存，不修复无效值，不规整排版，也不清理 6.2 按点号拆开的映射键。

所有写入都经过同一个写入闸门。每次写入声明自己拥有的键；渲染后，这些键之外的每个字节必须与读取时相同，且文件仍须是读取时的内容。否则不写入：一条 WARNING 列出文件、键和原因，不列值，程序继续使用内存中的值。

显式写入被安全检查拒绝时抛出 `ConfigWriteRefusedException`，文件不变。发布文件时的 I/O 故障会抛出 `IOException`。如果原地写入失败，框架会尝试恢复原文件；恢复也失败时会报警、保留备份并禁止后续写入，直到成功重载。见[原子替换](#原子替换)。

::: tip 7.0 的消息目录
自 v7.0.0 起，新的 `messages/<语言>.yml` 消息目录中的文本不通过复制文件来定制。服主只把要改的键写进覆盖文件，见[服主覆盖文件](/zh/guide/essentials/messages#operator-overrides)。
:::

### `save()`

`saveConfig(path, type)` 只保存当前模块中按该路径注册的配置实体。自 v7.0.0 起，如果该路径从未注册，即使磁盘上已有同名文件，也会抛出 `IllegalStateException`，异常消息会指出模块和路径。此时不会创建、注册或写入任何文件。如果已注册的实体不是请求类型的实例，则抛出 `ClassCastException`，异常消息会指出模块、路径、请求类型和已注册实体的类型。自 v7.1.0 起，路径未注册时报 `ULTI-5018`，类型不匹配时报 `ULTI-5019`。先注册配置实体再保存；若已持有注册过的实体，也可以直接调用它的 `save()`。不要用捕获 `IllegalStateException` 来判断是否已注册：不在服务器线程调用 `saveConfig` 时抛出的也是这个类型。

`save()` 只写模块自上次加载或保存以来改过的设置，并且只在文件该处仍是读取时的值时才写。声明为 `Map` 的设置按条目写入；列表，以及 `Location`、`Vector` 这类 Bukkit 值，要么整体写入，要么不写。保存从不补入文件缺少的键，从不改写注释，也从不删除模块没有删除的映射条目。

因此，服主在磁盘上改过的值、删掉的键，以及框架无法使用的值（`interval: 3O0`）都不会被覆盖。模块的改动留在内存中，一条 WARNING 列出该键。比较依据是上次读取的文字：服主不经 `/ul reload` 直接在磁盘上改过某个设置后，即使值不变（例如把 `64` 改成 `64.0`），模块对该设置的下一次改动也不会写入，直到重载重新读取文件。没有内容可写的保存不改动文件字节和修改时间。

### 服主命令

用 `saveOperatorChange` 写入服主要求修改的声明设置，用 `saveOperatorMapEntry` 只改一个映射条目。以下示例假定 `spawn.location` 声明为一个 `Location` 字段，而不是多个子字段：

```java
// /setspawn：把声明的 Location 设置作为一个值写入
config.setSpawn(player.getLocation());
config.saveOperatorChange("spawn.location");

// /autoreply add <名称>：只写一个映射条目，服主手加的条目保留
config.getRules().put(name, rule);
try {
    config.saveOperatorMapEntry("autoreply.rules", name);
} catch (ConfigWriteRefusedException refused) {
    config.getRules().remove(name); // 让内存与文件保持一致
    sender.sendMessage("未保存：" + refused.getReason());
}
```

用 `saveOperatorChange` 指定整个映射设置会整体写入，并丢掉服主手加的条目；只改一个条目的命令应使用 `saveOperatorMapEntry`。自 v7.12.2 起，上次加载时无法读取的条目不会因此丢失，[这次写入会被拒绝](#unread-entries)。被拒绝时抛出 `com.ultikits.ultitools.config.ConfigWriteRefusedException`，它是 `IOException`，`getReason()` 说明原因、不含任何值：请回复服主未保存及原因，并撤回内存中的改动，使运行状态与文件一致。路径不是已声明的配置项时抛 `IllegalArgumentException`。两个方法都在服务器线程执行。

自 v7.7.4 起，模块和已接入的外部插件都可以逐条向空映射设置添加条目。空映射在文件中仍写成 `rules: {}`。当本次写入可以修改整个空映射时，`saveOperatorMapEntry` 和 `save()` 会把第一条写在下一行并缩进，之后就可以继续添加。

自 v7.8.0 起，模块和已连接的外部插件也可以直接向 `rules: {}` 写入嵌套键。假设内存中的条目 `a` 包含 `k1` 和 `k2`，调用 `saveOperatorMapEntry("rules", "a", "k1")` 会创建 `a`，并且只写入 `k1`。缺失的各级父映射都必须由这次写入创建。如果某一级父映射显式写成 `null`，或所在行与其他条目共用，框架仍会拒绝写入。指定的键本身为 `null` 时，写入会替换这个值。

以下限制适用于逐条写入的 `saveOperatorMapEntry`（抛出 `ConfigWriteRefusedException`）和 `save()`（只记录警告，不抛异常）。如果服主要求替换整个映射，可直接调用 `saveOperatorChange("rules")`，这会覆盖上次读取后手动修改的内容。
如果旧文件里已有 `rules: {first: hello}`，添加第二条时就要改写 `first` 所在的行，框架会拒绝这次写入。请先备份文件，保留各条目的原值，在 `rules:` 下把每个条目分别写在单独的缩进行上，执行 `/ul reload` 后再试。

### 先写文件，再改内存

自 v7.10.0 起，模块和已连接的外部插件可以直接传入新值，不必先改字段。文件写好以后，配置才换成新值。无论抛出什么异常，配置里仍是调用前的那些对象，不需要撤回：

```java
// /setspawn
try {
    config.changeAndSave("spawn.location", player.getLocation());
} catch (IOException failure) {
    sender.sendMessage("出生点没有修改。");
}

// /autoreply add <名称>, setkeyword <名称>, remove <名称>
config.putOperatorEntry("autoreply.rules", name, rule, EntryPresence.MUST_BE_ABSENT);
config.putOperatorEntry("autoreply.rules", name, changedRule, EntryPresence.MUST_BE_PRESENT);
config.removeOperatorEntry("autoreply.rules", name);
```

`changeAndSave` 也可以传入 `Map`，一次修改多个设置：要么全部写入并生效，要么都不变。`putOperatorEntry` 也可以不带条件。这些方法写文件的方式与 `saveOperatorChange`、`saveOperatorMapEntry` 相同，上文关于拒绝写入和服主手加条目的说明同样适用，也都在服务器线程执行。

- 值必须符合声明的类型，否则抛 `IllegalArgumentException`；还必须满足校验注解和配置类自己的 [`check`](/zh/guide/advanced/config-validation#检查设置之间的关系)，否则抛 `ConfigurationException`。两种情况都不写入。
- 如果配置类重写了 `check`，而文件在上次读取之后有改动，调用会抛 `ConfigWriteRefusedException`。请先重载。
- 请传入新的对象。要修改列表或映射，先复制一份（要改动其中的元素时，元素也要复制），改好后传入副本。如果直接改动配置正在使用的对象再传进来，会抛 `IllegalArgumentException`，因为原来的内容已经无法恢复。
- `putOperatorEntry` 和 `removeOperatorEntry` 会用改好的副本替换原映射，正在遍历原映射的线程不受影响。请每次都从配置读取映射，不要长期保留引用。
- 字段没有同步。检查新值期间，其他线程可能短暂看到它，即使它随后被拒绝。
- 不会通知配置变更监听器。

如果要写入映射里的映射的某个条目，请使用 `saveOperatorMapEntry` 并传入多个键。

### 存在性条件

映射条目的写入还可以取决于该条目是否已在文件中。把 `EntryPresence` 作为 `saveOperatorMapEntry` 的第一个参数传入：新建条目的命令用 `MUST_BE_ABSENT`，这样不会替换服主在上次重载之后手动添加的同名条目；修改已有条目的命令用 `MUST_BE_PRESENT`，这样不会把服主删掉的条目写回去。模块不必自己读取文件：

```java
// /autoreply add <名称>：仅当文件里还没有同名规则时才新建
config.getRules().put(name, rule);
try {
    config.saveOperatorMapEntry(EntryPresence.MUST_BE_ABSENT, "autoreply.rules", name);
} catch (ConfigEntryPresenceException exists) {
    config.getRules().remove(name);
    sender.sendMessage("文件里已有名为 " + name + " 的规则；执行 /ul reload 后即可看到。");
} catch (ConfigWriteRefusedException refused) {
    config.getRules().remove(name);
    sender.sendMessage("未保存：" + refused.getReason());
}
```

条件在写入闸门据以校验这次写入的同一次读取上判断；此后保存的改动会让闸门以文件已被改动为由拒绝写入。条目存在，指它的完整键路径在框架读取该设置的位置上存在：嵌套键或扁平的带点键，再接映射键，每个都是一个完整的键。值为 `null` 的条目（`name: ~`）算存在；上级键缺失、为 `null`、为空映射（`{}`）或不是映射时，条目算不存在；缺失或只有注释的文件不含任何条目。

条件不成立时不写入，并抛出 `com.ultikits.ultitools.config.ConfigEntryPresenceException`。它是 `ConfigWriteRefusedException`：`getRequired()` 给出不成立的条件，`getReason()` 给出条目的键路径。框架对此只记 FINE 级日志，由你的命令告诉服主。条件为 `null` 时抛 `IllegalArgumentException`。不传 `EntryPresence` 时，`saveOperatorMapEntry` 不要求条目必须存在或缺失。

### 无法读取的条目 {#unread-entries}

列表、集合、映射或数组中有无法读取的条目时，加载会跳过它并记录警告，例如写错的材料名，或位于尚未加载的世界中的位置。该条目仍在文件中，但内存中的值没有它。

自 v7.12.2 起，服主命令不再删除这样的条目。更早的版本按模块持有的值写入设置，该条目会从文件中消失，且没有任何提示，只有含 [record](/zh/guide/advanced/config-converters#records) 的设置受到保护。以下规则对模块和已连接的外部插件都适用：

- 对该设置调用 `saveOperatorChange` 和 `changeAndSave` 会抛出 `ConfigWriteRefusedException`，文件不变。
- `saveOperatorMapEntry`、`putOperatorEntry` 和 `removeOperatorEntry` 仍可写入映射中的其他条目，也可以替换或删除键已读取、值无法读取的条目。如果指定条目的内部有无法读取的内容（例如其列表中的一个位置），写入会被拒绝。
- 如果键本身无法读取（例如用作键的材料名写错了），请在文件中改正。对这样的键，`putOperatorEntry` 和 `removeOperatorEntry` 抛出 `IllegalArgumentException`，`saveOperatorMapEntry` 则会从文件中删除该条目。
- 以上次加载的结果为准。即使世界随后加载，在重载之前写入仍会被拒绝，因为内存中的值仍缺少该条目。
- 空的列表项（只写了 `-` 的一行）也算无法读取的条目，元素类型为 `Object`，或自 v7.13.0 起为 [`ConfigText`](#config-texts) 时除外。请删除这一行或填上值，再重载。
- 如果代码在内存的映射中为无法读取的条目放入了新值，写入整个映射会被拒绝。请改用 `saveOperatorMapEntry` 写入该条目；或者不要先把值放进映射，直接把新对象传给 `putOperatorEntry`。之后就可以再写入整个映射。

整个值都无法读取的设置，写入方式与以前相同。`save()` 和面板编辑没有变化：`save()` 不会改动这样的条目，面板显示和写入的是文件中的内容。

`getReason()` 列出设置和条目，不含任何值。列表条目用从 0 开始的位置表示：

```text
'warps.1' in the file could not be read when it was last loaded, and writing setting 'warps' would delete it; correct the file (or load the world it names), then run /ul reload and try again
```

请在命令中显示这个原因。如果忽略该异常，发送者不会知道内容没有保存。

### 被拒绝的写入

文件无法读取或解析、使用了 YAML 锚点、别名或合并键、读取后被改动，或者无法单独修改指定的键时，框架拒绝写入，保留原文件。诊断会列出键和原因，能定位时还会指出行号。如果其他程序保存了文件，请先执行 `/ul reload` 并核对改动。

YAML 库在应用、渲染或校验一次写入时抛出的运行时异常也按拒绝处理。把映射写入一个值为 `null` 且带行内注释的条目（`foo: ~  # placeholder`）就是这样的排版。原因会给出键、失败的步骤和异常类名，例如 `the file cannot be written at autoreply.rules.foo: rendering the document failed (EmitterException)`。

自 v7.15.0 起，框架直接复制无关行，再解析文件，核对所有值。其他键的对齐空格、混用的换行符、前导零（`007`）、`[minecraft:stone, minecraft:dirt]`、多行文本、`!!binary` 值和块式集合可以保留原样。读取规则不变，可能被解析为数字的文字仍要加引号。不要用二进制值作键。

- 如果写入会移动或丢失注释，框架可能拒绝写入。例如，映射末尾有注释掉的条目时，请手工编辑或单独写入新键。改成多行文本前，把行内注释移到键上方。替换整个小节或改变列表长度仍可能丢失子项注释，请先另存。
- 修改小节失败时，先统一该节与文件其他部分的缩进宽度。字节顺序标记（BOM）紧接 `---` 之前时，修改首键可能失败。带 BOM 的文件中其他行写法特殊时，删除首键也可能失败。请另存为不带 BOM 的 UTF-8。
- 空文件以及只含空行、空格或注释（包括缩进注释）的文件在启动时可补入声明的键。`save()` 不补键。只有 BOM 时请先手工添加设置。

在 Windows 上，若其他程序占用目标文件导致移动失败，框架会在重试前核对目标，依次等待 10、20、40、80 毫秒，最多尝试 5 次，共等待 150 毫秒。若连读取也被阻止，框架立即停止。请关闭占用文件的程序后再试。

自 v6.3.2 起，框架可在冒号后没有值的键（如 `c:`）之后直接插入缺失的同级键。即使新设置带有声明的注释，也会逐字节保留原来那一行（[#628](https://github.com/UltiKits/UltiTools-Reborn/issues/628)）。如果要写入的键与本次写入范围之外的键共用一行，框架会拒绝写入并报告 `a key this write owns shares line N with a key it does not own`，其中 `N` 为行号。没有值的键会读为 `null`，不是空字符串；自 v7.13.0 起，[`ConfigText`](#config-texts) 会把它读为空文字。要将文本设置留空，请写 `key: ''`。

在 UltiTools 7.7.0 和 Paper 26.3 build 258 的另一项 `@ConfigEntity` 启动测试中，初始文件只有 `c:\n`。启动时追加了缺失的同级键及其声明的注释，原行保持不变。

### 读取器无法读取的排版

文件无法读取、不是有效 UTF-8 或无法解析时，启动会使用通过校验的声明默认值（不覆盖文件），重载会拒绝更新并保留原运行值。启动时的 SEVERE 原文为 `Cannot load <file>: <cause>; file will not be overwritten`。重载失败的原因原文为 `Cannot reload <file>: <cause>; the file and the running values are unchanged`。`<cause>` 是安全的错误信息，例如解析行列或异常类名，不含源配置片段。修复文件并成功重载后才能再次写入。

### 删除的键、被清空的节与留空的设置

删除一个键就是服主重置设置的方法：下次启动时，框架会把文件缺少的声明键连同默认值和注释补回。要让文本设置留空，服主写空字符串（`key: ''`）；对文本设置，空字符串读作“留空”，启动、重载或保存其他设置时都不会改写它。数字、true/false 等非文本设置没有“留空”的值：在那里写 `''` 会以一条 WARNING 报告，内存中使用声明默认值，文件里的 `''` 保持不变。如果你的模块文档说明如何重置或清空某个设置，请照此说明。

所在的节被服主清空的键也会补回（[#620](https://github.com/UltiKits/UltiTools-Reborn/issues/620)）。如果删除的是节里的最后一个键，节的键名会单独留在一行、冒号后什么都没有（`messages:`），读作“没有值”；删光所有子键多半是误删，所以补键会展开这一行，而不是每次启动都被拒绝。这一行是写入在补入的键之外唯一可以改动的行：它按原样保留键、注释文字和换行符，只有空白可能被规整（冒号前的空格、注释前的空格、行尾空格），所以 `messages :   # reset  ` 会变成 `messages: # reset`。节的值变成恰好是补入的那些键。服主在这一行下面注释掉的子键行留在原处、位于补回的键下面，前提是这些注释行紧跟节所在行、连成一段，并位于文件的缩进处；若前面有空行、两段注释被空行隔开，或注释比文件缩进更深，则每次启动都会拒绝补键，文件不变。`saveOperatorChange`、`saveOperatorMapEntry` 和面板编辑同样如此，所以向被清空的 `rules:` 添加第一条规则的命令会被写入，而不是被拒绝。

启动时，若节写成 `messages: {}`、`messages: ~` 或 `messages: null`，框架会保留服主写的值，拒绝在下面补入缺失的设置。日志会提示 `is written as an explicit empty value`。请删掉该值，让这一行止于冒号（`messages:`），或手动添加子键（[#610](https://github.com/UltiKits/UltiTools-Reborn/issues/610)）。

自 v7.7.4 起，空映射请保留 `rules: {}`。下文让这一行止于冒号（`rules:`）的变通办法只适用于 7.7.3 及更早版本。
对于映射设置，`saveOperatorMapEntry` 在遇到 `rules: ~` 或 `rules: null` 时会抛出 `ConfigWriteRefusedException`。在 7.7.3 及更早版本中，`rules: {}` 只接受第一条，后续新增条目会被拒绝（[#1667](https://github.com/UltiKits/UltiTools-Reborn/issues/1667)）。要连续添加条目，请删掉空值，让这一行止于冒号（`rules:`）。没有子键时，模块读到的映射字段为 `null`，即使字段声明时已初始化。添加第一条前请先判空，若为 `null`，给字段赋一个可变映射，再添加并保存。

缺少的设置插入到文件已有的那个节下面，绝不写成该节的第二种形式（[#614](https://github.com/UltiKits/UltiTools-Reborn/issues/614)）。文件中 `a.b:` 下有 `c: 3`、模块声明了 `a.b.d` 时，启动会把 `d:` 写在 `a.b:` 下面，而不是另加一份嵌套的 `a:` / `b:`——Bukkit 的 `YamlConfiguration` 会把后者当作替换了扁平的节。如果该节的另一个设置把路径的剩余部分写成一个带点键（`a:` / `  b.c: 3`），缺少的设置会以同样的形式写在它旁边（`  b.d: 2`）；兄弟设置拆分方式不同时无法决定，拒绝插入。如果文件把这个节写了几种形式，设置会插入到其中唯一一个还持有该节其他声明设置的形式下；没有或不止一个形式持有时拒绝插入，写明文件和设置，内存中使用声明默认值。

### 模块代管的服主文件

`com.ultikits.ultitools.config.OperatorFiles` 用于在服主明确编辑时，写入模块代服主管理的 YAML 文件，例如礼包文件。它只写指定的键，经过同一个写入闸门，并且只在文件仍是读取时的字节时写入：

```java
OperatorFiles.Snapshot snapshot = OperatorFiles.read(kitFile);
Map<List<String>, Object> edit = new LinkedHashMap<>();
edit.put(Arrays.asList(kitName, "items"), serializedItems); // 只能是普通数据
OperatorFiles.WriteResult result = OperatorFiles.write(snapshot, edit);
```

结果为 `WRITTEN`、`UNCHANGED`、`FILE_CHANGED`（`read` 之后文件被改动）或 `REFUSED`（排版或锚点问题，闸门会记一条 WARNING）。列表中的每一项是一个完整的键，名字里含 `.` 也仍是一个键。`OperatorFiles` 从不创建、删除或重命名文件，也不用于 `@ConfigEntity` 文件。

自 v7.7.2 起，`OperatorFiles.write` 和 `CrashSafeYamlFiles.write` 支持 `List.of(...)` 构造的不可变键路径。在 v7.7.1 及更早版本中，这两个方法收到这类路径时都会抛出 `NullPointerException`（[#1424](https://github.com/UltiKits/UltiTools-Reborn/issues/1424)）；如果仍需支持这些版本，请像上面的示例一样使用 `Arrays.asList(...)`。

自 v7.10.0 起，`OperatorFiles.writeAndReport` 以同样的方式写入，并返回下一次写入要用的快照，不必重新读取文件：

```java
OperatorFiles.WriteReport report = OperatorFiles.writeAndReport(snapshot, edit);
snapshot = report.getSnapshot().orElse(snapshot);
```

`getSnapshot()` 保存的是刚写入的文本，不是重新读取的结果。如果服主之后改了文件，下一次写入会返回 `FILE_CHANGED`，不会把服主的改动当成你自己的。结果为 `FILE_CHANGED` 或 `REFUSED` 时它为空。结果为 `REFUSED` 时，`getRefusal()` 说明是哪一类原因：

| 拒绝类别 | 含义 | 处理方式 |
|---|---|---|
| `UNSUPPORTED_FILE_SYSTEM` | 仅来自 `CrashSafeYamlFiles`：不支持该文件系统 | 如果较弱的保证已经够用，可以改用 `OperatorFiles.write` |
| `UNSUPPORTED_TARGET` | 仅来自 `CrashSafeYamlFiles`：文件只读、是符号链接或不是普通文件 | 告诉服主。这可能是有意设置的，不要换别的方式写入 |
| `UNEDITABLE_CONTENT` | 文件无法读取或解析，或者写入会改动其他内容 | 需要服主编辑文件 |

后续版本可能增加新的类别，遇到不认识的类别时请当作“不要写入”。

#### YAML 中的 ItemStack 持久化 {#itemstack-yaml-round-trip}

在 UltiTools 7.7.0 和 Paper 26.3 build 258 的测试中，先用 `OperatorFiles.write` 把 `ItemStackUtils` 生成的 Base64 字符串写入服主管理的 YAML 文件，再重启服务器读回。用 `ItemStack.equals()` 比较时，钻石剑和由 3 个金锭组成的物品栈均与原值相等；钻石剑保留了名称、说明行和持久数据。数组保留 4 个位置，原来的 `null` 和空的 `AIR` 位置都读为 `null`。在 Base64 字符串中插入一个 LF 不影响解码后的数组。

如果直接把钻石剑对象而不是字符串传给 `OperatorFiles.write`，测试中抛出 `IllegalArgumentException`，文件逐字节保持不变。请先序列化物品，再传给 `OperatorFiles.write`。这次测试不涉及用 `@ConfigEntry` 声明的 `ItemStack` 字段。

### 选择性启用的崩溃安全 YAML 写入

`com.ultikits.ultitools.config.CrashSafeYamlFiles` 为模块在服主明确创建或编辑文件时提供严格的单文件发布。模块必须主动采用它：现有模块、`OperatorFiles.write`、`@ConfigEntity` 保存和面板写入不会自动切换。它不用于自动保存、凭据、框架状态、任意字节、文件修复、删除或改名，也不是多文件事务。

| 方法 | 用途与结果 |
|---|---|
| `write(OperatorFiles.Snapshot, Map<List<String>, Object>)` | 只编辑指定的完整键路径，返回 `WRITTEN`、`UNCHANGED`、`FILE_CHANGED` 或 `REFUSED`。目标缺失时返回 `FILE_CHANGED`，不会重新创建。 |
| `create(File, Map<String, Object>)` | 仅在没有任何已有目录项时发布完整的普通数据根映射，返回 `WRITTEN`、`FILE_CHANGED` 或 `REFUSED`，从不返回 `UNCHANGED`。已有文件、目录或悬空符号链接均为 `FILE_CHANGED`，即使内容相同。父目录必须已存在。 |

两个方法都声明 `throws IOException`，在 I/O 前复制并校验参数。参数或键为 null、写入路径无效、值不是普通数据时抛 `IllegalArgumentException`，Bukkit 对象应先序列化。含点的键完整保留，允许 null 值，创建时允许空根映射。两个方法都不修改模块的运行对象。

```java
OperatorFiles.Snapshot snapshot = OperatorFiles.read(kitFile);
OperatorFiles.WriteResult edited = CrashSafeYamlFiles.write(snapshot,
        Collections.singletonMap(Arrays.asList(kitName, "items"), serializedItems));
OperatorFiles.WriteResult created = CrashSafeYamlFiles.create(newKitFile,
        Collections.singletonMap("items", serializedItems));
```

自 v7.10.0 起，`CrashSafeYamlFiles.writeAndReport` 和 `createAndReport` 也会返回新快照和拒绝类别，说明见 [`OperatorFiles.writeAndReport`](#模块代管的服主文件)。

仅在 `WRITTEN` 后更新运行状态，编辑时 `UNCHANGED` 也可以。`FILE_CHANGED` 表示快照已不再允许该编辑，或创建目标已存在；`REFUSED` 表示闸门无法安全执行操作。编辑复用普通数据、指纹以及解析、渲染、重新解析检查，未拥有的每个字节（包括注释、未知键、BOM、行尾）必须保持相同。无法解析、使用锚点或无法保留排版的 YAML 会被拒绝，不会被修复。空编辑和语义无变化的编辑返回 `UNCHANGED`，不暂存、不改变元数据。

#### 文件系统与元数据要求

`File` 和快照入口使用 JVM 默认文件系统。实际发布要求本地默认 POSIX 文件系统上的普通文件，具备原生原子 rename/link 语义和可用的 POSIX 属性。普通 Windows 文件系统不受支持。已有的末级符号链接或非普通编辑目标会被拒绝，不会被跟随；先解析真实父目录，再接上末级文件名。请传入可信的模块路径，该 API 不提供路径沙箱。

已有文件保留九位 POSIX 权限、所有者和组，在提交前应用到暂存 inode 并校验，失败则中止发布。目标没有写权限位或进程不可写时拒绝。暂存文件在写入内容前以 `0600` 排他创建，需要改变所有者或组时先收紧为 `0000`，之后设置并校验最终权限。新文件保留进程创建的所有者和组，权限为 `0600`。非 POSIX 文件系统，或父目录、目标、暂存文件暴露 Java ACL view 时，会被拒绝。

该入口不复制 ACL。没有 Java ACL view 不证明不存在 Linux ACL、默认 ACL、安全标签或 xattr。需要保留这些属性、特殊权限位、备用数据流、inode 身份、硬链接关系、创建时间或任意标记的文件，不应采用它。替换会创建新的 inode，已有硬链接别名仍保留旧内容；并非每种不兼容元数据布局都能被检测。

#### 发布与中断

同目录的 `<名称>.ultitools-stage-<32 位小写十六进制>.tmp` 在发布前接收完整 UTF-8 内容和承诺的元数据，执行 `FileChannel.force(true)` 并成功关闭。已有文件编辑通过 `ATOMIC_MOVE` 提交；创建则以原生 POSIX 硬链接排他发布完整暂存文件，不把原子移动当作“仅在不存在时创建”。不支持原子替换或硬链接发布时抛 `IOException`，不退回复制、普通移动、原地截断或日志方案。

操作系统和文件系统正常工作时，进程崩溃会留下旧内容、原本不存在的目标，或完整新内容。发布后的目录同步尽力执行，失败会警告；`WRITTEN` 表示完整发布，不表示普遍的断电持久性。操作系统崩溃、突然断电、远程存储、设备或控制器故障及文件系统恢复不在保证内。同一 JVM 的闸门写入串行执行，提交前重新检查字节、类型和承诺的元数据，但没有跨进程锁；外部编辑、改名或 chmod 仍可能发生在最后检查之后。不要让不协调的写入方共用这些文件。

#### 遗留临时文件

没有启动扫描、日志、重放、自动提升或回滚。清理只删除本次调用创建的那个普通临时文件，并且必须由非 null 文件键继续证明身份。清理失败或身份不确定时，警告会给出临时文件名；后续调用不复用或删除它。提交前的清理失败不掩盖原始错误，提交后的清理失败仍返回 `WRITTEN`；创建可能留下指向完整新内容的第二个硬链接。严格读取不运行旧的临时文件或备份维护逻辑。

中断后，先停止服务器和其他写入方，再检查目标及指明的遗留文件。不要假定临时文件更新或更权威，也不要自动将它变为正式文件。只删除已确认不再需要的临时文件；无法确认时保留它，使用独立可信的备份或模块明确的重新创建操作。遗留文件可能按最终 POSIX 权限保存新数据，请像保护 YAML 文件本身一样保护它。

### 原子替换

普通配置写入和 `OperatorFiles.write` 可以回退到备份后原地写入；上文的选择性入口不使用这种回退。

单个列表项的注释只有在列表长度不变时才可能保留；Bukkit 不保留列表项注释。自 v7.7.1 起，如果修改块状列表时长度不变，但写入会移动列表项的独立注释，框架会拒绝写入，文件保持不变。

先强制同步同目录临时文件，再原子替换。只有文件系统不支持原子移动、遇到 EBUSY 或跨设备错误，或创建临时文件被拒绝且允许回退时，框架才会先备份再原地写入。备份文件名为 `<文件名>.ultitools-backup-<16 位十六进制>`，在打开目标前同步；本次运行已为同一文件写过、且内容未变的备份，先从当前目标通过同步临时文件和原子替换刷新。服主自己的 `<文件名>.bak` 不会被读取、写入或删除。备份失败保持目标和旧备份。如果之后的原地写在打开目标后失败（写到一半中断，或 force 失败），框架先从备份写回目标原来的字节并删除备份，然后才把 `IOException` 交给调用方，因此文件保持写入前的内容。面板批次以同样方式放回它打开过的每个文件，并报告失败。

如果放回本身也失败，一条 SEVERE 列出文件和备份（从不含内容），备份保留。此后在重载之前，该配置把文件视为读取后已被改动：服主操作写入和面板编辑会以 “the file changed since it was read” 被拒绝，`save()` 不写入。服主对比文件与备份，必要时用备份覆盖文件，然后重载。成功的原地写入所用的备份，在下一次成功严格加载该文件、且备份内容仍与写入时一致时删除。

文件无法读取、无法解析或不是有效 UTF-8 时，所有实体写入路径都受保护。成功加载后才解除保护。启动时写入因 I/O 错误失败的文件也受同样的保护；自 v7.9.0 起，被拒绝的面板编辑和服主保存会注明原因是写入失败。

框架先缓存注册时的初始化写入，等所有选定实体完成绑定并通过校验后再写入。如果框架拒绝整个批次，所有文件都保持不变。批次通过后，各文件独立保存。写入前，框架会检查文件内容是否仍与注册时读取的字节一致。

面板先校验并暂存触及的文件，再一起提交；如果更新请求被正常拒绝，框架会在进程内回滚已写入的文件，保留原有运行值并返回失败。存储故障也可能阻止恢复；这不是跨文件的崩溃安全事务。

面板映射叶项按真实完整文件键和整个字段声明转换器处理。唯一变更保存，歧义或不存在变更拒绝整个请求并定位路径；未变显示项不算编辑。无关待保存内存和独立磁盘兄弟项保持。

面板编辑经写入闸门只写它指定的键：在这些键处替换服主改过的值（即服主的同意），文件的其余每个字节保持不变。闸门拒绝的文件会收到注明原因的错误回复。编辑 `Location` 这类 Bukkit 值中的一个字段时，写入的是文件中原样的整个值、只改该字段，其余字段保持服主写的文字（`y: 64` 不变），并且只在文件仍是读取时的值时写入；否则回复要求先重载。

## 重载配置文件

```java
UltiToolsPlugin.getConfigManager().reloadConfigs(module);
```

这个调用只重载文件，不会应用配置绑定、重读模块消息覆盖、刷新注释或调用 `onReload()`。自 v7.10.0 起，它会运行这些文件对应的 [`@OnConfigChange` 方法](#bean-reload-hooks)。`/ul reload` 会为模块执行上述全部步骤，模块自己的 `reloadSelf()` 和 `reloadWithReport()` 也一样。因此，模块可以在自己的命令里提供相同的重载。自 v7.10.0 起，`reloadAndReply` 还会用 `/ul reload <name>` 的消息、按发送者的语言回复结果：

```java
@CmdMapping(format = "reload", permission = "mymodule.reload")
public void reload(@CmdSender CommandSender sender) {
    plugin.reloadAndReply(sender); // plugin 是注入的 UltiToolsPlugin
}
```

重载失败时会记录日志并回复，不抛出异常。部分重载时控制台不会收到回复，因为日志已经列出未能重载的部分。在更早的版本中，或需要自定义回复时，使用 `reloadWithReport()`：

```java
@CmdMapping(format = "reload", permission = "mymodule.reload")
public void reload(@CmdSender CommandSender sender) {
    try {
        ReloadReport report = plugin.reloadWithReport(); // plugin 是注入的 UltiToolsPlugin
        sender.sendMessage(report.isPartial()
            ? "部分重载: " + String.join("; ", report.getPartialReasons())
            : "重载完成");
    } catch (RuntimeException e) {
        sender.sendMessage("重载失败: " + e.getMessage());
    }
}
```

`reloadWithReport()` 返回未能重载的部分；`reloadSelf()` 执行相同的步骤，但没有返回值。两者失败时都会记录日志，再重新抛出异常。请在服务器线程上调用，不要给这个命令加 `@RunAsync`。在其他线程上调用时不会重载任何内容：框架记录一条拒绝日志，报告标记为部分重载。

外部插件没有 `onReload()` 钩子，应调用 [`UltiToolsAPI.reload(this)`](/zh/guide/advanced/external-plugin-api#typed-configuration)，它同样返回 `ReloadReport`；自 v7.10.0 起也可以调用 `UltiToolsAPI.reloadAndReply(this, sender)`。同样自 v7.10.0 起，它的 Bean 可以用 [`@OnReload` 方法](#bean-reload-hooks)代替这个钩子。

重载时，框架将内存中的字段和磁盘文件分别与上次有效的配置比较。只有内存改过的值会保留并标记为未保存。只有磁盘改过时，框架采用磁盘值。两边都改过同一项时，以磁盘为准，并记录一条带位置、已脱敏的警告。映射按完整键递归，列表和标量原子处理。服主从文件中删掉的整个字段使用声明默认值，并警告一次列出该键；但模块自上次加载或保存后改过该字段时保留模块的值。两种情况都不写文件。单个配置实体的失败重载是全有或全无的：重载失败时（例如校验拒绝某个值），内存与调用前完全一致并重新抛出异常。被拒绝的值因此不会留在字段里，被下一次重载当作覆盖在已修正文件之上的未保存修改保留下来；修正文件后再次重载即可。文件无法读取或解析时同样如此：重载抛出列出该文件的 `ConfigurationException`。模块自己调用 `reload()` 且只捕获 `IOException` 的，应同时捕获 `ConfigurationException` 并在自己的回复里报告。磁盘该映射未变时保留内存独有顺序，重载不写入它；这不是并发映射插入顺序策略。

模块重载不是跨文件事务。首个失败文件会停止该模块剩余的重载步骤：此前成功的文件保留新值，失败的文件保留旧运行值。此时不会重读模块消息覆盖、执行最后的令牌注释刷新或调用 `onReload()`。完整重载仍会处理其他模块。

自 v7.0.0 起，完整 `/ul reload` 先重读框架配置、后备语言和框架消息覆盖，再重载各模块。自 v7.2.0 起，随后还会[重载已连接的外部插件](/zh/guide/advanced/external-plugin-api#typed-configuration)。自 v7.10.1 起，如果框架的 `config.yml` [无法读取](/zh/guide/essentials/data-storage#unreadable-config)，框架保留运行中的设置，并在回复中说明原因。`/ul reload <名称>` 不重读这些全局设置。成功重载模块配置后，框架应用配置绑定，重读该模块消息覆盖，按当前后备语言刷新框架拥有的令牌注释，再调用 `onReload()`。自 v7.10.0 起，[Bean 钩子](#bean-reload-hooks)在它之前运行。改 JAR 仍须重启；重载不重新注册命令。参阅[消息重载](/zh/guide/essentials/messages#reloading)。

### Bean 上的重载钩子 {#bean-reload-hooks}

自 v7.10.0 起，单例 Bean 可以自己响应重载，不再需要主类转发。模块和已连接的外部插件都能用。

```java
@Service
public class SideBarService {
    @Autowired
    private SideBarConfig config;

    @OnConfigChange(SideBarConfig.class)
    void rebuild() {
        // 重新读取文件后运行。
    }

    @OnReload
    void restart(ReloadReport report) {
        // 每次重载整个模块或插件时运行。
    }
}
```

| | `@OnConfigChange` | `@OnReload` |
|---|---|---|
| `/ul reload`、`/ul reload <名称>`、`UltiToolsAPI.reload(this)` | 每个方法运行一次，先运行 | 后运行 |
| 在面板编辑该配置文件（仅模块） | 运行 | 不运行 |
| 代码对该配置调用 `reload()` | 运行 | 不运行 |
| 启动时首次加载、`save()` | 不运行 | 不运行 |
| 参数 | 无 | 无，或一个 `ReloadReport` |

自 v7.14.1 起，一个变更监听器缺类或依赖库不兼容时，框架记录警告并继续调用后续监听器。只有模块支持面板编辑。保存后若模块因依赖链接失败而无法重载，面板会提示文件已保存、重载失败。请服主检查警告中提到的依赖。

- 重载整个模块或插件时，两者都在全部配置、配置绑定和消息重载完成后运行。模块主类的 `onReload()` 最后运行。
- Bean 按创建顺序运行，因此被注入的 Bean 先于使用它的 Bean。
- 每次重新读取文件都会运行 `@OnConfigChange`，即使没有值发生变化。不要在方法里重载它所监视的配置。
- 方法抛出异常时，控制台显示一条带堆栈的警告，其余方法照常运行。这次重载报告为部分完成，并列出该方法。面板编辑则回复已保存但未完全生效。
- 某个配置重载失败时，已经重载成功的文件对应的 `@OnConfigChange` 方法仍会运行，`@OnReload` 不运行。
- 方法必须是非静态的，并返回 `void`，可见性不限。其他写法会使模块或插件在启动时被拒绝。原型 Bean 和主类上的方法不会被调用。

用 `addChangeListener(...)` 添加的监听器会一直保留，直到你移除它。只添加一次，例如放在 `@PostConstruct` 方法里。如果放在每次重载都会运行的方法里，每次都会多出一个监听器。这两个注解不需要注册。

### 旧副本与失败消息

新版本副本替换旧副本时不保存旧副本的任何配置。新副本按文件现状读取；激活后警告一次，列出旧副本被丢弃的文件和键。卸载释放注册表所有者，不写入任何内容。

模块重载失败时，默认消息目录中的控制台消息分别是 `Module '<module>' failed to reload: <error>` 和 `模块 '<module>' 重载失败：<error>`；具体原因可能仍是英文。

## 已知限制

自 v7.3.0 起，框架启动时的写入检查通过后，如果您创建或修改了同名文件，或后续 I/O 错误导致写入失败，本次启动仍使用准备好的配置，不改变组件注册结果。模块和调用 `UltiToolsAPI.connect(this)` 的外部插件均如此。框架不会覆盖服主更新的文件。请查看告警、修复写入问题或确认磁盘上的配置，然后重启使其生效。

普通写入和选择性启用的崩溃安全写入都不承诺跨文件的崩溃安全事务。请勿让外部进程与服务器同时写同一文件。
