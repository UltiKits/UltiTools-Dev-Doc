---
layout: home
gitChangelog: false
markdownStyles: false
home:
  intro: A Java framework for Paper plugins
  actions:
  - - Write a module
    - ./guide/quick-start
  - - Add to a plugin
    - ./guide/advanced/external-plugin-api
  guides: Framework guides
  entries:
  - title: Commands
    href: ./guide/essentials/cmd-executor
    summary: Define arguments, permissions and cooldowns with annotations.
  - title: Data storage
    href: ./guide/essentials/data-storage
    summary: Use SQLite, MySQL or JSON. Group writes in a transaction.
  - title: Localized messages
    href: ./guide/essentials/messages
    summary: Send messages in each player’s client language.
  - title: Configuration
    href: ./guide/essentials/config-file
    summary: Generate YAML from Java fields and validate the values.
  - title: Scheduled tasks
    href: ./guide/advanced/scheduled-tasks
    summary: Run a method once or at a fixed interval.
  - title: Dependency injection
    href: ./guide/advanced/ioc-container
    summary: Inject services into commands and event listeners.
  - title: Test kit
    href: ./guide/advanced/testing
    summary: Run commands and check replies in JUnit without starting a server.
    experimental: true
  more:
  - Component reference
  - ./guide/advanced/layout-components
  platform: Paper 26.3 · Java 25
  setup: Getting started
  dependencies: Install UltiTools on the server. Use UltiTools-API and Paper API as compile-time dependencies only.
  footer:
  - - Reference
    - - - Javadoc
        - /api/
      - - Release notes
        - ./guide/release-notes/
      - - Error codes
        - ./guide/reference/errors
      - - Upgrade from 6.x
        - ./guide/advanced/upgrading-to-7
      - - Upgrade within 7.x
        - ./guide/advanced/upgrading-within-7
  - - Community
    - - - GitHub
        - https://github.com/UltiKits/UltiTools-Reborn
      - - Discord
        - https://discord.gg/rXCSNSc
      - - QQ group
        - https://qm.qq.com/q/i5GeDH6a7C
  - - Server owners
    - - - User documentation
        - https://doc.ultikits.com/
  ways:
  - UltiTools module
  - Existing Paper plugin
  experimental: Experimental
  ui:
    title: Player interfaces
    href: ./guide/advanced/layout-pages
    summary: Arrange controls in Java. Players who load the optional resource pack see this panel style. Others see vanilla dialogs.
    experimental: true
  shop:
    title: Player shop
    alt: Shop with a balance of 120 coins and a diamond priced at 40 coins
    summary: Players open the shop with /shop. Buying one diamond for 40 coins leaves 80 of the 120 coins shown here.
    source: Full shop source
    overview: Players choose an item and see the result and updated balance in the same view. The shop queues a separate receipt for each successful purchase.
    details:
    - - Command
      - UltiTools registers /shop from annotations. It rejects console calls with a message that only players can use this command.
      - ./guide/essentials/cmd-executor
    - - Interface
      - The experimental UI API shows the shop panel to players who load the optional resource pack and a vanilla dialog to everyone else.
      - ./guide/advanced/layout-pages
    - - Payment and refund
      - EconomyUtils.purchase charges the player before calling the delivery method. If the inventory is full, it requests a refund as configured by the shop.
      - ./guide/advanced/economy#purchase
    - - Purchase record
      - After delivery, the scheduler queues background writes of the player ID, item and price in order.
      - ./guide/essentials/data-storage
    - - Localization
      - The message service displays item names and purchase results in the player’s client language.
      - ./guide/essentials/messages
    href: https://github.com/UltiKits/UltiTools-Dev-Doc/blob/33f1fef97ff5edc568406e06fbad83964f0cfea6/examples/src/main/java/com/ultikits/docs/shop/PlayerShop.java
---

<script setup>
import { inject } from 'vue'
import { useData } from 'vitepress'
import panel from './guide/advanced/layout/shop.webp'

// The stable site may render the injected snapshot before its theme is updated.
const DeveloperHome = inject('DeveloperHome', null)
const { frontmatter } = useData()
</script>

<main v-if="!DeveloperHome" style="padding: 8rem 2rem">
  <h1>UltiTools</h1>
  <p>{{ frontmatter.home.intro }}</p>
  <p v-for="[label, href] in frontmatter.home.actions" :key="href">
    <a :href="href">{{ label }} →</a>
  </p>
</main>

<DeveloperHome v-else :panel="panel">

<template #default>

<<< @/../examples/src/main/java/com/ultikits/docs/shop/PlayerShop.java#shop

</template>

<template #form>

![Form with a note, a slider, a gift switch and a port selector](./guide/advanced/layout/form.webp)

</template>

<template #module>

1. Install the UltiKits CLI and run `ultikits create`.
1. The main class extends `UltiToolsPlugin` and carries `@UltiToolsModule`.
1. Build the JAR, put it in `plugins/UltiTools/plugins/` and restart the server.

</template>

<template #plugin>

1. Keep `JavaPlugin`. Add `depend: [UltiTools]` to `plugin.yml`.
1. Call `UltiToolsAPI.connect(this)` in `onEnable()` and `UltiToolsAPI.disconnect(this)` in `onDisable()`.
1. Put the JAR in `plugins/` and restart the server.

</template>

</DeveloperHome>
