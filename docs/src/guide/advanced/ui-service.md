# UI: Intents and Sessions

As of v7.0.0, modules show screens to players through the framework's `UiService` (package `com.ultikits.ultitools.ui`). As of v7.2.0, connected external plugins can use it too. You describe what you want to show or ask as an intent. The service picks a backend that can display it, a Paper dialog or a chest inventory, and returns a `UiSession` whose result says how the screen ended. The [declarative GUI](/guide/advanced/declarative-gui) builds its pages on the same service.

## Obtaining the service

Inject the service by its interface type:

```java
@Service
public class ArenaScreens {
    @Autowired
    private Messages messages;
    @Autowired
    private UiService ui;
    @Autowired
    private Scheduler scheduler;
}
```

The framework registers the service in the module's container before the component scan, so it is injected before any `@PostConstruct` method runs. The module's main class and its scanned beans receive the same instance.

Each loaded module instance has its own service. As of v7.2.0, each external plugin connection also has its own `UiService`, available to its managed beans before `@PostConstruct`. The framework does not use the name to identify the owner: replacing a module or reconnecting a plugin gives it a fresh service, and unloading or disconnecting one owner ends only its screens. `owner()` returns the module or plugin name for diagnostics only. Every method of `UiService` may be called from any thread, except `container(...)` and, as of v7.10.0, `findContainer(...)`, `canDeliver(...)` and `owns(...)`, which must be called on the server thread.

## Intents

An intent is an immutable description of one screen. `UiIntent<R>` is a sealed interface. Its permitted types are listed below.

| Intent | Screen | Result type `R` | Value of `Completed` |
| --- | --- | --- | --- |
| `Notice` | Dialog | `Ack` | `Ack.ACK` when the player presses the button |
| `Confirm` | Dialog | `Boolean` | `true` for yes, `false` for no |
| `Confirm.Mapped<A>` (7.16.0, experimental) | Dialog | `A` | The result of mapping Yes or No |
| `Choice<T>` | Dialog | `T` | The value of the option the player picked |
| `Form` | Dialog | `FormResponse` | The submitted values |
| [`Layout<A>`](./layout-pages) (7.15.0, experimental) | Dialog | `A` | The selected action |
| `Grid` | Chest inventory | `Ack` | None: a grid always ends with `Closed` |

More intent types may be added in a 7.x minor release. Do not switch over `UiIntent` exhaustively without a `default` branch.

`show(player, intent)` returns a `UiSession<R>`; for a `Grid` it returns a `GridSession`. Every builder takes a `Text` title from the [text engine](/guide/essentials/messages), and every title, body line, label and button is rendered in the viewer's language.

### Notice and Confirm

```java
Notice rules = Notice.builder(Text.of(messages.key("arena.rules.title")))
        .addBody(Text.of(messages.key("arena.rules.line1")))
        .build();
ui.show(player, rules);

Confirm leave = Confirm.builder(Text.of(messages.key("arena.leave.title")))
        .addBody(Text.of(messages.key("arena.leave.body")))
        .build();
ui.show(player, leave).result().thenAcceptAsync(result -> {
    if (result.isCompleted() && result.value()) {
        leaveArena(player);
    }
}, scheduler.entity(player));
```

Treat every result other than `Completed(true)` as "not confirmed". `UiResult.value()` throws `IllegalStateException` on a `Closed` result, so check `isCompleted()` first.

Since 7.16.0, `yesTone(Tone.DANGER)` puts No first. Other tones put Yes first. Use `cancelFirst()` for No first or `cancelFirst(false)` for Yes first with any tone. The new APIs here and below are experimental and may change. Both module authors and connected plugins can use them.

| Paper confirmation | Escape | Leave |
| --- | --- | --- |
| Standalone, Yes first | `Completed(false)`, like No | Absent |
| Standalone, No first | `Closed(PLAYER)` | `Closed(PLAYER)` |
| Inside a `UiPage`, either order | `Closed(PLAYER)` | `Closed(PLAYER)` |

Escape also declines a standalone `@CmdConfirm` prompt and sends the command’s not-run message. For custom rendering, identify dangerous actions by `ControlState.tone()`. Index zero can now mean No. Without the pack, a standalone No-first dialog puts both answers in the scrolling body and Leave in the footer. With the pack and Yes first, short standalone panels put both answers in the footer. Paged panels keep only No there.

~~~java
ui.show(player, confirm).result().thenAccept(result -> {
    if (!result.isCompleted()) {
        if (result instanceof UiResult.Closed<?> closed) handleClose(closed.reason());
        return;
    }
    if (result.value()) performAction();
    else handleNo();
});
~~~

With the panel pack, confirmations and notices use the component background, fonts and buttons. Long messages wrap across pages. Turning a page keeps the answer buttons in place. Only parts that cannot be drawn revert to native rendering. Without the pack the dialog uses native controls.

Since 7.16.0, confirmation and notice panels use a left-aligned title by default in a 288 × 10 pixel area. If the title does not fit, the framework uses the native title and logs a warning. Keep the title short and put key information in the body. Choice panels retain a 256 × 20 pixel title area.

In this example, Keep means No and Delete means Yes. Both buttons stay in place on the second page.

![Review draft, page one with entries 01 through 08 and Keep to the left of Delete](./layout/confirm-page1-716.webp)

![Review draft, page two with entries 09 through 12 above the answer and navigation buttons](./layout/confirm-716.webp)

![White border around the Leave button at the bottom on hover](./layout/confirm-hover-716.webp)

![Receipt notice with one draft entry and a Done button](./layout/notice-716.webp)

### Chat confirmation {#chat-confirmation}

The `Confirm` above is the only confirmation the framework offers. A module that wants a "click in chat" prompt writes it itself with Adventure's `ClickEvent.callback`. Import `java.util.UUID`, `org.bukkit.entity.Player`, `net.kyori.adventure.text.Component`, `net.kyori.adventure.text.format.NamedTextColor` and `net.kyori.adventure.text.event.ClickCallback` / `ClickEvent`. Given a target `Player player` and `Runnable onConfirm` / `onCancel`:

```java
UUID target = player.getUniqueId();
ClickCallback.Options once = ClickCallback.Options.builder().uses(1).build();
Component yes = Component.text("[Confirm]", NamedTextColor.GREEN).clickEvent(ClickEvent.callback(audience -> {
    if (audience instanceof Player clicker && clicker.getUniqueId().equals(target)) {
        onConfirm.run();
    }
}, once));
Component no = Component.text("[Cancel]", NamedTextColor.RED).clickEvent(ClickEvent.callback(audience -> {
    if (audience instanceof Player clicker && clicker.getUniqueId().equals(target)) {
        onCancel.run();
    }
}, once));
player.sendMessage(Component.text("Delete this home?").appendNewline().append(yes).append(Component.space()).append(no));
```

Properties to plan for:

- Prompts expire on the server after Paper's default callback lifetime (about 12 hours); clicking an expired button does nothing.
- Clicks do not pass through the command pipeline, so command blockers of other plugins never see them.
- Paper logs an exception thrown by a button's action and does not disconnect the player.
- The two buttons are independent: confirm and then cancel runs both actions once each. A module that needs mutually exclusive actions enforces that itself.
- Unloading a module or disconnecting an external plugin does not revoke pending callbacks. Until a callback expires, clicking an old button can still run the action.

### Choice

A `Choice<T>` shows one button per option. Options have text labels and an optional tooltip. Unless you set `emptyMessage(Text)`, at least one option is required. Values must be unique and should be immutable.

```java
Choice<String> kit = Choice.<String>builder(Text.of(messages.key("kit.title")))
        .option("warrior", Text.of(messages.key("kit.warrior")))
        .option(new ChoiceOption<>("archer", Text.of(messages.key("kit.archer")),
                Text.of(messages.key("kit.archer.tooltip"))))
        .build();
```

### Form

A `Form` collects several inputs and submits them at once. It needs at least one input. Each input has a key of at most 32 characters matching `[a-z0-9_]+`, unique within the form.

| Input | Value | Created with |
| --- | --- | --- |
| `TextInput` | `String`, possibly empty | `TextInput.builder(key, label)`; `maxLength` 1 to 8192 as of v7.10.0, 1 to 256 before (default 32), `maxLines` (default 1), `initial` |
| `ToggleInput` | `Boolean` | `ToggleInput.of(key, label, initial)` |
| `ChoiceInput<T>` | The picked option's value | `ChoiceInput.of(key, label, options)` or `ChoiceInput.of(key, label, options, initial)` |
| `SliderInput` | `Double` | `SliderInput.builder(key, label, min, max)`; `step` (default 1), `initial` (default `min`) |

There is no password (masked) input, because Paper's dialog text input has no such option.

Supply a `CreateHome` callback to handle a submission; it is not called if the form closes without a submission. The example uses `Text.plain`, so it does not need a message catalogue.

```java
package com.example.mymodule.ui;

import com.ultikits.ultitools.scheduling.Scheduler;
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.Form;
import com.ultikits.ultitools.ui.FormResponse;
import com.ultikits.ultitools.ui.SliderInput;
import com.ultikits.ultitools.ui.TextInput;
import com.ultikits.ultitools.ui.ToggleInput;
import com.ultikits.ultitools.ui.UiService;
import java.util.concurrent.CompletionStage;
import org.bukkit.entity.Player;

public final class HomeFormExample {
    @FunctionalInterface
    public interface CreateHome {
        void create(Player player, String name, boolean shared, double radius);
    }

    public static CompletionStage<Void> show(UiService ui, Scheduler scheduler, Player player,
                                             CreateHome createHome) {
        TextInput name = TextInput.builder("name", Text.plain("Name")).maxLength(24).build();
        ToggleInput shared = ToggleInput.of("shared", Text.plain("Shared"), false);
        SliderInput radius = SliderInput.builder("radius", Text.plain("Radius"), 1, 10)
                .initial(3)
                .build();
        Form form = Form.builder(Text.plain("Create a home"))
                .input(name)
                .input(shared)
                .input(radius)
                .build();

        return ui.show(player, form).result().thenAcceptAsync(result -> {
            if (!result.isCompleted()) {
                return;
            }
            FormResponse response = result.value();
            createHome.create(player, response.get(name), response.get(shared), response.get(radius));
        }, scheduler.entity(player));
    }
}
```

Read values with the input handles of the form you showed. `FormResponse.get` matches handles by identity, so an equal handle from another form throws `IllegalArgumentException`.

As of v7.15.2, `FormResponse.toString()` lists only field names. Each input’s `toString()` shows its type and key. Your module or plugin can still expose sensitive data by logging the values returned by `response.get(input)` or the input’s `initial()` method.

Since 7.16.0, use [sensitive fields](./layout-forms) to clear input on retries and redraws.

#### Long text {#long-text}

As of v7.10.0, a `TextInput` can hold up to 8192 characters, enough for a mail or a report:

```java
TextInput report = TextInput.builder("report", Text.plain("Report")).maxLength(2000).maxLines(100).build();
```

- The client counts wrapped lines toward `maxLines`. Since v7.15.0, both plain `Form` dialogs and panels raise the client limit for multiline fields to the length of the existing text plus one when needed. This preserves the text at any field width or font size.
- On submission, the server counts only explicit line breaks. For example, `maxLines(3)` allows two line breaks. If the player enters more, the form keeps the input and prompts for a correction. When you build the field, `initial` must already meet the line and length limits.
- When a form has an input above 256 characters, all its text inputs together may allow at most 8192. `Form.Builder.build()` throws `IllegalArgumentException` above that. The server disconnects a player who submits an oversized form, and this limit keeps clear of it.
- The box of an input above 256 characters is at most 16 lines high and scrolls.
- `TextInput.MAX_LENGTH` is a compile-time constant. Code compiled against an older version keeps 256 until you rebuild it. If your storage column holds 256 characters, write `maxLength(256)`. Also write a number when the form has other text inputs: `MAX_LENGTH` plus another input is over the combined limit, so `build()` throws after you rebuild.
- A form closes after 10 minutes by default, and the typed text is lost. Give long inputs more time with `ShowOptions`; see [Timeouts](#timeouts).

### Slider values and precision

A slider value is `min + k * step` for a whole number `k`, computed in `double` arithmetic, or exactly `max` for the largest `k`. `max - min` must be a whole number of steps. A slider from 0 to 10 with step 0.1 therefore returns `7.300000000000001` at step 73, not `7.3`; round the value when you display it.

Paper's dialog carries slider numbers as `float`. The dialog backend accepts a form only if every slider fits that precision: the `float` spacing at the larger absolute endpoint must be at most half a step, and `min`, `max` and `initial` must each be within a quarter step of their `float` value. A slider from 0 to 100,000,000 with step 1 fails this check. Such a form is not shown at all: the session ends with `Closed(UNSUPPORTED)`. It does not fall back to a chest screen, because the chest backend shows only grids.

## Dialog content and pages {#dialog-pages}

As of v7.15.0, module authors and connected external plugin developers can use the following experimental APIs. They may change in a later minor release. Modules relying on this behavior should declare at least `api-version: 71500`. For external plugins, document the UltiTools minimum separately. Paper’s `api-version` does not enforce it.

### Appearance {#dialog-appearance}

Use `icon(UiIcon.item(Material.APPLE))`, `summary(Text)` and `status(Text)` on any dialog builder. Set `yesTone(Tone.DANGER)` on a confirmation for a destructive action. A choice accepts `columns(1)` through `columns(3)` (one column by default) and `cancel(Text)`. In plain three-column dialogs each button is 100 GUI pixels wide. With Force Unicode Font and a narrow window (about 240 GUI pixels), the outer buttons can extend off screen.

Use `ChoiceOption.builder(value, label).tooltip(hint).tone(Tone.PRIMARY).icon(icon).detail(price).build()` to add details. Plain dialogs omit icons and tone colors, show status, summary and body in order, and append details with a space on each side of `·`. Keep essential information in text.

Since 7.16.0, `Choice.Builder.detailLines()` moves the current options’ details below the body in plain dialogs. Buttons show only labels. Panels keep their layout. Tooltips generated by automatic fallback are separate.

![Next with its price above the buttons](./layout/details-716.webp)

Use `Choice.<Integer>builder(title).emptyMessage(message).build()` to allow an empty list. Only an empty list shows the message after the body. The single button uses `cancel(Text)` if set, otherwise the page’s Cancel label or standalone OK. Clicking it or pressing Escape returns `Closed(PLAYER)` without calling the page action. For an empty list without a message, `build()` throws `IllegalArgumentException`.

![Empty list with a custom Back button](./layout/empty-716.webp)

The original constructor, `of` and accessors remain binary compatible. When recompiling, use accessors or match all six record components in order (`value`, `label`, `tooltip`, `tone`, `icon`, `detail`). Equality, hashing and string representation include the new components.

### Page transitions {#page-transitions}

Use immutable state. Return `UiPage.next(state)` to change pages in the same window or `UiPage.end()` to finish.

```java
UiSession<Ack> session = UiPage.of(1)
    .view(step -> step == 1
        ? Choice.<Integer>builder(Text.plain("Start")).option(2, Text.plain("Next")).build()
        : Choice.<Integer>builder(Text.plain("Review")).option(0, Text.plain("Finish")).build())
    .on((step, answer) -> answer == 0 ? UiPage.end() : UiPage.next(answer))
    .show(ui, player);
```

The returned session exposes `result()`, `closeCause()` and `close()`. Its `intent()` always refers to the waiting notice. Each page has a fresh ten-minute idle timeout. The first accepts answers immediately. For 300 ms after each subsequent page appears, even after a waiting screen, the server ignores answers except for [repeatable component actions](./layout-pages#page-clicks). The page stays open for another attempt. Escape and exit work immediately, including while waiting. Choices keep their cancel label. Confirmations and notices add Leave (`ultitools:ui.leave`) so exiting cannot answer No or acknowledge a notice.

### Form validation and asynchronous actions {#form-validation}

Register rules in order, using the same inputs as the form. `required` rejects blank text, `range` checks inclusive slider bounds and `check` accepts a predicate on one value or the whole response. Here your nonblocking `saveOrder(String, double)` returns a `CompletionStage<Boolean>`. If it returns `false`, the next page builds a fresh form. This example stores the submitted values and failure message in `Order` to initialize the inputs and status line. Read each response with the input handles from the page that produced it.

```java
record Order(TextInput name, SliderInput count, String status) {
    static Order of(String name, double count, String status) {
        return new Order(TextInput.builder("name", Text.plain("Name")).initial(name).build(),
            SliderInput.builder("count", Text.plain("Count"), 1, 10).initial(count).build(), status);
    }

    Form form() {
        return Form.builder(Text.plain("Order")).status(Text.plain(status))
            .input(name).input(count)
            .required(name, Text.plain("Enter a name"))
            .range(count, 1, 5, Text.plain("Choose at most five"))
            .check(name, s -> s.length() <= 20, Text.plain("Name too long"))
            .check(r -> !r.get(name).equals("Guest") || r.get(count) == 1,
                   Text.plain("Guests can order one item"))
            .build();
    }
}

UiPage.of(Order.of("", 1, "Enter your order")).view(Order::form)
    .onAsync((order, response) -> {
        String name = response.get(order.name());
        double count = response.get(order.count());
        return saveOrder(name, count).thenApply(saved -> saved ? UiPage.<Order>end()
            : UiPage.next(Order.of(name, count, "Could not save the order. Try again.")));
    })
    .show(ui, player);
```

A standalone form shown with `ui.show` supports retries if it has validation rules or a multiline field with `initial.length() >= maxLines`. Even with retries, a standalone form without rules keeps the native submit and cancel buttons and ignores Escape. On validation failure, forms with retries and forms in a `UiPage` preserve non-sensitive fields and replace the status above the summary with the first error. Only valid submissions reach the result or action. Each retry resets the idle timeout and ignores submissions for 300 ms.

Keep checks fast and free of side effects. If one throws, the framework notifies the player and logs the owner. A standalone form closes with `UNSUPPORTED` and no close cause. An asking grid can resume. A page session closes with `INTERRUPTED`.

Views and actions run on the viewer’s entity thread. Never block it. The stage may complete on any thread. An action that throws or completes exceptionally with `Refusal` ends the session and sends its text. Other view or action errors close the dialog, notify the player and log the owner.

Timing starts when the action runs. Pending work shows a waiting screen after about one second. After about ten seconds the dialog closes with a reminder to check later. Closing does not cancel work. Deduplicate charges by business ID across retries and reopened sessions.

Exit, death, disconnect, replacement by another framework screen, timeout or owner unload discard late results. World changes, respawns and inventory opens interrupt the session after the first page appears. As of v7.15.2, they also interrupt it while a page [waits for a pack reply](#pack-reply). The framework does not detect another plugin calling `Player.showDialog` directly. A late result may cover that dialog or a timeout may dismiss it.

## Dialog panels for server owners {#dialog-panel}

For pack upgrades, animations and optional image downloads, see [component page settings](./layout-settings).

As of v7.15.0, existing dialogs can show a dark background and borders without code changes. Only recognized Java Edition 26.3 clients qualify. Bedrock, other versions, missing or declined downloads and oversized or unmeasurable titles use plain dialogs. With the pack loaded, dialogs with unmeasurable body or button text can keep native controls under a decorated title. `Choice`, `Confirm` and `Notice` can use [one theme](./layout-custom#window-theme) for the title, plate, buttons and exit button.

As of v7.15.2, panels can measure ⚠, ✔ and ★ in titles, buttons, details and body text. A missing standalone glyph appears as □. Combining marks and scripts that require shaping, such as Arabic, can still cause a fallback to native controls. See [item icons](./layout-guide#item-icons) for missing textures.

For non-form dialogs, `Unsupported panel layout for` identifies the module or plugin and the layout limit. The server logs each combination once, up to 64 per run. The end of the warning describes the result.

- `Showing the original plain dialog.` The entire dialog uses the original appearance.
- `Using native controls with a decorated title.` Only the title keeps its decoration.
- `Using the default for this part. Use plain text within the slot or remove its custom style or renderer.` Only the affected part of the confirmation or notice uses its default appearance.

When you show a `Form` directly, forms within the [form page limits](./layout-forms) automatically use the panel. The icon, status, summary and body appear above the fields. With validation rules or a multiline field where `maxLength >= maxLines`, the panel reserves space from the first display regardless of the initial text. It uses 16 pixels or the wrapped status height, whichever is greater. Errors replace the status in place and end with an ellipsis if too long. Fields, Submit and extra buttons stay in place.

The framework switches to the native form before sending it if other text does not fit, cannot be measured, is dynamic or uses strikethrough, underline or italics. The same fallback applies if a theme callback fails. Submission results and Esc behavior stay the same.

On first use of a non-form dialog or component page (including a form page), the server records use in `dialog-used`. Upgrading can add one optional pack prompt per subsequent eligible connection, sometimes while the world loads. Standalone forms alone never trigger offers. UltiTools does not kick players for declining.

UltiTools uses the defaults on upgrade without adding `dialog-panel` to an existing `plugins/UltiTools/config.yml`. Add this top-level section yourself to disable panels or change the download URL. For a mirror, set `mode` to `auto` and set `url` in the same section to the panel pack URL. Run `/ul reload` after editing the file while the server is running. To disable panels before upgrading, stop the server, add the following settings and then replace the framework JAR.

```yaml
dialog-panel:
  mode: "off"
```

The following values are available for `dialog-panel.mode`.

- `auto` (default) follows the [pack source settings](./layout-settings#pack-sources) when `url` is empty. As of v7.16.0, the game server is the first source for `ultitools-dialog-panel-3.zip`. For a mirror, set `url` to a public HTTP(S) direct link to the identical file. Players see the URL, so omit credentials. Set `controls-url` separately for a [controls pack](./layout-settings#optional-shader-pack) mirror.
- `merged` lets UltiTools draw panels without downloading the panel pack separately. New dialogs may still [wait for a reply to the controls pack offer](#pack-reply). Copy the entire `assets/ultitools` directory into your pack. Missing or outdated assets can leave gaps. Use this mode for required server packs, which suppress separate offers.
- `"off"` keeps dialogs plain. Use it for custom default fonts or proxies that report older clients as protocol 777. If a plugin kicks on any pack refusal or failure without checking the pack ID, use `"off"` or combine `merged` with `controls: "off"` for the [controls pack](./layout-settings#optional-shader-pack).

```yaml
dialog-panel:
  mode: "auto"
  url: "https://example.org/ultitools-dialog-panel-3.zip"
  colors:
    panel: "#203040"
    primary: "#4A86FF"
```

Quote `#RRGGBB` values. Invalid colors log a warning and use their defaults. Set `panel`, `border`, `text`, `secondary`, `status`, `button` and `detail` for the corresponding elements. The six tones (`default`, `primary`, `success`, `warning`, `danger`, `info`) set the left stripe. Forms also use `primary` for toggles, choices and Submit, and `danger-status` for validation errors. Use `danger-button` and `danger-status` for the destructive button background and confirmation status. On component pages without a theme, these keys also set the [page colors](./layout-settings#colors).

After `/ul reload`, mode and colors apply on the next display. If you switch download sources or change the custom URL, even players who loaded the previous pack see plain dialogs until they reconnect and load the new pack successfully. Reloading leaves installed packs in place. Swapping packs mid-dialog can leave gaps until reopening. Three different players’ download failures without a successful load pause offers. Restart or change mode or custom URL to retry failed downloads on reconnect. Three consecutive rendering errors disable panels until restart.

### Resource pack replies {#pack-reply}

As of v7.15.2, a new dialog or page waits for the first reply to the panel pack offer (the controls pack in `merged` mode) or until 200 server ticks after the offer, whichever comes first. Offers from other plugins do not start this wait.

The wait starts only when UltiTools sends the offer. As in v7.15.1, a login form requested earlier opens immediately. Even 20 ticks after joining, the client may still be loading the world. The prompt can then cover the form. Once the player answers, the form reappears with the text they entered.

UltiTools sends the offer when Paper fires [`PlayerClientLoadedWorldEvent`](https://jd.papermc.io/paper/26.3/io/papermc/paper/event/player/PlayerClientLoadedWorldEvent.html) at join, on either client confirmation or timeout. To open a login form after confirmed loading, handle this event at `EventPriority.HIGH` in your module or external plugin, after UltiTools handles it at `NORMAL`. Check that login is still pending and `event.isTimeout()` is `false`. On timeout, provide another way to open the form because a late confirmation does not fire the event again.

The latest request replaces the previous one even while waiting. UltiTools shows the latest dialog as soon as the wait ends, even if the pack is still downloading. The answer timeout starts when the dialog appears.

Changing worlds, dying, respawning, opening a container or reloading panel settings interrupts a waiting dialog. Opening a container also ends the wait for subsequent dialogs. A request while the player is dead is refused immediately (`OPEN_REFUSED`).

## How a session ends

`UiSession.result()` completes exactly once with a `UiResult<R>`: `UiResult.Completed` with the answer, or `UiResult.Closed` with a `CloseReason`. The outcome is chosen by the first of these events; from then on `isOpen()` returns `false` and later events are ignored.

Since 7.16.0, plain dialogs, panels and redraws share the same text limit. If any single string exceeds 65,535 bytes in modified UTF-8, the framework logs a warning and does not send the dialog. Split long text into separate strings. A standalone dialog closes with `UNSUPPORTED`. A failed `UiPage` redraw closes with `INTERRUPTED`. Shorten labels and initial values as well.

| Result | When |
| --- | --- |
| `Completed(value)` | The player answered |
| `Closed(PLAYER)` | The player cancels a form or choice, closes a chest inventory, or uses Leave or Escape on a No-first standalone confirmation or any page confirmation. An invalid answer also returns this result and logs a warning with the owner. |
| `Closed(INTERRUPTED)` | The game or another plugin ended the screen rather than the player, or the framework could not open it. See [When each reason appears](#close-reasons) (as of v7.0.0) |
| `Closed(DISCONNECTED)` | The player left the server, or was already offline when `show` was called |
| `Closed(REPLACED)` | Another intent was shown to the same player; a player has at most one open session, apart from a grid waiting behind [its own question](#ask-from-grid) |
| `Closed(TIMED_OUT)` | The timeout elapsed |
| `Closed(CLOSED_BY_CODE)` | Code called `session.close()` |
| `Closed(OWNER_UNLOADED)` | The module was unloaded or, as of v7.2.0, the external plugin disconnected |
| `Closed(UNSUPPORTED)` | No backend can show the intent to this player, or opening it failed |

When no backend supports an intent, nothing opens and the player's previous session stays open. More `CloseReason` constants may be added in a 7.x minor release.

`session.close()` may be called from any thread and more than once. The screen closes and the result completes later, never inside the call, so it is safe from a grid action or an event handler.

### When each reason appears {#close-reasons}

As of v7.0.0, `INTERRUPTED` covers the cases where the screen ended without the player choosing to close it. The table lists what produces each reason on each backend:

| Reason | Dialog | Chest screen |
| --- | --- | --- |
| `PLAYER` | The player canceled, used Leave or Escape to close without answering, or submitted an invalid answer | The player closed the inventory |
| `DISCONNECTED` | The player left the server | The player left the server. A close the game reports as "cannot use" followed by a quit in the same tick also counts |
| `INTERRUPTED` | The player died, changed worlds, or another inventory opened for the player (the open event was not cancelled). This also covers [interruptions while waiting for a pack reply](#pack-reply) | The game or another plugin closed the inventory: death, another inventory opened, a plugin call. Also when the framework could not open the screen, or reopen it after a title change or a [question](#ask-from-grid), and when the player changed worlds during a question |
| `REPLACED` | The framework showed the player's next screen | The same |
| `CLOSED_BY_CODE` | Code called `session.close()` | The same |
| `OWNER_UNLOADED` | The module was unloaded or, as of v7.2.0, the external plugin disconnected | The same |
| `TIMED_OUT` | The timeout elapsed | The same, if you set a timeout |

On Paper 26.3 build 258, teleporting does not by itself close a chest screen. Paper does not emit the `TELEPORT` close reason, which was deprecated in Paper 1.21.10.

A chest screen also ends at once with `INTERRUPTED` when its first open, its reopen after a title change, or its return after a [question](#ask-from-grid) is refused, for example because another plugin cancelled the open event. The storage commit still runs as usual (see below).

As of v7.3.0, `show(...)` ends with `DISCONNECTED` for either backend if the viewer is already offline at the call or is offline when the scheduled first-open task runs. The quit listener runs at `MONITOR` priority and ends all of the player's sessions, including ones that have not opened. The first-open task can only find the viewer offline if `show` is called after that quit handler runs or races it on another thread. As of v7.10.0, sessions that show a container with `returnDuringQuit(true)` already end at `LOWEST` priority; see [Return items while the player is quitting](#return-items-while-the-player-is-quitting).

As of v7.7.0, the dialog backend also checks the viewer immediately before preparing the inventory for display. An offline viewer closes the dialog session with `DISCONNECTED`; a dead viewer closes it with `INTERRUPTED`. Neither case prepares the inventory or presents the dialog.

When another inventory opens and interrupts a dialog, the new inventory stays open.

### Interruption causes {#close-cause}

As of v7.10.0, the session tells the cases behind `INTERRUPTED` apart, for dialogs and chest screens:

- `session.wasShown()` is `true` once the server has opened the screen for the player. It stays `false` if the open was refused or the session ended first. It does not prove that the client drew the screen.
- `session.closeCause()` returns an `Optional<CloseCause>`. It is empty while the session is open, after an answer, and for every reason other than `INTERRUPTED`.

| `CloseCause` | What happened |
| --- | --- |
| `DEATH` | The player died |
| `WORLD_CHANGE` | The player changed worlds. This ends a dialog, and a grid whose [question](#ask-from-grid) is on screen |
| `OTHER_SCREEN` | The game or another plugin opened another inventory |
| `PLUGIN` | A plugin called `Player#closeInventory()`, including your own |
| `OPEN_REFUSED` | The screen was refused, or a chest could not reopen to show a new title or to come back after a [question](#ask-from-grid): the player was dead, another plugin cancelled the chest's open event, or opening the chest inventory threw. Other failures to open end with `UNSUPPORTED` and have no cause |
| `OTHER` | A panel settings reload while the dialog waits for a pack reply, or any other cause not listed above |

```java
GridSession session = ui.show(player, menu);
session.result().thenAccept(result -> {
    if (!session.wasShown()) {
        cancelTrade();
    } else if (session.closeCause().filter(CloseCause.DEATH::equals).isPresent()) {
        returnItemsAfterDeath();
    }
});
```

On Paper 26.3 build 258, a chest screen closes after every `PlayerDeathEvent` listener has run. If one of those listeners closes the inventory itself, the cause is `PLUGIN`. `CloseReason` has no new constants, so an existing `case INTERRUPTED` still covers all of these. More `CloseCause` constants may be added in a 7.x minor release; keep a default branch.

### Interrupted dialogs {#interrupted-dialogs}

A shown dialog ends with `Closed(INTERRUPTED)` when its player dies, changes worlds, or another inventory opens for the player. A cancelled death event or inventory-open event does not interrupt it. As of v7.15.2, an interruption while [waiting for a pack reply](#pack-reply) also ends the dialog with `Closed(INTERRUPTED)`. Reloading panel settings during this wait gives `CloseCause.OTHER`. The result is delivered like every other result, in a task of the viewer's entity context.

Paper sends no signal for other ways a dialog can be displaced, for example another plugin showing its own dialog. The framework cannot tell, so such a session stays open until its timeout. The timeout dismisses whichever dialog is then visible, including the other plugin's dialog. Give a dialog that can sit on screen for a long time a suitable explicit timeout with `ShowOptions` instead of relying on the 10-minute default.

### The close reason does not change storage {#close-reason-and-storage}

For a screen bound to a storage container, the reason only describes how the screen ended. A container with unsaved changes is committed the same way whether the session ended with `PLAYER`, `INTERRUPTED`, `DISCONNECTED` or any other reason, and an unchanged container writes nothing. The reason adds no tick before the commit.

## Dialog buttons

Use the buttons to close a standalone `Notice`, nonempty `Choice` or `Form` without validation rules shown with `ui.show`. These dialogs ignore Escape. As of v7.15.0, standalone forms with validation rules and `UiPage` sessions support Escape. On a component page, Escape closes the session and returns a single close result (`CloseReason.PLAYER`).

| Intent | Buttons | Default label key |
| --- | --- | --- |
| `Notice` | One acknowledge button | `ultitools:ui.ok` |
| `Confirm` and `Confirm.Mapped` | Yes and No, plus Leave when No comes first or inside a `UiPage` | `ultitools:ui.yes`, `ultitools:ui.no`, `ultitools:ui.leave` |
| `Form` | Submit and Cancel | `ultitools:ui.submit`, `ultitools:ui.cancel` |
| `Choice` | One button per option and Cancel. An empty standalone choice defaults to OK alone | `ultitools:ui.cancel`, `ultitools:ui.ok` |

The framework catalogue renders these keys as OK, Yes, No, Submit and Cancel in English and 确定, 是, 否, 提交, 取消 in Chinese. A module can replace the label per intent with `Notice.Builder.button(Text)`, `Confirm.Builder.yes(Text)` and `no(Text)`, and `Form.Builder.submit(Text)`. As of v7.15.0, `Choice.Builder.cancel(Text)` sets the cancel label.

A `Choice` shows each option's tooltip on its button. Inside a form, the options of a `ChoiceInput` are not shown with tooltips, because Paper's option entries have no tooltip field.

### What the client shows {#client-display}

- The native client draws a safety-warning icon next to a dialog's title. It is not a button the framework adds. Do not count it among the action buttons listed above.
- A slider shows its label and the current value, not the two ends of its range. To let players know the range, put it in the label or the body text.

## Timeouts

Notice, Confirm, Form and Choice time out after 10 minutes by default; a grid has no timeout. A timeout is also what ends a dialog that the game displaced in a way the server cannot see (see [Interrupted dialogs](#interrupted-dialogs)). Pass `ShowOptions` to change it:

```java
ui.show(player, form, ShowOptions.builder().timeout(Duration.ofMinutes(2)).build());
```

`timeout(Duration)` accepts a positive duration of at most 12 hours. `noTimeout()` is honoured only for a grid; other intents keep their default.

Dialog button callbacks expire after 12 hours of wall-clock time. Session timeouts count server ticks, so under sustained lag the callbacks can expire while the session is still open.

## Threads

| What | Thread |
| --- | --- |
| `result()` completes | In a task of the viewer's entity context, or of the global context if the viewer has quit |
| `result()` at owner unload or disconnect | On the server thread before unload or disconnect returns |
| `GridAction` | In a later task of the viewer's entity context, never inside the inventory event |
| `SlotContainer` methods | The server thread only, except `owner()`, `size()` and `kind()` |

A non-async dependent attached before the result completes runs on the completing thread. A non-async dependent attached after completion runs at once on the attaching thread, which may be an async thread. To touch the player whatever thread attaches the dependent, use an async variant with your [scheduler](/guide/advanced/scheduled-tasks#scheduler-api):

```java
session.result().thenAcceptAsync(result -> handle(player, result), scheduler.entity(player));
```

If the player has quit by then, that executor rejects the task and the dependent stage completes exceptionally with `RejectedExecutionException`. Use `scheduler.global()` for work that must run even then.

## Chest screens

A `Grid` is a snapshot of a chest screen: 1 to 6 rows of 9 columns (`Grid.COLUMNS`), addressed by zero-based `GridSlot(row, column)`. Each slot is empty, an icon, or a binding to a container index.

### Icons and clicks

An icon is a `GridItem`: an `ItemSpec` and an optional `GridAction`. The player can never take an icon.

Supply a `joinArena` callback that takes the player who clicked the icon. After the callback returns, the click action closes the session.

```java
package com.example.mymodule.ui;

import com.ultikits.ultitools.item.ItemSpec;
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.Grid;
import com.ultikits.ultitools.ui.GridSession;
import com.ultikits.ultitools.ui.UiService;
import java.util.function.Consumer;
import net.kyori.adventure.key.Key;
import org.bukkit.entity.Player;

public final class ArenaMenuExample {
    public static GridSession show(UiService ui, Player player, Consumer<Player> joinArena) {
        ItemSpec icon = ItemSpec.builder(Key.key("minecraft:diamond_sword"))
                .name(Text.plain("Join arena"))
                .build();
        Grid menu = Grid.builder(Text.plain("Arena"), 1)
                .set(0, 4, icon, click -> {
                    joinArena.accept(click.viewer());
                    click.session().close();
                })
                .build();
        return ui.show(player, menu);
    }
}
```

A `GridClick` carries `viewer()`, `slot()`, `kind()` (a `ClickKind`) and `session()`. The action runs only if the session is still open when its task runs. It may call `update`, `close()` or show another intent. An exception from the action is logged with the owner and swallowed.

As of v7.13.0, a [`Refusal`](./exception-handling#refusals) is treated differently: the viewer reads its text in chat in their own language, the screen stays open and no error is logged. This covers icon actions only. In a callback on `result()`, which receives the answer to a `Confirm` or `Form` or the end of a screen, and in the callbacks of a `SlotContainer` that store or take items, catch the refusal and send `getText()` yourself.

The chest backend never dispatches a double-click event on an icon. By default, it also ignores a left click less than 250 ms after the last accepted left click on the same slot. A repaint does not reset this timer.

As of v7.4.0, set an icon to `GridItem.of(icon, action).repeatable()` for inputs such as keypad digits or quantity buttons. This bypasses the 250 ms check for that icon only. Pass the resulting item to `Grid.Builder.set(GridSlot, GridItem)`. In a declarative GUI, use `repeatable()` on the `ItemDisplay` or `TextButton` builder. One vanilla double click can now invoke the action twice if the client sends two ordinary left clicks. The `DOUBLE_CLICK` event itself is still cancelled and does not invoke the action.

As of v7.5.0, both widget builders support `repeatable(boolean)`. Pass `false` to restore the default throttle on a reused builder. `GridItem.toString()` includes the repeatability flag.

As of v7.10.0, `click.arrivedAtNanos()` gives the time the server handled the click, on the `System.nanoTime()` clock. The action runs in a later task, so use this value to measure the time between two clicks. Clicks that waited while the server lagged are handled together, so their times can be closer than the player's clicks were.

The 250 ms check starts again on every screen. As of v7.10.0, share a `ClickThrottle` between screens to stop the second of two quick clicks from acting on the next screen:

```java
private final ClickThrottle clicks = ClickThrottle.of(Duration.ofMillis(300));

private void buy(GridClick click) {
    if (!clicks.tryAcquire(click)) {
        return;
    }
    // Charge the player and hand out the item.
}
```

`tryAcquire` accepts one click per player in each window, counted from the last accepted click. Call it once at the start of every action that shares the limit, including the action that opens the next screen. The throttle only sees clicks that pass the 250 ms check. Keep it in a field of your module or plugin, not in a static field.

As of v7.3.0, while the displayed grid has a storage container bound, the chest backend cancels drops from bound slots and drops of the cursor stack outside the window. Dropping from the player's inventory slots still works. A grid with only template bindings or no bindings still allows outside cursor drops. Closing a grid follows the [normal cursor cleanup](#cursor-on-close) instead.

As of v7.12.2, the chest backend also cancels a click outside the window with an empty cursor, in every grid. Players notice no difference. An `InventoryClickEvent` listener registered with `ignoreCancelled = true` no longer receives it; leave that setting out if your listener needs the click. This applies to the screens of modules and connected external plugins, not to inventories opened with `Bukkit.createInventory`.

Icons are rendered for each viewer through the [item renderer](/guide/essentials/items#rendering), so names and lore appear in the viewer's language; the title is rendered for the viewer as well.

### Redrawing

`session.update(next)` replaces the snapshot. `current()` returns `next` as soon as the call returns; the backend is told in a later task of the viewer's entity context, and several updates made before that task may reach it as one. The row count cannot change (`IllegalArgumentException`). The title may change: the backend then reopens the inventory, which does not end the session, and it does not reopen while the player holds an item on the cursor.

As of v7.8.0, the chest backend reuses a slot’s rendered icon while its `ItemSpec`, resolved locale, fallback language and message catalogues stay the same. You can replace the click action without rendering the icon again. Each update still checks the actual inventory and restores any display copy another plugin changed. Use immutable message arguments and component values. For example, pass `counter.get()` to `Arg.number` so the icon changes when the count does.

As of v7.13.1, a chest screen is drawn once more right after it opens, also when it opens again under a new title. When something other than the framework changed a slot of an open screen, the framework restores that slot before the next redraw and when the screen closes. It logs one warning that names the module or plugin the screen belongs to, the player and the number of slots, at most once in ten minutes for each module or plugin. In earlier versions the slot was overwritten at some later redraw, and nothing was logged.

- Module authors and external plugin developers: do not write to the inventory of a framework screen directly. Such a change does not survive the next redraw and logs this warning. Use `GridSession.update` or the bound `SlotContainer`.
- Server owners: if you see this warning, look for a plugin that sorts or moves items in open inventories, and make it skip the screens of the module or plugin that the warning names.
- Screens that a plugin opens with `Bukkit.createInventory` are not affected.

A click is applied to the snapshot the backend had when the click was reported. A click made on an older picture that arrives after a redraw runs the action of the redrawn slot, so keep each action safe for whatever the slot shows now. Slots bound to a container are redrawn automatically when the container changes.

### Paged lists {#paged-lists}

As of v7.10.0, `PagedGrid` spreads a list over several pages of one chest screen. Modules and connected external plugins can both use it. Module authors must declare `api-version` of at least `71000`, not `710`. Connected external plugins need UltiTools 7.10.0 or later installed on the server.

Give `PagedGrid` a frame, which is a `Grid` with the title, the row count and everything that is the same on every page, and the list to show:

```java
package com.example.mymodule.ui;

import com.ultikits.ultitools.item.ItemSpec;
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.Grid;
import com.ultikits.ultitools.ui.GridItem;
import com.ultikits.ultitools.ui.GridSlot;
import com.ultikits.ultitools.ui.PagedGrid;
import com.ultikits.ultitools.ui.UiService;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.Player;

public final class WarpListExample {
    public static void show(UiService ui, Player player, List<String> warps) {
        ui.show(player, menu(warps).page(1));
    }

    static PagedGrid<String> menu(List<String> warps) {
        Grid frame = Grid.builder(Text.plain("Warps"), 6)
                .set(0, 4, icon(Material.COMPASS, "Pick a warp"), null)
                .build();
        return PagedGrid.builder(frame, warps)
                .area(1, 1, 4, 7)
                .item(warp -> GridItem.of(icon(Material.ENDER_PEARL, warp),
                        click -> click.viewer().performCommand("warp " + warp)))
                .previous(GridSlot.of(5, 0), icon(Material.ARROW, "Previous page"))
                .next(GridSlot.of(5, 8), icon(Material.ARROW, "Next page"))
                .indicator(GridSlot.of(5, 4),
                        (page, pages) -> icon(Material.PAPER, page + " / " + pages))
                .build();
    }

    private static ItemSpec icon(Material material, String name) {
        return ItemSpec.builder(material).name(Text.plain(name)).build();
    }
}
```

`area(row, column, rows, columns)` is the rectangle that entries fill, row by row. `area` and `item` are required; the buttons and the indicator are optional. `page(n)` returns an ordinary `Grid`, so showing, updating and closing it work as described on this page.

Pages are numbered from 1, and a number outside the list is moved to the first or last page. An empty list has one page. A slot that a page does not need keeps what the frame has there: area slots after the last entry, the previous button on the first page and the next button on the last page. The area, the buttons and the indicator must not share slots or cover a slot that the frame binds to a container; `build()` then throws `IllegalArgumentException`.

The list is copied. When the data changes, build a new `PagedGrid` and use `pageOf` to keep the viewer on the same page. Read the current page, draw the new one and update in one task of the viewer's entity context:

```java
scheduler.entity(player).run(() ->
        session.update(menu(newWarps).page(PagedGrid.pageOf(session.current()))));
```

The buttons run in that context too, so a page turn cannot fall between these steps. If you refresh from another thread, such as the callback of an asynchronous load, a page turn at the same moment can bring the old list back or return the viewer to the previous page. A click action already runs in the right context and can call `session.update` directly.

The buttons turn from the page the session currently shows, so with this refresh a click made just before it pages through the new list. They skip the 250 ms check, so quick clicks turn one page each. The `item` and `indicator` functions run each time a page is drawn; prepare slow data before you build the list. As with any redraw, a click on the old page can run the action of the entry that is now in that slot, so show a `Confirm` before an entry does something that cannot be undone.

### Cursor before opening and on close {#cursor-on-close}

As of v7.0.0, before it shows a chest screen or a dialog, the framework checks the menu the player has open. If it is the player's own backpack (survival or creative) and the cursor or the 2x2 crafting grid holds items, the framework closes that menu the way vanilla does: the items go back into the backpack, and what does not fit drops at the player's feet. Those items are not carried into the new screen. An empty backpack gets no extra close, and a container the player already has open is left to Paper's normal opening rules.

Players can pick up items from their own inventory in any chest grid, even one with no bindings. When the grid closes with an item on the cursor, vanilla returns it to the player's inventory and drops any overflow at their feet. The items in the chest inventory are display copies, never real items.

### Recognizing your own screens {#own-screens}

As of v7.10.0, `ui.owns(inventory)` tells whether an inventory is a chest screen shown by your own service. The answer is already right during `InventoryOpenEvent`, so a login or freeze feature can block every other screen:

```java
@EventHandler
public void onOpen(InventoryOpenEvent event) {
    if (isFrozen(event.getPlayer()) && !ui.owns(event.getInventory())) {
        event.setCancelled(true);
    }
}
```

It returns `false` for the screens of other modules and plugins. Do not compare the class or the class name of the inventory's holder instead: the class is internal, and its name changed in v7.12.2. Dialogs have no inventory and do not fire this event.

### Bound containers and storage

Real items live in a `SlotContainer`, created with `ui.container(ContainerSpec)` on the server thread. A grid binds slots to container indexes with `bind(slot, container, index, mode)` or `bindRange(...)`. `BindingMode.EDITABLE` lets the player move items in and out, subject to the container's `TransferPolicy` and state; `BindingMode.VIEW` refuses every gesture. A container outlives its screens and can be shown by several screens at once.

As of v7.6.0, every bound-slot transfer checks that the player still has the same `InventoryView` object open (`isSameView`), regardless of the gesture. A server fork that returns a new view object on each `getOpenInventory()` call rejects all bound-slot transfers.

| Spec | Use |
| --- | --- |
| `ContainerSpec.storage(size)` | Real items. Requires a `Disposition` and an `UndeliveredHandler` |
| `ContainerSpec.template(size)` | Copies for editing definitions, such as a kit; no disposition, store or handler |

A storage container ends with its disposition: `COMMIT` writes the contents through a `ContainerStore` (required for `COMMIT`), and `RETURN_TO_CONTRIBUTORS` gives items back to the players who put them in. By default a container ends when no screen shows it any more (`endWhenUnviewed(true)`). As of v7.10.0, a grid waiting behind a question [asked from it](#ask-from-grid) still shows its containers.

As of v7.10.1, a refused commit and `RETURN_TO_CONTRIBUTORS` give each player at most what they put in minus what they took out. Similar items count together, in any order, so moving stored items within the container returns nothing. If one player takes stored items out and another puts similar ones in, those replace the stored items and are not given back. `ContainerChanges#putInBy()` holds these net amounts, which can add up to less than `putIn()`. A refused commit does not take back items that a player took out and kept.

```java
SlotContainer bag = ui.container(ContainerSpec.storage(27)
        .baseline(loadBag(player.getUniqueId()))
        .disposition(Disposition.COMMIT)
        .store(snapshot -> saveBag(player.getUniqueId(), snapshot)) // returns CompletionStage<StoreAnswer>
        .undelivered(owed.handler("bag"))
        .build());

ui.show(player, Grid.builder(Text.of(messages.key("bag.title")), 3)
        .bindRange(0, 0, 27, bag, 0, BindingMode.EDITABLE)
        .build());
```

As of v7.10.0, `owed` in this example is an injected [`OwedItems`](../essentials/items#owed-items). It stores the items that could not be returned and hands them to the player later. You can also write the handler yourself as `(playerId, items) -> …`.

The store answers `StoreAnswer.written()`, `refused(current)` or `unknown(cause)`. An answer later than the spec's commit timeout (default 30 seconds, at most 10 minutes) counts as unknown; the container then becomes `FAILED`, refunds nothing and the store is responsible for the items. `ui.deliver(player, items)` gives items to a player's inventory and drops the rest at their feet. As of v7.10.1, no other player can pick up what it drops. Hoppers and mobs that collect items still can, and the items despawn as usual. The full rules are in the Javadoc of `SlotContainer`, `ContainerSpec` and `ContainerStore`.

As of v7.10.0, `ui.canDeliver(player, items)` tells beforehand whether `deliver` would put everything into the inventory without dropping anything. Ask right before you take payment, then deliver in the same handler:

```java
if (!ui.canDeliver(player, goods)) {
    return; // tell the player to make room; nothing was charged
}
charge(player, price);
ui.deliver(player, goods);
```

The answer counts deliveries your service has already accepted for this player but not yet made. It is not a reservation: another plugin or the player can change the inventory before the items arrive, so still handle `Delivery.dropped()` and `Delivery.undelivered()`.

As of v7.14.0, while another module or plugin [holds the player's inventory](./player-holds), `canDeliver` answers `false`, `deliver` lists every item in `Delivery.undelivered()`, and items that a container returns to that player go to its `UndeliveredHandler`. Handle this like a full inventory, or use [`OwedItems`](../essentials/items#owed-items), which waits until the player has their own inventory again.

#### Players who died or rejoined {#dead-or-rejoined-players}

The server removes a dead player's entity about one second after the death. Items that `deliver` gives before that stay in the inventory after the respawn. From then until the respawn, and during the end credits, `deliver` gives nothing and lists every item in `Delivery.undelivered()`. Deliver them again after the respawn, or use [`OwedItems`](../essentials/items#owed-items), which does that for you.

As of v7.10.1, `canDeliver` answers `false` while the entity is removed, and both methods work again after the respawn. Inside `PlayerRespawnEvent`, `canDeliver` already answers for the returning player. In earlier versions, a call to `deliver` or `show` or a container return while the entity was removed made later deliveries fail until the player rejoined.

If a delivery fails immediately before the respawn, others can still fail until the next tick, and `canDeliver` answers `false` until then. A task that a respawn listener submits with `Bukkit.getScheduler().runTask` can run too early. Submit it with `scheduler.entity(player).run`, or handle `undelivered()`.

After asynchronous work, get the player again with `Bukkit.getPlayer(uuid)`. A `Player` object from before the player left and rejoined still returns `true` from `isOnline()`. As of v7.10.1, such an object receives nothing: `deliver` reports every item as undelivered, `canDeliver` answers `false`, and `show` ends with `DISCONNECTED`. In earlier versions, `deliver` could report the items as given although they were lost.

#### Open a container by key

As of v7.10.0, module authors and connected external plugins can open a container by key. The call returns the live container for that key, or loads one if there is none, so two viewers never edit separate copies of the same items:

```java
ui.container("bag:" + ownerId + ":" + page, () -> loadPageSpec(ownerId, page)) // returns CompletionStage<ContainerSpec>
        .thenAccept(bag -> ui.show(player, bagGrid(bag)).result().thenRun(() -> {
            if (!bag.isViewed()) { bag.end(); } // the player left before the page was shown
        }));
```

- A live container is returned without calling the loader. It can be `COMMITTING` or `FAILED`, so check `state()` if that matters to you.
- While the previous container is still saving, the stage waits until that container has ended and only then calls the loader.
- If that save timed out and the store has still not answered it, the stage fails with `CommitPendingException` and the loader is not called. The key opens again once the store answers. Tell the player to try again later.
- If the store answered `unknown(cause)`, the loader is called. It must find out itself what was written.
- Callers that ask during a load share its result. If the load fails, the stage fails and the next call loads again.
- The loader runs on the server thread and can complete its stage on any thread. The framework sets no time limit on it.
- `ui.findContainer(key)` returns the live container without loading one.

Keys are private to one module or one external plugin connection. They only cover one server: servers that share a database still need a store that refuses outdated writes.

#### Return items while the player is quitting

By default, items owed to a player who quits go to the `UndeliveredHandler`. As of v7.10.0, `returnDuringQuit(true)` on a `RETURN_TO_CONTRIBUTORS` container puts them into the player's inventory inside `PlayerQuitEvent`, before the server saves the player. This works for module authors and connected external plugins.

The framework closes the player's screens on that container at `LOWEST` priority and completes their results there. A container that ends at that point returns the items at once. The option does not end a container that another player still views or that uses `endWhenUnviewed(false)`; for those, call `end()` from the session's result or from your own `PlayerQuitEvent` listener below `MONITOR` priority.

Keep the `UndeliveredHandler` working. It still receives what does not fit in the quitting player's storage slots, everything owed to a player who quits while dead, and items owed to other contributors who are offline. Nothing is dropped on the ground for the quitting player.

As of v7.3.0, if a protection plugin refuses an overflow drop, that stack is in `Delivery.undelivered()`, not `Delivery.dropped()`. For storage returns, the `UndeliveredHandler` receives these items too.

As of v7.8.0, a container gesture reads stacks as needed and writes back only the player slots and cursor it changes. Template gestures leave the player’s items untouched. Keep the inventory and cursor unchanged in transfer policies and refusal callbacks. Your edits can affect a later read or be overwritten when the gesture commits.

As of v7.7.2, each stack in an `Undelivered` callback or `Delivery` result respects the item's stack-size limit. Several stacks can represent one contributor's returned items. Sum similar stacks within that contributor's batch when you need totals. `ContainerChanges` still uses aggregate counts.

#### Optional storage gestures {#optional-storage-gestures}

As of v7.4.0, module authors and connected external plugins can enable extra chest gestures per storage container. Add `allowGestures(...)` to the `ContainerSpec.storage(...)` builder with one or more `ContainerSpec.StorageGesture` values. By default, all three gestures stay disabled. Template containers cannot enable them.

| Opt-in | Behavior |
| --- | --- |
| `COLLECT_TO_CURSOR` | Double-click an enabled editable binding, or double-click in player storage while such a binding is visible. Collects matching items from enabled editable bindings and player storage up to the cursor stack limit. |
| `OFFHAND_SWAP` | Swap the item in an enabled editable binding with the viewer's offhand item. The cursor and other player slots are not involved. |
| `CROSS_DRAG` | Drag into both editable storage bindings and player storage. Every targeted binding must enable this gesture. Left drag divides the cursor stack across targets; right drag places one item per target. Stack limits apply, and any remainder stays on the cursor. |

The framework still cancels the native event, so display copies cannot move. It asks `TransferPolicy` for each proposed transfer at a bound slot. If a policy refuses or allows less than the proposed amount, the whole gesture leaves the container, player inventory and cursor unchanged. Transfers between the cursor and player storage do not invoke a container policy.

While deciding one of these gestures, the policy can read earlier approved steps through the container's `contents()` and `changes()`. For example, an offhand swap's put-in policy sees the preceding take-out. The player's items are still unchanged. The contribution ledger and `onChange` notifications are only committed after all bound steps are allowed; a refusal restores the original contents and contribution records.

Known limitation: writes to the viewer's cursor, inventory slots, and offhand are not atomic. These are server setters called by the framework, not hooks that module authors or external plugin developers can implement. Paper's setters for these locations do not throw during normal play. If a server implementation throws from one of these setters, the framework cannot guarantee item conservation; items may be lost or duplicated.

As of v7.5.0, a policy can request `GridSession.close()` or `SlotContainer.end()`. The framework closes the session or runs the container's disposition after the current gesture commits or rolls back. Do not wait for the result inside the policy. Other container mutators, including `drain()`, remain unsupported in a policy. This also applies to `drain()` in code invoked synchronously by the policy, such as an `InventoryCloseEvent` listener.

As of v7.6.0, if an `onChange` listener drains the container after the gesture commits but before a pending `end()` runs, that stage completes with `EndOutcome.DRAINED`. The caller of `drain()` owns the drained items; the disposition does not run.

Use `GridSession.close()` to request a close from a transfer policy. Calling Bukkit's `Player.closeInventory()` there is not supported: Bukkit closes the view immediately. If Bukkit still closes or replaces the view during the policy, the framework rolls back the current gesture before cleaning up the container. It does not overwrite the cursor or items Paper returned from it.

### Asking from an open grid {#ask-from-grid}

As of v7.10.0, `GridSession.ask(question)` shows a `Form`, `Choice`, `Confirm` or `Notice` from an open grid and brings the grid back when the question ends. Module authors and external plugin developers can both use it. With `ui.show(...)` the question would end the grid with `REPLACED`, and you would have to reopen it on every way out.

```java
private void askPrice(GridClick click) {
    GridSession sale = click.session();
    TextInput price = TextInput.builder("price", Text.of(messages.key("sale.price"))).build();
    Form form = Form.builder(Text.of(messages.key("sale.price-title"))).input(price).build();
    sale.ask(form).result().thenAccept(result -> {
        if (result instanceof UiResult.Completed<FormResponse> answer) {
            sale.update(saleGrid(answer.value().get(price)));
        }
    });
}
```

`ask(question, options)` also takes `ShowOptions` for the question. The grid's own session stays open while the question is on screen: its result does not complete, a timeout you set on it keeps running, and `update(next)` works. The grid returns with the latest snapshot, after the question's result has completed. A dependent like the one above can therefore update the grid, close it or ask again before the old picture appears.

| What happens during the question | Question ends with | Grid |
| --- | --- | --- |
| The player answers | `Completed` | Comes back (see the exception below) |
| The player presses Cancel, the question times out, or code closes the question | `PLAYER`, `TIMED_OUT`, `CLOSED_BY_CODE` | Comes back |
| The same grid asks another question | `REPLACED` | Comes back after the second question |
| No backend supports the question | `UNSUPPORTED` | Stays on screen |
| The player dies, changes worlds, or another inventory opens | `INTERRUPTED` | Ends with `INTERRUPTED` |
| The grid ends: `close()`, its timeout, a quit, `ui.show(...)` or an unload | The grid's reason | Ends |

The return itself can be refused, for example because another plugin cancels the open event or the player is dead. The grid then ends with `INTERRUPTED`, even though the question may already have an answer.

**Close the grid before you open another inventory.** The returning grid covers whatever is open at that moment. If a dependent of the question's result opens an inventory without the framework, such as another plugin's menu, call `sale.close()` first.

**Give the question a short timeout.** If another plugin's dialog covers the question, the server reports nothing. The question then stays open until its own timeout, 10 minutes by default, and the real items wait in their containers for that long. Pass a shorter one, for example `sale.ask(form, ShowOptions.builder().timeout(Duration.ofMinutes(2)).build())`.

**Real items stay in their container.** The grid still counts as showing its bound containers, so `isViewed()` stays `true` and `endWhenUnviewed(true)` does not end them. Other viewers can keep editing them. If the grid ends during the question, each container is released as usual and its disposition runs once. An item on the player's cursor goes back to their inventory when the question opens, and any overflow drops at their feet.

Check balances, items and other players again when the answer arrives, because they can change while the player types.

## Unload and server stop

As of v7.0.0, `/upm uninstall <module>` queues removal for the next restart; it does not unload the running module or close its UI. See [module changes on a server](/guide/advanced/module-versioning#updating-and-uninstalling-on-a-server). When a module actually unloads, for example at server stop or after a load failure once the service was issued, the framework ends its UI before it cancels the module's `@Scheduled` tasks and before `onUnregister()` runs. On the unloading thread it runs pending deliveries, starts the write of every `COMMIT` container with changes, ends every open session with `Closed(OWNER_UNLOADED)` (or the outcome already chosen), and then waits for the store answers. `show` during or after the unload returns a session that is already `Closed(OWNER_UNLOADED)` and opens nothing.

As of v7.2.0, an external plugin's sessions end the same way on `disconnect`, including when Paper disables the plugin. They end before its scheduler retires and before its managed beans run `@PreDestroy`. An old service's `show` returns `Closed(OWNER_UNLOADED)` after disconnect and opens nothing. Call `disconnect` on the server thread.

The store wait is bounded:

| Situation | Wait |
| --- | --- |
| Unloading one module or disconnecting one external plugin during normal operation | Each write waits at most its remaining commit timeout or the remaining unload wait of about 10 seconds, whichever comes first |
| UltiTools shutdown | Modules and external connections torn down during UltiTools shutdown share one budget of about 10 seconds. Only the time spent unloading UI storage is charged, not time spent in other shutdown steps; the budget is never refilled |

Once storage waits have used up the shutdown budget, later owners get no wait at all: their writes are treated as timed out at once. Unanswered writes count as unknown and those containers end with `UNKNOWN_KEPT_BY_STORE`: no items are returned and the store is responsible for them.

::: warning Storage resources during teardown
Keep the connections and thread pools your `ContainerStore` uses open until `onUnregister()` for a module or until `disconnect` completes for an external plugin. Complete the store's stage without relying on the server thread, which is waiting during teardown.
:::

## Known limitations

- During UltiTools shutdown, the shared storage-wait budget described above can run out before a module or external connection is torn down.
- Chest inventories contain display copies. The backend cancels clicks and drags before it applies its own transfers. Another plugin must not clear that cancellation with `setCancelled(false)` or `setResult(ALLOW)`, or vanilla can move the display copies and duplicate items.
- Number-key swaps and Shift moves depend on the `InventoryAction` Paper computes from the displayed copy. While a redraw is pending the input may be ignored; wait for the redraw and retry.
- Paper gives no signal when another plugin replaces a dialog. If another plugin shows its own dialog after yours, the timeout dismissal of yours also closes that dialog.
- Do not open two screens for the same storage key at once. If a screen for a key is still open with unsaved changes and you open another for the same key, the new screen reads the old data; the framework does not merge the two copies. End the old screen, wait for its commit, then read the key and show it again. As of v7.10.0, [opening the container by key](#open-a-container-by-key) does this for you on one server.
- As of v7.10.0, if a store never completes the stage of a timed-out write, the key of that container cannot be opened again until the module unloads or the external plugin disconnects. Give each write its own time limit so that its stage always completes.
- When the framework rejects a click, the client first draws its own prediction and the server then corrects it, so the picture can flicker. This is part of the game protocol. Other viewers of the same container see a change one tick later than the player who made it.
- During an actual module unload or reload, or when an external plugin disconnects on a running server, the framework waits on the server thread for unsaved storage screens for up to about 10 seconds. That equals Paper's default `watchdog.early-warning-delay` (10000 milliseconds), so a full wait can make Paper print `The server has not responded for 10 seconds! Creating thread dump` and a thread dump. This warning does not mean the server crashed; check the store that did not answer. Paper prints no such warning while the server is stopping.

## Page actions and results {#page-results}

Since 7.16.0, `confirm.mapAnswer(yes -> yes ? Action.BUY : Action.BACK)` lets a confirmation and a choice share an action type. Closing still produces no answer. Keep the mapper free of side effects. A null return or exception interrupts the session without calling the action. Include a `default` branch in switches on `UiIntent<?>` to handle new types such as `Confirm.Mapped`.

Use `onAsyncWithContext((state, answer, context) -> ...)` to check `context.isCurrent()` from any thread. A waiting screen keeps the action current. Navigation, closing, disconnecting or unloading the owner invalidates it. A late result can still time out. Check again on the server thread before granting items or charging a player and deduplicate by transaction ID. A direct `page.on(state, answer)` call has no current session.

For a typed result use `onResult` or `onResultAsync`. Return `UiPage.continueWith(state)` to redraw or `UiPage.end(value)` to finish. After `show`, read `result()` for the outcome or `session()` for the underlying `UiSession<Ack>`. Closing preserves the reason even if a value arrives later.
