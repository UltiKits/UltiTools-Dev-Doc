# Several Servers, One Database

Several servers can connect to the same MySQL database. An SQLite file or a JSON directory can be used by one server only.

This page explains what your code must look out for when servers share a database. With a single server, you can skip it.

## Caches Become Out of Date {#stale-cache}

When another server changes the data, your server is not told. What you have in memory is still the old value.

- Do not change a balance in a cache and write the whole row back. That overwrites the changes of the other server. Use [`modify`](./operations#modify), which works with the newest value in the database.
- To change one column, use `update(column, value, id)`.
- Keep a player in the cache only while they are on this server, and remove them when they quit.
- When a player moves to another server, let the old server finish saving before the new one reads.

If each player has only one row, use [player data](../../advanced/player-data), which already follows these rules. For several rows, see [Caching Several Stored Rows](../../advanced/player-cache#caching-stored-data).

## Work for One Server Only {#claim}

Take handing out a reward. Reading "nobody has handed it out yet" and then handing it out does not work: two servers can read that at the same time. Let the database decide who gets the work, and do it only after that.

One column of the reward stores who took it:

<<< @/../examples/src/main/java/com/ultikits/docs/shared/PendingReward.java

[`updateIf`](./operations#conditional-update) writes only while that column is empty, so only one of all servers gets `true`:

<<< @/../examples/src/main/java/com/ultikits/docs/shared/RewardClaims.java

If several servers may create the same reward, give it a fixed ID and insert it with [`insertIfAbsent`](./operations#insert-if-absent). Then there is never a second one.

### A Crash During the Work {#crash}

If a server crashes after it took the reward and before it recorded that it was handed out, the row stays "taken" and no other server handles it. The row alone does not tell whether the player got anything. Choose what to do by the kind of work:

| Work | What to do |
|---|---|
| Must not happen twice, such as giving items | Leave the row and let an administrator check it. `unfinished()` lists such rows |
| May happen twice, such as sending a notice | Repeat the rows of `unfinished()` at start-up |
| Only changes the same database | Take the work and do it in one [transaction](../../advanced/transactions), so a crash undoes both |

To give items to players, you can also use [owed items](../items#owed-items), which already handle disconnects and crashes.

If a server is shut down for good, the rows it took have to be released by hand.

### Claims That Expire {#no-lease}

UltiTools has no claims that expire after some minutes. When the time is up, the first server has not necessarily stopped. It may only have been stuck and go on later, and the clocks of two servers can differ. If you build expiry yourself, use it only for work that may happen twice.

## Server ID {#server-id}

For the `serverId` above, you can use `CommonUtils.getUltiToolsUUID()`. It is a text of 32 characters that stays the same after restarts and updates.

- Get it once at start-up and keep it. Every call reads a file.
- If it cannot be read, it throws an `IOException`. Do not start work that needs the ID then.
- It is stored in `.ultikits/credentials.json`, together with the UltiCloud credentials. Do not log the content of this file or send it to anyone.
- It is not the server ID that `/ulticloud status` shows.

### Copied Servers {#copied-server}

If a server owner copies a whole server directory, both servers have the same ID and take each other's rows for their own. The class below can notice this. It writes a random value at every start:

<<< @/../examples/src/main/java/com/ultikits/docs/shared/ServerMark.java

<<< @/../examples/src/main/java/com/ultikits/docs/shared/DuplicateServerCheck.java

Call `start()` at start-up, and `replaced()` every few minutes after that. `true` means that another server with the same ID has started since. Stop the work that needs the ID, and log an error.

Only the server that started first notices. The later one always gets `false`. So repeat `unfinished()` at start-up only for work that may happen twice.

For how a server owner fixes it, see [After Copying a Server Directory](../../server/data-storage#copied-server).
