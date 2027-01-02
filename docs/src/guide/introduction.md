---
description: "What UltiTools does for a Paper plugin, and the two ways to use it: write a module, or add the framework to a plugin you already have."
footer: false
---

# Introduction

UltiTools is a Paper plugin. It takes care of commands, configuration, data, messages and UI, so you only write your own features. This guide is for UltiTools-API 7.18.

## What is UltiTools?

There are two ways to use UltiTools:

![Paper loads UltiTools and your external plugin. UltiTools loads modules. An external plugin connects to UltiTools.](./advanced/diagrams/modules-and-external-plugins.svg)

| | Module | External plugin |
|---|---|---|
| What it is | A JAR that UltiTools loads | Your own Paper plugin, which extends `JavaPlugin` |
| Good for | New features | A plugin you already have that should use UltiTools |
| Start here | [Quick Start](/guide/quick-start) | [External plugin API](/guide/advanced/external-plugin-api) |

Most pages apply to both. A page for only one of them says so at the top.

## Runtime Requirements

- Server: as of v7.19.0, Paper 1.21.8 to 1.21.11 with Java 21 or newer, and Paper 26.1.2 to 26.3 with Java 25. UltiTools 7.0 to 7.18 need Paper 26.3. See [Supported Servers and Clients](/guide/advanced/older-servers).
- Development: JDK 25, and Maven or Gradle.

## Module APIs

| What you want to do | Page |
|---|---|
| Add a command | [Commands](/guide/essentials/cmd-executor) |
| Let server owners change settings | [Configuration files](/guide/essentials/config-file) |
| Save data | [Data storage](/guide/essentials/data-storage) |
| Send players text in their language | [Messages and languages](/guide/essentials/messages) |
| Open a UI | [UI](/guide/advanced/ui-service) |
| Run something on a schedule | [Scheduled tasks](/guide/advanced/scheduled-tasks) |
| Let your classes use each other | [Dependency injection](/guide/advanced/ioc-container) |
| Test your code | [Testing](/guide/advanced/testing) |

## 6.x Documentation

If your server is older than Paper 1.21.8, stay on UltiTools 6.x and read the [archived 6.5.0 guide](/v6.5.0/guide/introduction.html). To move a 6.x module forward, see [Migrating from UltiTools 6.x](/guide/advanced/upgrading-to-7).

## The Team

<script setup>
import { VPTeamMembers } from 'vitepress/theme';

const members = [
  {
    avatar: 'https://www.github.com/wisdommen.png',
    name: 'wisdommen',
    title: 'Creator',
    links: [
      { icon: 'github', link: 'https://github.com/wisdommen' }
    ]
  },
  {
    avatar: 'https://www.github.com/qianmo2233.png',
    name: 'QianMo SAMA',
    title: 'Main Developer',
    links: [
      { icon: 'github', link: 'https://github.com/qianmo2233' }
    ]
  },
  {
    avatar: 'https://www.github.com/JueChenChen.png',
    name: 'Jue Chen',
    title: 'Main Tester',
    links: [
      { icon: 'github', link: 'https://github.com/JueChenChen' }
    ]
  },
  {
    avatar: 'https://www.github.com/Shpries.png',
    name: 'Shpries',
    title: 'Developer',
    links: [
      { icon: 'github', link: 'https://github.com/Shpries' }
    ]
  },
]
</script>

<VPTeamMembers size="small" :members="members" />
