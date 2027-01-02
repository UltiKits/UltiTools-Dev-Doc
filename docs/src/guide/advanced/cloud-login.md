# Cloud Login

This page is for server owners. It shows how to link the server to UltiCloud, how to check the connection, and what to do when it fails. Once linked, you can view and manage the server on the web panel, see [Panel Permissions and Logs](../server/panel-access).

## Linking the Server {#link}

1. Run `/ulticloud login` in the server console.
2. The console shows a web address, a device code and a direct link. Open it in a browser, log in and confirm.
3. Run `/ulticloud status` in the console. `Connection: connected` means that you are done.

A device code expires after a few minutes. You can use the login command once every 60 seconds.

The credential is stored in `.ultikits/credentials.json` in the server root. Do not give it to anyone, and do not copy it to another server.

## Commands {#commands}

These commands need operator permission and run in the console or over RCON. The two login commands and `logout` cannot be run from the panel.

| Command | What it does |
|---|---|
| `/ulticloud login` | Requests a device code and links the server |
| `/ulticloud login <code>` | Links with a re-pair code from the panel |
| `/ulticloud status` | Shows the linked server and the state of the connection |
| `/ulticloud reconnect` | Tries to connect now. Works once every 10 seconds |
| `/ulticloud logout` | Unlinks the server |

Over RCON, the device code and the result appear in the server console.

## Unlinking {#unlink}

Run `/ulticloud logout`. It makes the credential invalid and then deletes it from the server.

- If it says that the credential may still be valid, revoke it in the server settings on the panel.
- It also deletes the [records of the server](../server/panel-access#logs) in `.ultikits/history`. To keep them, link the server again with a re-pair code from the panel instead <Badge type="info" text="7.19+" />.
- If it says that the local file could not be deleted, check the server log and run it again.

## State of the Connection {#status}

| `/ulticloud status` shows | What to do |
|---|---|
| `connected` | Nothing |
| `connecting` | Wait a moment and look again |
| `reconnecting in <seconds>s` | It tries again by itself, at most 60 seconds apart. If this goes on, check whether the server can reach the internet |
| `paused — plan limit reached` | It tries again every 15 minutes. After you renew, run `/ulticloud reconnect` |
| `stopped — UltiCloud no longer accepts this UltiTools version` | Update UltiTools and restart the server |
| `stopped — another connection is using this server's credential` | Another server uses the same credential, see below |
| `stopped — UltiCloud answered for a different server ID` | Contact UltiCloud support, or run `logout` and then `login` |
| `not connected` | Run `/ulticloud reconnect` |

## Problems With the Credential {#credentials}

**Two servers use the same credential.** This usually happens after copying a whole server folder. Stop the copy, delete its `.ultikits/credentials.json`, start it and link it again. Then restart the original server.

**You restored the credential file, or a message says that the credential was refused.** Restart the server, which reads the file again. `/ulticloud reconnect` does not.

::: warning Do not log out when you are asked to restart
If a message asks for a restart to load the saved credential, `/ulticloud logout` would make that working credential invalid too.
:::

**You revoked the credential in the panel, and `/ulticloud login <code>` says that the server is already linked.** Another machine with the same credential had taken over the connection, so this server did not notice. Run `/ulticloud reconnect` or restart the server, then log in again. `/ulticloud logout` would delete its records.

## For Developers {#developers}

To find out who a person on the website is in the game, use [player links](./player-link). Do not call `CloudAuthManager`, which is an internal class.

## Where Old Links Went {#moved}

If you followed an old link, find the former heading here.

| Page | Former heading |
|---|---|
| This page | [Operator commands](#commands){#operator-commands .moved-anchor}, [Linking a server](#link){#linking-a-server .moved-anchor}, [Unlinking a server](#unlink){#unlinking-a-server .moved-anchor}, [Connection status and retries](#status){#connection-status-and-retries .moved-anchor}, [Credentials changed while the server is running](#credentials){#credentials-changed-while-the-server-is-running .moved-anchor}, [Panel capabilities and module APIs](#developers){#panel-capabilities-and-module-apis .moved-anchor} |
