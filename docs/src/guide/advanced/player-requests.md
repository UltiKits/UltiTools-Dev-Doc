# Requests Between Players

For teleports, trades and friendships, one player sends a request and another accepts or denies it. A request has to expire, and it has to end when either player quits. [`@PlayerCache`](./player-cache) knows only one player for each entry and has no time limit, so it does not fit here.

This class keeps the open requests. It works in modules and in [external plugins](./external-plugin-api). A module has to enable [auto registration](./auto-register):

<<< @/../examples/src/main/java/com/ultikits/docs/requests/TeleportRequests.java

Each action of the command needs only one call:

<<< @/../examples/src/main/java/com/ultikits/docs/requests/TeleportRequestCommand.java

To deny or cancel a request, call `take` and do nothing else.

- Call `take` before you teleport. Then a second click on "accept" does not teleport again.
- The player who runs the command is the receiver, so they go into `to`. The other way round, players could accept requests sent to somebody else.
- Call all methods on the server thread. In a `@RunAsync` command, switch to [`scheduler.global()`](./scheduled-tasks#scheduler-api) first.
- Every method first drops expired requests, so you do not need a clean-up task.
- Open requests are lost when the module unloads or the server stops.

## Variations {#variations}

| What you want | How to change it |
|---|---|
| Only one open request for each receiver | Check `incoming(to)` before you send a request, and refuse if it is not empty |
| Requests in both directions count as accepted | Call `take(to, from)` first. If it returns `true`, act on it, otherwise call `offer(from, to)` |
| Tell the players when a request expires | Add a `@Scheduled(period = 20)` method that calls `dropExpired`, and send the messages there |
| Keep requests over a restart | Store them in a [table](../essentials/data-storage) with times from `System.currentTimeMillis()`. `System.nanoTime()` means nothing after a restart |
