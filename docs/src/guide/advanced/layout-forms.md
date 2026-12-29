# Form pages

Since 7.15.0, `FormPage` adds a drawn header to a native form. This experimental API may change. Use the [page imports](./layout-pages) and return `page` from the view.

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

## Space and labels

Without a header or validation rules, both appearances fit three labeled single-line text fields, five toggles, four sliders or four choices. These are separate examples. Mixed forms share the height. Text takes 33 pixels per row, toggles 17 and other fields 20, with 10 between rows. Reserve room for the header and validation message. Construction fails if a field does not fit.

Use server-localized labels. Native labels retain colors at regular weight. Hover over Submit to read shortened labels in full.

## Submission and retries

The drawn view omits `body`, `status` and `summary`. The ordinary form omits the drawn header and its navigation. Repeat essential instructions in both views. Only Submit sends values. Use `allowDiscardOnNavigation()` to allow navigation that discards edits.

Submitting 6 displays Too many and keeps the values. An explicit fallback applies only on first display. If the retry cannot be drawn, the original form opens with the error and submitted values.

## In-process tests

With the experimental [test kit](./testing), call `dialogs.submit(player, Map.of("note", "Oak", "notify", false, "quantity", 6.0, "color", "Red"))` on the open form. Provide one typed value per key, including the choice value. Check the error and retry with 5.0. Allow for the 300 ms transition guard.

For geometry, create `TestLayout.scope(page, locale, resolve)` with a `Function<Text, Component>` for translations. Pass the scope and page to `TestLayout.record(page, scope)`. This checks drawing independently of submissions.
