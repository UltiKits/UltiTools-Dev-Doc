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
    .appearance(Layout.Appearance.FULL).header(text(plain("Delivery")), 9).build();
~~~

In 7.15.0, `FULL` keeps the vanilla appearance of text fields, sliders, toggles, choices and both footer buttons. Use the default `PANEL` to override field labels, colors, widths or corner radii, or to supply custom field and button faces.

## Panel fields

Pass the exact field objects added to the `Form` to the styling methods. The screenshot shows all four field types. The code below uses two of them so players can edit a note and quantity before clicking the plus button.

![Empty note, amount 3, Gift on and Oak selected above Confirm](./layout/form.webp)

~~~java
var note = TextInput.builder("note", plain("Note")).build();
var qty = SliderInput.builder("quantity", plain("Quantity"), 0, 100).step(1).initial(1).build();
var form = Form.builder(plain("Order")).input(note).input(qty).submit(plain("Save")).build();
var page = FormPage.of(form, r -> "save=" + r.get(note) + "," + r.get(qty).intValue())
    .label(note, plain("Delivery note")).width(note, 194).radius(note, 4)
    .background(note, 0xeef4ff).border(note, 0x2165bf).textColor(0x132238)
    .width(qty, 110).track(qty, 0x253957).thumbColor(0xffffff)
    .below("add", Node.button(plain("+"), "add")).build();
~~~

| Field | Panel options |
|---|---|
| `TextInput` | Single or multiline. `width` accepts 106, 194 (default) or 282. `radius` ranges from 0 to 8. Set the background and outline with `background` and `border`. `textColor` applies to all text fields. |
| `SliderInput` | `width` accepts 110 (default), 178 or 266. Set the track with `track`. `thumbColor` applies to all sliders. |
| `ToggleInput` | `render` receives `false` and `true` in turn and returns a face for each. |
| `ChoiceInput` | `render` receives each value in option order and returns its face. |

With both packs loaded, the slider track (`track`) and text field background and border (`background`, `border`) show the specified colors. With only the main pack, a translucent tint makes them look darker. Wider sliders still display the live value in white, so choose a dark track.

![Empty Note field above Confirm](./layout/input.webp)

![Amount slider set to 3](./layout/slider.webp)

![Gift switch enabled above Confirm](./layout/switch.webp)

![Oak selected between left and right arrows](./layout/option.webp)

Panels support multiline text fields. Building a `FULL` page with a text field whose `maxLines` exceeds 1 throws `IllegalArgumentException`. Set the line limit with `TextInput.Builder.maxLines`. A limit of 2 or 3 gives a 38-pixel box with three fully visible lines. A limit of 4 or more gives a 56-pixel box with five fully visible lines. If the fourth or sixth displayed line is partly hidden, scroll manually to see the rest.

Including the caption, these fields take 51 and 69 pixels respectively. Allow 61 and 79 pixels respectively when you include the 10-pixel gap before the next row.

![Three lines of announcement text in one field](./layout/multiline.webp)

Wrapping preserves existing text at any width. When the original plain form opens as a fallback, its multiline fields keep their panel widths. If explicit line breaks exceed the line limit, submitting the form prompts the player to correct the text and preserves the input. See [Long text](./ui-service#long-text).

Use `label` on all four types to change the panel caption. Keep meaningful labels on the original form for plain dialogs. Toggle and choice faces have 278 × 20 slots. The visible slot for `submitFace` measures 108 × 15. A taller face fails during layout. The `leaveFace` slot measures 108 × 20. Faces cannot contain actions. Input text and thumb colors require the [shader pack](./layout-settings).

~~~java
var notify = ToggleInput.of("notify", plain("Notify"), false);
var color = ChoiceInput.of("color", plain("Color"), List.of(
    ChoiceOption.of("Red", plain("Red")), ChoiceOption.of("Blue", plain("Blue"))), "Red");
var form = Form.builder(plain("Options")).input(notify).input(color).submit(plain("Save")).build();
var page = FormPage.of(form, r -> r.get(color) + ":" + r.get(notify))
    .render(notify, on -> Node.text(plain(on ? "Notify: yes" : "Notify: no")))
    .render(color, value -> Node.text(plain("Color: " + value)))
    .submitFace(Node.box(Style.builder().width(108).height(15).radius(4).fill(0x2165bf).build(),
        new Align<>(Alignment.CENTER, Alignment.CENTER,
            new Label<>(plain("Save"), FontSize.BODY, 0xffffff, false, Overflow.WRAP))))
    .leaveFace(Node.box(Style.builder().width(108).height(20).radius(0).fill(0x374151).build(),
        new Align<>(Alignment.CENTER, Alignment.CENTER,
            new Label<>(plain("Cancel"), FontSize.BODY, 0xffffff, false, Overflow.WRAP))))
    .build();
~~~

## Drafts and buttons below fields

Passing `Node.button(...)` directly to `below` fills the 278 × 20 slot and centers the label. A custom face should cover the entire slot. Leave and the extra buttons sit outside the panel over opaque native buttons. Use `radius(0)` to keep the light corners underneath from showing through. Submit sits inside the panel and can have rounded corners.

![Hello retained after Add 1](./layout/add.webp)

Building a `FULL` page with `below` throws `IllegalArgumentException`. Each node becomes one native button after Submit with one action and a unique nonblank key. The plus button sends `"add"` for the page to handle. The click carries field values. Only Submit validates them. Keep the `Form` in page state and reuse that instance on redraw to retain edits and queued clicks. For rapid clicks on the same action, keep its key and position stable. The queue holds up to 64 pending clicks. Build a new `Form` for each record even if you reuse field objects. Plain forms omit these buttons, so provide a fallback if necessary.

## Space and labels

Without a header or rules, a panel fits three labeled single-line text fields, four toggles, four sliders or four choices. `FULL` fits five toggles with the other limits unchanged. These counts are separate. When mixing fields, allow 33 pixels for single-line text, 20 for sliders, choices and panel toggles and 17 for full-screen toggles, with 10 between rows. Reserve space for headers and errors. Excess height fails construction. Smaller windows may require scrolling.

Each panel toggle is 20 pixels tall. Five toggles exceed the height limit, as do two single-line text fields with a slider and a toggle. Both combinations throw an exception when you build the form page.

Translate labels on the server. Panels retain colors and bold weight, with Submit after the fields and Leave in the footer. Full-screen labels use regular weight and both buttons are in the footer. To read shortened labels, hover over Leave on panels or Submit in full-screen mode.

![Delivery with Hello, notifications off, quantity 1 and Red selected](./layout/delivery.webp)

## Submission and retries

The drawn view omits `body`, `status` and `summary`. The ordinary form omits the drawn header and its navigation. Repeat essential instructions in both views. Use `allowDiscardOnNavigation()` to allow navigation that discards edits.

In the first example, submitting 6 displays Too many and keeps the values. An explicit fallback applies only on first display. If the retry cannot be drawn, the original form opens with the error and submitted values.

![Too many above Hello, notifications on, quantity 8 and Blue selected](./layout/error.webp)

## In-process tests

With the experimental [test kit](./testing), call `dialogs.submit(player, Map.of("note", "Oak", "notify", false, "quantity", 6.0, "color", "Red"))` on the first example’s open form. Provide one typed value per key, including the choice value. Check the error and retry with 5.0. Allow for the 300 ms transition guard.

For geometry, create `TestLayout.scope(page, locale, resolve)` with a `Function<Text, Component>` for translations. Pass the scope and page to `TestLayout.record(page, scope)`. This checks drawing independently of submissions.

## Vanilla client limits

- The vanilla text field fixes the font, size and cursor shape. It sends no per-keystroke updates and has no password mask. Use label hints and validation on submit in place of live checks, or a choice field for predefined suggestions. Avoid collecting passwords.
- The vanilla slider controls dragging, the value font and color, and the filled portion. Dragging cannot update other components. Wider sliders show a white live value, so use a dark track. For updates on each click, use `Controls.quantityBar`.
- A vanilla slider has about `(width − 8) × GUI scale + 1` positions. With more values, both the mouse and arrow keys can skip a value. Choose a step that divides the range evenly and is at least `range ÷ (width − 8)`. At width 110 over 0 to 100, 100 ÷ 102 is about 0.98, so use 1. For more precise values, validate a number entered in a text field on submit.
- Vanilla cannot set text and slider thumb colors independently for each field. On panels, the shader uses the nearest page-wide presets chosen by the framework, with eight text colors and four slider thumb colors. Choose contrasting backgrounds for all fields.
- Each click on a composed control goes to the server. On slow connections, use a native slider for continuous changes. To preserve edits on a panel, place `below` buttons after the fields. Vanilla sends the values at click time. Redrawing restores that text and slider position but loses anything typed after the click. Wait for the update, then click the field or press Tab to resume. Long text scrolls to the end.
- Vanilla dialogs have no file upload control. Offer a choice of server resources instead.

## Known limits in the first release

- In the first release, panel text fields support widths of 106, 194 or 282 and panel sliders support 110, 178 or 266.
- The framework provides preset animations and hover hints. For effects beyond those presets or arbitrary opacity, use hints, solid colors and an explicit selected state.
