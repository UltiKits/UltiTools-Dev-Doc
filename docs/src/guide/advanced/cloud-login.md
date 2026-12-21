# Cloud Login

This page describes the framework side of server linking as of v7.0.0; see the [7.0.0 release notes](/guide/release-notes/7.0.0) for an overview of the changes.

## Operator commands

Run these operator-only commands from the server console or RCON. `/ulticloud login` (with or without an argument) and `/ulticloud logout` are refused from the panel even when the [remote command blocklist](/guide/advanced/panel-integration#remote-command-blocklist) is empty.

| Command | Framework behavior |
|---|---|
| `/ulticloud login` | Requests a device code and polls for a result. |
| `/ulticloud login <code>` | Redeems a re-pair code without requesting a new device code. The command rejects malformed input without sending it. |
| `/ulticloud logout` | Stops the local cloud session and cancels a pending login, or attempts to revoke and delete the saved server credential. |
| `/ulticloud status` | Reports whether the server is linked and, if linked, its name, server ID and connection state. |
| `/ulticloud reconnect` | Requests an immediate connection attempt. Use `/ulticloud status` to check the result. |

## Linking a server

`/ulticloud login` prints a verification address, a device code, a direct link and the remaining validity in minutes. Follow the instructions in the console. The framework polls in the background and starts a connection after it has saved the server credential. The credential is stored as the `cloud_credential` entry of `<server root>/.ultikits/credentials.json`, a framework-owned file that the [remote file API](/guide/advanced/panel-integration#remote-file-api-boundary) does not serve. Both login forms refuse to run when the server is already linked and share a 60-second login cooldown. As of v7.7.4, if the linked server has no name, both login forms and `/ulticloud status` use the same label (`an unnamed server` in English).

As of v7.8.0, the startup and successful device login messages in the console use the same localized label. If a script matches `linked as null`, match the server ID instead.

Over RCON, the English reply to `/ulticloud login` is `Requesting a device code from UltiCloud. The code and the link will be printed in the server console.` For a re-pair request it is `Redeeming the re-pair code with UltiCloud. The result will be printed in the server console.` As of v7.7.3, the Chinese catalogue provides both replies in Chinese. Check the server console for the code, link or result.

## Unlinking a server

As of v7.0.0, `/ulticloud logout` stops the local session before attempting remote revocation. When there is a saved credential, the revocation request and the local deletion run on the framework scheduler's `async()` context, not on the server tick thread. A failed revocation can still leave the server unlinked locally; in that case the command warns `The cloud credential may still be valid. Revoke it in the panel: server settings > Revoke credential.` A local delete failure is reported separately: check the server log and run `/ulticloud logout` again.

## Connection status and retries

A linked server is not necessarily connected. In English, `/ulticloud status` prints `UltiCloud: Linked as <name> (server ID <server_id>)` and `Connection: <connection>` when linked, or `UltiCloud: Not linked` and `Use /ulticloud login to link this server.` when unlinked. As of v7.7.3, the Chinese catalogue translates both lines in each case. As of v7.7.4, the connection detail follows the language of the reply. The table below shows the English messages.

| `<connection>` | Meaning |
|---|---|
| `connected` | The framework has accepted the connection's `welcome` message. |
| `connecting` | An attempt is in progress, including a socket open but still awaiting `welcome`. |
| `reconnecting in <seconds> s (attempt <attempt>)` | Another attempt is scheduled. |
| `paused — plan limit reached; retrying every 15 minutes (next in <minutes> min). Run /ulticloud reconnect after renewing.` | The framework received a plan-limit refusal. It retains the credential and retries at the slower interval. |
| `stopped — this UltiTools version is no longer accepted; upgrade UltiTools` | Automatic retries stopped. Upgrade UltiTools and restart the server. |
| `stopped — another connection is using this server's credential` | Automatic retries stopped after repeated connection replacements. |
| `stopped — UltiCloud answered with a different server ID than this server is linked to; contact UltiCloud support, or run /ulticloud logout and then /ulticloud login` | Automatic retries stopped because the connection reported a different server ID. |
| `not connected` | The server remains linked but has no active connection or scheduled retry. |

`/ulticloud reconnect` has a 10-second cooldown, including invocations refused by the connection state. `Reconnecting to UltiCloud now.` means an attempt was queued, not that the server is connected. An active connection or attempt, a required upgrade, an unlinked server or a server-ID mismatch each gets a separate reply. With `language: auto`, command feedback for non-player senders uses `fallback-language`; see [Messages and Languages](/guide/essentials/messages).

As of v7.7.2, each of the first two normal reconnects waits a random 1–2 seconds. After that, the maximum delay doubles with each retry up to 60 seconds; the minimum stays at one second. The longer retry interval after a plan-limit refusal is unchanged.

As of v7.8.0, a heartbeat timeout starts a graceful close. If the peer does not respond within three seconds, the framework forces the old connection closed. The retry schedule stays the same.

### Credentials changed while the server is running

As of v7.3.0, if UltiCloud rejects the credential used by the connection but a different credential is already saved in `credentials.json`, the console tells you to restart. The framework keeps the saved credential; `/ulticloud reconnect` does not reload it from disk. As of v7.7.4, `/ulticloud reconnect` also explains the rejection and tells you to restart the server to load the saved credential. Do not run `/ulticloud logout`, which would revoke it.

As of v7.7.4, if the rejected credential is still on disk, the command tells you to check `credentials.json`. If the server started unlinked and you restored the credential file later, restart the server to load it.

If another connection displaces this server three times in a row, UltiTools stops retrying but keeps the credential and the server remains linked. Make sure only one server uses the credential, then restart the server; `/ulticloud login` does not replace a credential while the server is linked.

## Panel capabilities and module APIs

See [Panel Integration](/guide/advanced/panel-integration#capabilities) for the defaults under `ultipanel.capabilities` in `plugins/UltiTools/config.yml`. `/ul reload` can renegotiate the offered capabilities but does not apply pending module changes or reload module JARs.

`CloudAuthManager` is internal. Modules and connected external plugins that need to link a player use the [player-link API](/guide/advanced/player-link), not the server login command. See [Sensitive commands](/guide/advanced/panel-integration#sensitive-commands) for command argument redaction.
