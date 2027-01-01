# Text Written by the Server Owner <Badge type="info" text="7.13+" />

A server name or a welcome line is written by the server owner in a configuration file. Declare such a setting as `ConfigText`. The server owner can then use colours and placeholders such as `{player}`, and you do not have to replace anything yourself. A module declares `api-version: 71300` or higher.

## Where a Text Belongs {#where}

A default text written to a configuration file has only one language, and it stays the same when the server changes its language. Therefore:

| Text | Where to put it |
|---|---|
| Written by you: replies, titles, item names, help | [Language files](../messages), which the server owner can [change](../../server/language#overrides) |
| Known only to the server owner: server name, web address, title of a shop | A setting. Leave the default empty, or use something that is the same in every language |
| You have a default, but owners often want their own | Both. The setting is empty by default and is used once it is filled in |

## Declaring and Sending {#send}

<<< @/../examples/src/main/java/com/ultikits/docs/mail/GreetingConfig.java#setting

<<< @/../examples/src/main/java/com/ultikits/docs/mail/Greeting.java#send

The server owner can write:

```yaml
join-message: '&6Welcome back, <bold>{player}</bold>! Day {days}'
```

The player sees "Welcome back, Steve! Day 3" in gold, with the name in bold. If the setting is empty, the player sees `join.welcome` from the language file, in their own language.

- Without a default message, use `with(args…)` instead of `orMessage`.
- A `ConfigText` is also a `Text`. It works in the chat, the action bar, titles, item names, menus and [`Refusal.of`](../command/guards#refusals).
- What the server owner wrote is the same in every language. Numbers and dates in it follow the language of the player. With `shared`, they have one language too.
- Arguments that are not used are ignored. Two arguments with the same name throw an exception.
- `raw()` returns what the server owner wrote.

### Sending Nothing When Empty {#empty}

`with` sends an empty text as an empty message, so the player sees an empty line. Check first:

```java
if (!config.getJoinMessage().raw().isBlank()) {
    messages.send(player, config.getJoinMessage().with(name));
}
```

An [external plugin](../messages#external-plugin-messages) without language files must not use `messages.key`, which would name a key of the framework. Write the default text in the setting and use only `with`.

## Content From Players {#values}

Pass everything a player can control with `Arg.string`. It is shown as it is:

| Value of `{player}` | `&a{player}` shows |
|---|---|
| `&cAdmin` | `&cAdmin` in green |
| `<red>Admin` | `<red>Admin` in green |
| `{days}` | `{days}` in green |
| `§cAdmin` | `Admin` in green |

::: danger Do not replace placeholders yourself
`raw().replace("{player}", name)` makes colour codes and tags in a player name work. The same holds for values from the [placeholders of other plugins](../../advanced/placeholders#reading), which can contain text typed by players.
:::

`Arg.component` and `Arg.text` keep colours and click events. Use them only for your own text.

## What the Server Owner Can Write {#syntax}

Put the forms your setting needs into its comment. The whole text belongs in single quotes, which the table leaves out. `player` is `Steve` and `price` is `12345`:

| In the file | The player sees |
|---|---|
| `&aHi {player}`, `<green>Hi {player}` or `<green>Hi <player>` | `Hi Steve` in green |
| `&#ff8800News` or `&x&f&f&8&8&0&0News` | `News` in that colour |
| `&lNews &6today` | `today` in gold and not bold. A colour code ends the formats of earlier codes |
| `<bold>News &6today` | `today` in gold and bold. A colour code does not end a tag |
| `<bold>&6at eight</bold> then` | `then` without colour. A colour code inside a tag lasts until the tag ends |
| `<price:"#,##0.00"> coins` | `12,345.00 coins` |
| `<{player}> hi` | `<Steve> hi` |
| `{plyaer}` | `{plyaer}`, as typed, because there is no such value |
| `R&<i></i>D` | `R&D`. In a plain `R&D`, `&D` is a colour code |
| `\<red>` | `<red>` |

- A colour code is `&` or `§` followed by `0-9`, `a-f`, `k-o` or `r`, in upper or lower case. Any other `&` is an ordinary character, and any other `§` is removed. `&r` ends all colours and formats, also those of tags.
- When tags for the same format are nested, the innermost one counts.
- `{player}` can be in upper or lower case. `{gold}` is your value, and `<gold>` is the colour.
- Inside a tag, `&` and `{player}` do not work. Use tags and `<player>`, for example `<hover:show_text:"<red><player> is online">`. Commands and web addresses of clicks cannot contain placeholders.
- `<selector>`, `<nbt>`, `<score>`, clicks that open a file, hover that does not show text, and addresses other than `http` or `https` are not supported and are shown as typed. An address without a protocol gets `https://`.
- One line break at the end is removed.
- A text that cannot be shown, for example because its tags are nested too deeply, appears as typed, and the log has a warning.

For quotes, several lines and lists, see [Types of Settings](../config/types#config-texts).

## Replacing a Default Text You Released {#replace-defaults}

You used to put the default text in the setting, and now it should follow the language of the player:

1. Add the text to every language file.
2. Make the default of the setting empty. Existing files stay as they are.
3. When reading, treat every default you ever released as if it were empty:

<<< @/../examples/src/main/java/com/ultikits/docs/mail/Greeting.java#shipped

Compare a list as a whole. Owners who never changed the text then get the one that follows the language, and the others keep their own.

::: danger Do not empty the setting for the server owner
If you miss a single old default, you delete text that somebody wrote. The code above does not write to the file.
:::

An owner who wants everyone to see the old default text cannot be told apart from one who never changed it. Say so in your release notes. They can write the text into [the file of each language](../../server/language#overrides).

## Moving & Colour Codes to Language Files {#legacy-text}

Language files do not know `&a`. Convert a text once with this code and copy the output:

```java
Component old = LegacyComponentSerializer.legacyAmpersand()
        .deserialize("&aWelcome, &l{PLAYER}&r!");
String line = MiniMessage.miniMessage().serialize(old)
        .replace("{PLAYER}", "<player>");
// <green>Welcome, <bold><player></bold></green>!
```
