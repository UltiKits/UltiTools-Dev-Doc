---
description: "Choose the version and the api-version of a module in plugin.yml, so that server owners know what an update needs and which UltiTools can load it."
---

# Module Versioning

Your module has two numbers to choose in `plugin.yml`. `version` tells server owners whether an update needs anything more from them. `api-version` decides which versions of UltiTools can load the module.

This page is for module authors. If you write an external plugin, you only need [Checking the version in code](#runtime-check). For how a server owner installs and updates modules, see [Install, update and troubleshoot modules](../server/modules).

## Choosing the version number {#choosing-the-number}

It depends on whether the server owner has to do anything else after swapping in the new JAR:

| | What the owner does | Example |
|---|---|---|
| MAJOR, `1.4.2` → `2.0.0` | Something by hand: edit a config, migrate data, upgrade UltiTools first | You renamed a permission node, so the permissions already granted stop working |
| MINOR, `1.4.2` → `1.5.0` | Swap the JAR, and there is something new | You added a command |
| PATCH, `1.4.2` → `1.4.3` | Swap the JAR | You fixed a bug, or rewrote code inside the module |

### Checklist {#checklist}

- [ ] Does the owner have to edit a config file by hand? → MAJOR
- [ ] Does old data have to be migrated? → MAJOR
- [ ] Did you remove or rename a command or permission node? → MAJOR
- [ ] Did you raise `api-version`? Owners on an older UltiTools must upgrade it first. → MAJOR
- [ ] Do other developers compile against your module, and did you remove or change a public method? → MAJOR
- [ ] None of these, and there is a new feature? → MINOR
- [ ] None of these, and no new feature? → PATCH

Change the version for every release. The version in the JAR's `plugin.yml` must be the version you publish.

### How versions are compared {#comparing}

UltiTools uses the version to tell whether there is an update. It splits it at `.` and `-` and compares part by part:

- Numbers compare by size, so `1.10.0` is newer than `1.9.0`.
- `1.0.0-alpha`, `1.0.0-beta`, `1.0.0-rc` and `1.0.0-SNAPSHOT` are in rising order, and all are older than `1.0.0`.
- A `+` and everything after it is ignored. `1.2.1+a` and `1.2.1+b` are the same version.

::: warning The version only goes up
Do not change your numbering scheme later, for example from `2026.1` to `1.0`. Owners would miss updates, or be offered an older version.
:::

## Setting api-version {#version-selection-by-api-level}

`api-version` is the API level of the oldest UltiTools you support. It is not the Paper version and not the version of your module.

| UltiTools-API | API level | How it is made |
|---|---|---|
| 7.0.0, 7.9.0 | `700`, `790` | Before 7.10.0: the version without the dots |
| 7.10.0, 7.10.1 | `71000`, `71001` | From 7.10.0: major × 10000 + minor × 100 + patch |
| 7.18.0, 8.0.0 | `71800`, `80000` | The same |

UltiTools checks it when it loads a module and when `/upm` installs one. It must be a whole number, at least `700`, and no higher than the level of the UltiTools on the server. Otherwise the module is not loaded or not installed.

::: warning 7.10.0 is 71000, not 710
`710` is 7.1.0. If you write `710`, servers on 7.1 to 7.9 load your module too, and it fails only when it reaches a newer feature.
:::

A JAR you publish to UltiCloud must have an `api-version`. Owners only see the versions their UltiTools can install.

### The dependency version and api-version {#the-pin-and-api-version}

The `UltiTools-API` version in your `pom.xml` matters only when you compile. It does not go into the JAR and the server never sees it. The server checks `api-version` and nothing else.

![You compile with 7.13.0 and write api-version 700. The server runs 7.5.0. Only api-version is checked at load, so the module loads, and then throws NoSuchMethodError when it reaches a method that came in 7.10. With api-version 71000 it is refused at load instead.](./diagrams/two-versions.svg)

- If you use something that came in a certain version, raise `api-version` to that version. The small “7.10+” labels in these docs are there to remind you.
- The safest way is to compile with the oldest version you support, too. A method it does not have is then an error when you compile. {#the-ultitools-api-pin}
- You do not have to follow the newest version. Raise it when you use something new.
- A JAR you already published can also break when the framework is upgraded. See [Binary compatibility](./binary-compatibility).

### Checking the version in code {#runtime-check}

`UltiTools.getPluginVersion()` returns the API level of the UltiTools on the server. An external plugin has nowhere to declare the UltiTools version it needs, so it can check this when it starts:

```java
if (UltiTools.getPluginVersion() < 71000) {
    throw new IllegalStateException("This plugin needs UltiTools 7.10.0 or newer.");
}
```

Put it in `onEnable()`, before `UltiToolsAPI.connect(this)`.

## Helping /upm recognise your module {#upm-rules}

- Write an `identify-string` of your own in `plugin.yml`. Without it, modules with the same name can be mixed up.
- The version registered on UltiCloud must equal `version` in the JAR, or the download is refused.
- If an owner updates with `/upm` and the new version does not start, UltiTools puts the old JAR back by itself. If the update had started to [convert data](../essentials/data/upgrades#upgrade-steps), the owner has [one more step](../server/modules#restart) to do.

## The framework's own version {#differences-from-the-framework-s-version}

The version of `UltiTools-API` itself is not strict semantic versioning, and a minor version may remove an interface. For what each version changed, see the [release notes](../release-notes/7.18.0) and [`COMPATIBILITY.md`](https://github.com/UltiKits/UltiTools-Reborn/blob/main/COMPATIBILITY.md).

## Two copies of one module {#two-copies-of-one-module}

If an owner forgets to delete the old JAR when updating, the module directory has two. UltiTools loads only the one whose file name sorts first and **does not look at the version**: `MyModule-1.0.0.jar` wins over `MyModule-1.1.0.jar`, and the new version has no effect.

The start-up log reports `ULTI-6021` with all copies and the one that was loaded. When someone says “I updated and nothing changed”, ask them to look for this line first.

Copies with an unsuitable `api-version` are left out.

As of v7.19.0, a module can also be in `plugins/`. If it is in both directories, the one in the module directory runs. See [Modules in the plugins Directory](./modules-in-plugins#limits).

## Where old links went {#moved}

| Page now | Old headings |
|---|---|
| Binary compatibility | [Compatibility breaks caused by the framework](./binary-compatibility){#compatibility-breaks-caused-by-the-framework .moved-anchor}, [Removed API](./binary-compatibility#removed){#removed-api .moved-anchor}, [Changed descriptors](./binary-compatibility#changed){#changed-descriptors .moved-anchor}, [Both directions](./binary-compatibility#changed){#both-directions .moved-anchor}, [What has to be released](./binary-compatibility#changed){#what-has-to-be-released .moved-anchor}, [Checking an artifact](./binary-compatibility#check){#checking-an-artifact .moved-anchor}, [Reading the output](./binary-compatibility#check){#reading-the-output .moved-anchor}, [Supporting two framework versions at once](./binary-compatibility#several-versions){#supporting-two-framework-versions-at-once .moved-anchor}, [Other linkage errors](./binary-compatibility#errors){#other-linkage-errors .moved-anchor}, [New annotation attributes](./binary-compatibility#annotations){#new-annotation-attributes .moved-anchor} |
| Install, update and troubleshoot modules | [Updating and uninstalling on a server](../server/modules#upm){#updating-and-uninstalling-on-a-server .moved-anchor}, [Commands and pending changes](../server/modules#upm){#commands-and-pending-changes .moved-anchor}, [Names that /upm accepts](../server/modules#upm-names){#upm-names .moved-anchor}, [Application and recovery at start-up](../server/modules#restart){#application-and-recovery-at-start-up .moved-anchor}, [Known limitations](../server/modules#restart){#known-limitations .moved-anchor} |
| Moving from UltiTools 6.x | [7.0 API baseline](./upgrading-to-7){#modules-6x-to-7 .moved-anchor}, [native item and sound APIs in 7.0](./upgrading-to-7#items-and-sounds){#native-item-and-sound-apis-in-7-0 .moved-anchor}, [removal of the chest pages](./upgrading-to-7#chest-and-confirmation){#legacy-chest-removal .moved-anchor} |
| The 6.5.0 docs | [Updates and uninstalls in 6.x](/v6.5.0/guide/advanced/module-versioning.html){#updates-and-uninstalls-in-6-x .moved-anchor} |
