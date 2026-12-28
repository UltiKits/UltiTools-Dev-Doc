# Messages and Languages

As of v7.0.0, the framework has a text engine in the package `com.ultikits.ultitools.text`. Messages are Adventure components written in MiniMessage. Each player sees them in their own Minecraft client language, and the texts come from YAML language files with dotted keys. Operators change texts in override files, and a fallback language covers players whose language has no translation and the console.

::: info As of v7.0.0
This page describes the framework as of v7.0.0.
:::

## Language files

As of v7.14.1, an invalid hover or click tag appears literally while other formatting and arguments still render. This covers unknown item, entity or item component names, air, counts outside 1–99, invalid web URLs and control characters in commands. UltiTools warns once per key and language. Item component values are unchecked and can still prevent delivery.

A module ships one UTF-8 file per language under `messages/` at the root of its JAR, that is `src/main/resources/messages/<locale>.yml` in a Maven project:

```text
src/main/resources/messages/en.yml
src/main/resources/messages/zh.yml
```

Each value is a MiniMessage string. A key is a lowercase path of dot-separated segments made of `a-z`, `0-9`, `_` and `-`. Nested mappings and dotted keys are equivalent, so the two files below define the same key `home.set.success`:

```yaml
home:
  set:
    success: "<green>Home <home> set.</green>"
```

```yaml
home.set.success: "<green>Home <home> set.</green>"
```

The rules the loader applies:

- Only `.yml` files are read. A `.yaml` file is skipped with a warning. A file name consists of letters, digits, `_` or `-` followed by `.yml`; subdirectories of `messages/` are not catalogues.
- Files must be UTF-8; a UTF-8 BOM is accepted.
- Scalar keys and values are read as literal strings. Unquoted `yes`, `no`, `Yes`, `true`, `123`, `null` and `~` stay text and are not converted to YAML booleans, numbers or nulls.
- Lists and non-scalar keys are rejected with warnings. Nested mappings only group dotted paths.
- Use MiniMessage tags such as `<green>`. An ampersand code such as `&a` appears literally. A legacy code such as `§a` makes MiniMessage reject the whole template. The framework logs a format warning once and displays the original text, including unresolved arguments such as `<home>`.
- Use language-only files such as `zh.yml`. When you add a regional variant such as `zh_CN.yml`, ship the base `zh.yml` as well: a regional-only language warns on load and is not selected for other regions or for language-only requests.

## Source language

The source language is the language a module's own texts are written in. Declare it in the module's `plugin.yml`:

```yaml
source-language: en
```

If the key is omitted, the source language is `en`. An invalid value is logged as `Module '<name>' has invalid source-language '<value>'; using en`. The source language is the last catalogue the lookup tries before it shows the key itself (see [Language selection](#language-selection)), so ship a complete file for it.

## Using `Messages`

Each module gets its own `Messages` service. Inject it like any other bean:

```java
@Service
public class HomeNotices {
    @Autowired
    private Messages messages;

    public void homeSet(Player player, String homeName) {
        messages.send(player, messages.key("home.set.success"), Arg.string("home", homeName));
    }
}
```

The injected instance is bound to the module's namespace. The namespace is the module's `plugin.yml` name in lower case, with every character outside `a-z`, `0-9`, `_`, `.` and `-` replaced by `_` (`MessageKey.namespaceFor`). The framework's own namespace is `ultitools`.

- `messages.key(path)` returns the `MessageKey` `<namespace>:<path>`. `MessageKey.of(namespace, path)` and `MessageKey.parse("namespace:path")` build keys for any namespace, and every namespace can be rendered.
- `Text.of(key, args...)` is a deferred message: a key and its arguments, rendered only when the viewer's locale is known. Use it for names, titles, labels and lore that are stored before delivery. `Text.plain(string)` and `Text.literal(component)` are fixed text, identical for all locales. As of v7.13.0, a [`ConfigText`](#config-text), which an operator writes in a configuration file, is a `Text` too.
- `send(audience, text)` and `send(audience, key, args...)` send chat text. `sendActionBar(audience, text)` sends action-bar text.
- `render(text, viewer)` and `render(text, locale)` return the `Component` without sending it. Both have a `(key, viewer or locale, args...)` shorthand.
- `isDefined(key, locale)` reports whether the exact locale or its language defines the key, without fallback.

As of v7.3.0, modules and external plugins connected through `UltiToolsAPI.connect(this)` can use the methods below on their injected `Messages`. Module authors must declare `api-version` of at least `730` in the module descriptor. External plugins need UltiTools 7.3.0 or later installed on the server; keep the Paper API version in their own descriptor.

| Method | Result |
| --- | --- |
| `text(path, args...)` | Builds deferred `Text`, equivalent to `Text.of(key(path), args...)`. Use it when you need to keep or reuse the text before rendering or sending it |
| `sendPath(audience, path, args...)` | Sends chat text for a path, equivalent to `send(audience, text(path, args...))` |
| `sendActionBar(audience, key, args...)` | Sends action-bar text for a `MessageKey`, equivalent to `sendActionBar(audience, Text.of(key, args...))` |
| `sendActionBarPath(audience, path, args...)` | Sends action-bar text for a path, equivalent to `sendActionBar(audience, text(path, args...))` |

The `path` forms use the namespace of the `Messages` view, just like `key(path)`; pass `home.set.success`, not `namespace:home.set.success`. The send helpers use the same per-recipient language selection as `send` and `sendActionBar` with a `Text`.

As of v7.10.0, `plain(text)` returns a `String` for log lines: the text in the server's [fallback language](#language-selection), without colours, decorations or click and hover events. Line breaks are kept. It works for modules (`api-version` of at least `71000`) and for connected external plugins:

```java
getLogger().info(messages.plain(messages.text("shop.loaded", Arg.number("count", count))));
```

`Messages` is thread-safe and can be called from any thread. A missing catalogue or key never throws.

### Per-recipient delivery

`send`, `sendActionBar` and `forEachRecipient(audience, text, action)` expand a forwarding audience, such as the server audience or a group of players, and resolve each recipient's locale. As of v7.8.0, recipients with the same locale share one rendered component within a call. The action still runs once for each recipient and never for the forwarding audience itself. A player who joins during the call may be skipped, and one who quits during the call may still be passed to the action, where sending does nothing.

### Shared objects

An object every player sees, such as an entity name, a text display or a shared boss bar, cannot be rendered per recipient. Use `messages.shared(text)` for its text:

```java
display.text(messages.shared(Text.of(messages.key("hologram.welcome"))));
```

With `language: auto`, a translated text becomes a translatable component that Paper renders per client; its fallback is the text rendered in the fallback language. With a concrete `language`, the text is rendered on the server in the forced language. Literal text stays literal.

As of v7.13.0, a [`ConfigText`](#config-text) is rendered once, in the forced language or, with `language: auto`, in the fallback language. Numbers and lengths of time in it do not follow each player's language here. To show them in each player's language, send the text to each player.

## Arguments

A translation refers to arguments by name, for example `"Welcome, <player>!"`. Positional arguments are not supported. Argument names match `[a-z0-9_-]+`, must be unique within one `Text`, and take precedence over a built-in MiniMessage tag of the same name.

| Factory | Value | Formatting written in the translation |
| --- | --- | --- |
| `Arg.string(name, value)` | `String` | none; shown literally |
| `Arg.number(name, value)` | immutable `Number` such as `Integer`, `Long`, `Double`, `BigDecimal` | `<n>` default number format; `<n:'#,##0.00'>` a `DecimalFormat` pattern; `<n:'de-DE':'#,##0.00'>` an explicit locale; `<n:choice:'…'>` a `ChoiceFormat` pattern |
| `Arg.time(name, value)` | `Instant`, `ZonedDateTime`, `OffsetDateTime`, `LocalDateTime`, `LocalDate`, `LocalTime` | `<t>` the locale's medium style; `<t:'d MMMM yyyy'>` a `DateTimeFormatter` pattern |
| `Arg.duration(name, value)` | `Duration`, as of v7.10.0 | none; `1 day 12 hours 30 minutes` in the render locale |
| `Arg.text(name, text)` | `Text` | none; rendered in the enclosing message's locale |
| `Arg.component(name, component)` | `ComponentLike` | none; shorthand for `Arg.text(name, Text.literal(component))` |

As of v7.3.0, `Arg.of(name, value)` chooses `Arg.text`, `Arg.component`, `Arg.number` or `Arg.time` based on whether the value is a `Text`, `ComponentLike`, `Number` or `TemporalAccessor`, respectively. It rejects `null`. Other values become literal string arguments through `String.valueOf(value)`, which calls `toString()`; MiniMessage does not parse the result.

As of v7.10.0, `Arg.duration` shows every unit that is not zero, from days down to seconds. Two weeks are `14 days`, a fraction of a second is dropped, and a negative length starts with `-`. The unit names are the framework's own messages under `text.duration`, in English and Chinese. Other languages show the unit names in the server's fallback language, unless the server owner adds translations to `plugins/UltiTools/messages/<locale>.yml`. `Arg.of` still shows a `Duration` as its ISO form, such as `PT36H`. A module that uses `Arg.duration` must declare `api-version: 71000`; an external plugin needs UltiTools 7.10.0 or later on the server.

Use immutable values. For example, pass an `Integer` instead of an `AtomicInteger`, whose later changes would change the rendered number. `Date` and `Calendar` become strings; convert them to an `Instant` for locale-aware formatting. A `MessageKey` likewise renders as the literal `namespace:path`; wrap it in `Text.of(key)` to render the translation instead.

A choice pattern selects text by the number, for example `<n:choice:'0#no items|1#one item|1<<n> items'>`; the selected text is parsed as MiniMessage with the same arguments, so `<n>` inside it prints the formatted number.

Formatting uses the requested locale, even when the message text came from a fallback catalogue. An `Instant` is shown in the server's default time zone; zoned and offset values are shown in their own zone or offset. Quote a pattern that contains `:`, `<`, `>` or a quote. A format the engine cannot apply never makes rendering throw: the value is shown in its default format, and one warning is logged. As of v7.13.1, there is one warning per key, argument and language file, and it names the language of that file. In earlier versions there was one for each requested language, and it named that language. The same applies to a malformed template. There is no boolean choice and no plural category in 7.0.

```java
messages.send(player, messages.key("shop.bought"),
        Arg.number("count", 3),
        Arg.time("when", Instant.now()));
```

```yaml
shop:
  bought: "Bought <count:'#,##0'> items at <when>."
```

### Text from players and operators

Text that a player typed, such as a home name, a chat line or a sign, goes in as an argument, usually `Arg.string`. Its MiniMessage tags are never interpreted, so `<red>` in a home name is shown as those five characters. Do not join such text into a MiniMessage template. `Text.plain` and `Arg.string` show their characters as they are.

The Minecraft client applies `§` color codes inside plain text too. `Arg.string` and `Text.plain` keep that character, so remove it from a value that can come from a file, a database or a website. As of v7.13.0, a value that you give to a [`ConfigText`](#config-text-values) with `with` or `orMessage` needs no such step.

A text that an operator writes in a configuration file, with colors and placeholders, is declared as [`ConfigText`](#config-text) as of v7.13.0. Pass an operator's text that should show without formatting, such as a server name, as `Arg.string`.

### Lists in pages {#chat-pages}

As of v7.10.0, `ChatPage` selects one page of a list for chat. Modules and external plugins can both use it. The lines are your own messages:

```java
ChatPage<Mail> page = ChatPage.of(mails, 8, number);
int position = page.first();
for (Mail mail : page.entries()) {
    messages.sendPath(sender, "mail.line",
        Arg.number("position", position++), Arg.string("subject", mail.subject()));
}
messages.sendPath(sender, "mail.footer",
    Arg.component("pages", page.turner(target -> "/mail list " + target)));
```

`turner` draws `« 2/5 »`. Clicking an arrow runs the command for the page before or after, and an arrow is left out where there is no such page. Pages are numbered from 1; a number outside the list selects the nearest page. `first()` is the position of the page's first entry in the whole list.

To let a later command act on "number 2 of the list I was just shown", keep the list you showed in a `Map<UUID, List<Mail>>` field with [`@PlayerCache`](/guide/advanced/player-cache). Check that the entry still exists before acting on it. For a list in a chest screen, use [`PagedGrid`](/guide/advanced/ui-service).

### Legacy color codes and placeholders {#legacy-text}

As of v7.0.0, the framework reads its own texts, and those of your message files, only as MiniMessage. To move a text such as `&aWelcome, &l{PLAYER}&r!` into a message file, convert it once and copy the printed line:

```java
Component old = LegacyComponentSerializer.legacyAmpersand().deserialize("&aWelcome, &l{PLAYER}&r!");
String line = MiniMessage.miniMessage().serialize(old).replace("{PLAYER}", "<player>");
// <green>Welcome, <bold><player></bold></green>!
```

As of v7.13.0, a text that stays in a configuration file needs no conversion. Declare the setting as [`ConfigText`](#config-text), which reads color codes such as `&a` and placeholders such as `{player}`. For 7.12 and earlier, use the [helper classes from the 7.12.2 documentation](https://github.com/UltiKits/UltiTools-Dev-Doc/tree/docs-v7.12.2/examples/src/main/java/com/ultikits/docs/text).

### Text from PlaceholderAPI {#placeholderapi-text}

This section covers reading the placeholders of other plugins. To offer your own values as placeholders, see [Placeholders](../advanced/placeholders).

As of v7.10.0, `PlaceholderApiText.resolve(viewer, text)` replaces PlaceholderAPI placeholders such as `%player_name%`. Modules and external plugins can both call it, and neither needs its own dependency on PlaceholderAPI. An external plugin needs `depend: [UltiTools]` but does not have to be connected. Module authors must declare `api-version: 71000`, not `710` (see [Version selection by API level](/guide/advanced/module-versioning#version-selection-by-api-level)). External plugins need UltiTools 7.10.0 or later installed on the server.

```java
String rank = PlaceholderApiText.resolve(player, "%vault_rank%");
messages.sendPath(player, "profile.rank", Arg.string("rank", rank));
```

- `viewer` can be an offline player or `null`. Without an online player, many expansions return empty text and others leave their placeholder as written. With `null`, both `%player_name%` and `%vault_rank%` become empty text. Do not compare the result with the original text to detect a missing value.
- If PlaceholderAPI is missing or disabled, the text comes back unchanged. A placeholder that no expansion answers stays as written.
- Call it on the server thread. Any other thread gets an `IllegalStateException`, even on a server without PlaceholderAPI, because expansions run on the calling thread and may read Bukkit state.
- If an expansion throws, the whole text comes back unchanged. The framework logs a warning with the stack trace, at most once a minute for the server.
- PlaceholderAPI loads the expansions in its own folder only after every plugin is enabled. Resolve a text when you show it, not while your module or plugin is starting.

The result is untrusted, because many expansions return text that players choose, such as a nickname. Do not parse it as MiniMessage or join it into a template: a nickname could then add a click event. Pass it as `Arg.string`, also in a [`ConfigText`](#config-text-values). To keep `&` color codes, convert it to a component first; use `legacySection()` for an expansion that returns `§` codes:

```java
Component colored = LegacyComponentSerializer.legacyAmpersand().deserialize(rank);
messages.sendPath(player, "profile.rank", Arg.component("rank", colored));
```

PlaceholderAPI placeholders that an operator writes in a [`ConfigText`](#config-text), such as `%player_name%`, are not replaced. Offer a placeholder of your own instead, such as `{rank}`, and pass the resolved value.

If operators choose the placeholders in a MiniMessage string that your code parses itself, let them write `<papi:player_name>` instead of `%player_name%`, and insert each value as plain text:

```java
TagResolver papi = TagResolver.resolver("papi", (arguments, context) ->
        Tag.selfClosingInserting(Component.text(PlaceholderApiText.resolve(player,
                "%" + arguments.popOr("placeholder name").value() + "%"))));
Component line = MiniMessage.miniMessage().deserialize(operatorText, papi);
```

Never pass text typed by a player as the `text` argument. The player could then read any placeholder on the server.

## Language selection

Two keys in `plugins/UltiTools/config.yml` control the language. New installations ship both as `auto`:

```yaml
language: "auto"
fallback-language: "auto"
```

`language` decides what players see:

- `auto` follows each player's current client locale. The player locale is read on every delivery and never cached, so a client language change applies to the next message.
- A concrete locale such as `en` or `zh` forces that language for all players. A custom name such as `zh-myserver` forces its official prefix language (`zh`); a safe name with no matching prefix uses `en`.

`fallback-language` is the console language and the language used when a player's language has no translation. Console, command blocks and other non-player audiences always use it. It is chosen in this order:

1. A concrete `fallback-language`, such as `en` or `zh`, always wins and skips time-zone detection.
2. If `fallback-language` is `auto`, blank or missing, it inherits a concrete `language`, including the official prefix of a custom name. `language: en` with `fallback-language: auto` therefore uses English for players and console, even on a host in China.
3. Only when `language` is also `auto`, blank or missing does the time-zone rule apply. The system time-zone IDs `Asia/Shanghai`, `Asia/Urumqi`, `Asia/Hong_Kong`, `Asia/Macau` and the aliases `PRC`, `Asia/Chongqing`, `Asia/Chungking`, `Asia/Harbin`, `Asia/Kashgar`, `Hongkong`, `Asia/Macao` choose `zh`; every other ID chooses `en`. The UTC offset is irrelevant: `Asia/Singapore` and `Etc/GMT-8` choose `en`.

The fallback is resolved at startup and on a successful full `/ul reload`, which logs the selected language and the reason, for example `Fallback language: <language> (system time zone <zone>; set fallback-language in config.yml to override)`. An invalid value is logged as `Invalid language locale: <value>` or `Invalid fallback-language locale: <value>`.

As of v7.0.0, catalogue-backed framework logs, such as the message that a module finished reloading, use the server's fallback language. The full `/ul reload` summary uses that language even when a player runs the command. Some diagnostics, such as the warning for a missing configuration comment key, are fixed English text.

Cloud hosts and containers commonly use UTC, so a new installation there uses English. Chinese clients still see Chinese wherever the catalogue has it. To choose Chinese, set `fallback-language: zh` and run a full `/ul reload`.

Existing configuration files are never rewritten. An existing concrete `language: zh` or `en` without a fallback key keeps that language as its fallback. A configuration without a `language` key is treated as `auto`, not as `zh`, and the key is not written back.

### Lookup order

For each message the engine tries, in order: the requested locale, the fallback locale, the module's source language, and finally the namespaced key itself. Each candidate is tried exactly and then by its language only, so `zh_CN` also tries `zh`. As of v7.13.1, a key that has no text in the requested, the fallback or the source language logs one warning. In earlier versions it logged one for each requested language.

## Operator overrides

Operators do not edit the module JAR. They put only the keys they want to change into an override file with the same name as the shipped one:

| Texts of | Override file |
| --- | --- |
| a module | `plugins/UltiTools/pluginConfig/<module>/messages/<locale>.yml` |
| the framework | `plugins/UltiTools/messages/<locale>.yml` |

An override file with a new locale name adds a language. Override files follow the same rules as shipped files (`.yml` only, UTF-8, dotted keys, MiniMessage). The framework reads these files but never writes them.

Next to them, the framework keeps read-only reference copies of the shipped files in `messages/reference/`. They start with this header and are rewritten from the shipped bytes; editing them has no effect:

```text
# Generated by UltiTools on every startup; edits here have no effect.
# Copy keys to the same-named override file in the parent directory instead.
```

As of v7.4.0, a module's reference copies are written only after the module activates successfully. If validation or activation refuses the module, UltiTools leaves any existing copies untouched and does not create `messages/reference/`. External plugins already write their copies only after a successful connection.

As of v7.5.0, if writing the reference copies throws a runtime exception, UltiTools logs a warning. The module stays active or the external plugin stays connected, and its bundled catalogue remains available.

## Texts in configuration files {#configuration-texts}

A text shipped as the default of a setting is written to the operator's file in one language and stays that way when the operator changes the server language. Decide by who writes the text:

| Text | Place |
| --- | --- |
| Your module or plugin ships the wording: replies, titles, item names, help | `messages/<locale>.yml`. Operators change it in an [override file](#operator-overrides). |
| Only the operator can know it: server name, website address, the title of a shop they create | A setting. Use an empty or language-neutral default. |
| Shipped wording that operators often replace with one text for everybody | Both: the message file has the text, and the setting is empty by default and wins when it is filled. |

### Texts written by operators {#config-text}

As of v7.13.0, declare a setting that holds an operator's text as `ConfigText`. Modules must declare `api-version: 71300`; external plugins need UltiTools 7.13.0 or later on the server.

```java
@ConfigEntry(path = "join-message", comment = "You can use {player} and {days}")
private ConfigText joinMessage = ConfigText.of("&aWelcome {player}! Day {days}");
```

Give the values for the placeholders when you send the text:

```java
messages.send(player, config.getJoinMessage().with(
        Arg.string("player", player.getName()),
        Arg.number("days", days)));
```

The operator can then write, for example:

```yaml
join-message: '&6Welcome back, <bold>{player}</bold>! Day {days}'
```

Steve reads `Welcome back, Steve! Day 3` in gold, with the name in bold.

A `ConfigText` is a `Text`, so everything that takes a `Text` takes it: chat, the action bar, titles, item names, menus and [`Refusal.of`](./cmd-executor#refusals). The operator's words are the same in every language. Numbers, dates and lengths of time in it follow the viewer's language.

`with` ignores a value whose name the text does not use. Two values with the same name throw an `IllegalArgumentException`. `raw()` returns the text as the operator wrote it. For lists, maps, quotes and other rules of the file, see [Configuration](./config-file#config-texts).

### What operators can write {#config-text-syntax}

Operators can use color codes, MiniMessage tags and placeholders in one text. In the file, [put the whole text in single quotes](./config-file#config-texts); the table leaves them out. In this table, `player` is `Steve` and `price` is `12345`:

| Text in the file | What players see |
| --- | --- |
| `&aHi {player}`, `<green>Hi {player}` or `<green>Hi <player>` | `Hi Steve` in green |
| `&#ff8800News` or `&x&f&f&8&8&0&0News` | `News` in that color |
| `&lNews &6today` | `News` in bold, `today` in gold and not bold: a color code ends the formats of earlier codes |
| `<bold>News &6today` | both in bold, `today` in gold: a color code does not end the format of a tag |
| `<bold>&6at &ceight</bold> then` | `then` without color or bold: codes inside a pair of tags end with it |
| `<price:"#,##0.00"> coins` | `12,345.00 coins` |
| `<{player}> hi` | `<Steve> hi`: a `<` that begins no known tag is a plain character |
| `{plyaer}` | `{plyaer}`: a placeholder without a value stays as written |
| `R&<i></i>D` | `R&D`. In `R&D`, `&D` is a color code. |
| `\<red>` | `<red>` |

These rules also apply:

- Codes are `&` or `§` with `0-9`, `a-f`, `k-o` or `r`, in upper or lower case. Any other `&` is a plain character, and any other `§` is dropped. `&r` is the same as `<reset>`: it ends all colors and formats, also those of tags.
- If tags for the same format are inside each other, such as `<b>` and `<!b>`, the innermost one counts.
- The case of `{player}` does not matter. A built-in tag comes before a placeholder of the same name, so `{gold}` shows your value but `<gold>` is the color. In a message file the argument comes first.
- `&` codes and `{player}` have no effect inside a tag. In the text of a hover event and in a number choice, write tags and `<player>`: `<hover:show_text:"<red><player> is online">`, `<count:choice:"0#nothing|1#one item|1<<count> items">`. The command or address of a click event takes no placeholders.
- Tags that are not supported are shown as ordinary text. These include `<selector>`, `<nbt>`, `<score>`, a hover event that shows anything but text, a click event that opens a file, and a click event with an address that is not `http` or `https`. If the address has no protocol, `https://` is added.
- One line break at the very end is dropped.
- A text that cannot be shown by these rules, for example because its tags are nested too deeply, is shown as written, with one warning in the server log.

### Values from players {#config-text-values}

Pass everything that a player can control as `Arg.string`. The value is shown as it is. `with` and `orMessage` remove `§` and the color letter after it from the value, also when `orMessage` shows a message of your message files.

| Value for `{player}` in `&a{player}` | What players see |
| --- | --- |
| `&cAdmin` | `&cAdmin` in green |
| `<red>Admin` | `<red>Admin` in green |
| `{price}` | `{price}` in green, even if the call also has a value for `price` |
| `§cAdmin` | `Admin` in green |

Do not put a value into the text yourself:

```java
// Wrong: with the input "&cAdmin" the message shows a red "Admin".
ConfigText.of(config.getChatFormat().raw().replace("{text}", typed));

// Right: the message shows "&cAdmin" as typed.
config.getChatFormat().with(Arg.string("text", typed));
```

The same applies to the result of [`PlaceholderApiText.resolve`](#placeholderapi-text), because it can contain a text that a player chose. `Arg.component` and `Arg.text` keep the colors and events of what you pass, so use them only for your own texts.

### Texts left empty {#config-text-empty}

A key without a value (`join-message:`) is an empty text, not `null`. With `orMessage`, a blank text is replaced by a message of your message files, in each viewer's language and with the same values:

```java
messages.send(player, config.getJoinMessage().orMessage(messages.key("join.welcome"),
        Arg.string("player", player.getName()),
        Arg.number("days", days)));
```

An external plugin without [message files of its own](#external-plugin-messages) must not use `messages.key` here, because that key belongs to the framework. Write the real text as the default of the setting and use `with` only.

`with` sends a blank text as an empty message. To send nothing, check first:

```java
if (!config.getJoinMessage().raw().isBlank()) {
    messages.send(player, config.getJoinMessage().with(Arg.string("player", player.getName())));
}
```

### Moving an existing default

1. Add the old default to `messages/en.yml` and to every other language you ship, [converted to MiniMessage](#legacy-text).
2. Collect every default the setting was ever released with, from all versions and languages. For a list setting, compare whole lists.
3. Change the default of the setting to an empty text. New files get the empty value. Existing files keep what they hold.
4. When you read the setting, treat an empty value and every old default as "use the message file". Anything else is the operator's own text.

As of v7.13.0, `ConfigText` does this with little code. For 7.12 and earlier, use the [helper classes from the 7.12.2 documentation](https://github.com/UltiKits/UltiTools-Dev-Doc/tree/docs-v7.12.2/examples/src/main/java/com/ultikits/docs/text).

```java
@ConfigEntry(path = "join-message", comment = "Own text for all languages; '' uses join.welcome from the message files")
private ConfigText joinMessage = ConfigText.of("");
```

```java
// Every default this setting was ever released with, in every language.
private static final Set<String> SHIPPED = Set.of(
        "&aWelcome, {PLAYER}!",
        "&a欢迎，{PLAYER}！");

public Text welcome(Player player) {
    ConfigText text = config.getJoinMessage();
    Arg name = Arg.string("player", player.getName());
    return SHIPPED.contains(text.raw())
            ? messages.text("join.welcome", name)
            : text.orMessage(messages.key("join.welcome"), name);
}
```

With this code an untouched default follows the player's language after the update, and an edited text stays in use for all languages. Nothing is written to the operator's file. Do not empty the setting or create an override file for the operator: a missed old default would then delete a text somebody wrote.

An operator who wants exactly the old default for everybody cannot be told apart from one who never touched it. Mention this in your release notes. They can put the text into the override file of each language.

External plugins connected through `UltiToolsAPI.connect(this)` can use the same code if their JAR ships its own `messages/` files.

## Reloading

As of v7.0.0, the full `/ul reload` re-reads the framework's override files at `plugins/UltiTools/messages/<locale>.yml` and reloads the modules. As of v7.2.0, it also reloads connected external plugins after the modules. `/ul reload <name>` reloads the selected module's or external plugin's messages without reloading the framework's messages.

Reloading messages reads the overrides and re-reads the bundled catalogue from the module or external plugin JAR on disk. If you replace or remove the running module's or plugin's JAR, the reload can read another version's messages or find no bundled messages, even though it does not reload classes. Stop the server before replacing or removing the JAR.

| Change | Takes effect on |
| --- | --- |
| `language` or `fallback-language` in `config.yml` | a successful full `/ul reload`, or a restart |
| a module override file | reloading the module (`/ul reload <module>`), a full `/ul reload`, or a restart |
| an external plugin override file | `/ul reload <name>`, a full `/ul reload`, or `UltiToolsAPI.reload(this)` (v7.2.0+); `UltiToolsAPI.reloadMessages(this)` after connection, or a restart |
| a framework override file | a full `/ul reload`, or a restart |
| a player's client language | the next message |

As of v7.0.0, if an override file cannot be parsed as a YAML catalogue, the framework logs a warning with the file name and the parser's error location when available. The reload continues without that file: messages fall back to the shipped text where available, not the last valid override. Deleting the file has the same fallback effect on the next reload.

As of v7.5.0, startup reports problems with the framework's own catalogue and overrides after logging the selected fallback language. Malformed overrides do not replace the shipped messages. As of v7.6.0, if dependency initialization fails after the catalogue is loaded, startup still reports those warnings before logging the initialization failure.

The startup notice for leftover `lang/` folders covers the framework data folder and immediate module configuration directories, not external plugins' data folders. As of v7.5.0 it skips an unreadable module directory and continues scanning; paths in the notice show console control characters and `§` as visible escapes (line breaks remain spaces). As of v7.6.0, the notice also escapes Unicode format characters, such as those that change text direction, and doubles literal backslashes to distinguish them from escapes. The notice does not change the old files. To move those files to `messages/<locale>.yml` or an operator override, see [Legacy language files and configuration comments](/guide/advanced/upgrading-to-7#legacy-language-files).

::: warning Stop the server before replacing the framework JAR
As of v7.0.0, the full `/ul reload` also re-reads the bundled message catalogue from the framework JAR on disk. Replacing it or reloading while it is only partly copied can break framework messages until the server restarts.
:::

## External plugin messages {#external-plugin-messages}

As of v7.0.0, a `JavaPlugin` connected through `UltiToolsAPI.connect(this)` gets its own namespace-bound `Messages` when its JAR includes a recognized `messages/<locale>.yml`. The same file format and [language selection](#language-selection) apply. Without a bundled locale file, the plugin inherits the framework `Messages` instance and does not get its own catalogue or messages directory. The inherited view currently resolves under `ultitools`, but that namespace is not guaranteed.

Put overrides in `plugins/<plugin name>/messages/<locale>.yml`, not in `messages/reference/`. As of v7.2.0, full and named reloads and `UltiToolsAPI.reload(this)` refresh these overrides after the plugin's typed configuration reloads successfully. After connection, `UltiToolsAPI.reloadMessages(this)` can still refresh only messages, including when the typed configuration cannot be reloaded. Before v7.2.0, `/ul reload` did not refresh external overrides. See [External Plugin API](/guide/advanced/external-plugin-api#external-plugin-messages) for locale filenames, source language and reload restrictions.

Disconnect withdraws the published catalogue. While no catalogue is published for that namespace, the old `Messages` view cannot find its keys: `isDefined` returns `false` and rendering falls back to the namespaced key itself. The view can render messages from a catalogue later published under the same namespace. Discard the view on disconnect and use the newly injected `Messages` after reconnecting.

A module using the [legacy connector constructor](../advanced/auto-register) does not publish a catalogue and can load after an external plugin with the same namespace; it does not replace the external catalogue.

## Module annotation text {#module-annotation-text}

::: info Annotation text as of v7.0.0
Configuration comments, the `description` of a module's `@CmdExecutor` and completion hints use the server fallback language, not the player's locale. The `description` of `@CmdMapping` follows the reader's language; see [Generated help](./cmd-executor#generated-help).
:::

The token in `@ConfigEntry(comment = "{path}")`, `@CmdExecutor(description = …)`, and `@CmdParam(suggest = …)` when no completion method matches can reference a key in the module's `messages/` catalogue. Paths are at most 128 characters long and consist of segments of lowercase letters, digits, underscores or hyphens, separated by dots. A single lowercase word can also match a top-level key; use a full sentence for a literal description or hint.

The lookup tries the server fallback locale and its base language, then the module's source locale and its base language, including operator overrides. A matching MiniMessage value is rendered as plain text. If the path is invalid or no translation is available, a comment keeps the original token and warns at most once per field per load; descriptions and hints keep the original text.

When you change a configuration comment translation, list the exact old wording in `@ConfigEntry(previousComments = …)`. This lets the framework recognize the existing `config.yml` comment as its own and replace it. Unrecognized comments are preserved as operator content.

For example, if the existing comment was `Lock timeout`, keep it in the annotation when you change the translation:

```java
@ConfigEntry(comment = "{config.lock.timeout}", previousComments = {"Lock timeout"})
private int lockTimeout = 30;
```

```yaml
# messages/en.yml
config.lock.timeout: "How long to wait for the lock"
```

After a successful full `/ul reload`, hints use the new fallback language and configuration comments still recognized as framework-owned are refreshed. `@CmdExecutor` descriptions are resolved only when the command is registered, so restart to refresh them after a change.

## Known limitations

- The time-zone rule uses the zone ID, not the UTC offset, and is resolved only at startup and on a full `/ul reload`.
- A configuration without a `language` key is treated as `auto`, not as `zh`.
