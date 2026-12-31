# Form pages

Since 7.15.0, the experimental `FormPage` combines native fields with custom controls. This API may change. Use the [page imports](./layout-pages). This full-screen example checks the quantity on submit.

~~~java
var note = TextInput.builder("note", plain("Note")).build();
var qty = SliderInput.builder("quantity", plain("Quantity"), 1, 10).step(1).initial(1).build();
var notify = ToggleInput.of("notify", plain("Notify"), false);
var color = ChoiceInput.of("color", plain("Color"), List.of(
    ChoiceOption.of("Red", plain("Red")), ChoiceOption.of("Blue", plain("Blue"))), "Red");
var form = Form.builder(plain("Delivery")).input(note).input(notify).input(qty).input(color)
    .check(qty, v -> v <= 5, plain("Too many")).submit(plain("Submit")).build();
var page = FormPage.of(form, r -> "submit=" + r.get(note) + "," + r.get(notify)
    + "," + r.get(qty).intValue() + "," + r.get(color))
    .appearance(Layout.Appearance.FULL).noTitle().header(text(plain("Delivery")), 9).build();
ui.show(player, page);
~~~

`FULL` and the default `PANEL` share the same fields, parts and spacing. Here `noTitle()` frees 14 pixels for a custom header and validation feedback. Apply styles in order from theme to page to field. Omit the field argument for a page-wide setting. Combine changes to the same part in one callback at each level because the last registration wins.

To collect field values, you can call `ui.show(player, form)` directly. When the panel pack is loaded and all content fits, the panel includes the instructions and fields. Use `FormPage` for a custom header, part overrides or buttons below the fields.

## Field parts

Pass the exact field objects added to the `Form` to the styling methods. The screenshot shows all four field types. The code below uses two of them so players can edit a note and quantity before clicking the plus button.

![Empty note, amount 3, Gift on and Oak selected above Confirm](./layout/form.webp)

~~~java
var note = TextInput.builder("note", plain("Note")).build();
var qty = SliderInput.builder("quantity", plain("Quantity"), 0, 100).step(1).initial(1).build();
var form = Form.builder(plain("Order")).input(note).input(qty).submit(plain("Save")).build();
var page = FormPage.of(form, r -> "save=" + r.get(note) + "," + r.get(qty).intValue())
    .render(note, FormPart.LABEL, c -> Node.text(plain("Delivery note")))
    .style(note, FormPart.INPUT, (s, st) -> s.width(194).radius(4)
        .fill(0xeef4ff).border(0x2165bf))
    .style(FormPart.INPUT, (s, st) -> s.textColor(0x132238))
    .style(qty, FormPart.TRACK, (s, st) -> s.width(110).fill(0x253957))
    .style(FormPart.THUMB, (s, st) -> s.fill(0xffffff))
    .below("add", Controls.button(plain("+"), "add")
        .style(ButtonPart.BODY, (s, st) -> s.height(15).radius(0)),
        r -> "add=" + r.get(note)).build();
~~~

| Field | Parts and options |
|---|---|
| `TextInput` | `INPUT` accepts widths 106, 194 (default) or 282, uniform radius 0–8, `fill` and `border`. `textColor` applies to all text fields. |
| `SliderInput` | `TRACK` accepts widths 110 (default), 178 or 266. `THUMB` fill applies to all sliders. |
| `ToggleInput` | `TOGGLE` supplies both faces through `c.state().on()`. |
| `ChoiceInput` | `CHOICE` exposes `c.state().value()` and zero-based `index()` for each option. |

With both packs loaded, the slider track (`fill` on `TRACK`) and text field background and border (`fill` on `INPUT`, `border`) show the specified colors. With only the main pack, a translucent tint makes them look darker.

The vanilla client draws slider values and typed text. You cannot set their colors per control. By default, the framework uses a dark background for white slider values and chooses black or white for text fields to contrast with the shared input text color. If you set a fill on `FormPart.TRACK` or `FormPart.INPUT`, check its contrast with the white digits or the shared input text color, respectively.

![Empty Note field above Confirm](./layout/input.webp)

![Amount slider set to 3](./layout/slider.webp)

![Gift enabled on a rounded switch above Confirm](./layout/switch.webp)

![Oak selected between left and right arrows](./layout/option.webp)

Set the line limit with `TextInput.Builder.maxLines`. A limit of 2 or 3 gives a 38-pixel box with three fully visible lines. A limit of 4 or more gives a 56-pixel box with five fully visible lines. If the fourth or sixth displayed line is partly hidden, scroll manually to see the rest.

Including the caption, these fields take 51 and 69 pixels respectively. Allow 61 and 79 pixels respectively when you include the 10-pixel gap before the next row.

![Three lines of announcement text below the reserved feedback area](./layout/multiline.webp)

Wrapping preserves existing text at any width. When the original plain form opens as a fallback, its multiline fields keep their panel widths. If explicit line breaks exceed the line limit, submitting the form prompts the player to correct the text and preserves the input. See [Long text](./ui-service#long-text).

Use `FormPart.LABEL` to change a caption. Keep meaningful labels on the original form for plain dialogs. `render` on INPUT or TRACK decorates the caption while vanilla handles typing and dragging. Toggle and choice faces occupy 278 × 20, Submit 108 × 15 and Leave 108 × 20. Keep actions out of these faces. Input text and thumb colors require the [shader pack](./layout-settings).

For Leave, Submit, the plate, toggles and choices, `style` starts with the default appearance. Change just the border on `LayoutPart.PLATE` to keep its fill. The plate accepts radii from 0 to 7 pixels. Larger corners would expose the white focus outline of the native button. A `LayoutPart` callback receives `LayoutPart.State` with the original page title in `title()`.

Both a `Form` opened directly with `ui.show(player, form)` and a `FormPage` support smooth edges. With the controls pack at GUI scales 1 through 4, the default switch, switch and choice row borders, text field corners and panel outline have smooth edges. Only the straight edges of switch and choice rows brighten on hover. The default full-screen background keeps square corners. To cover the native focus outline, plate radii of 5 to 7 pixels keep their vertical radius but extend only 4 pixels horizontally.

With only the panel pack or at GUI scale 5 and above, curves use bitmaps. At these higher scales with the controls pack, individual rows along rounded corners on a custom plate or a form’s button area may shift sideways by one screen pixel. The switch and its hit area stay in place.

~~~java
var notify = ToggleInput.of("notify", plain("Notify"), false);
var color = ChoiceInput.of("color", plain("Color"), List.of(
    ChoiceOption.of("Red", plain("Red")), ChoiceOption.of("Blue", plain("Blue"))), "Red");
var form = Form.builder(plain("Options")).input(notify).input(color).submit(plain("Save")).build();
var page = FormPage.of(form, r -> r.get(color) + ":" + r.get(notify))
    .render(notify, FormPart.TOGGLE, c -> Node.text(plain(c.state().on() ? "Yes" : "No")))
    .render(color, FormPart.CHOICE, c -> Node.text(plain("Color: " + c.state().value())))
    .style(LayoutPart.TITLE, (s, state) -> s.bold(true))
    .style(LayoutPart.PLATE, (s, state) -> s.border(0x2165bf).borderWidth(2).radius(4))
    .render(FormPart.SUBMIT, c -> Node.box(Style.builder().width(108).height(15)
        .radius(4).fill(0x2165bf).textColor(0xffffff).build(),
        Node.align(Alignment.CENTER, Alignment.CENTER, Node.text(plain("Save")))))
    .render(LayoutPart.LEAVE, c -> Node.box(Style.builder().width(108).height(20)
        .radius(0).fill(0x374151).textColor(0xffffff).build(),
        Node.align(Alignment.CENTER, Alignment.CENTER, Node.text(plain("Cancel")))))
    .build();
~~~

## Drafts and buttons below fields

Since 7.16.0, call `TextInput.Builder.sensitive()` for a field that must start blank. If you also set `initial(...)`, even to an empty string, `build()` throws `IllegalArgumentException`. Submission rules and the submitted answer can read it. Draft actions receive an empty string. Retries and redraws clear the field. When page submission fails, framework logs include exception types and stack traces but omit exception messages. Keep it out of your own logs, exceptions and validation messages.

Vanilla inputs cannot mask characters. Anyone watching the screen can read them, and other clicks may send the text. Use `FormPage.Builder.belowDiscarding(key, node)` for Back to send just the action and discard all edits. Both additions are experimental and may change.

Each `below` button appears after Submit and has a visible area of 278 × 15, the same height as Submit. The native hit area is 278 × 20. A disabled button still takes up a row and cannot be clicked. Without the pack, it appears as a line of text.

![Parcel with Hello in the note field and Add 1 below Confirm](./layout/add.webp)

Leave sits outside the panel. Use `radius(0)` there to hide the light corners of the native button underneath.

Give each button a unique nonblank key and one action. Enter Oak and click the plus button above to send `"add=Oak"`. Omitting the third argument sends the fixed action `"add"`. If the action depends on what the player just entered, use the three-argument `below`. The third argument maps the field values at click time to an action. Values are never `null`, but text can be empty. Missing fields or a malformed response prevent the mapper from running. Return a non-null action. Only Submit runs validation.

Keep the `Form` in page state and reuse that instance on redraw to retain ordinary fields. Create a new `Form` for each record, even if you reuse field objects. See [repeated clicks](./layout-pages#page-clicks).

For the same `Form`, the framework identifies each `below` button by its row and key. Disabled rows still count. If the action completes immediately and both rows stay in place, enabling or disabling the minus button does not interrupt repeated clicks on the plus button.

## Space and labels

### Framework canvas

The framework checks three limits independently for both `Form` and `FormPage`. A form can use up to 540 pixels from the top through the last field. The heading counts toward that total and has its own limit of 162 pixels. Submit and `below` buttons are outside both limits. Ordinary component pages still have 162 pixels for the entire layout. Enlarging the client window does not raise these limits.

Estimate the height from the top of the panel to the bottom of the last field.

1. Count 14 pixels for the title (0 if hidden) and add the custom header height. Count `status`, `summary` and each `body` entry as separate text entries. Allow 8 pixels per line after wrapping and 2 between entries. An icon sits beside the text and sets a minimum text height of 8 pixels.
2. If the form has validation rules or a multiline field with `maxLength >= maxLines`, count a feedback area in place of the status from the first display. Even without a status, it counts as one text entry. Use the greater of 16 pixels and the wrapped status height. Otherwise count only the actual status, if any. Round the entire heading up to a multiple of 9, with a minimum of 18. Check the 162-pixel limit, then add 10 before the first field.
3. Add 20 per toggle, slider or choice. A text field needs 13 for its label plus 20 for one line, 38 for two or three lines, or 56 for four or more, based on `maxLines`. Add 10 between adjacent fields.

With just a title and validation rules, round `14 + 16 = 30` up to 36. The first field starts at `36 + 10 = 46`. A single-line name, toggle, slider and choice take `46 + 33 + 3 × 20 + 3 × 10 = 169` pixels in total.

With a title, one status line, one summary line and validation rules, the status uses the 16-pixel feedback area. Round `14 + 16 + 2 + 8 = 40` up to 45 pixels. Six text fields with `maxLines` set to 6 need `45 + 6 × (10 + 13 + 56) = 519` pixels in total. A seventh brings the total to 598. Split the form into steps.

By height alone, a title with no rules or feedback area takes 18 pixels after rounding. The 540-pixel canvas then fits 12 single-line text fields or 17 toggles. With just a title and a 16-pixel feedback area, the heading takes 36 pixels and the canvas fits 11 single-line text fields or 16 toggles.

If you keep all seven fields on one page without specifying a fallback, the player sees the native form.

![Bottom of the native Order form showing fields 6 and 7 above Save and Cancel](./layout/long-native.webp)

### Component JSON size

Each form allows up to 512 KiB of component JSON. Submit and `below` buttons do not count toward the height limits, but they count toward this size along with the drawing, tooltips, options and current field values. A form with many options or buttons can exceed the limit even if its height fits. A form that opens successfully can also exceed the limit on redraw after a player enters a long value.

These examples use only the panel pack, the default plate and short labels without validation rules. Custom styles or longer text can change the actual size.

| Form contents | Approximate component JSON size |
|---|---:|
| 12 single-line text fields and 4 `below` buttons | 251 KiB |
| 10 single-choice fields with 10 options each | 288 KiB |
| 17 single-choice fields with 5 options each | 277 KiB |
| 17 single-choice fields with 10 options each | 455 KiB |

With 12 short options per field, the last form stays 528 pixels tall but can exceed 512 KiB and fall back. With both packs loaded, the same `Form` opened directly may still fit because the smooth plate uses fewer bytes. Split the form into steps or reduce the number of options and buttons per step.

### Fallback and logs

For a directly displayed `Form`, the framework retries once with bitmap graphics if smooth rendering exceeds the size limit or a curve cannot be encoded. Theme callbacks may run again, so avoid changing state in them.

If the form exceeds a height limit or the final component JSON exceeds the size limit, the original form opens with native controls unless an explicit fallback applies. If both height limits are exceeded, one log entry lists both measured heights and their limits. For a size overflow, the log lists the measured size and limit in bytes. The server logs height and size overflows separately, each once per owner, at `FINE` for a directly displayed `Form` and as a warning for `FormPage`.

### Client scrolling

At the default window height of 240, the header and footer take 33 each, leaving 174. The table compares the default panel with a title alone and with a title plus a 16-pixel feedback area. Neither form has extra buttons. The first field is a single-line text input (33 including its label). Each subsequent field is a toggle, slider or choice (20).

| Fields | Height with Submit, no feedback | Scroll distance | Height with Submit and feedback | Scroll distance |
|---:|---:|---:|---:|---:|
| 1 | 99 | 0 | 117 | 0 |
| 2 | 129 | 0 | 147 | 0 |
| 3 | 159 | 0 | 177 | 3 |
| 4 | 189 | 15 | 207 | 33 |

The title, spacing and Submit account for 56 pixels without feedback or 74 with a 16-pixel feedback area. For the default panel, add 38 to the height through the last field for spacing and Submit. Add 22 per `below` button. The client scrolls when the result exceeds the available height. For example, the six-field form above needs `519 + 38 = 557` pixels. In a 174-pixel viewport, scroll 383 pixels to see the whole Submit button.

These screenshots show the top and bottom of the same six-field form in a 1280 × 800 window at GUI scale 3.

![Ready in the feedback area above the Ferry summary and the first fields](./layout/long-top.webp)

![Fields 5 and 6 above the fully visible Save button, with Leave below the panel](./layout/long-bottom.webp)

Translate labels on the server. Both appearances preserve color and bold weight. Submit follows the fields. Hover over Leave in the footer to read shortened labels.

![Delivery with an empty feedback area above Hello, notifications off, quantity 1 and Red selected](./layout/delivery.webp)

## Submission and retries

Both views show `status`, `summary`, the custom header and `body` in that order. On the panel, the first error replaces the status above the summary. Text that exceeds the feedback area ends with an ellipsis. Fields, Submit and extra buttons keep their positions within the form.

To let header actions discard unsaved edits when navigating, call `allowDiscardOnNavigation()`. If the header contains actions and you omit this call, the framework logs a warning and falls back. In the plain dialog, including when the pack is unavailable, these controls appear as text with each hint on a separate line.

In the first example, submitting 6 displays Too many. When the form reopens after a validation error, it keeps submitted non-sensitive values, scrolls back to the top and clears focus from the text field. Select the field again to edit it. An explicit fallback takes priority if the initial display or a normal redraw cannot be drawn. If the retry cannot be drawn, the original form opens with the error and submitted values.

![Too many in the feedback area above Hello, notifications on, quantity 8 and Blue selected](./layout/error.webp)

## In-process tests

With the experimental [test kit](./testing), call `dialogs.submit(player, Map.of("note", "Oak", "notify", false, "quantity", 6.0, "color", "Red"))` on the first example’s open form. Provide one typed value per key, including the choice value. Check the error and retry with 5.0. Allow for the 300 ms transition guard.

For geometry, create `TestLayout.scope(page, locale, resolve)` with a `Function<Text, Component>` for translations. Pass the scope and page to `TestLayout.record(page, scope)`. This checks drawing independently of submissions. The preflight uses default navigation labels and reports fields or buttons that do not fit. `Shown.body()` contains only the drawn body. Read all text with `dialogs.layout(player).orElseThrow().lines()`.

## Form limits

On wider sliders (178 or 266 pixels), the initial value text may overlap the thumb.

In a long sequence of 110-pixel sliders, some rows use a wider value box (92 pixels instead of 56) to fit long, right-aligned numbers. The labels on these rows stay in place and the narrator may read the value twice. The client still sends one number per slider.

On Java Edition 26.3, each disabled `below` button on a drawn form adds one invisible Tab stop. Press Tab again to move past it. Enter does not trigger its action.

With the panel pack loaded, a form with the default plate, the default Submit button and no `below` buttons shows three white edges when you hover over Submit or focus it with the keyboard. The bottom edge stays black. The four corners of toggle and choice rows keep their color.

If you add buttons with `below`, customize the plate or change the appearance of Submit, you can still click Submit, but it shows no visible change on hover or keyboard focus. The extra buttons also lack these cues. The server draws these buttons without access to the client’s hover state. Keyboard users cannot see which button is selected.

See [vanilla client limits](./layout-pages#vanilla-limits) for input handling, slider precision and overlay order. See [first-release limits](./layout-pages#framework-limits) for footers, control widths and color presets.
