---
description: "Use a Java record as the type of a setting to keep values that belong together, such as the keywords, answer and chance of an automatic reply."
---

# Records <Badge type="info" text="7.10+" />

An automatic reply has keywords, an answer, and a chance. A button has an item, a position, and a permission. Write such a group of values as a Java record, and you can use it directly as the type of a setting, without a converter. Modules and external plugins can both do this.

## Basic Usage {#basic-usage}

Write the record first. Each component is one key:

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/AutoReply.java

Then use it as a field, a list element, or a map value:

<<< @/../examples/src/main/java/com/ultikits/docs/spawn/AutoReplyConfig.java#replies

The file looks like this:

```yaml
replies:
  ip:
    keywords:
    - ip
    - address
    answer: play.example.com
    chance: 100
```

`permission` is `null`, so it is not written. To let admins add and remove entries with commands, see [Changing One Entry of a Map](./saving#map-entries).

::: danger Mark every component you add later with @Nullable
Old files do not have the new key. Without `@Nullable`, none of the server owner's existing entries can be read. With it, the new component is `null`, and your code decides the default.
:::

## Reading Rules {#rules}

| Case | Result |
|---|---|
| The name of a key | Exactly the name of the component. For another name, write `@ConfigEntry(path = "click-commands")` on the component. It has one level only and contains no `.` |
| A key is missing, or has no value | The whole record cannot be read. A component with `@Nullable` is `null`, and a `ConfigText` is an empty text |
| A wrong type, such as `2.5` for an `int` | The whole record cannot be read |
| One item of a list or map inside it cannot be read | The whole record cannot be read. The item is not skipped on its own |
| The server owner added other keys | A warning, and the record is still read. When the program writes the record, these keys are kept |

- A list item or map entry that cannot be read is skipped, and the others are used as usual. When the setting itself is one record, its default is used. The log names the file, the entry, and the component. The file does not change.
- An entry that could not be read is still in the file, and commands that write have some limits, see [Entries That Could Not Be Read](./saving#unread-entries).
- `@Nullable` from any package works. Primitive types such as `int` cannot have it, so use `Integer`.
- A record can contain another record and [every other type that a setting can have](./types). It cannot be the key of a map.
- When the program writes a record, a component without `@Nullable` must not be `null`.
- A component cannot have a `comment`. Write the explanation in the comment of the whole setting.

## Checking Components {#validation}

You can write [constraint annotations](../../advanced/config-validation) directly on components, such as `@Range` above. By default, a wrong value refuses the whole file. With `USE_DEFAULT`, the whole setting uses its default, not only this component.

Write your own rules in the constructor of the record:

```java
public record Reward(String name, int amount) {
    public Reward {
        if (amount <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
    }
}
```

An entry that breaks the rule is treated as one that cannot be read. The text of the exception appears in the log, so write it for the server owner.

## Changing a Value in a Record {#changing}

A record cannot be modified. Create a new one and write it:

```java
AutoReply old = config.getReplies().get(name);
AutoReply changed = new AutoReply(
        old.keywords(), newAnswer, old.chance(), old.permission());
config.putOperatorEntry("replies", name, changed,
        EntryPresence.MUST_BE_PRESENT);
```

## When Not to Use a Record {#when-not}

- To write the value as one line of text in the file, such as `10,64,-20`, use a [converter](../../advanced/config-converters).
- A type that is a normal class and not a record also needs a converter. If you can change it to a record, do that instead.
- When each entry needs its own comments, or the server owner manages each one separately, use [several files in one directory](../config-file#directory).
