# Form Layouts {#form-pages}

A `FormPage` adds a header, more buttons and your own style to a [form](./ui/forms).

To only collect a few values, use `ui.show(player, form)`. Players with the resource pack see it in the panel style, and you do not need this page.

## Extra buttons that keep the input {#draft}

This form has an additional "Add a box" button. After a click on it, the note that the player has written is still there:

<<< @/../examples/src/main/java/com/ultikits/docs/layout/OrderForm.java#page

![A parcel form with a note and an extra plus-one button below the submit button](./layout/add.webp)

- The second argument of `FormPage.of(form, ...)` turns the submitted values into an action.
- `header(content, height)` puts your own content above the fields.
- `below(key, button)` adds a button under the submit button. The key must be unique on the page.
- Extra buttons do not check the form. Only a submit does.
- If an extra button needs the entered values, add a third argument: `.below("add", button, answer -> ...)`.

::: danger Creating the form again clears it
Keep the `Form` in the state and use the same object every time. If you create a new `Form` in `view`, everything the player entered is gone, without an error. Create a new one when you move to another record.
:::

Keep extra buttons for rapid clicks in the same place. If a button cannot be used for now, set its action to `null` instead of removing it.

To let a button drop what was entered, use `belowDiscarding(key, button)` <Badge type="info" text="7.16+" />. If the header contains something clickable, call `allowDiscardOnNavigation()` to state that a click on it may drop the input. Otherwise the whole page is shown in its fallback form.

For values such as passwords, use `sensitive()`. See [passwords and sensitive values](./ui/forms#sensitive). Extra buttons read an empty string for them.

## Style {#field-parts}

A form has these parts, and each part has a name:

![From top to bottom, a form page has the header, field label, field, submit button and extra button. The leave button is outside the panel. The name of each part is on the right.](./layout/form-parts.svg)

`style` changes colours and sizes, and `render` replaces what is shown. Name a field to change only that one, or leave it out to change the whole page:

<<< @/../examples/src/main/java/com/ultikits/docs/layout/OrderForm.java#style

![An empty note, a quantity of 3, a gift switch that is on and oak selected, above the submit button](./layout/form.webp)

| Field | What you can change |
|---|---|
| `TextInput` | Width of `INPUT` (106, 194, 282), corners (0 to 8), fill and border |
| `SliderInput` | Width of `TRACK` (110, 178, 266) and its fill |
| `ToggleInput` | `TOGGLE`; `part.state().on()` tells you whether it is on |
| `ChoiceInput` | `CHOICE`; `part.state().value()` is the value of the option |

- The text colour of inputs and the colour of slider handles are shared by the whole page. The value of a slider is always white, so use a dark fill.
- If you set the same thing twice for the same part, only the last one counts.
- The look of the submit button, toggles and options cannot contain anything clickable.
- The plate behind the page, `LayoutPart.PLATE`, supports only `style`, with corners from 0 to 7.

See [form sizes](./layout-parts#forms) for the sizes of buttons and other numbers.

## Forms that do not fit {#space-and-labels}

With a title, a form holds about 12 single-line inputs or 17 toggles. If it does not fit, the player sees a plain dialog that works the same way, and a `FormPage` writes a warning to the log. A long form is easier to fill in when it is split into steps. See [a series of pages](./ui/pages).

In a window of the default size, the submit button is visible without scrolling when the form has up to three fields.

## Long forms on Minecraft 26.4 clients {#long-forms}

As of v7.19.0, a form that is clearly too long for the smallest game window looks different for players on a 26.4 or 26.4.1 client, whatever the size of their window. Examples are forms with four text fields or five switches. These clients do not draw the parts of a form that have left the scroll area. Your colours, fonts and controls stay, and so do the answers:

| Part | What is different |
|---|---|
| Plate | 324 pixels wide, from the top to the bottom of the window, and 1078 pixels high at most. Only a window of more than 1078 real pixels at GUI scale 1 is higher. Your own fill and border colour still apply. Radius, shadow, gradient and border width have no effect |
| Title | At the top of the window, a little left of the middle. Its usual place in the form stays empty |
| Sliders | Always 264 pixels wide, with the label at the left end of the track and the value at the right end. The track has the blue, green, red or purple of its handle, and a fill of `TRACK` only tints it slightly |
| Text fields | 2 pixels narrower, or 4 if the width is 106. The corner radius is at most 7. When the label has scrolled away, the field shows the plate colour inside its border |
| Buttons | Without your own look, the submit button has a black border. The exit button is 20 pixels high |

The handle of a slider can cover part of the text on the track:

- Near the right end, it covers part of the value. For two digits this is from about 92 to 99 percent of the way, for three digits from 89 percent. A slider with few steps, such as 1 to 4 or 0 to 10, never stops there.
- Further left, it can cover part of the label.

A long form keeps the input fields and buttons of the game, with a panel behind them, in these cases:

- The page uses `Layout.Appearance.FULL`, a background image or `contentFill(false)`.
- The drawn form would exceed the [page size](./layout-parts#page-size).
- A custom renderer for the label of a slider returns content wider than 160 pixels.

You do not need to change any code. Short forms look the same on 26.3 and 26.4. If a form has to look like a card everywhere, split it into [several pages](./ui/pages).

## When a check fails {#submission-and-retries}

The first error is shown in the header. The entered values stay, and the fields and buttons do not move:

![The header shows that the quantity is too high, and the entered values are still there](./layout/error.webp)

The client goes back to the top of the page, and the player has to click the input again.

## Using the keyboard {#form-limits}

With extra buttons, or with a changed style of the submit button or the plate, the submit button looks the same when it is selected with the keyboard. Players who use only the keyboard cannot see which button is selected.

## Filling in a form in a test {#in-process-tests}

Submit with `TestDialogs` of the [test kit](./testing), and give a value for every field. Wait 300 milliseconds after each page before the next step:

```java
dialogs.clickKey(player, "add", Map.of("note", "Oak")); // Click the extra button.
time.advance(Duration.ofSeconds(1));
dialogs.submit(player, Map.of("note", "Oak"));
```

To check only whether it fits, use `TestLayout.record(page, TestLayout.scope(page, locale, resolve))`. It throws an error when a field or a button does not fit.

## Where old links lead {#moved}

When you follow an old link, the page moves you to the new place by itself. If it does not, use this table:

| Old section | Where it is now |
|---|---|
| Drafts and buttons below fields | [Extra buttons that keep the input](#draft){#drafts-and-buttons-below-fields .moved-anchor} |
| Framework canvas | [Form sizes](./layout-parts#forms){#framework-canvas .moved-anchor} |
| Component JSON size | [Page size](./layout-parts#page-size){#component-json-size .moved-anchor} |
| Fallback and logs | [Page size](./layout-parts#page-size){#fallback-and-logs .moved-anchor} |
| Client scrolling | [Forms that do not fit](#space-and-labels){#client-scrolling .moved-anchor} |
