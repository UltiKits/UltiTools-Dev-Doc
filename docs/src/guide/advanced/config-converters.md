# Config Converters

This guide targets UltiTools-API 7.x (examples target 7.15). For 6.x, see the [archived v6.5.0 guide](/v6.5.0/guide/advanced/config-converters.html).

`ConfigConverter<T>` converts a declared Java value to plain configuration data and back. Register a converter with `@ConfigConverterFor` in the scan packages of your module or connected plugin before configuration construction. The storage document and registry coordination bridges are internal, not a module transaction API.

## Records without a converter {#records}

As of v7.10.0, a record can be the type of a setting, a list element, a map value or a component of another record, without a converter. This works the same way in a module and in a plugin connected with `UltiToolsAPI.connect(this)`. Ordinary classes still need a converter, and a converter you register for a record, or Bukkit serialization, still comes first.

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

The file format follows these rules:

| Question | Rule |
|---|---|
| Key name | The component's name, matched exactly. `@ConfigEntry(path = "...")` on the component gives another name. It is one key: a dot is refused at load, and so are a `comment` on a component and two components with the same key. |
| Missing key | The record is refused, unless the component is `@Nullable`; then it is `null`. The setting's declared default never fills in one component. |
| Empty value (`item: ~`) | The same as a missing key. As of v7.13.0, a [`ConfigText`](/guide/essentials/config-file#config-texts) is an empty text instead. |
| Wrong type | The record is refused. Numbers are never cut: `2.5` or a number that is too large is refused for an `int`. A whole number is accepted for a `double`. Text follows the coercions listed below. |
| List or map inside the record | One unreadable element refuses the whole record. Elements inside a record are never skipped. |
| Constraint annotation | Checked on the component. A violation refuses the load, reload or panel edit; with `onViolation = USE_DEFAULT`, the whole setting runs on its declared default. See [Config Validation](/guide/advanced/config-validation). |
| Your own rule | Throw an exception in the record's constructor. The record is refused, and the exception's message is shown to the operator. |
| Unknown key | Not used. It is reported at every load and reload, and stays in the file with its place and comment when the record is written. |
| Write order | Keys already in the file keep their place. New ones follow in component order. A `null` component is written without its key. |

`@Nullable` can come from any package, for example `org.jetbrains.annotations` or `org.jspecify.annotations`. A primitive component cannot be `@Nullable`.

A refused record is never repaired. A map value or list element is left out and the others load; a setting that is itself a record runs on its declared default. The file is not changed. The log and the reload report name the file, the component and the entry:

```text
File 'config/menu.yml', key 'buttons.shop.position', declared as int: found Double 2.5 (reason: Number is not exactly representable as java.lang.Integer); the whole entry 'buttons.shop' is left out (the file is not changed)
```

While the file holds a record that cannot be read:

- `save()` does not write over it.
- `saveOperatorChange` and `changeAndSave` on that setting throw `ConfigWriteRefusedException`, because writing the setting would delete what the operator wrote.
- `saveOperatorMapEntry`, `putOperatorEntry` and `removeOperatorEntry` can still write the other entries of a map. They can also replace or remove an entry that is itself such a record, but refuse an entry that holds one inside, for example in a list.

As of v7.12.2, the same rules cover [entries of every other type](/guide/essentials/config-file#unread-entries), and what the last load could not read counts until the next reload.

Also note:

- A component you add in a later release is missing from every existing file, so all existing records would be refused. Declare it `@Nullable` and choose the default in your code.
- A reload never mixes two versions of a record. If both your code and the operator changed the same one, the file's version wins, with a warning.
- When your code changes a list of records, an element keeps its unknown keys if the file has an equal element. If the list kept its length, an element changed in place keeps them too. Any other element counts as new.
- An unknown key with a value such as an unquoted date (`since: 2026-01-01`) refuses the record, because a save could not write it back. Quote the value.
- A record cannot be a map key.
- In the panel, a component that is missing from the file cannot be added by editing its path. Add it in the file.

## Converter API

The public types are in `com.ultikits.ultitools.config.convert`.

```java
public interface ConfigConverter<T> {
    Object toPlain(T value, ConversionContext ctx) throws ConversionException;
    T fromPlain(Object plain, ConversionContext ctx) throws ConversionException;
}
```

`ConversionContext` supplies `file()`, `path()` (an immutable list of whole keys), and `declaredType()` including generic arguments. Use `ctx.toPlain(nested)` for a nested runtime value and `ctx.fromPlain(nested, type)` for a nested declared type. A `ConversionException` takes a reason, file, whole path and declared type, optionally a cause; it provides located conversion failure information. The reason you pass is shown to the operator in the skip warning as `(reason: ...)`, redacted together with the value under a secret-shaped key, so write it for the operator: say what the setting expects.

## Plain data and round trips

Plain data is null, `String`, `Boolean`, `Integer`, `Long`, `BigInteger`, `Double`, lists and string-keyed maps of plain data. Return neither Bukkit `MemorySection` nor an arbitrary Java bean. UUIDs, enums and `BigDecimal` use text through their built-in converters. As of v7.13.0, so do [`Duration`](/guide/essentials/config-file#durations) and [`ConfigText`](/guide/essentials/config-file#config-texts). A registered Bukkit `ConfigurationSerializable` uses its serialization alias and plain map; a value read into an `Object` field stays plain, rather than automatically constructing a Bukkit object.

As of v7.14.1, the built-in UUID converter requires all 36 characters, including hyphens, in either letter case.

Your converter must satisfy forward equality for every value `x` of the declared type whose collections and arrays contain no null element. Typed collections (including `List<Object>`) and reference arrays (including `Object[]`) omit null elements on write with one located warning per field; a null element of a typed collection read from the file is skipped with a located warning. Null map values and null whole fields still round-trip. Plain data in a declared `Object` slot is unchanged. Reverse equality applies to canonical plain values `p` emitted by the converter (`p = toPlain(x)`):

```text
fromPlain(toPlain(x)) equals x
toPlain(fromPlain(p)) equals p
```

A converter may accept noncanonical input `q`. Its canonical form is `toPlain(fromPlain(q))`, and normalization must be stable:

```text
fromPlain(toPlain(fromPlain(q))) equals fromPlain(q)
```

Built-in coercions include number to String, numeric text to `int` or `float`, `"false"` to boolean and duplicate elements to a Set. They need not preserve the original noncanonical representation. Equality is semantic, not object identity; numeric plain values compare by value. Adding ten on read without subtracting ten on write violates forward equality. Panel map leaf edits and three-way reload depend on that equality to preserve unchanged siblings. Test null, nested values, converter-emitted plain values and accepted noncanonical inputs.

## Registration and lookup

A discovered converter must be a public top-level class with a public no-argument constructor. The package scanner does not discover nested converters. It is instantiated before configuration entities and is not an IoC bean; do not use injected dependencies or module initialization side effects. Put it in a scanned package: by default the package of the module class, or the packages named by `@UltiToolsModule(scanBasePackages = {...})`. Two registrations for the same target class refuse load and name both classes. `@ConfigConverterFor(value = T.class, exact = true)` serves only that exact class; the default `exact = false` also serves subtypes.

For an external plugin, put the converter in the package scanned by `UltiToolsAPI.connect`. A duplicate declaration fails the connection.

Lookup order is:

1. The module registry: exact class, non-exact superclass chain, then non-exact interfaces.
2. The framework registry, in the same order. As of v7.10.0 it includes [Bukkit registry types](/guide/essentials/config-file#enums-and-registry-values) such as `Sound`; your own converter for such a type still takes precedence. As of v7.13.0 it also includes `Duration` and `ConfigText`. A converter of your own for `Duration` still comes first, so nothing changes if you have one, but a setting that uses it cannot declare [`bareNumber`](/guide/essentials/config-file#bare-numbers).
3. Generic collection/map/array/enum and `Object` conversion.
4. Bukkit `ConfigurationSerializable` fallback with a registered alias.
5. As of v7.10.0, a [record](#records) that is not a collection or map.
6. No converter for a selected field type: module loading or plugin connection fails.

The framework checks full inherited generic types before it reads or creates any selected config file. As of v7.1.0, the refusal also names the declaring class and field, carries an error code and points to a page in the API JAR. The exception attached to the module's load warning reads, for example:

```text
[ULTI-5007] What happened: Module 'RecipeExample', file 'config/recipes.yml', key 'recipes' (example.config.Recipes#recipes): no config converter for example.config.RecipeDefinition (declared as Map<String, RecipeDefinition>)
How to fix: Register a converter for the missing type with @ConfigConverterFor in the host's scan packages, or use a supported plain-data field type such as Map<String, Object>.
Where to read: META-INF/ultitools-docs/errors/ULTI-5007.md in the UltiTools-API JAR
```

A whole-field conversion failure uses the initially declared default; invalid elements of typed collections or maps are skipped. The first line of a binding warning can read `[ULTI-5024] What happened: File '<file>', key '<key>', declared as <type>: found <kind> <value> (reason: <reason>); skipped or using the declared default`. The reason is omitted when unavailable; on a secret-shaped value, both the value and reason are shown as `<redacted>`. Unsupported runtime objects refuse a save before the file changes. As of v7.0.0, the world key in a Paper-serialized location is `world_key`; see [Saved locations](/guide/essentials/config-file#saved-locations).

## Converter example

Create `TokenConfig.java` and `TokenConverter.java` in `example.config`, a package your module scans. The first file declares the config entity and immutable value; the second contains the public top-level converter. The example targets 7.15. The map accepts exactly one `text` key holding text or null. As of v7.10.0, a record like this needs a converter only if you want rules other than those [above](#records); here, a map with an extra key is refused.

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
