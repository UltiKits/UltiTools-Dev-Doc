---
description: "UltiTools 能替 Paper 插件做什么，以及两种用法：编写模块，或者把框架接入你已有的插件。"
footer: false
---

# 简介

UltiTools 是一个 Paper 插件。它替你处理命令、配置、数据、消息和界面，你只写自己的功能。本指南适用于 UltiTools-API 7.18。

## 什么是 UltiTools？

使用 UltiTools 有两种方式：

![Paper 加载 UltiTools 和外部插件。UltiTools 加载模块。外部插件连接到 UltiTools。](./advanced/diagrams/modules-and-external-plugins.svg)

| | 模块 | 外部插件 |
|---|---|---|
| 它是什么 | 由 UltiTools 加载的 JAR | 你自己的 Paper 插件，继承 `JavaPlugin` |
| 适合 | 新写的功能 | 已经有插件，想用上 UltiTools |
| 从哪里开始 | [快速开始](/zh/guide/quick-start) | [外部插件 API](/zh/guide/advanced/external-plugin-api) |

多数页面对两种方式都适用，只适用一种时会在开头写明。

## 运行环境

- 服务器：自 v7.19.0 起，Paper 1.21.8 到 1.21.11 用 Java 21 或更新，Paper 26.1.2 到 26.3 用 Java 25。UltiTools 7.0 到 7.18 只能用 Paper 26.3。见[支持的服务端和客户端](/zh/guide/advanced/older-servers)。
- 开发：JDK 25，以及 Maven 或 Gradle。

## 模块 API

| 想做什么 | 看哪一页 |
|---|---|
| 添加命令 | [命令](/zh/guide/essentials/cmd-executor) |
| 让服主修改设置 | [配置文件](/zh/guide/essentials/config-file) |
| 保存数据 | [数据存储](/zh/guide/essentials/data-storage) |
| 给玩家发送不同语言的文字 | [消息与语言](/zh/guide/essentials/messages) |
| 打开界面 | [界面](/zh/guide/advanced/ui-service) |
| 定时执行 | [定时任务](/zh/guide/advanced/scheduled-tasks) |
| 让各个类互相使用 | [依赖注入](/zh/guide/advanced/ioc-container) |
| 测试写好的代码 | [测试](/zh/guide/advanced/testing) |

## 6.x 文档

服务器低于 Paper 1.21.8 时，请留在 UltiTools 6.x，看[归档的 6.5.0 指南](/zh/v6.5.0/guide/introduction.html)。要把 6.x 的模块升上来，看 [UltiTools 6.x 迁移](/zh/guide/advanced/upgrading-to-7)。

## 鸣谢列表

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
