---
description: "Which servers and Minecraft clients UltiTools supports, how long a Minecraft version stays supported, and what to do if your server is older."
---

# Supported Servers and Clients

UltiTools 7.x supports only Paper 26.3 with Java 25. It does not run on older Paper versions or on Spigot.

## Clients {#clients}

As of v7.19.0, each supported server version works with its own vanilla client. Players on a 26.3 server, for example, use the 26.3 client.

ViaVersion and Geyser let other clients join. UltiTools does not promise that everything works for them, and pages can look different. You can still report a problem that you find this way.

## Other Server Software {#other-servers}

| Server | Support |
|---|---|
| Purpur and Leaf | As of v7.19.0, UltiTools is started and briefly tested on both before a release, on Minecraft 26.3 only. The full tests run on Paper |
| Other servers based on Paper | Not tested. If you find a problem, check first whether it also happens on Paper |
| Spigot | Not supported |
| Folia | Not supported |

## How Long a Version Is Supported {#how-long}

There is no upper limit on the number of Minecraft versions that UltiTools supports.

At some point, a new UltiTools version will stop supporting some Minecraft versions. Its release notes then list all of them at once, and the release notes of the version before it announce this in advance.

If your server is on such a Minecraft version, you can keep using the last UltiTools version that supports it. You can still download that version.

UltiTools 7.19.0 does not stop supporting any version.

## Servers Older Than 7.x Supports {#older}

If you cannot upgrade the server, stay on UltiTools 6.x and choose modules that support 6.x. The [archived 6.5.0 guide](/v6.5.0/guide/advanced/older-servers.html) explains how, and what the limits are.

- To write a module for 6.x, create the project with the old command-line tool: `npx @ultikits/cli@2.0.1 create`.
- To move a 6.x module to 7.x, see [Migrating from UltiTools 6.x](./upgrading-to-7).
