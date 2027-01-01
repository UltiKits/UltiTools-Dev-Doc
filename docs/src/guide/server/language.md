# Language and Text

This page is for server owners. It shows how to choose the language of the server, and how to change the text of UltiTools and its modules.

## Choosing the Language {#language}

The settings are in `plugins/UltiTools/config.yml`. Run `/ul reload` after a change:

```yaml
language: "auto"
fallback-language: "auto"
```

| Setting | What it does |
|---|---|
| `language` | The language players see. With `auto`, each player gets the language of their client. `zh` or `en` gives everyone the same |
| `fallback-language` | The language of the console and the log, also used when a player's language is missing |

Common wishes:

- **The console in Chinese:** write `fallback-language: zh`. Cloud servers and containers often use the UTC time zone, where `auto` chooses English.
- **Everyone in English:** write `language: en`.
- **Your own text for everyone:** write `language: en` and put your text into [`en.yml`](#overrides). Names such as `zh-myserver` in an old configuration mean the same as `zh`.

With `auto` as `fallback-language`, the choice is made like this: if `language` names a language, that one is used. If `language` is `auto` too, the time zone of the server decides. Time zones of mainland China, Hong Kong and Macau give Chinese, and all others give English, including Singapore and `Etc/GMT-8`. The line `Fallback language` in the startup log shows the choice and the reason.

A few log messages are always in English.

## Changing Text {#overrides}

1. Find the original text. At startup, UltiTools copies it to `messages/reference/` for you to read. Changing those files has no effect.
2. Create a file with the same name one directory above, and write only the keys you want to change:

   | Text of | File |
   |---|---|
   | UltiTools | `plugins/UltiTools/messages/<locale>.yml` |
   | A module | `plugins/UltiTools/pluginConfig/<module>/messages/<locale>.yml` |
   | A plugin connected to UltiTools | `plugins/<plugin name>/messages/<locale>.yml` |

3. Run `/ul reload`. To update only one module or plugin, use `/ul reload <name>`.

For example, to show one sentence of a module in gold:

```yaml
home:
  limit_reached: "<gold>At most <max> homes. Donors get more."
```

- The file name has to end in `.yml`, and the encoding is UTF-8.
- Write colours as tags such as `<gold>`. `&6` is shown as typed, and with `§6` nothing in the sentence works.
- Names such as `<max>` are filled in by the program. Keep them as they are.
- A file with a new language name, such as `ja.yml`, adds a language.

If the format of a file is wrong, the log names the file and the place, and the original text is used. UltiTools never changes your files.

## Stop the Server Before Replacing JARs {#replacing-jars}

`/ul reload` reads text from the JARs again. If you replace or delete the JAR of UltiTools, a module or a plugin while the server is running, text can turn into keys until the restart. Stop the server first.
