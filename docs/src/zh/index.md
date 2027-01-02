---
title: "UltiTools：Paper 插件的 Java 框架"
description: "UltiTools 是用于开发 Paper 插件的 Java 框架，提供命令、配置、数据存储、多语言消息、玩家界面和测试。"
layout: home
gitChangelog: false
markdownStyles: false
home:
  intro: 用于开发 Paper 插件的 Java 框架
  actions:
  - - 编写模块
    - ./guide/quick-start
  - - 接入已有插件
    - ./guide/advanced/external-plugin-api
  guides: 开发指南
  entries:
  - title: 命令
    href: ./guide/essentials/cmd-executor
    summary: 用注解声明参数、权限和冷却时间。
  - title: 数据存储
    href: ./guide/essentials/data-storage
    summary: 支持 SQLite、MySQL 和 JSON。用事务一起提交或撤销多次写入。
  - title: 多语言消息
    href: ./guide/essentials/messages
    summary: 按玩家的客户端语言发送消息。
  - title: 配置
    href: ./guide/essentials/config-file
    summary: 根据 Java 字段生成 YAML 文件并检查配置值。
  - title: 定时任务
    href: ./guide/advanced/scheduled-tasks
    summary: 让方法执行一次，或按固定间隔重复执行。
  - title: 依赖注入
    href: ./guide/advanced/ioc-container
    summary: 将服务注入命令和事件监听器。
  - title: 测试包
    href: ./guide/advanced/testing
    summary: 在 JUnit 中执行命令并检查回复，无需启动服务器。
    experimental: true
  more:
  - 组件参考
  - ./guide/advanced/layout-components
  platform: Paper 26.3 · Java 25
  setup: 快速开始
  dependencies: 在服务器上安装 UltiTools。编译时引入 UltiTools-API 和 Paper API，打包时排除这两个依赖。
  footer:
  - - 参考文档
    - - - Javadoc
        - /api/
      - - 发布说明
        - ./guide/release-notes/
      - - 错误码参考
        - ./guide/reference/errors
      - - 从 6.x 升级
        - ./guide/advanced/upgrading-to-7
      - - 7.x 升级指南
        - ./guide/advanced/upgrading-within-7
  - - 社区
    - - - GitHub
        - https://github.com/UltiKits/UltiTools-Reborn
      - - Discord
        - https://discord.gg/rXCSNSc
      - - QQ 群
        - https://qm.qq.com/q/i5GeDH6a7C
  - - 服主
    - - - 用户文档
        - https://doc.ultikits.com/
  ways:
  - UltiTools 模块
  - 已有 Paper 插件
  experimental: 实验性
  ui:
    title: 玩家界面组件
    href: ./guide/advanced/layout-pages
    summary: 框架的面板包提供操作面板，示例的图片包在面板上显示自绘地图。未加载面板包时，玩家看到的原版对话框包含相同的信息和选项。
    experimental: true
  expedition:
    title: 雪山远征
    summary: 玩家在地图上选择营地，调整物资并查看负重。点击「出发」后，示例直接显示抵达页。奖励仅供展示，不会发放给玩家。
    code: 用 Node.image 放置自绘地图，再用 Node.target 在各个营地的坐标上添加可点击的标记。
    source: 远征完整源码
    video: 雪山远征实机录像 · 选择营地、调整物资和出发
    href: https://github.com/UltiKits/UltiTools-Dev-Doc/tree/2f9e9890630e0c93663d162624937cff0cbba140/examples/src/main/java/com/ultikits/docs/expedition
    panels:
    - [路线选择, "松湖、冰隘和北峰三个营地中已选中北峰，海拔 3,420 米"]
    - [出发准备, "队伍携带面包、灯笼和蜂蜜瓶，负重 12 千克，上限 20 千克"]
    - [行程与奖励, "抵达北峰，经过三个营地，奖励栏显示 12 颗绿宝石和 2 颗钻石"]
  examples: 开发示例
  cases:
  - id: transfer
    title: 转账回滚
    href: ./guide/essentials/data/operations#modify-in-transaction
    summary: Alex 向 Robin 转账 600 分。两次写入在同一笔事务中完成。测试在提交前抛出异常，两个账户的余额都恢复到转账前的数值。
    result: 回滚后的余额（分）
    balances:
    - [Alex, "1,000"]
    - [Robin, "50"]
  - id: toggle
    width: 556
    height: 194
    title: 玩家开关
    href: ./guide/advanced/player-toggles
    summary: 注册计分板开关后，玩家可以在 /settings 中查看并切换「显示计分板」。
    result: MyMine 的「显示计分板」开关已勾选
  - id: coins
    height: 198
    width: 220
    title: 计分板占位符
    href: ./guide/advanced/placeholders
    summary: MyMine 模块提供玩家的金币数。在支持 PlaceholderAPI 的计分板中填入 %mymine_coins%，即可显示玩家的余额。
    result: 计分板显示 Alex 有 120 金币
  - id: welcome
    title: 命令回复测试
    href: ./guide/advanced/testing
    experimental: true
    summary: 用测试包在 JUnit 中模拟玩家执行 /welcome，检查首条回复的内容和颜色。
    result: "Tests run: 1, Failures: 0, Errors: 0, Skipped: 0"
  shop:
    title: 玩家商店
    alt: 商店中玩家余额为 120 金币，一颗钻石售价 40 金币
    summary: 玩家输入 /shop 打开商店。图中玩家有 120 金币，花 40 金币购买一颗钻石后，余额为 80 金币。
    source: 商店完整源码
    overview: 玩家在同一个界面中选择商品、查看购买结果和更新后的余额。每次购买成功后，商店都会单独记录这笔交易。
    details:
    - - 命令
      - UltiTools 根据注解注册 /shop。控制台执行时，框架会拒绝命令并提示只有玩家可以使用。
      - ./guide/essentials/cmd-executor
    - - 界面
      - 界面组件根据玩家是否加载可选资源包，显示商店面板或原版对话框。该接口仍为实验性接口。
      - ./guide/advanced/layout-pages
    - - 购买与退款
      - EconomyUtils.purchase 先扣款再调用发货方法。背包已满时，框架按商店设置请求退款。
      - ./guide/advanced/economy#purchase
    - - 购买记录
      - 发货成功后，调度器按顺序在后台写入玩家 ID、商品和价格。
      - ./guide/essentials/data-storage
    - - 多语言
      - 消息服务按玩家的客户端语言显示商品名称和购买结果。
      - ./guide/essentials/messages
    href: https://github.com/UltiKits/UltiTools-Dev-Doc/blob/33f1fef97ff5edc568406e06fbad83964f0cfea6/examples/src/main/java/com/ultikits/docs/shop/PlayerShop.java
---

<script setup>
import { inject } from 'vue'
import { useData } from 'vitepress'
import panel from './guide/advanced/layout/shop.webp'

import map from './home/panel-zh.webp'
import gear from './home/gear-zh.webp'
import summit from './home/summit-zh.webp'
import toggle from './home/toggle-zh.webp'
import coins from './home/coins-zh.webp'
import video from './home/expedition-zh.mp4'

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

<DeveloperHome v-else :panel="panel" :media="{ map, gear, summit, toggle, coins, video }">

<template #default>

<<< @/../examples/src/main/java/com/ultikits/docs/shop/PlayerShop.java#shop

</template>

<template #camps>

<<< @/../examples/src/main/java/com/ultikits/docs/expedition/ExpeditionPages.java#camps

</template>

<template #transfer>

<<< @/../examples/src/main/java/com/ultikits/docs/storage/TransferService.java#homepage

</template>

<template #toggle>

<<< @/../examples/src/main/java/com/ultikits/docs/toggles/BoardToggle.java#homepage

</template>

<template #coins>

<<< @/../examples/src/main/java/com/ultikits/docs/mine/CoinPlaceholders.java#homepage

</template>

<template #welcome>

<<< @/../examples/src/test/java/com/example/welcome/WelcomeCommandTest.java#homepage

</template>

<template #module>

1. 安装 UltiKits CLI，运行 `ultikits create` 生成工程。
1. 主类继承 `UltiToolsPlugin`，并加上 `@UltiToolsModule`。
1. 将打包好的 JAR 放入 `plugins/UltiTools/plugins/`，重启服务器。

</template>

<template #plugin>

1. 保留 `JavaPlugin`，在 `plugin.yml` 中加入 `depend: [UltiTools]`。
1. 在 `onEnable()` 中调用 `UltiToolsAPI.connect(this)`，在 `onDisable()` 中调用 `UltiToolsAPI.disconnect(this)`。
1. 将打包好的 JAR 放入 `plugins/`，重启服务器。

</template>

</DeveloperHome>
