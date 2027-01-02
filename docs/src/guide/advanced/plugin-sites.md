---
description: "What Hangar, Modrinth and MineBBS accept, what to prepare before you upload a plugin, and how to say that it needs UltiTools."
---

# Publish on Plugin Sites

This page is for authors of [external plugins](./external-plugin-api), whose JAR goes into `plugins/`. As of v7.19.0, it also applies to modules that [work in `plugins/`](./modules-in-plugins). Do not upload other modules to these sites, because Paper cannot load them from there. To offer a module in the `/upm` market, see [Publish a module](./publishing).

We read the rules of the sites on 2 January 2027. They can change, so open the links below before you upload.

| Site | Rules | What we could read |
|---|---|---|
| Hangar | [Resource Guidelines](https://hangar.papermc.io/guidelines), last updated on 30 December 2025 | All of it |
| Modrinth | [Content Rules](https://modrinth.com/legal/rules), last modified on 13 August 2026 | All of it |
| MineBBS | [Terms](https://www.minebbs.com/help/terms/) and the pinned rules of the [server plugin forum](https://www.minebbs.com/forums/mcjeplugin/) | Only the terms |

## What to Prepare {#prepare}

- The JAR that you tested. Use the same file on every site, and do not build it again.
- A name without a version, a platform or a slogan. Hangar does not accept names such as `Warps-1.19` or `Warps-Paper`.
- A description that says what the plugin does, why someone would want it, and what they must know first. Modrinth requires these three, in English too unless the project is for one language only.
- The server versions and the Java version that you tested.
- A licence, and the names of the projects whose code or images you use.
- Real screenshots, if you show any.

## Declaring UltiTools {#dependency}

Without UltiTools your plugin does not start. Say so in three places:

1. In the descriptor inside the JAR, with [`depend` or `dependencies.server`](./external-plugin-api#_2-dependencies-in-plugin-descriptors).
2. In the dependency settings of the site. Modrinth wants every dependency in the `Dependencies` section of each version. Hangar accepts a project on Hangar or a link to another site.
3. At the top of the description, with the lowest UltiTools version that works and a link to the [downloads](https://github.com/UltiKits/UltiTools-Reborn/releases). Paper checks only that UltiTools is there, not its version.

For a module, also write in the description that UltiTools 7.19.0 or newer is needed to run it from `plugins/`, and that `/upm` does not update it there.

With the [publishing plugin of Hangar](https://docs.papermc.io/misc/hangar-publishing/) for Gradle, write the dependency like this, inside `register(Platforms.PAPER)`:

```kotlin
dependencies {
    url("UltiTools", "https://github.com/UltiKits/UltiTools-Reborn") {
        required.set(true)
    }
}
```

## Hangar {#hangar}

- The plugin must load when its file is put into the plugin directory of the platform you select. Dependencies and settings may be needed for that.
- Obfuscated code is not allowed.
- No feature may need a payment or a licence key from you. Links to donations and to paid support are allowed.
- Upload the file itself if you can. A download link must lead directly to that version, without an account, a password or advertising.
- A fork needs significant changes, or must continue an abandoned project. Name the original and its authors.
- The plugin may not give you or people you choose special rights, for example a display name or operator permission.
- Do not promote use on servers that avoid Mojang accounts.

## Modrinth {#modrinth}

- The title is only the name. The summary is short, has no formatting and does not repeat the title.
- The description must make sense as plain text. Do not use headings for ordinary sentences.
- Files under `Additional files` are for things such as a source JAR. Publish a plugin with other functions as its own project.
- You need the right to distribute everything you upload. To upload the work of someone else, you need their permission or a licence that allows it.
- Fill in the [content disclosures](https://support.modrinth.com/en/articles/16567675-content-disclosures) that apply, for example if the plugin has paid features or sends usage data.

### Content Made With AI {#modrinth-ai}

Modrinth has rules for generative AI since 13 August 2026. You must add the disclosure `Contains AI-generated content` if one of these is true:

- A substantial portion of the code is AI output.
- An image or another asset is mostly or entirely AI output.
- The design or a function of the project depends on generative AI.
- A part of the project page, such as the description, or the publishing relies on generative AI.

Two things are not allowed even with the disclosure:

- Images made with AI anywhere on the project page, including the icon.
- A public project whose content is mostly or entirely AI output.

Modrinth explains in [its help article](https://support.modrinth.com/en/articles/16551575-disclosure-and-usage-of-ai) what counts as substantial. Checking grammar, reviewing code or refactoring a few functions usually does not. Entire classes, translations or a generated description do.

## MineBBS {#minebbs}

MineBBS is a Chinese forum. Its terms forbid files with viruses or backdoors, and its staff can edit, move or delete any resource.

The rules for plugins are in the pinned thread `【版规】Java版多人游戏-服务端插件区资源发布规范（2024/8/04）` of the [server plugin forum](https://www.minebbs.com/forums/mcjeplugin/). We could not open it without an account, so this page does not repeat it. Log in and read it before you upload.

## Before You Submit {#before}

These points break a rule of at least one site:

| Problem | Site |
|---|---|
| The JAR does not load from `plugins/` | Hangar |
| The name contains a version, a platform or a slogan | Hangar, Modrinth |
| UltiTools is missing from the dependencies of the version | Modrinth |
| The description does not say what the plugin does, or has no English text | Modrinth |
| The code is obfuscated, or a function needs a licence key | Hangar |
| The download link needs an account or a password | Hangar |
| It is a copy of another project, or a fork that does not name the original | Hangar, Modrinth |
| The use of AI is not disclosed, or the icon was made with AI | Modrinth |
