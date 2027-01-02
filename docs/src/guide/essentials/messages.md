---
description: "Send players text in the language of their Minecraft client. Keep it in language files, where the server owner can change the wording."
---

# Messages and Language

Text for players belongs in language files, not in code. Every player sees the version for the language of their Minecraft client, and the server owner can change the text. This works in modules and external plugins.

- For text that the server owner writes, such as a server name or a welcome line, see [Text Written by the Server Owner](./message/config-text).
- To show the `%…%` placeholders of other plugins, see [Placeholders](../advanced/placeholders#reading).

## A First Message {#first-message}

Write one file per language in `src/main/resources/messages/`:

```yaml
# en.yml
mail:
  received: "<green><player> sent you a letter:</green> <text>"
```

```yaml
# zh.yml
mail:
  received: "<green><player> 给你写了一封信：</green><text>"
```

Inject `Messages` through the constructor, then send:

<<< @/../examples/src/main/java/com/ultikits/docs/mail/Mailbox.java#received

A player with an English client sees "Alex sent you a letter:" in green, followed by the letter.

## Language Files {#files}

Tags such as `<green>` are [MiniMessage](https://docs.papermc.io/adventure/minimessage/format/) and set colours, clicks and hover text. Names such as `<player>` are the arguments you pass.

| Rule | Meaning |
|---|---|
| File name | `en.yml`, `zh.yml`. Files ending in `.yaml` and files in subdirectories are not read |
| Region | With `zh_CN.yml` you also need `zh.yml`. Otherwise only players of that region get it, and there is a warning |
| Encoding | UTF-8 |
| Key | Lower-case letters, digits, `_` and `-`, with `.` between levels. `mail.received: "…"` and the same key on two levels are equal |
| Value | Always read as text. A list is not allowed |
| Colours | Tags only. `&a` is shown as typed. With `§a`, the whole message is shown as typed, arguments included, and there is a warning |

If a click or hover tag is wrong, only that tag is shown as typed, and the log has a warning. The exception is the components of an item in hover text. The framework does not check their values, and a wrong one can keep the message from being sent.

## Sending {#sending}

| Method | What it does |
|---|---|
| `sendPath(receiver, "path", args…)` <Badge type="info" text="7.3+" /> | Sends to the chat |
| `sendActionBarPath(receiver, "path", args…)` <Badge type="info" text="7.3+" /> | Sends to the action bar |
| `text("path", args…)` <Badge type="info" text="7.3+" /> | Gives a `Text` to send later, or to use as a menu title or item name |
| `send(receiver, text)`, `sendActionBar(receiver, text)` | Sends a `Text` |
| `render(text, player)` | Gives an Adventure `Component` without sending it |
| `plain(text)` <Badge type="info" text="7.10+" /> | Gives a `String` without colours, for the log |
| `isDefined(key, locale)` | Whether this language has the key |

- The receiver can be a player, a group of players or the whole server. Each one gets the version in their language.
- A path is looked up only in your own language files. For a key from elsewhere, write `Text.of(MessageKey.of("namespace", "path"))`. The namespace is the module name in lower case, and `ultitools` for the framework.
- You can call these methods from any thread. A missing file or key does not throw. The key is shown instead.
- For methods marked 7.3+, a module declares `api-version: 730`, and for those marked 7.10+ `71000`. An external plugin keeps its own `api-version`, but the server needs UltiTools 7.3.0 or 7.10.0, or a later version.

Writing to the log:

<<< @/../examples/src/main/java/com/ultikits/docs/mail/Mailbox.java#log

### Text That Everyone Sees Alike {#shared}

An entity name, a text display or a shared boss bar exists only once and cannot differ per player. Use `shared` for it:

<<< @/../examples/src/main/java/com/ultikits/docs/mail/Mailbox.java#shared

Each client then shows it in its own language. With the result of `render(text, player)`, everyone sees the language of that one player.

## Arguments {#arguments}

| Call | What is shown |
|---|---|
| `Arg.string("name", text)` | The text as it is |
| `Arg.number("name", number)` | The number in the style of the language |
| `Arg.time("name", time)` | A date or time, such as an `Instant` or a `LocalDate` |
| `Arg.duration("name", duration)` <Badge type="info" text="7.10+" /> | For example `1 day 12 hours`. Parts of a second are dropped |
| `Arg.text("name", text)` | Another message |
| `Arg.component("name", component)` | An Adventure component |
| `Arg.of("name", value)` <Badge type="info" text="7.3+" /> | Chosen by the type of the value, and plain text for unknown types. A `Duration` is such a type, so use `Arg.duration` |

- Names consist of lower-case letters, digits, `_` and `-`, and a name can appear only once per message.
- Pass values that no longer change. With an `AtomicInteger`, for example, the number shown can differ from the one at the time of sending.
- `Arg.duration` has unit names only in English and Chinese. Players with another language see those of the fallback language, and the server owner can add more.

### Text Typed by Players {#player-text}

::: danger Do not build a message out of text typed by players
Tags in that text would then work, and a player could add a command that runs on a click. Pass the text with `Arg.string`, which shows `<red>` as typed.
:::

The client also understands `§` colour codes, and `Arg.string` keeps them. If a text comes from a file, a database or a website, remove `§` first.

### Number and Time Formats {#formats}

Formats belong in the language file, so a translator can choose one for each language:

```yaml
mail:
  loaded: "Loaded <count:'#,##0'> letters."
  sent_at: "Sent on <when:'d MMM yyyy'>, opens in <wait>."
```

| Form | Meaning |
|---|---|
| `<count:'#,##0.00'>` | A Java `DecimalFormat` pattern |
| `<count:'de-DE':'#,##0.00'>` | A pattern with the number style of one region |
| `<count:choice:'0#no letters\|1#one letter\|1<<count> letters'>` | Chooses a text by the number |
| `<when:'yyyy-MM-dd'>` | A Java `DateTimeFormatter` pattern |

- Put a pattern in quotes if it contains `:`, `<`, `>` or quotes.
- An `Instant` is shown in the time zone of the server.
- With a wrong pattern, the default format is used, and there is one warning.

## Lists in Pages <Badge type="info" text="7.10+" /> {#chat-pages}

`ChatPage` takes one page out of a list and makes a clickable `« 2/5 »`:

<<< @/../examples/src/main/java/com/ultikits/docs/mail/Mailbox.java#pages

Pages count from 1, and a number outside the range gives the nearest page. For lists in a chest menu, use [`PagedGrid`](../advanced/ui/chest#paged).

::: tip The list can change between two commands
A player who types "delete letter 2" means the list they just saw. Keep it in a field with [`@PlayerCache`](../advanced/player-cache), and check that the entry still exists.
:::

## Which Language Is Shown {#language}

![How a message chooses its language. It is looked up in the language of the player, then the fallback language of the server, then the source language of the module. If all are missing, the key is shown. Each step tries the full locale first, such as zh_CN, and then the language zh.](./message/lookup.svg)

- The language of a player comes from the client. The server owner can [force one language for everyone](../server/language).
- The fallback language is set by the server owner. The console and command blocks always use it, and so does the log.
- The source language is in the `plugin.yml` of the module, for example `source-language: zh`. Without it, it is `en`. Make the file of this language complete, because it is the last resort.
- In every language, text changed by the server owner comes first.

If you see something like `mymodule:mail.received`, none of the three languages has the key, and the log has a warning.

## How the Server Owner Changes Text {#operator-overrides}

Nobody has to change your JAR. The server owner writes the keys to change into `plugins/UltiTools/pluginConfig/<module>/messages/<locale>.yml`, and can add a language in the same way. The directory `reference/` beside it holds your original text.

The steps are in [Language and Text](../server/language#overrides), a page you can send to server owners.

## Reloading {#reloading}

`/ul reload` reads the changed text again. In code:

- When a module reloads its configuration, its messages are reloaded too.
- An external plugin calls `UltiToolsAPI.reload(this)` <Badge type="info" text="7.2+" />, or `UltiToolsAPI.reloadMessages(this)` for the messages alone.

A reload also reads the language files in the JAR again, so do not replace a JAR while the server is running.

## External Plugins {#external-plugin-messages}

If your JAR contains a valid `messages/<locale>.yml`, the `Messages` injected after connecting uses your own files, with the plugin name as the namespace. The server owner's file is `plugins/<plugin name>/messages/<locale>.yml`.

::: warning Without language files, you get the Messages of the framework
Your paths are then looked up in the files of the framework, and players see the keys. Nothing tells you so at startup.
:::

After disconnecting, do not use the old `Messages`. Use the one injected after you connect again.

## Where Old Links Went {#moved}

If you followed an old link, find the former heading here.

| Page | Former heading |
|---|---|
| This page | [Language files](#files){#language-files .moved-anchor}, [Source language](#files){#source-language .moved-anchor}, [Using Messages](#sending){#using-messages .moved-anchor}, [Per-recipient delivery](#sending){#per-recipient-delivery .moved-anchor}, [Shared objects](#shared){#shared-objects .moved-anchor}, [Text from players and operators](#player-text){#text-from-players-and-operators .moved-anchor}, [Language selection](#language){#language-selection .moved-anchor}, [Lookup order](#operator-overrides){#lookup-order .moved-anchor} |
| Text Written by the Server Owner | [Legacy color codes and placeholders](./message/config-text#legacy-text){#legacy-text .moved-anchor}, [Texts in configuration files](./message/config-text){#configuration-texts .moved-anchor}, [Texts written by operators](./message/config-text#send){#config-text .moved-anchor}, [What operators can write](./message/config-text#syntax){#config-text-syntax .moved-anchor}, [Values from players](./message/config-text#values){#config-text-values .moved-anchor}, [Texts left empty](./message/config-text#empty){#config-text-empty .moved-anchor}, [Moving an existing default](./message/config-text#replace-defaults){#moving-an-existing-default .moved-anchor} |
| Placeholders | [Text from PlaceholderAPI](../advanced/placeholders#reading){#placeholderapi-text .moved-anchor} |
| Text in Annotations | [Module annotation text](./message/annotation-text){#module-annotation-text .moved-anchor} |
| Language and Text | [Known limitations](../server/language#language){#known-limitations .moved-anchor} |
