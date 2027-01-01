# Text in Annotations

Comments of settings, descriptions of commands and completion hints can also come from [language files](../messages) and follow the language of the server. They are for the server owner or exist only once for everybody, so they use the [fallback language](../messages#language) and not that of each player.

## Naming a Key {#keys}

| Place | How to write it | External plugin |
|---|---|---|
| Comment of a setting | `@ConfigEntry(comment = "{config.interval}")` | Works |
| Description of a command class | `@CmdExecutor(description = "command.mail")` | Not looked up, shown as written |
| Completion hint | `@CmdParam(value = "text", suggest = "hint.text")`, if there is no completion method with that name | Not shown |

A path consists of lower-case letters, digits, `_` and `-`, with `.` between levels, and has at most 128 characters.

- The fallback language is tried first, then the source language of the module or plugin. Text changed by the server owner comes first. Colours are removed.
- If nothing is found, a comment shows the original `{…}`, and there is a warning. A description or hint shows what you wrote.
- A description of one lower-case word may happen to match a key. Write a full sentence if you want the text itself.

The description in `@CmdMapping` on a method is different. It follows the language of whoever reads the help, see [Help](../cmd-executor#generated-help).

## Changing a Comment {#previous-comments}

After you change the text of a comment, list the old text in `previousComments`:

```java
@ConfigEntry(comment = "{config.lock.timeout}",
        previousComments = {"Lock wait timeout"})
private int lockTimeout = 30;
```

::: warning If you leave it out, the old comment stays in the server owner's file
The framework replaces only comments that it recognises as its own. Everything else counts as written by the server owner and is not touched.
:::

## When It Changes {#updating}

After a successful `/ul reload`, completion hints and comments written by the framework use the new language. Descriptions of command classes change after a restart.
