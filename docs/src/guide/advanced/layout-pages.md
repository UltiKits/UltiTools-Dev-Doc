---
description: "Build your own full-page interface in a Minecraft dialog with Layout: arrange text, buttons and images, and update the page after a click."
---

# Component Pages

<Badge type="info" text="7.15+" /> With a `Layout`, you arrange the whole dialog yourself and put text, buttons and images together. It works the same way in modules and in [external plugins](./external-plugin-api).

To ask one question, offer a choice or collect a few values, use [dialogs and menus](./ui-service). That needs less code, and players with the resource pack see a panel in the same style.

The classes on this page and the pages below are still experimental, and later 7.x versions may change them.

## A first page {#first-page}

Each click on the button adds 1 to the number in the title:

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Counter.java#counter

![A count of 0 above an Add button](./layout/count.webp)

A page does not change by itself. After a click, `on` returns a new state, and the framework calls `view` again with it:

![State 0 goes to view, which builds the page. The player sees Count 0 and clicks Add, which gives 1. on returns the new state 1, which goes to view again.](./layout/page-loop.svg)

- The second argument of the button is the value that `on` receives after a click.
- `UiPage.next(state)` shows a new page, and `UiPage.end()` closes it.
- Waiting for a database, timeouts and errors work as in [a series of pages](./ui/pages).

See [obtaining the service](./ui-service#obtaining-the-service) for `UiService`. In the examples, `plain` is `Text.plain`, and `text`, `row` and `column` are static methods of `Node`. They are static imports.

## Players without the resource pack {#plain-dialogs}

Only players on Java Edition 26.3 (as of v7.19.0, also 26.4 and 26.4.1) who have loaded the UltiTools resource pack see the page as in the picture. Other players see a plain dialog with the same text and buttons, but without colours, icons and arrangement.

- Each plain page has at most 8 texts and 8 buttons. More content is split into pages.
- To decide yourself what the plain dialog contains, pass a `Choice` with the same action values to `fallback(...)`.
- The plain dialog is also shown when a page is too large, does not fit or fails to draw. The log then has a warning. See [page size](./layout-parts#page-size) for the limits.

To test it yourself, join again, accept the resource pack, and then open the page.

## Showing a page directly {#direct-display}

When the player only has to click once, you do not need a `UiPage`:

```java
Layout<String> page = Layout.<String>builder(plain("Order"))
        .root(Controls.button(plain("Save"), "save", Tone.SUCCESS))
        .build();
UiSession<String> session = ui.show(player, page);
```

`session.result()` gives you `"save"`. See [how a session ends](./ui-service#how-a-session-ends).

## Rapid clicks {#page-clicks}

Clicks in the first 0.3 seconds of a new page are ignored, so that players do not hit a button of the new page by mistake. Give a key to buttons that need rapid clicks, such as "Add":

```java
Controls.button(plain("Add"), 1).key("add")
```

- A key must be unique on its page. When the meaning of the button changes, for example to another product, change the key.
- Rapid clicks work only while the key and the position stay the same. A change such as a title with two lines also moves the button. See [conditions for rapid clicks](./layout-parts#clicks).
- Pagination, steppers and quantity bars create their own keys. When a page has two controls of the same kind, give them different keys.
- When an action has to wait, rapid clicks run it only once.
- Only one click is handled per tick, so some are lost when the server lags. For an exact amount, use an input in a [form](./layout-forms).

For actions such as a purchase, you still need an order number to charge only once.

## Showing long text {#paged-body}

<Badge type="info" text="7.16+" /> `PagedBody` wraps a long text at the real width of the page and splits it into pages:

<<< @/../examples/src/main/java/com/ultikits/docs/layout/Reader.java#reader

- The state is the character at which this page starts. Use only 0 and the values of `nextStart()`. Other numbers can throw an `IllegalArgumentException`.
- To go back, keep the earlier starts in the state as well.
- The example leaves 100 pixels for the text and puts the "Next" button below it.
- Links and hover texts inside the text are lost. Add a separate button for them.

## Limits of the client {#vanilla-limits}

- After a page opens, pressing Tab twice and then Enter clicks the first clickable control on the page. Do not put a delete or payment button first.
- An input cannot hide a password, and it cannot check or filter while the player types.
- The server gets no value while a slider is being dragged, so nothing else can follow it. For that, use `Controls.quantityBar`.
- When a slider has a wide range and a small step, players may not be able to reach some values. At a width of 110 pixels and a range of 0 to 100, a step of 1 works. For finer values, use an input.
- Italic, underlined and struck-through text cannot be drawn. The whole page then becomes a plain dialog.
- Text that the client translates itself, such as the translation key of an item, can appear as the raw key. Translate it on the server in the player's language first. As of v7.17.0, [`ItemNames`](../essentials/items#item-names) does this for item names.
- Keep button texts short. A button of a plain dialog has only one line, and a long text scrolls.
- When a page with a form is drawn again, the last characters that the player is typing can be lost.

## What each page covers {#pages}

| Page | Question it answers |
|---|---|
| [Page layout](./layout-guide) | How to put things where you want them |
| [Components](./layout-components) | Which buttons, lists and charts exist and how to write them |
| [Form layouts](./layout-forms) | How to give a form a header, more buttons and your own style |
| [Custom components](./layout-custom) | How to change colours and themes, and how to write a component |
| [Publishing a component library](./layout-library) | How to let others use your components |
| [Images and animation](./layout-images) | How to put your own images on a page |
| [Parts and limits](./layout-parts) | Names of the parts, and limits of size and number |

Server owners can turn the panel on and off. See [UI and items for server owners](../server/ui-and-items).

## Where old links lead {#moved}

When you follow an old link, the page moves you to the new place by itself. If it does not, use this table:

| Old section | Where it is now |
|---|---|
| State and actions | [A first page](#first-page){#state-and-actions .moved-anchor} |
| Known limits of the first version | [Form sizes](./layout-parts#forms){#framework-limits .moved-anchor} |
| Display limits | [Limits of the client](#vanilla-limits){#display-limits .moved-anchor} |
