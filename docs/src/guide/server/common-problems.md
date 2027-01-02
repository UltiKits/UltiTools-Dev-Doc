---
description: "For server owners: what some UltiTools log messages and symptoms mean, for example when economy features do not work, and how to fix them."
---

# Common Problems

This page is for server owners. It explains the causes of some log messages and symptoms.

## Economy Features Do Not Work {#economy}

After startup, the log has one line about the economy:

| Log | Meaning | What to do |
|---|---|---|
| `Vault not installed` | Vault is missing | Install Vault and an economy plugin |
| `no economy provider is registered` | Vault is there, but no economy plugin | Install an economy plugin that supports Vault, such as EssentialsX |
| `registered only a VaultUnlocked economy` | The economy plugin supports only VaultUnlocked | Turn on support for the older Vault in that plugin |
| `Hooked into Vault, economy provider: …` | It works | Nothing |

If a warning like `Module '<name>' requested the economy service` appears later, a module needs an economy and there is none. This is not a fault of the module. Follow the table above.

If you have several economy plugins, the framework uses the one with the highest priority in Vault. It does not combine balances.

## A Boss Bar Never Disappears {#stuck-boss-bar}

If you disable UltiTools with a plugin manager or run `/reload`, a boss bar that is showing stays on the screen. It is gone once the player joins again. To update plugins, restart the server.
