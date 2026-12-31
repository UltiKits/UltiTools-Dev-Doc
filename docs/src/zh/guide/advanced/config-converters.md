# 配置转换器

本页以 UltiTools-API 7.x（示例面向 7.16） 为准；使用 6.x 时，请参阅[归档的 v6.5.0 指南](/zh/v6.5.0/guide/advanced/config-converters.html)。

`ConfigConverter<T>` 在声明 Java 值与普通配置数据之间双向转换。通过模块或已连接外部插件的扫描包内的 `@ConfigConverterFor` 在配置构造前注册。文档存储和注册表协调桥接是内部实现，不是模块事务 API。

## 不写转换器的 record {#records}

自 v7.10.0 起，record 可以直接作为设置、列表元素、映射值或另一个 record 的组件的类型，不需要转换器。模块和通过 `UltiToolsAPI.connect(this)` 连接的外部插件用法相同。普通类仍需要转换器；为 record 注册的转换器和 Bukkit 序列化仍然优先。

```java
public record Button(String item,
                     @Range(min = 0, max = 53) int position,
                     @Nullable String permission,
                     @ConfigEntry(path = "click-commands") List<String> commands) {}

@ConfigEntry(path = "buttons")
private Map<String, Button> buttons = Map.of("close", new Button("BARRIER", 49, null, List.of()));
```

```yaml
buttons:
  close:
    item: BARRIER
    position: 49
    click-commands: []
```

文件格式遵循以下规则：

| 问题 | 规则 |
|---|---|
| 键名 | 组件名，须完全一致。在组件上写 `@ConfigEntry(path = "...")` 可以换一个名字。它是一个完整的键：含点号时加载会被拒绝，组件上写 `comment`、两个组件使用同一个键也会被拒绝。 |
| 缺少键 | 拒绝该 record；组件标了 `@Nullable` 时取 `null`。不会用设置的声明默认值补上单个组件。 |
| 空值（`item: ~`） | 与缺少键相同。自 v7.13.0 起，[`ConfigText`](/zh/guide/essentials/config-file#config-texts) 为空文字。 |
| 类型不对 | 拒绝该 record。数值不会被截断：组件是 `int` 时，`2.5` 或过大的数会被拒绝。`double` 可以接受整数。文字按下文列出的内置转换处理。 |
| record 内的列表或映射 | 有一个元素无法读取，就拒绝整个 record。record 内部的元素不会被跳过。 |
| 约束注解 | 对组件进行检查。违反时拒绝加载、重载或面板编辑；设为 `onViolation = USE_DEFAULT` 时，整个设置改用声明默认值。参阅[配置校验](/zh/guide/advanced/config-validation)。 |
| 自定规则 | 在 record 的构造器中抛出异常。该 record 会被拒绝，异常消息会显示给服主。 |
| 陌生键 | 不使用。每次加载和重载都会报告；写入该 record 时，它连同位置和注释原样保留在文件中。 |
| 写入顺序 | 文件中已有的键保持原位，新键按组件顺序排在后面。值为 `null` 的组件不写键。 |

`@Nullable` 可以来自任何包，例如 `org.jetbrains.annotations` 或 `org.jspecify.annotations`。基本类型的组件不能标 `@Nullable`。

被拒绝的 record 不会被自动修补。映射值或列表元素会被略去，其余照常加载；设置本身就是 record 时，改用声明默认值。文件不会被修改。日志和重载报告会写明文件、组件和条目：

```text
File 'config/menu.yml', key 'buttons.shop.position', declared as int: found Double 2.5 (reason: Number is not exactly representable as java.lang.Integer); the whole entry 'buttons.shop' is left out (the file is not changed)
```

文件中存在无法读取的 record 时：

- `save()` 不会覆盖它。
- 对该设置调用 `saveOperatorChange` 和 `changeAndSave` 会抛出 `ConfigWriteRefusedException`，因为写入整个设置会删掉服主写的内容。
- 仍可用 `saveOperatorMapEntry`、`putOperatorEntry` 和 `removeOperatorEntry` 写入映射中的其他条目。条目本身就是这样的 record 时，可以替换或删除；条目内部含有这样的 record（例如在列表里）时，写入会被拒绝。

自 v7.12.2 起，同样的规则适用于[其他所有类型的条目](/zh/guide/essentials/config-file#unread-entries)，并以上次加载的结果为准，直到下次重载。

另请注意：

- 以后版本中新增的组件，在已有文件里都没有对应的键，会导致已有的 record 全部被拒绝。请将它标为 `@Nullable`，并在代码中取默认值。
- 重载不会把一个 record 的两个版本混在一起。代码和服主都改了同一个 record 时，以文件为准，并输出警告。
- 代码修改 record 列表时，如果文件中有相等的元素，该元素会保留陌生键；列表长度不变时，原位修改的元素也会保留。其他元素视为新元素。
- 陌生键的值如果是未加引号的日期（`since: 2026-01-01`）等，保存时无法写回，因此会拒绝该 record。请给值加上引号。
- record 不能作为映射的键。
- 文件中没有的组件，无法在面板中通过编辑其路径来添加，请直接写进文件。

## 转换器 API

公开类型位于 `com.ultikits.ultitools.config.convert`。

```java
public interface ConfigConverter<T> {
    Object toPlain(T value, ConversionContext ctx) throws ConversionException;
    T fromPlain(Object plain, ConversionContext ctx) throws ConversionException;
}
```

`ConversionContext` 提供 `file()`、完整键不可变列表 `path()` 和包含泛型的 `declaredType()`。用 `ctx.toPlain(nested)` 转换嵌套运行值，`ctx.fromPlain(nested, type)` 转换嵌套声明类型。`ConversionException` 构造参数是原因、文件、完整路径、声明类型，可选底层原因；它提供定位转换失败信息。传入的原因会以 `(reason: ...)` 显示在给服主的跳过警告里，键名形似密钥时与值一起脱敏，所以原因要写给服主看：说明该设置期望什么。

## 普通数据与往返

普通数据是 null、`String`、`Boolean`、`Integer`、`Long`、`BigInteger`、`Double`、这些数据组成的列表和字符串键映射。不能返回 Bukkit `MemorySection` 或任意 Java Bean。UUID、枚举、`BigDecimal` 由内置转换器用文字表示。自 v7.13.0 起，[`Duration`](/zh/guide/essentials/config-file#durations) 和 [`ConfigText`](/zh/guide/essentials/config-file#config-texts) 也是如此。注册的 Bukkit `ConfigurationSerializable` 使用序列化别名和普通映射；读入 `Object` 字段的值保持普通数据，不自动构造 Bukkit 对象。

自 v7.14.1 起，内置 UUID 转换器要求写全 36 个字符（含连字符），字母大小写均可。

转换器对声明类型中集合和数组均无 null 元素的每个值 `x` 必须满足正向相等。类型化集合（包括 `List<Object>`）和引用数组（包括 `Object[]`）写入时省略 null 元素，每个字段记录一条定位警告；从文件读取时，类型化集合里的 null 元素被跳过并给出定位警告。映射的 null 值与整个 null 字段仍可往返。声明为 `Object` 的普通数据槽保持原样。反向相等适用于转换器输出的规范普通值 `p`（`p = toPlain(x)`）：

```text
fromPlain(toPlain(x)) equals x
toPlain(fromPlain(p)) equals p
```

转换器可以接受非规范输入 `q`。其规范形式为 `toPlain(fromPlain(q))`，规范化必须稳定：

```text
fromPlain(toPlain(fromPlain(q))) equals fromPlain(q)
```

内置转换包括：数值转 String、数值文字转 `int` 或 `float`、`"false"` 转 boolean、重复元素转 Set。无需保留原始非规范表示。比较的是语义值，不是对象身份；普通数值按值比较。读时加十、写时不减十违反正向相等。面板映射叶编辑和三方重载依靠正向相等保持未改兄弟项。测试 null、嵌套值、转换器输出的普通值及接受的非规范输入。

## 注册与查找

发现的转换器需要是 public 顶层类，带 public 无参构造器；扫描器不发现嵌套转换器。转换器在配置实体前实例化，不是 IoC Bean；不能依赖注入或模块初始化副作用。放进会被扫描的包：默认是模块主类所在的包，或 `@UltiToolsModule(scanBasePackages = {...})` 指定的包。重复目标类型拒绝加载并列两个类。`@ConfigConverterFor(value = T.class, exact = true)` 只服务精确类型，默认 `exact = false` 也服务子类型。

外部插件请将转换器放在 `UltiToolsAPI.connect` 扫描的包内。重复声明会导致连接失败。

查找顺序为：

1. 模块注册表：精确类、非 exact 父类链、非 exact 接口。
2. 框架注册表，同样顺序。自 v7.10.0 起包含 `Sound` 等 [Bukkit 注册表类型](/zh/guide/essentials/config-file#枚举与注册表值)；你为这些类型注册的转换器仍然优先。自 v7.13.0 起还包含 `Duration` 和 `ConfigText`。你自己的 `Duration` 转换器仍然优先，已有转换器时行为不变，但使用它的设置不能声明 [`bareNumber`](/zh/guide/essentials/config-file#bare-numbers)。
3. 泛型集合、映射、数组、枚举、`Object` 转换。
4. 有注册别名的 Bukkit `ConfigurationSerializable` 后备转换。
5. 自 v7.10.0 起，不是集合或映射的 [record](#records)。
6. 所选字段类型缺少转换器时，模块加载或外部插件连接失败。

在读取或创建选中的配置文件前，框架会检查字段完整的继承泛型类型。自 v7.1.0 起，拒绝信息还会写出声明该字段的类和字段名，带上错误码，并给出 API JAR 中的说明文件。模块加载警告所附异常的消息例如：

```text
[ULTI-5007] What happened: Module 'RecipeExample', file 'config/recipes.yml', key 'recipes' (example.config.Recipes#recipes): no config converter for example.config.RecipeDefinition (declared as Map<String, RecipeDefinition>)
How to fix: Register a converter for the missing type with @ConfigConverterFor in the host's scan packages, or use a supported plain-data field type such as Map<String, Object>.
Where to read: META-INF/ultitools-docs/errors/ULTI-5007.md in the UltiTools-API JAR
```

整个字段转换失败时使用最初声明的默认值；类型化集合或映射中的无效项跳过。绑定警告的首行示例：`[ULTI-5024] What happened: File '<file>', key '<key>', declared as <type>: found <kind> <value> (reason: <reason>); skipped or using the declared default`。有转换原因才输出括号部分；检测到形似密钥的值时，值和原因均显示为 `<redacted>`。保存时遇到不支持的运行时对象，写入会被拒绝，文件不变。自 v7.0.0 起，Paper 序列化位置的世界键是 `world_key`，详见[保存的位置](/zh/guide/essentials/config-file#saved-locations)。

## 转换器示例

在模块扫描包 `example.config` 中分别创建 `TokenConfig.java` 和 `TokenConverter.java`。第一个文件定义配置实体和不可变值；第二个文件定义公开顶层转换器。示例面向 7.16，映射只接受一个值为文本或 `null` 的 `text` 键。自 v7.10.0 起，这样的 record 只有在需要与[上文](#records)不同的规则时才需要转换器；本例会拒绝带有多余键的映射。

```java
package example.config;

import com.ultikits.ultitools.abstracts.AbstractConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntry;

@ConfigEntity("config/tokens.yml")
public class TokenConfig extends AbstractConfigEntity {
    public record Token(String text) {}

    @ConfigEntry(path = "token")
    private Token token = new Token("hello");

    public TokenConfig(String path) {
        super(path);
    }
}
```

```java
package example.config;

import java.util.LinkedHashMap;
import java.util.Map;
import example.config.TokenConfig.Token;
import com.ultikits.ultitools.config.convert.ConfigConverter;
import com.ultikits.ultitools.config.convert.ConfigConverterFor;
import com.ultikits.ultitools.config.convert.ConversionContext;
import com.ultikits.ultitools.config.convert.ConversionException;

@ConfigConverterFor(Token.class)
public class TokenConverter implements ConfigConverter<Token> {
    @Override
    public Object toPlain(Token value, ConversionContext ctx) {
        if (value == null) { return null; }
        Map<String, Object> plain = new LinkedHashMap<>();
        plain.put("text", value.text());
        return plain;
    }

    @Override
    public Token fromPlain(Object plain, ConversionContext ctx) throws ConversionException {
        if (plain == null) { return null; }
        if (!(plain instanceof Map<?, ?> map) || map.size() != 1 || !map.containsKey("text")) {
            throw failure(ctx);
        }
        Object text = map.get("text");
        if (text != null && !(text instanceof String)) { throw failure(ctx); }
        return new Token((String) text);
    }

    private ConversionException failure(ConversionContext ctx) {
        return new ConversionException("Expected only a text key containing text or null",
                ctx.file(), ctx.path(), ctx.declaredType());
    }
}
```
