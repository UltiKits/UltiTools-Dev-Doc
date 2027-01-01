# Notifications

`NotificationService` shows one player a title, text in the action bar, or a boss bar that goes away by itself. The text comes from the [language files](./messages) and is shown in the language of the player.

## Titles {#titles}

<<< @/../examples/src/main/java/com/ultikits/docs/market/MarketNotices.java#title

`notifications` is the [injected](../advanced/ioc-container#provided) `NotificationService`, and `messages` is `Messages`.

The title fades in for 0.5 seconds, stays for 2.5 seconds and fades out for 1 second. For other times:

<<< @/../examples/src/main/java/com/ultikits/docs/market/MarketNotices.java#times

## Boss Bars {#boss-bars}

<<< @/../examples/src/main/java/com/ultikits/docs/market/MarketNotices.java#bar

It starts full, and is empty and gone after 10 seconds. Without a time it lasts 25 seconds. Without a colour and style it is green and has no segments. The time must be above 0.

Each player has at most one. Sending another replaces it and starts the time again.

## All Methods {#methods}

| Shows | Method | Arguments you can add |
|---|---|---|
| Chat message | `sendMessageNotification(player, text)` | Sound |
| Title and subtitle | `sendTitleNotification(player, title, subtitle)` | Sound, then times |
| Subtitle only | `sendSubTitleNotification(player, text)` | Sound |
| Action bar | `sendActionBarNotification(player, text)` | None |
| Boss bar | `sendBossBarNotification(player, text)` | Time, colour and style, sound |

The sound is a `Sound` of Adventure and can be `null`. The other arguments cannot be `null`.

Pass text typed by players with [`Arg.string`](./messages#player-text), and do not build it into the message. For text that the server owner writes in a configuration file, use [`ConfigText`](./message/config-text).

## Good to Know {#threads}

- You can call it on any thread. A boss bar appears at a later tick, and everything else is sent at once.
- When the player leaves, the boss bar ends, and it does not come back when they return. Sending a boss bar to a player who has left has no effect.
- Sending a boss bar while the server stops can throw a `RejectedExecutionException`.

## Where Old Links Went {#moved}

If you followed an old link, find the former heading here.

| Page | Former heading |
|---|---|
| This page | [Obtaining the service](#titles){#obtaining-the-service .moved-anchor}, [Chat](#methods){#chat .moved-anchor}, [Titles and subtitles](#titles){#titles-and-subtitles .moved-anchor}, [Action bar](#methods){#action-bar .moved-anchor}, [Boss bar](#boss-bars){#boss-bar .moved-anchor}, [Language and arguments](#methods){#language-and-arguments .moved-anchor}, [Boss-bar replacement](#boss-bars){#boss-bar-replacement .moved-anchor}, [Known limitations](#threads){#known-limitations .moved-anchor} |
