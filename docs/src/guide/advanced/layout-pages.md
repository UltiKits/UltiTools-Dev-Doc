# Component pages

Since 7.15.0, a `UiPage` can display a `Layout` with text, buttons and images in one dialog. The layout API is experimental and may change.

## First page

Call `Counter.open(ui, player)` from a player command. The title starts at Count 0. Each accepted click on Add increases it by one. Leave or Escape closes the page.

![Count 0 above the Add button](./layout/count.webp)

~~~java
import com.ultikits.ultitools.ui.*;
import com.ultikits.ultitools.ui.layout.*;
import static com.ultikits.ultitools.text.Text.plain;
import org.bukkit.entity.Player;

public class Counter {
    public static void open(UiService ui, Player player) {
        UiPage.of(0).<Integer>view(n ->
            Layout.<Integer>builder(plain("Count " + n))
                .root(Controls.primaryButton(plain("Add"), 1)).build())
            .on((n, step) -> UiPage.next(n + step))
            .show(ui, player);
    }
}
~~~

In a module, inject `UiService` into a managed bean. In a standalone Paper plugin, declare `depend: [UltiTools]`, call `UltiToolsAPI.connect(this)` in `onEnable()`, then obtain `UltiToolsAPI.getBeanRegistry(this).getBean(UiService.class)`. Disconnect in `onDisable()`. See [UI service](./ui-service#obtaining-the-service).

You can style, replace and rearrange the parts of each built-in control. You can also implement `UiComponent` from scratch, as in the [star rating and square switch](./layout-custom) examples.

## State and actions

Here `n` is the page state. The button returns the action `1` to `on`. Return `UiPage.next(newState)` to rebuild the view or `UiPage.end()` to finish. Each view accepts one answer.

The built-in `Controls.button` and `Controls.primaryButton` have no click key. The framework ignores clicks on them for 300 ms after a redraw. A `Node.Target` with the same unique key and visible position can accept a click immediately on the new page. Change the key when the operation changes.

An ordinary page accepts only one answer to prevent duplicate actions such as charging twice. It ignores further clicks before the next page arrives. At about 200 ms of latency, clicking Add rapidly can therefore produce fewer increments than clicks. For repeated actions, use a [form page](./layout-forms) with a `below` button. Reuse the same `Form`, key and button position so clicks can queue across redraws.

## Plain dialogs

Players without a working panel pack see a plain dialog. Supply a `Choice` with matching action values to `Layout.Builder.fallback` for a custom alternative. Otherwise the framework converts the components to text and actions. Include a `default` branch when switching over `UiIntent`, `Node` or layout enums.

This example has eight lines of text and a footer button. In the plain dialog, players read the eight lines and go to the next page to reach Save.

![Plain dialog with lines 1 through 8 and a next page button](./layout/fallback-1.webp)

![Second page with the previous page and Save buttons](./layout/fallback-2.webp)

~~~java
var page = Layout.<String>builder(plain("Lines"))
    .root(Node.column(1, java.util.stream.IntStream.rangeClosed(1, 8)
        .mapToObj(i -> Node.<String>text(plain(Integer.toString(i)))).toList()))
    .footer(Node.button(plain("Save"), "Save")).build();
~~~

The following examples use the imports above, plus `com.ultikits.ultitools.text.Text`, `java.util.*`, `java.time.*` and `static com.ultikits.ultitools.ui.layout.Node.*`. Pass a node to `root` and return the built layout from `view`.

[Custom components](./layout-custom) · [Layout](./layout-guide) · [Components](./layout-components) · [Forms](./layout-forms) · [Images and animation](./layout-images) · [Server settings](./layout-settings)

## Vanilla client limits

- The vanilla text field fixes the font, size and cursor shape. It sends no per-keystroke updates and has no password mask. Use label hints and validation on submit in place of live checks, or a choice field for predefined suggestions. Avoid collecting passwords.
- The vanilla slider controls dragging, the value font and color, and the filled portion. Dragging cannot update other components. Wider sliders show a white live value, so use a dark track. For updates on each click, use `Controls.quantityBar`.
- A vanilla slider has about `(width − 8) × GUI scale + 1` positions. With more values, both the mouse and arrow keys can skip a value. Choose a step that divides the range evenly and is at least `range ÷ (width − 8)`. At width 110 over 0 to 100, 100 ÷ 102 is about 0.98, so use 1. For more precise values, validate a number entered in a text field on submit.
- Vanilla cannot set text and slider thumb colors independently for each field. The shader uses the nearest page-wide presets chosen by the framework, with eight text colors and four slider thumb colors. Choose contrasting backgrounds for all fields.
- Each click on a composed control goes to the server. On slow connections, use a native slider for continuous changes. To preserve edits on a panel, place `below` buttons after the fields. Vanilla sends the values at click time. Redrawing restores that text and slider position but loses anything typed after the click. Wait for the update, then click the field or press Tab to resume. Long text scrolls to the end.
- Vanilla dialogs have no file upload control. Offer a choice of server resources instead.

## Known limits in the first release

- The first release offers three widths per control, 106, 194 or 282 for text and 110, 178 or 266 for sliders.
- The framework provides preset animations and hover hints. For effects beyond those presets or arbitrary opacity, use hints, solid colors and an explicit selected state.
