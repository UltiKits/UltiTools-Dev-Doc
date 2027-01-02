# Forms

A `Form` collects several values in one dialog, and the player submits them together. It works the same way in modules and in [external plugins](../external-plugin-api). See [obtaining the service](../ui-service#obtaining-the-service) for `UiService`.

If you have to wait for a database after the submit and then tell the player how it went, put the form in [a series of pages](./pages#async). To arrange the form yourself, see [form layouts](../layout-forms). [Long forms](../layout-forms#long-forms) look different on Minecraft 26.4 clients.

## Collecting and checking values {#form}

<<< @/../examples/src/main/java/com/ultikits/docs/ui/HomeForm.java#form

- When a value is not accepted, the form stays on screen, shows the first error and keeps what was entered. `result()` completes only when every check passes.
- Read each value with the same input object, as in `answer.get(name)`. Reading with an input object of another form throws an `IllegalArgumentException`, even if the key is the same. Do not create the inputs again in the callback.
- When the player cancels, the result is `Closed`, so check `isCompleted()` first.

## Input types {#inputs}

| Input | Value | How to create it |
|---|---|---|
| Text | `String`, may be empty | `TextInput.builder(key, label)`, with optional `maxLength` (default 32), `maxLines` (default 1) and `initial` |
| Toggle | `Boolean` | `ToggleInput.of(key, label, initial)` |
| Single choice | The value of the option | `ChoiceInput.of(key, label, options, initial)`; `initial` is optional |
| Slider | `Double` | `SliderInput.builder(key, label, min, max)`, with optional `step` (default 1) and `initial` (default `min`) |

A key has lowercase letters, digits and underscores, at most 32 characters, and is unique in its form. A form needs at least one input.

The options of a single choice show no tooltip. When you need one, ask separately with a [`Choice`](../ui-service#choice).

## Checking the values {#validation}

<Badge type="info" text="7.15+" /> Checks run in the order you add them:

| Method | What it checks |
|---|---|
| `required(textInput, error)` | Not empty and not only spaces |
| `range(slider, min, max, error)` | The slider value is in the range, both ends included |
| `check(input, condition, error)` | One value |
| `check(condition, error)` | Several values together; the condition gets the whole `FormResponse` |

Checks run on the server thread. Keep them fast and do not change data in them. Put a check that needs a database in [a series of pages](./pages#async).

When a check throws an exception, a form shown on its own ends with `UNSUPPORTED`, and a form in a `UiPage` ends with `INTERRUPTED`.

A submit in the first 0.3 seconds after the form is shown again is ignored. Each time it is shown again, the timeout starts over.

## Passwords and sensitive values {#sensitive}

::: warning The input does not hide a password
The vanilla client has no password input. The characters are visible while the player types.
:::

Use `sensitive()` <Badge type="info" text="7.16+" /> for values such as passwords. After a failed check, this field is cleared instead of being shown again:

```java
TextInput password = TextInput.builder("password", Text.plain("Password"))
        .maxLength(64)
        .sensitive()
        .build();
```

- You cannot also set `initial(...)`, not even to an empty string. Otherwise `build()` throws an `IllegalArgumentException`.
- Do not write `answer.get(password)` to the log, an exception message or an error text. The framework does not hide it for you.
- Do not ask for the password of a player's Minecraft or email account.

### The email warning of Minecraft 26.4 clients {#email-warning}

When a player types something that looks like an email address, the Minecraft 26.4 client colours the text red and shows a tooltip that warns against entering login details. Both stay until the dialog is opened again, even if the player changes the text.

The client does this by itself, with or without the resource pack, and UltiTools cannot turn it off. The text is still submitted. If you need an email address, tell the player in the form that this warning may appear.

## Long text {#long-text}

<Badge type="info" text="7.10+" /> A text input holds up to 8192 characters, enough for a letter or a report:

```java
TextInput report = TextInput.builder("report", Text.plain("Report"))
        .maxLength(2000)
        .maxLines(100)
        .build();
```

- As soon as one input allows more than 256 characters, the limits of all text inputs together must not exceed 8192. Otherwise `build()` throws an `IllegalArgumentException`. With several text inputs, write a number instead of `TextInput.MAX_LENGTH`.
- On submit, lines are counted by line breaks. `maxLines(3)` allows two line breaks. With more, the player is asked to correct the text.
- The initial text must also fit both limits.
- Your database column must be able to hold a text of this length.
- A form times out after 10 minutes by default, and a half-written text is lost. [Set a longer timeout](../ui-service#timeouts).

## Sliders {#slider}

- The maximum minus the minimum must be a whole number of steps, or `build()` throws an exception.
- With a fractional step, the value can carry a small error. For example, step 73 of a slider from 0 to 10 with step 0.1 gives `7.300000000000001`. Round it before you show or compare it.
- The client shows only the label and the current value, not the range. Put the range in the label, as in `Radius (1-10)`.
- When the numbers are large and the step is small, the client cannot represent the values and the whole form ends with `UNSUPPORTED`. An example is 0 to 100,000,000 with step 1. Use a text input instead.
