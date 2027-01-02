---
description: "Show confirmations, choices and notices to players in Minecraft dialogs with UiService, and react to the answer. For modules and external plugins."
---

# Dialogs and Menus {#ui-intents-and-sessions}

`UiService` shows a screen to a player and tells you how the player answered. You describe what to show, and the framework opens it, handles the clicks and closes it. It works the same way in modules and in [external plugins](./external-plugin-api).

## Asking before you delete {#notice-and-confirm}

Show a confirmation and delete only when the player chooses "Yes":

<<< @/../examples/src/main/java/com/ultikits/docs/ui/HomeDialogs.java#confirm

- Check `isCompleted()` first. When the player closed the screen without an answer, `value()` throws an `IllegalStateException`.
- An exception in a result callback is neither shown to the player nor logged. Catch the exceptions of anything that can fail there.
- `scheduler.entity(player)` runs the callback on the thread that owns the player, so it is safe to change the player there. See [threads](#threads).
- `yesTone(Tone.DANGER)` <Badge type="info" text="7.15+" /> marks a dangerous action and puts "No" first.

To only show some text, use a `Notice`:

<<< @/../examples/src/main/java/com/ultikits/docs/ui/HomeDialogs.java#notice

The examples contain plain English text. Put your real texts in the [message catalogue](../essentials/messages), so that players see their own language.

## Obtaining the service {#obtaining-the-service}

Inject it in a module:

```java
@Service
public class HomeScreens {
    @Autowired
    private UiService ui;
    @Autowired
    private Scheduler scheduler;
}
```

Managed beans of an external plugin do the same. In the main class you can get it directly:

```java
UiService ui = UltiToolsAPI.getBeanRegistry(this).getBean(UiService.class);
```

After the module is unloaded or the plugin is disconnected, the old service no longer opens any screen.

## Choosing a screen {#intents}

| What you want | What to use | What an answer gives you |
|---|---|---|
| Show some text | `Notice` | The player clicked the button |
| Ask yes or no | `Confirm` | `true` or `false` |
| Pick one from a list | [`Choice`](#choice) | The chosen value |
| Enter text, numbers or switches | [`Form`](./ui/forms) | The value of each input |
| Several steps, or waiting for a database | [`UiPage`](./ui/pages) <Badge type="info" text="7.15+" /> | The answer of each step |
| A menu of icons to click | [`Grid`](./ui/chest) | Nothing; the actions are on the icons |
| Put in or take out items | [`Grid` with a container](./ui/containers) | Nothing; the items are in the container |
| A full page that you arrange yourself | [`Layout`](./layout-pages) <Badge type="info" text="7.15+" /> | The chosen action |

A `Grid` is shown as a chest, and everything else as a dialog. A player has one screen at a time, and calling `ui.show` again ends the previous one. To ask a question over a chest menu, use [`ask`](./ui/chest#ask).

Later 7.x versions may add kinds of screens and close reasons. Keep a `default` branch when you `switch` over them.

## Picking from a list {#choice}

<<< @/../examples/src/main/java/com/ultikits/docs/ui/HomeDialogs.java#choice

- Each option needs a different value. Do not use objects that change.
- `columns(1)` to `columns(3)` <Badge type="info" text="7.15+" /> sets the number of columns. The default is one.
- `emptyMessage(...)` <Badge type="info" text="7.16+" /> is shown when the list is empty. Without it, `build()` throws an `IllegalArgumentException` for an empty list.
- For a tooltip, a colour or extra text on an option, use `ChoiceOption.builder(value, label)` <Badge type="info" text="7.15+" />. `detailLines()` <Badge type="info" text="7.16+" /> moves the extra text below the body and keeps the buttons short.

## Appearance {#dialog-appearance}

Every dialog can have body text with `addBody(...)`, and an icon, summary and status with `icon(...)`, `summary(...)` and `status(...)` <Badge type="info" text="7.15+" />.

::: tip Put what matters in words
Most players see the vanilla dialog, which has no icons and no colours. Say in the text when an action is dangerous.
:::

### Players with the panel {#dialog-panel}

<Badge type="info" text="7.15+" /> For players on Java Edition 26.3 (as of v7.19.0, also 26.4 and 26.4.1) who have loaded the UltiTools resource pack, the same dialogs are drawn as a panel with colours and icons. Your code stays the same, and you do not need to check who has the pack.

- The server owner can turn the panel off or change its colours. See [UI and items for server owners](../server/ui-and-items).
- Keep titles short. A title that does not fit is shown in the vanilla style, and a warning is logged.
- The text of a `Confirm` or `Notice` can have a very long hover text, up to 65,535 bytes in one piece. As of v7.17.0, neighbouring text on a line that shares the same hover, click or insertion content sends that content once. Earlier versions repeat it for every colour, and many colours with a long hover text can disconnect the player.
- As of v7.17.0, if such text with hover or click content exceeds 1 MiB on any page, the whole dialog uses the vanilla style, and the player can answer as usual. The log names your plugin and the reason. Shorten the hover text to get the panel back.
- If your plugin sends its own resource pack, use `player.addResourcePack(...)`. `setResourcePack` removes the packs the player already has.
- If your plugin serves web pages or files on the game port, send `Connection: close` in the response. Otherwise downloading the resource pack can fail.

## How a session ends {#how-a-session-ends}

`ui.show` returns a `UiSession` at once. Its `result()` completes exactly once: with `Completed` when the player answers, and otherwise with `Closed` and a reason.

You can call `session.close()` from any thread, and more than once.

### Close reasons {#close-reasons}

| Reason | When it happens |
|---|---|
| `PLAYER` | The player cancels, presses Esc or closes the chest. Also when the client submits an invalid answer |
| `INTERRUPTED` | The player dies, changes world or opens another inventory, or the screen could not be opened |
| `DISCONNECTED` | The player left, or was already offline when you called `show` |
| `REPLACED` | The framework showed this player another screen |
| `TIMED_OUT` | The time limit was reached |
| `CLOSED_BY_CODE` | You called `session.close()` |
| `OWNER_UNLOADED` | The module was unloaded or the external plugin was disconnected |
| `UNSUPPORTED` | It cannot be shown to this player, for example because a slider has very large numbers or a text is too long. [The previous screen usually stays open](#unsupported) |

A chest screen does not always close when the player changes world, and a teleport does not close it. Whatever the reason, a screen with containers saves and returns items in the same way. See [who owns the items at the end](./ui/containers#end).

### The previous screen after a failure {#unsupported}

When a slider has very large numbers, the previous screen stays open. As of v7.18.0, it also stays open when a text in the new dialog is too long or cannot be rendered. The same applies to the first view of a `UiPage`, but with such a text the page ends with `INTERRUPTED` instead of `UNSUPPORTED`.

In these cases, the previous screen has already ended, and so has a container that only it was showing:

- A form check throws an exception, because the form is already on screen by then.
- Sending the finished dialog fails.
- The player still had to answer a resource pack prompt. The previous screen ends, the dialog waits for the answer, and only then turns out to be unusable.

To keep a chest screen, ask with [`ask`](./ui/chest#ask). It stays in all of these cases.

### What interrupted it {#close-cause}

<Badge type="info" text="7.10+" /> When the result is `INTERRUPTED`, `session.closeCause()` says why. In all other cases it is empty:

| `CloseCause` | Meaning |
|---|---|
| `DEATH` | The player died |
| `WORLD_CHANGE` | The player changed world |
| `OTHER_SCREEN` | Another inventory was opened |
| `PLUGIN` | A plugin called `closeInventory()`, which can be your own code |
| `OPEN_REFUSED` | It could not be opened, for example because the player was dead or another plugin cancelled the open event |
| `OTHER` | Anything else |

`session.wasShown()` tells you whether the screen was opened. Even `true` does not prove that the player saw it.

### Dialogs of other plugins {#interrupted-dialogs}

When another plugin shows its own dialog directly, the server does not tell the framework. Your session stays open until it times out, and the timeout then closes whatever dialog is on screen. Set a suitable time limit for dialogs that stay open for long.

## Buttons and Esc {#dialog-buttons}

| Dialog | Buttons | Esc when shown on its own |
|---|---|---|
| `Notice` | OK | Does nothing |
| `Choice` | Each option, and Cancel | Does nothing. `PLAYER` when the list is empty |
| `Form` without checks | Submit, Cancel | Does nothing |
| `Form` with checks | Submit, Cancel | `PLAYER` |
| `Confirm`, "Yes" first | Yes, No | `Completed(false)`, the same as clicking "No" |
| `Confirm`, "No" first | No, Yes, Leave | `PLAYER`, the same as clicking "Leave" |

- In a `UiPage`, Esc always means `PLAYER`, and `Confirm` and `Notice` both get a "Leave" button.
- `cancelFirst()` puts "No" first, and `cancelFirst(false)` puts "Yes" first <Badge type="info" text="7.16+" />.
- You can change the button texts with `button`, `yes`, `no`, `submit` and `cancel`.

## Timeouts {#timeouts}

Every screen except a `Grid` times out after 10 minutes by default, and what the player has typed is lost. To change the limit:

```java
ui.show(player, form, ShowOptions.builder().timeout(Duration.ofMinutes(30)).build());
```

The limit must be more than 0 and at most 12 hours. `noTimeout()` works only for a `Grid`. You cannot change the limit of a `UiPage`, which is 10 minutes for each page.

## Threads {#threads}

You can call `show` and `close` from any thread. Call these only on the server thread: `container`, `findContainer`, `canDeliver`, `owns`, and the methods of a container.

A result callback may run on another thread, depending on when you add it. When the callback changes the player, use `thenAcceptAsync(..., scheduler.entity(player))`.

::: warning The callback does not run after the player leaves
Once the player is gone, `scheduler.entity(player)` rejects the task and the callback is skipped. For work that must be done, such as a refund, use `scheduler.global()`.
:::

## Opening a form on join {#pack-reply}

Open a login or registration form only after the client has loaded the world. Otherwise the loading screen or the resource pack prompt can cover it. Listen to Paper's `PlayerClientLoadedWorldEvent`:

```java
@EventHandler(priority = EventPriority.HIGH)
public void onLoaded(PlayerClientLoadedWorldEvent event) {
    if (!event.isTimeout() && needsLogin(event.getPlayer())) {
        showLogin(event.getPlayer());
    }
}
```

- `HIGH` makes it run after UltiTools has sent its resource pack prompt. The framework waits for the player's reply, up to 200 ticks, and then shows your form.
- When `isTimeout()` is `true`, the client never reported that it finished loading, and the event does not fire again. Give these players another way in, such as a login command.
- If the player dies, changes world or opens an inventory while waiting, the form ends with `INTERRUPTED`.

## Confirming in chat {#chat-confirmation}

If you do not want a dialog, you can send a message that can be clicked. This is a feature of Adventure and does not use `UiService`:

```java
ClickCallback.Options once = ClickCallback.Options.builder().uses(1).build();
Component yes = Component.text("[Confirm]", NamedTextColor.GREEN)
        .clickEvent(ClickEvent.callback(audience -> {
            if (audience instanceof Player clicker && clicker.getUniqueId().equals(target)) {
                onConfirm.run();
            }
        }, once));
player.sendMessage(Component.text("Delete this home? ").append(yes));
```

- If you add a "Cancel" button, the two buttons do not know about each other. A player can click both, and both actions run unless you prevent it.
- After the module is unloaded or the plugin is disconnected, old buttons still work until Paper lets them expire, by default after about 12 hours.

To confirm a command, [`@CmdConfirm`](../essentials/command/guards#confirmation) is simpler.

## Troubleshooting {#troubleshooting}

| Symptom | Cause |
|---|---|
| The result is `UNSUPPORTED` | A text is longer than 65,535 bytes, a slider has very large numbers, or a form check threw an exception. See the log |
| The chest menu is gone after a confirmation | It was opened with `ui.show`. Use [`ask`](./ui/chest#ask) |
| `RejectedExecutionException` | The player has left. See [threads](#threads) |
| The buttons of a very old dialog do nothing | Dialog buttons stop working after 12 hours |
| There is an exclamation mark next to the title | The vanilla client draws it. It is not a button |

The test kit can click and fill in dialogs in a test. See [testing](./testing).

## What each page covers {#pages}

| Page | Question it answers |
|---|---|
| [Forms](./ui/forms) | How to let players enter values and check them |
| [A series of pages](./ui/pages) | How to build a process with steps, and how to wait for a database |
| [Chest screens](./ui/chest) | How to build icon menus and paged lists, and ask a question from a menu |
| [Storing real items](./ui/containers) | How to build backpacks and trades, and who gets the items afterwards |
| [Declarative GUI](./declarative-gui) | How to build chest screens from reusable parts |
| [Component pages](./layout-pages) | How to arrange a full page yourself |

## Version marks {#version-marks}

A mark such as `7.10+` tells you the first version that has the feature. Everything without a mark works from 7.0. When you use a marked feature, set the `api-version` of your module to that version, for example `71600` for 7.16.0. For an external plugin, state the UltiTools version you need in your own documentation.

Screen features marked 7.15 and 7.16 are still experimental, and later 7.x versions may change them.

## Where old links lead {#moved}

When you follow an old link, the page moves you to the new place by itself. If it does not, use this table:

| Old section | Where it is now |
|---|---|
| Form | [Forms](./ui/forms){#form .moved-anchor} |
| Long text | [Long text](./ui/forms#long-text){#long-text .moved-anchor} |
| Slider values and precision | [Sliders](./ui/forms#slider){#slider-values-and-precision .moved-anchor} |
| Dialog content and page sequences | [A series of pages](./ui/pages){#dialog-pages .moved-anchor} |
| Page transitions | [Next, back and finish](./ui/pages#steps){#page-transitions .moved-anchor} |
| Form validation and asynchronous actions | [Waiting for a database](./ui/pages#async){#form-validation .moved-anchor} |
| Page actions and results | [Returning a result](./ui/pages#result){#page-results .moved-anchor} |
| Close reasons do not change storage | [Who owns the items at the end](./ui/containers#end){#close-reason-and-storage .moved-anchor} |
| Client display | [Sliders](./ui/forms#slider){#client-display .moved-anchor} |
| Chest screens | [Chest screens](./ui/chest){#chest-screens .moved-anchor} |
| Icons and clicks | [Opening a menu](./ui/chest#menu){#icons-and-clicks .moved-anchor} |
| Redrawing | [Updating the screen](./ui/chest#update){#redrawing .moved-anchor} |
| Paged lists | [Paged lists](./ui/chest#paged){#paged-lists .moved-anchor} |
| The cursor before opening and on close | [Items on the cursor](./ui/chest#cursor){#cursor-on-close .moved-anchor} |
| Recognising your own screens | [Recognising your own screens](./ui/chest#own-screens){#own-screens .moved-anchor} |
| Asking from an open grid | [Asking before acting](./ui/chest#ask){#ask-from-grid .moved-anchor} |
| Bound containers and storage | [Storing real items](./ui/containers){#bound-containers-and-storage .moved-anchor} |
| Dead or rejoined players | [Delivering items](./ui/containers#deliver){#dead-or-rejoined-players .moved-anchor} |
| Opening a container by key | [Opening a container by key](./ui/containers#by-key){#open-a-container-by-key .moved-anchor} |
| Returning items while the player is quitting | [Return on close](./ui/containers#return){#return-items-while-the-player-is-quitting .moved-anchor} |
| Optional storage gestures | [More gestures](./ui/containers#gestures){#optional-storage-gestures .moved-anchor} |
| Unload and server stop | [Unload and server stop](./ui/containers#unload){#unload-and-server-stop .moved-anchor} |
| Known limitations | [Container troubleshooting](./ui/containers#troubleshooting){#known-limitations .moved-anchor} |
