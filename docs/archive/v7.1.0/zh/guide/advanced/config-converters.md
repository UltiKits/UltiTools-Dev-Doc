# 配置转换器

本页以 UltiTools-API 7.0 为准；使用 6.x 时，请参阅[归档的 v6.5.0 指南](/zh/v6.5.0/guide/advanced/config-converters.html)。

`ConfigConverter<T>` 在声明 Java 值与普通配置数据之间双向转换。通过模块扫描包内的 `@ConfigConverterFor` 在配置构造前登记。文档存储和注册表协调桥接是内部实现，不是模块事务 API。

## 转换器 API

公开类型位于 `com.ultikits.ultitools.config.convert`。

```java
public interface ConfigConverter<T> {
    Object toPlain(T value, ConversionContext ctx) throws ConversionException;
    T fromPlain(Object plain, ConversionContext ctx) throws ConversionException;
}
```

`ConversionContext` 提供 `file()`、完整键不可变列表 `path()` 和包含泛型的 `declaredType()`。用 `ctx.toPlain(nested)` 转换嵌套运行值，`ctx.fromPlain(nested, type)` 转换嵌套声明类型。`ConversionException` 构造参数是原因、文件、完整路径、声明类型，可选底层原因；它提供定位转换失败信息。传入的原因会以 `(reason: ...)` 显示在给服主的跳过警告里，键名像密钥时与值一起脱敏，所以原因要写给服主看：说明该设置期望什么。

## 普通数据与往返

普通数据是 null、`String`、`Boolean`、`Integer`、`Long`、`BigInteger`、`Double`、这些数据组成的列表和字符串键映射。不能返回 Bukkit `MemorySection` 或任意 Java bean。UUID、枚举、`BigDecimal` 由内置转换器用文字表示。注册的 Bukkit `ConfigurationSerializable` 使用序列化别名和普通映射；读入 `Object` 字段的值保持普通数据，不自动构造 Bukkit 对象。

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

发现的转换器需要是 public 顶层类，带 public 无参构造器；扫描器不发现嵌套转换器。转换器在配置实体前实例化，不是 IoC bean；不能依赖注入或模块初始化副作用。放进会被扫描的包：默认是模块主类所在的包，或 `@UltiToolsModule(scanBasePackages = {...})` 指定的包。重复目标类型拒绝加载并列两个类。`@ConfigConverterFor(value = T.class, exact = true)` 只服务精确类型，默认 `exact = false` 也服务子类型。

查找顺序为：

1. 模块注册表：精确类、非 exact 父类链、非 exact 接口。
2. 框架注册表，同样顺序。
3. 泛型集合、映射、数组、枚举、`Object` 转换。
4. 有登记别名的 Bukkit `ConfigurationSerializable` 后备转换。
5. 无转换器：选中配置类型检查拒绝模块加载。

在读取或创建选中的配置文件前，框架会检查字段完整的继承泛型类型。自 v7.1.0 起，拒绝信息还会写出声明该字段的类和字段名，带上错误码，并给出 API JAR 中的说明文件。模块加载警告所附异常的消息例如：

```text
[ULTI-5007] What happened: Module 'RecipeExample', file 'config/recipes.yml', key 'recipes' (example.config.Recipes#recipes): no config converter for example.config.RecipeDefinition (declared as Map<String, RecipeDefinition>)
How to fix: Register a converter for the missing type with @ConfigConverterFor in the module's scan packages, or use a supported plain-data field type.
Where to read: META-INF/ultitools-docs/errors/ULTI-5007.md in the UltiTools-API JAR
```

整个字段转换失败时使用最初声明的默认值；类型化集合或映射中的无效项跳过。绑定警告的首行示例：`[ULTI-5024] What happened: File '<file>', key '<key>', declared as <type>: found <kind> <value> (reason: <reason>); skipped or using the declared default`。有转换原因才输出括号部分；检测到疑似秘密的值时，值和原因均显示为 `<redacted>`。保存时遇到不支持的运行时对象，写入会被拒绝，文件不变。自 v7.0.0 起，Paper 序列化位置的世界键是 `world_key`，详见[保存的位置](/zh/guide/essentials/config-file#saved-locations)。

## 转换器示例

在模块扫描包 `example.config` 中分别创建 `TokenConfig.java` 和 `TokenConverter.java`。第一个文件定义配置实体和不可变值；第二个文件定义公开顶层转换器。示例面向 7.0，映射只接受一个值为文本或 `null` 的 `text` 键。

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

## 旧解析器迁移

7.0 不提供 `@ConfigEntry(parser = ...)`。删掉该参数；自定义转换改成扫描包中的 `@ConfigConverterFor`，基本类型和普通映射直接使用内置转换。其他迁移步骤见[从 6.x 升级到 7.0](/zh/guide/advanced/upgrading-to-7)。写入保护与重载规则见[配置文件](/zh/guide/essentials/config-file)。
