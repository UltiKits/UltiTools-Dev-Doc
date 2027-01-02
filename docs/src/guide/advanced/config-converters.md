---
description: "Write a converter when the text in a configuration file does not match the Java object, for example when one line 10,64,-20 stands for a position."
---

# Config Converters

The framework already knows the [common types](../essentials/config/types) and [records](../essentials/config/records). You need your own converter only when the text in the file does not match the Java object, for example when the file has one line `10,64,-20` and your code needs a position object. Modules and external plugins can both use converters.

## Basic Usage {#basic-usage}

This is the type that the code uses:

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/BlockPoint.java

A converter works in both directions. `toPlain` writes to the file, and `fromPlain` reads from it:

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/BlockPointConverter.java

With `@ConfigConverterFor`, there is nothing to register. A setting can use the type directly:

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/TypesConfig.java#converter

```yaml
# x,y,z
portal: 10,64,-20
```

It also works inside lists, maps, and records, such as `List<BlockPoint>`.

## Requirements {#rules}

- The class is a public top-level class with a public constructor without arguments.
- It is in a package that is scanned. By default, that is the package of the main class and the packages below it, see [Scanned Packages](./auto-register#packages).
- It is not a bean, so nothing can be injected. It is created before the configurations are read, so it cannot use a configuration or the database either.
- When one type has two converters, the module does not load.

`toPlain` can return only `null`, text, numbers, `true` or `false`, lists, and maps with text keys.

::: warning Writing a value and reading it back must give an equal object
`fromPlain(toPlain(x))` must `equals` the original `x`. Otherwise, a reload treats an unchanged setting as changed and can overwrite an edit of the server owner. The type needs a correct `equals`, and a record is the easiest way to get one.
:::

When the file has a key without a value, the framework does not call the converter, and the field is `null`. Code that uses the setting has to check for it.

## Reporting Errors {#errors}

When the server owner wrote something wrong, throw a `ConversionException` with four arguments, as in the example above: the reason, the file, the path of the key, and the declared type.

The reason appears in the log, so say what should be entered. The setting then uses its default, and in a list or map only this element is skipped. The file does not change.

## Types That Contain Other Types {#nested}

When your type contains a type that the framework knows, such as a `Location` or an enum, do not convert it yourself. Use `context`:

| Method | Where to use it |
|---|---|
| `context.toPlain(value)` | In `toPlain`, to convert a value inside your object |
| `context.fromPlain(plain, type)` | In `fromPlain`, to read a value of the given type |

## Precedence {#lookup}

Your converter comes before the ones of the framework. With a converter for `Sound`, for example, you can accept old constants that have been renamed.

- By default it is also used for subclasses. To use it only for this class, write `@ConfigConverterFor(value = Shape.class, exact = true)`.
- With your own converter for `Duration`, you can no longer use [`bareNumber`](../essentials/config/types#bare-numbers).
- When no converter can handle the type of a field, the module stops loading before any file is read. The log has the code `ULTI-5007` and names the field.

## Where Old Links Went {#moved}

The headings of this page have changed, and records have their own page. An old link takes you to the new place. If it does not, look it up here.

| Page | Former heading |
|---|---|
| Records | [Records without a converter](../essentials/config/records){#records .moved-anchor} |
| This page | [Converter API](#basic-usage){#converter-api .moved-anchor}, [Plain data and round trips](#rules){#plain-data-and-round-trips .moved-anchor}, [Registration and lookup](#rules){#registration-and-lookup .moved-anchor}, [Converter example](#basic-usage){#converter-example .moved-anchor} |
