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
                .root(Controls.button(plain("Add"), 1, Tone.PRIMARY).key("count-add")).build())
            .on((n, step) -> UiPage.next(n + step))
            .show(ui, player);
    }
}
~~~

On release builds with default settings, the console reports the first recorded use of a non-form dialog or component page (including a form page). Eligible players then receive an optional pack offer on joining. Players already online see a plain dialog. Rejoin with Java Edition 26.3, accept the pack and wait for it to load. Open the page again to see the panel above. As of v7.15.1, snapshot builds also support downloads from the game server. See [pack sources](./layout-settings#pack-sources).

In a module, inject `UiService` into a managed bean. In a standalone Paper plugin, declare `depend: [UltiTools]`, call `UltiToolsAPI.connect(this)` in `onEnable()`, then obtain `UltiToolsAPI.getBeanRegistry(this).getBean(UiService.class)`. Disconnect in `onDisable()`. See [UI service](./ui-service#obtaining-the-service).

You can style, replace and rearrange the parts of each built-in control. You can also implement `UiComponent` from scratch, as in the [star rating and square switch](./layout-custom) examples.

Use `Card`, `Badge` and `Separator` to organize a view, `Alert` and `EmptyState` for feedback, and `Accordion` and `ButtonGroup` for interactive sections. See the [component lookup](./layout-components#lookup) and [examples](./layout-components#content-actions).

## Direct display

For one answer, pass the layout directly to `show`. The session returns the selected action. Use `UiPage` when that action should redraw the page.

~~~java
var page = Layout.<String>builder(plain("Order"))
    .root(Controls.button(plain("Save"), "save", Tone.SUCCESS)).build();
UiSession<String> session = ui.show(player, page);
~~~

## State and actions

Here `n` is the page state. The button returns the action `1` to `on`. Return `UiPage.next(newState)` to rebuild the view or `UiPage.end()` to finish.

### Repeated clicks {#page-clicks}

By default, `Controls.button` and the actions in `Alert` and `EmptyState` do not preserve repeated clicks across redraws. To enable them, set a page-wide unique `key` on the built component, as in `.key("count-add")` above. Change the key when the record or operation changes, even if the label stays the same.

Pagers, steppers and quantity bars generate keys by direction or value. Give each instance of the same kind a distinct prefix with `key`. `Accordion` and `ButtonGroup` use each item's ID as its key by default.

Use `key` and `hint` only on components with a click target. Other components reject them. For `tabs` and `radio`, the framework appends the option index to an explicit key. Change the prefix when you reorder the options.

If the action completes immediately, a click from the previous page runs the current action when the same unique key, visible hit area and alignment offset remain unchanged after the redraw. The server ignores clicks on a changed target for 300 ms after the redraw.

Count rendered text rows, including any alignment offset. Expanding a section or adding content can change the row count even when the button stays in place.

- Without form inputs, a change in row count preserves repeated clicks only if both versions have at most 13 rows (117 pixels). If either has 14 or more, the whole panel can shift up in the smallest window. The 300 ms guard then applies even to the section heading.
- If either version has form inputs, layout targets require the same row count before and after the redraw.

On ordinary pages, each click on a preserved target counts across separate server ticks. The server handles at most one click per player per tick. If lag brings several clicks into the same tick, only one counts. Use a text field or slider for an exact quantity.

On a [form page](./layout-forms), `below` buttons can queue up to 64 clicks and process one per tick. Keep the same `Form` instance, button row and key for the same record. Use a new form and key for a different record.

If an action takes time, such as waiting for a purchase result, repeated clicks count only once. The framework drops queued clicks and restores the 300 ms guard on the next page. Deduplicate purchases across sessions by order ID.

## Plain dialogs

Players without a working panel pack see a plain dialog. Supply a `Choice` with matching action values to `Layout.Builder.fallback` for a custom alternative. Otherwise the framework converts the components to text and actions. Include a `default` branch when switching over `UiIntent`, `Node` or layout enums.

If the page exceeds the available height or drawing fails, the framework logs a warning and opens the text version.

Since 7.16.0, automatic plain pages allow eight body entries and eight buttons separately, excluding navigation. Eight lines and Save fit together. With nine lines the second page shows line 9 and Save. The screenshots use a different title and a Back label.

![Bottom of page one with line 8 and Next page](./layout/fallback-1-716.webp)

![Line 9, Previous page and Save](./layout/fallback-2-716.webp)

~~~java
var page = Layout.<String>builder(plain("Lines"))
    .root(Node.column(1, java.util.stream.IntStream.rangeClosed(1, 9)
        .mapToObj(i -> Node.<String>text(plain(Integer.toString(i)))).toList()))
    .footer(Controls.button(plain("Save"), "Save")).build();
~~~

The following examples use the imports above, plus `com.ultikits.ultitools.text.Text`, `java.util.*`, `java.time.*` and `static com.ultikits.ultitools.ui.layout.Node.*`. Pass a node to `root` and return the built layout from `view`.

[Custom components](./layout-custom) · [Layout](./layout-guide) · [Components](./layout-components) · [Forms](./layout-forms) · [Images and animation](./layout-images) · [Server settings](./layout-settings)

## Vanilla client limits {#vanilla-limits}

- Java Edition 26.3 treats the component page as a single block of text with one keyboard focus. After the page opens, press Tab twice and then Enter to activate the first click target in the body. The arrow keys cannot move focus between buttons in the body. Never put a delete or payment action first. Ask for separate confirmation for these actions.
- The vanilla text field fixes the font, size and cursor shape. It sends no per-keystroke updates and has no password mask. Use label hints and validation on submit in place of live checks, or a choice field for predefined suggestions. Avoid collecting passwords.
- The native slider sends no updates to the server while the player drags it. To update other components on each click, use `Controls.quantityBar`.
- A vanilla slider has about `(width − 8) × GUI scale + 1` positions. With more values, both the mouse and arrow keys can skip a value. Choose a step that divides the range evenly and is at least `range ÷ (width − 8)`. At width 110 over 0 to 100, 100 ÷ 102 is about 0.98, so use 1. For more precise values, validate a number entered in a text field on submit.
- Each click on a composed control goes to the server. On slow connections, use a native slider for continuous changes. To preserve edits on a form, place `below` buttons after the fields. Vanilla sends the values at click time. Redrawing restores that text and slider position but loses anything typed after the click. Wait for the update, then click the field or press Tab to resume. Long text scrolls to the end. Each time the server resends a [form](./layout-forms), the vanilla client scrolls to the top and clears input focus.
- Vanilla dialogs have no file upload control. Offer a choice of server resources instead.
- Vanilla draws fields after the dialog body, covering overlays and fade effects in the body. On forms, omit `fadeIn` or use `Duration.ZERO`. For a transition, fade in an ordinary page before opening the form.

## Known limits in the first release {#framework-limits}

- On dark themes, the hover outline on toggle and choice rows on forms can be hard to see.
- This release does not support a custom `footer` on forms. Put instructions in `header` and extra actions in `below`.
- The framework selects the nearest page-wide shader presets from eight input text colors and four slider thumb colors. Wider sliders show the live value in white, so choose a dark track.
- The framework sets the width of Submit and Leave to 108 pixels. Use `style` to adjust the plate. You cannot replace it with `render`.
- The framework offers three preset widths per control. Choose 106, 194 or 282 for text fields and 110, 178 or 266 for sliders. Adjust the surrounding spacing to fit.
- The framework provides preset animations and hover hints. For effects beyond those presets or arbitrary opacity, use hints, solid colors and an explicit selected state.
- The framework fixes the panel width at 308 pixels. Use a narrower inner box or divide larger content across pages.

## Measured pagination {#paged-body}

Since 7.16.0, `PagedBody.of` wraps text with label metrics. Start at zero. Pass each `nextStart()` back as a UTF-16 offset into the same resolved text until the optional is empty. Save visited offsets for Back. Give each grapheme enough width and allow at least one line. This example reserves 18 pixels for text and leaves 2 pixels above Next so the button does not cover the bottom of a letter. Call `Reader.open(ui, player, Text.plain(message))` with the text to display.

![Long word wrapped above Next](./layout/body-716.webp)

~~~java
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.*;
import com.ultikits.ultitools.ui.layout.*;
import org.bukkit.entity.Player;

public class Reader {
    public static void open(UiService ui, Player player, Text source) {
        UiPage.of(0).<Integer>view(start -> {
            UiComponent<Integer> body = scope -> {
                PagedBody<Integer> page = PagedBody.of(scope.withSize(scope.width(), 18), source, start);
                var next = page.nextStart();
                if (next.isEmpty()) return page;
                return Node.column(2, page, Controls.button(Text.plain("Next"), next.getAsInt()));
            };
            return Layout.<Integer>builder(Text.plain("Reader")).root(body).build();
        }).on((start, offset) -> UiPage.next(offset)).show(ui, player);
    }
}
~~~

### Display limits {#display-limits}

- In confirmations and notices, passages the panel font cannot draw, such as italics, use the centered vanilla font. In a component layout, italics, underline or strikethrough in body text switch the entire page to a plain dialog. Use regular text to keep the panel.
- Native buttons have one line. Long labels scroll horizontally. Shorten the label and put details in the body.
- Vanilla inputs show typed characters. Avoid entering secrets on a shared screen.
- Confirmations and notices reserve two lines for a client translation because the server cannot measure it in advance. Item names translated by the client appear on separate lines in the body. To keep a sentence on one line, resolve the item name on the server first. Component pages may display the literal key instead. Resolve translations on the server before layout or pagination.
- Pagination keeps no links, hover events, custom fonts or obfuscation. Put interactive content in separate buttons.
- A dialog opened from gameplay has no selected button. Tab first focuses the vanilla warning icon beside the title. Enter there opens vanilla help. Continue with Tab or click the intended action.
- Plain dialogs, buttons, hover text and confirmation bodies can display item names in the player’s language. Component bodies require measurable text. Resolve the name for the player before layout.
- Stacking standard and compact cards may shift 8-pixel icons by up to 4 pixels because rows use a 9-pixel grid. Follow the console spacing suggestion or use 16-pixel item icons.
