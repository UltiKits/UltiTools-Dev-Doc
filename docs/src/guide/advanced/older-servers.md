---
description: "Which servers and Minecraft clients UltiTools supports, what is missing on older ones, and how long a Minecraft version stays supported."
---

# Supported Servers and Clients

As of v7.19.0, the same UltiTools JAR runs on every Paper version in the table below. UltiTools 7.0 to 7.18 run only on Paper 26.3 (build 258) with Java 25.

## Paper Versions {#servers}

| Paper | Java on the server | Minecraft client |
|---|---|---|
| 1.21.8 | 21 or newer | 1.21.8 |
| 1.21.10 | 21 or newer | 1.21.10 |
| 1.21.11 | 21 or newer | 1.21.11 |
| 26.1.2 | 25 | 26.1.2 |
| 26.2 | 25 | 26.2 |
| 26.3 | 25 | 26.3 |

The [support matrix](https://github.com/UltiKits/UltiTools-Reborn/blob/main/COMPATIBILITY.md#support-matrix) names the tested build of each version. A newer build of the same version should work too. Versions that are not in the table are not promised.

Modules and plugins have their own limits. On Paper 1.21.8 to 1.21.11, install only those whose authors say that they support your version.

### Paper 26.4 {#paper-26-4}

Paper 26.4.1 is still a beta. We try to keep UltiTools working on it, and every code change is started on it and runs a short test. It is not in the table, so expect problems.

## Clients {#clients}

As of v7.19.0, each supported server version works with its own vanilla client. Players on a 26.3 server, for example, use the 26.3 client.

ViaVersion and Geyser let other clients join. UltiTools does not promise that everything works for them, and pages can look different. You can still report a problem that you find this way.

## What Older Versions Lack {#missing}

Some things depend on the version of the server, others on the version of the player's client. Commands, data, configuration and dialogs work on all of them.

| Version | What is different | What the player or server owner sees |
|---|---|---|
| Clients other than 26.3, 26.4 and 26.4.1 | No [component pages](./layout-pages) and no [dialog panels](../server/ui-and-items#panel) | The ordinary Minecraft dialog with the same text and buttons, without colours, icons and arrangement |
| 26.4 and 26.4.1 clients | [Long forms](./layout-forms#long-forms) look different | A panel from the top to the bottom of the window instead of a card |
| Servers before 1.21.9 | No item pictures and player heads in text | The page leaves them out |
| Servers before 1.21.11 | Older names of game rules | The panel shows and accepts `keepInventory` instead of `minecraft:keep_inventory` |

With ViaVersion on the server, the version of the player's own client counts.

To write a module or plugin for several of these versions, see [One JAR for Several Minecraft Versions](./minecraft-versions).

## Other Server Software {#other-servers}

| Server | Support |
|---|---|
| Purpur and Leaf | As of v7.19.0, every code change is started on both and runs a short test, on Minecraft 26.3 only. The full tests run on Paper |
| Other servers based on Paper | Not tested. If you find a problem, check first whether it also happens on Paper |
| Spigot | Not supported |
| Folia | Not supported |

## How Long a Version Is Supported {#how-long}

There is no upper limit on the number of Minecraft versions that UltiTools supports.

At some point, a new UltiTools version will stop supporting some Minecraft versions. Its release notes then list all of them at once, and the release notes of the version before it announce this in advance.

If your server is on such a Minecraft version, you can keep using the last UltiTools version that supports it. You can still download that version.

UltiTools 7.19.0 does not stop supporting any version.

## Servers Older Than 1.21.8 {#older}

If you cannot upgrade the server, stay on UltiTools 6.x and choose modules that support 6.x. The [archived 6.5.0 guide](/v6.5.0/guide/advanced/older-servers.html) explains how, and what the limits are.

- To write a module for 6.x, create the project with the old command-line tool: `npx @ultikits/cli@2.0.1 create`.
- To move a 6.x module to 7.x, see [Migrating from UltiTools 6.x](./upgrading-to-7).
