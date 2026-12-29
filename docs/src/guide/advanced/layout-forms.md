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
        .style(ButtonPart.BODY, (s, st) -> s.height(20).radius(0))).build();
~~~

| Field | Parts and options |
|---|---|
| `TextInput` | `INPUT` accepts widths 106, 194 (default) or 282, uniform radius 0–8, `fill` and `border`. `textColor` applies to all text fields. |
| `SliderInput` | `TRACK` accepts widths 110 (default), 178 or 266. `THUMB` fill applies to all sliders. |
| `ToggleInput` | `TOGGLE` supplies both faces through `c.state().on()`. |
| `ChoiceInput` | `CHOICE` exposes `c.state().value()` and zero-based `index()` for each option. |

With both packs loaded, the slider track (`fill` on `TRACK`) and text field background and border (`fill` on `INPUT`, `border`) show the specified colors. With only the main pack, a translucent tint makes them look darker. Wider sliders still display the live value in white, so choose a dark track.

![Empty Note field above Confirm](./layout/input.webp)

![Amount slider set to 3](./layout/slider.webp)

![Gift switch enabled above Confirm](./layout/switch.webp)

![Oak selected between left and right arrows](./layout/option.webp)

Set the line limit with `TextInput.Builder.maxLines`. A limit of 2 or 3 gives a 38-pixel box with three fully visible lines. A limit of 4 or more gives a 56-pixel box with five fully visible lines. If the fourth or sixth displayed line is partly hidden, scroll manually to see the rest.

Including the caption, these fields take 51 and 69 pixels respectively. Allow 61 and 79 pixels respectively when you include the 10-pixel gap before the next row.

![Three lines of announcement text in one field](./layout/multiline.webp)

Wrapping preserves existing text at any width. When the original plain form opens as a fallback, its multiline fields keep their panel widths. If explicit line breaks exceed the line limit, submitting the form prompts the player to correct the text and preserves the input. See [Long text](./ui-service#long-text).

Use `FormPart.LABEL` to change a caption. Keep meaningful labels on the original form for plain dialogs. `render` on INPUT or TRACK decorates the caption while vanilla handles typing and dragging. Toggle and choice faces occupy 278 × 20, Submit 108 × 15 and Leave 108 × 20. Keep actions out of these faces. Input text and thumb colors require the [shader pack](./layout-settings).

For Leave, Submit, the plate, toggles and choices, `style` starts with the default appearance. Change just the border on `LayoutPart.PLATE` to keep its fill. The plate accepts radii from 0 to 7 pixels. Larger corners would expose the white focus outline of the native button. A `LayoutPart` callback receives `LayoutPart.State` with the original page title in `title()`.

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

Each `below` button has a 278 × 20 slot. A custom face should cover the entire slot. Leave and the extra buttons sit outside the panel over opaque native buttons. Use `radius(0)` to keep the light corners underneath from showing through. Submit sits inside the panel and can have rounded corners.

Each node becomes one native button after Submit with one action and a unique nonblank key. The plus button sends `"add"` for the page to handle. The click carries field values. Only Submit validates them. Keep the `Form` in page state and reuse that instance on redraw to retain edits and queued clicks. For rapid clicks on the same action, keep its key and position stable. The queue holds up to 64 pending clicks. Build a new `Form` for each record even if you reuse field objects. Plain forms omit these buttons, so provide a fallback if necessary.

## Space and labels

With the default title, no header and no rules, the first field begins at y = 28. Each row below assumes a single field type.

| Field | Height | `PANEL` | `FULL` |
|---|---:|---:|---:|
| Single-line text | 33 | 3 | 3 |
| Text, 2–3 lines | 51 | 2 | 2 |
| Text, 4+ lines | 69 | 1 | 1 |
| Slider, toggle or choice | 20 | 4 | 4 |

Allow 10 pixels between fields. Two single-line inputs, a slider and a toggle need 136 pixels, exceeding the 134 available. A header or validation message may reduce the available space. Excess height fails construction. Small windows may require scrolling.

Translate labels on the server. Both appearances preserve color and bold weight. Submit follows the fields. Hover over Leave in the footer to read shortened labels.

![Delivery with Hello, notifications off, quantity 1 and Red selected](./layout/delivery.webp)

## Submission and retries

An explicit `FormPage` omits `body`, `status` and `summary`. The ordinary form omits the drawn header and its navigation. Repeat essential instructions in both views. Use `allowDiscardOnNavigation()` to allow navigation that discards edits.

In the first example, submitting 6 displays Too many and keeps the values. An explicit fallback applies only on first display. If the retry cannot be drawn, the original form opens with the error and submitted values.

![Too many above Hello, notifications on, quantity 8 and Blue selected](./layout/error.webp)

## In-process tests

With the experimental [test kit](./testing), call `dialogs.submit(player, Map.of("note", "Oak", "notify", false, "quantity", 6.0, "color", "Red"))` on the first example’s open form. Provide one typed value per key, including the choice value. Check the error and retry with 5.0. Allow for the 300 ms transition guard.

For geometry, create `TestLayout.scope(page, locale, resolve)` with a `Function<Text, Component>` for translations. Pass the scope and page to `TestLayout.record(page, scope)`. This checks drawing independently of submissions.

## Vanilla client limits

- The vanilla text field fixes the font, size and cursor shape. It sends no per-keystroke updates and has no password mask. Use label hints and validation on submit in place of live checks, or a choice field for predefined suggestions. Avoid collecting passwords.
- The vanilla slider controls dragging, the value font and color, and the filled portion. Dragging cannot update other components. Wider sliders show a white live value, so use a dark track. For updates on each click, use `Controls.quantityBar`.
- A vanilla slider has about `(width − 8) × GUI scale + 1` positions. With more values, both the mouse and arrow keys can skip a value. Choose a step that divides the range evenly and is at least `range ÷ (width − 8)`. At width 110 over 0 to 100, 100 ÷ 102 is about 0.98, so use 1. For more precise values, validate a number entered in a text field on submit.
- Vanilla cannot set text and slider thumb colors independently for each field. The shader uses the nearest page-wide presets chosen by the framework, with eight text colors and four slider thumb colors. Choose contrasting backgrounds for all fields.
- Each click on a composed control goes to the server. On slow connections, use a native slider for continuous changes. To preserve edits on a form, place `below` buttons after the fields. Vanilla sends the values at click time. Redrawing restores that text and slider position but loses anything typed after the click. Wait for the update, then click the field or press Tab to resume. Long text scrolls to the end.
- Vanilla dialogs have no file upload control. Offer a choice of server resources instead.

## Known limits in the first release

- Vanilla draws the fade before native inputs, so it cannot cover them. Leave `fadeIn` unset or use `Duration.ZERO`. For a transition, fade in an ordinary page before opening the form.
- Vanilla places all body content before the fields. A form rejects `footer`. Put instructions in `header` and extra actions in `below`.
- The framework offers three preset widths per control. Choose 106, 194 or 282 for text fields and 110, 178 or 266 for sliders. Adjust the surrounding spacing to fit.
- The framework provides preset animations and hover hints. For effects beyond those presets or arbitrary opacity, use hints, solid colors and an explicit selected state.
- The framework fixes the panel width at 308 pixels. Use a narrower inner box or divide larger content across pages.
