# A Series of Pages

<Badge type="info" text="7.15+" /> `UiPage` shows several dialogs one after another in the same window. Use it for a process with several steps, or for a form that waits for a database after the submit. It works the same way in modules and in [external plugins](../external-plugin-api).

## Next, back and finish {#steps}

<<< @/../examples/src/main/java/com/ultikits/docs/ui/OrderPages.java#steps

- `of(1)` is the first state. A state can be any object that does not change, such as a number or a `record`.
- `view(...)` builds the page for a state. It can return a `Choice`, `Confirm`, `Notice`, `Form` or [`Layout`](../layout-pages). The answer type must be the same on every page.
- `on(...)` handles the answer. `UiPage.next(state)` shows the next page, and `UiPage.end()` finishes.

`view` and `on` run on the server thread, so do not wait in them.

## Waiting for a database {#async}

When the action has to wait, use `onAsync` and return a `CompletionStage`. If saving fails, this form is shown again with what was entered:

<<< @/../examples/src/main/java/com/ultikits/docs/ui/OrderPages.java#async

The input objects are part of the state, so the values are always read with the inputs of the current page.

`save` returns `false` only if the order was certainly not saved, and only then is the form shown again. If you cannot tell, let the stage fail. The window closes and the player sees an error message. Showing the form again in that case could store the order twice.

While waiting, the player sees:

| Time | What the player sees |
|---|---|
| After about 1 second | A "Processing" page that can be left |
| After about 10 seconds | The window closes, and a chat message says to check later. The session ends with `Closed(TIMED_OUT)` |

::: danger Closing the window does not cancel your work
After a timeout, or when the player leaves, the database work still finishes and its return value is dropped. The player may open the page and submit again, so use an order number to charge only once.
:::

### Checking again before giving items {#is-current}

To give items after the wait, use `onAsyncWithContext` <Badge type="info" text="7.16+" />. It adds a `context`:

```java
.onAsyncWithContext((state, answer, context) ->
        orders.find(answer).thenApplyAsync(order -> {
            if (context.isCurrent()) {
                chargeAndDeliverOnce(player, order);
            }
            return UiPage.<Integer>end();
        }, scheduler.entity(player)))
```

When `isCurrent()` is `false`, the player has left this page. It is true only for the moment you ask, so it does not replace the order number.

## Returning a result {#result}

<Badge type="info" text="7.16+" /> When the whole process should give you one value, use `onResult` or `onResultAsync`:

```java
UiPage.ResultSession<String> session = UiPage.of(1)
        .view(this::colorPage)
        .onResult((page, color) -> color.equals("more")
                ? UiPage.<Integer, String>continueWith(page + 1)
                : UiPage.<Integer, String>end(color))
        .show(ui, player);
session.result().thenAccept(result -> {
    if (result.isCompleted()) {
        setColor(result.value());
    }
});
```

`session.session()` is the normal session. Use it to close the window.

### One answer type for different pages {#map-answer}

A `Confirm` answers with a `Boolean`. To share one action type with the other pages, use `mapAnswer` <Badge type="info" text="7.16+" />:

```java
Confirm.builder(Text.plain("Buy it?")).build()
        .mapAnswer(yes -> yes ? Action.BUY : Action.BACK)
```

If it returns `null` or throws an exception, the session ends with `INTERRUPTED`.

## Leaving, timeouts and errors {#leaving}

- Players can press Esc or click "Leave" at any time, also while waiting. The result is `Closed(PLAYER)`. Pressing Esc on a `Confirm` here does not mean "No".
- Each page times out after 10 minutes. This cannot be changed.
- Clicks in the first 0.3 seconds of a new page are ignored, so that a double click does not answer it by mistake. The player can click again. Buttons for rapid clicks in a [component page](../layout-pages#page-clicks) are an exception.
- When an action throws a [`Refusal`](../exception-handling#refusals), the window closes and its message appears in chat. To stay on the page and show an error, return `UiPage.next(...)` and put the error in `status(...)`.
- When `view` or an action throws any other exception, the window closes, the player sees an error message, and the details are in the log.

In both error cases, and when the player dies, changes world or opens an inventory, the result is `Closed(INTERRUPTED)`.

You can change texts such as "Cancel", "Leave" and "Processing" with `page.labels(UiPage.Labels.DEFAULT.withCancel(...))`.
