# UltiTools 6.x 迁移

把 6.x 的模块或外部插件搬到 7.x，照本页做。旧的 JAR 不能直接在 7.x 上用，必须改代码并重新构建。

已经在 7.x 上、只是升级到更新的 7.x，请看[7.x 内升级](./upgrading-within-7)。

## 开始之前 {#scope}

- 目标环境是 Paper 26.3（build 258）和 Java 25。自 v7.19.0 起，[从 Paper 1.21.8 开始的其他版本](./older-servers#servers)也可以。
- 从 6.0 到 6.4 开始搬的，还要做 [6.3.0](../release-notes/6.3.0)、[6.4.0](../release-notes/6.4.0) 和 [6.5.0](../release-notes/6.5.0) 发布说明里的改动。
- 不能直接降回 6.x。要回去，只能恢复升级前的备份。

## 步骤 {#steps}

![左边是你的电脑：改构建设置，编译并修改报错的地方，再逐节检查不报错的变化。右边是服务器：在 6.x 上重启一次让排队的更新生效，停服备份，用备份的副本在测试服验证，最后正式服换成 7.x。换过以后写入的物品 6.x 读不了，回去只能用备份。](./diagrams/migration-route.svg)

1. 改[构建设置](#build-target)，重新编译。报错的类和方法，到[旧新 API 对照](./upgrading-to-7-api)里查替代写法。
2. 编译通过后，从[命令](#command-migration)开始逐节看本页。这些地方编译不报错，行为却变了。
3. [重新构建并检查产物](#rebuild-and-check)。
4. [备份服务器](#before-upgrade)，先在测试服验证，再[换到正式服](#apply-and-recover)。

## 构建设置 {#build-target}

- 用 Java 25 编译。还要支持 1.21 的服务器时，用[支持多个版本的构建设置](./minecraft-versions#build)。
- 依赖改成 `com.ultikits:UltiTools-API` 7.x 和 `io.papermc.paper:paper-api:26.3.build.258-stable`，都用 `provided`（Gradle 用 `compileOnly`）。
- 模块的 `plugin.yml` 里必须写整数的 `api-version`：

```yaml
api-version: 700
```

这是 UltiTools 的 API 级别，不是 Paper 的版本。数字怎么定，见[模块版本规范](./module-versioning#按-api-级别选择版本)。只改这个数字而不重新编译，旧 JAR 仍然用不了。

模块没有加载时，在启动日志里搜索这些文字：

| 日志里的文字 | 原因 |
|---|---|
| `未声明有效的 api-version` | 没有写，或者不是整数 |
| `要求的最低级别` | 低于 `700`，还是 6.x 的 JAR |
| `ULTI-6020` | 高于服务器上的 UltiTools，要升级 UltiTools |

- 用到别的服务器插件的类，要在 `plugin.yml` 里写 `depend` 或 `softdepend`。6.x 不写也能用，7.x 会报[找不到类](./startup-phases#其他插件的类)。
- UltiTools 不再附带 XSeries、obliviate-invs 和 UniversalScheduler。还要用，就打进你的 JAR 并重定位包名。

## 命令 {#command-migration}

命令现在由 Paper 注册。6.x 接受的一些格式会让模块加载失败，请对照[被拒绝的格式](../essentials/command/registration#rejected-formats)检查一遍。

下面这些编译不报错，但玩家的输入方式变了：

| 参数 | 6.x | 7.x |
|---|---|---|
| `boolean` | `yes` 之类的输入会变成 `false` | 只接受 `true` 和 `false` |
| `Player` | 找不到玩家时传入 `null` | 拒绝执行，并提示玩家 |
| `Location` | `world,x,y,z` | `x y z`，在玩家所在的世界，可以用 `~` |
| `Material` | `DIAMOND` | `minecraft:diamond` |
| 数组 | 可以放在中间 | 只能放在最后，写成 `<name...>` |
| 补全没有候选 | 显示在线玩家 | 什么都不显示 |

`@AsyncCommand(processingMessageKey = …)` 要写成 `<命名空间>:<路径>`。写错时只有一条警告，显示的是默认提示。

## 文本与语言 {#messages-migration}

`i18n(...)` 和 `lang/` 没有了。现在用 [`Messages`](../essentials/messages)：{#removed-text-apis}

1. 把 `lang/` 里的文字搬到 `src/main/resources/messages/<语言>.yml`。键改成小写加点的形式，例如 `home.set`。
2. 文字里的 `&a`、`§a` 改成 MiniMessage，例如 `<green>`。转换办法见[旧式颜色码](../essentials/message/config-text#legacy-text)。
3. 源语言不是英文时，在 `plugin.yml` 里写 `source-language: zh`。漏写会按英文处理，不报错。
4. 代码改用注入的 `Messages`：

```java
// 6.x
player.sendMessage(String.format(i18n("Home %s set"), name));
// 7.x，messages/en.yml 里写 home.set: "Home <home> set"
messages.send(player, messages.key("home.set"), Arg.string("home", name));
```

::: warning 玩家输入的文字只能用 Arg.string 传入
把玩家输入直接拼进消息模板，玩家就能在消息里加上可点击的内容。
:::

### 服主改过的译文 {#legacy-language-files}

旧的 `lang/` 文件不会自动导入，服主改过的文字也不会带过来。启动日志会列出找到的旧文件，请服主手动搬到[覆盖文件](../essentials/messages#operator-overrides)。

配置文件的注释如果换了说法，在 `@ConfigEntry(previousComments = …)` 里列出旧的文字，旧注释才会被替换，见[配置文件](../essentials/config-file)。

## 物品与音效 {#items-and-sounds}

- 材质和音效直接用 Paper 的 `Material` 和 `Sound`。`XVersionUtils` 的每个方法怎么换，见[对照表](./upgrading-to-7-api#xversionutils)。{#xversionutils-replacements}
- 用 `Material.matchMaterial(name)` 把文字变成材质。它不认识很旧的名字，会返回 `null`，要先检查。
- 不要在静态字段里取音效和附魔。

`ItemStackBuilder` 换成 [`ItemSpec`](../essentials/items)，文字放进消息文件：{#item-migration}

```java
// 6.x
ItemStack item = ItemStackBuilder.of(Material.DIAMOND).name("&aShop").amount(3).glow().build();
// 7.x
ItemSpec spec = ItemSpec.builder(Material.DIAMOND)
        .name(messages.key("shop.name")).amount(3).glint(true).build();
ItemStack item = itemRenderer.render(spec, player);
```

物品名不再默认是斜体。颜色和样式都写在文字里。

::: danger 6.x 读不了 7.x 保存的物品
`ItemStackUtils` 能读 6.x 保存的物品，但 7.x 写出来的 6.x 读不了。升级前一定要备份。读取失败时，不要用空背包盖掉原来的数据。
:::

## 定时任务 {#scheduler-and-screens}

- 直接用 Bukkit 调度器的任务，改用注入的 [`Scheduler`](./scheduling/scheduler)。不改的话，模块卸载后它们还在运行。
- `@Scheduled(async = true)` 现在按实际时间计时，服务器卡顿时也不会变慢。
- `@Scheduled(delay = …)` 不能是负数，否则模块不会加载。不用等待就写 `0`。
- 不要在 `onUnregister()` 和 `@PreDestroy` 里提交任务，这时会抛出异常。

## 界面 {#gui-migration}

旧的箱子页面全部删除了，要重写：{#chest-and-confirmation}

| 6.x | 7.x |
|---|---|
| `BaseInventoryPage` | 继承 [`DeclarativeGui`](./declarative-gui)，在 `build()` 里返回组件 |
| `BasePaginationPage` | [`PagedGrid`](./ui/chest#paged)（7.10 起），或者在 `DeclarativeGui` 里用 `GridView` |
| `BaseConfirmationPage`、`InventoryConfirm` | [`Confirm`](./ui-service#notice-and-confirm)，用 `UiService` 显示 |
| `ChatConfirm` | 自己发[可点击的聊天提示](./ui-service#chat-confirmation) |

- 已经在用 `DeclarativeGui` 的，构造函数和组件的参数变了，见[对照表](./upgrading-to-7-api#gui)。{#声明式-gui-的构造与组件}
- 玩家可能按 Esc 关掉确认界面。先看 `isCompleted()`，再取 `value()`。{#confirm-migration}

## 通知与悬浮字 {#notifications-migration}

`NotificationService` 的文字参数改成了 `Text`，时长改成了 `Duration`：

```java
// 6.x
notificationService.sendBossBarNotification(player, "Arena closes soon", 10);
// 7.x
notifications.sendBossBarNotification(
        player, Text.of(messages.key("arena.closing")), Duration.ofSeconds(10));
```

- 这些方法不再返回 `boolean`。其他参数的变化见[对照表](./upgrading-to-7-api#notifications)。
- 再发一次 Boss 栏，会替换上一条的文字并重新计时。
- 进度弹窗（`Toast`）没有替代，改用标题或动作栏。

`Hologram` 也删除了，用 Paper 的 `TextDisplay` 自己生成：{#display-and-toast}

```java
TextDisplay display = world.spawn(location, TextDisplay.class, d -> {
    d.text(messages.shared(Text.of(messages.key("hologram.welcome"))));
    d.setBillboard(Display.Billboard.CENTER);
    d.setPersistent(false);
});
// 不用时调用 display.remove()
```

## 配置 {#config-migration}

- 配置类要放在你自己的 JAR 里。别的 JAR 里的不再被找到，也不报错。{#module-config-discovery}
- `@ConfigEntry(parser = …)` 没有了，改成 [`@ConfigConverterFor`](./config-converters)。{#legacy-config-data}
- 旧的 `Location` 仍然能读。保存以后多了 `world_key`，手动换世界要改它，改 `world` 不起作用。见[保存的位置](../essentials/config/types#saved-locations)。
- `saveConfig(path, type)` 的路径没有注册时，现在抛出 `IllegalStateException`，以前是空指针异常。{#config-save-and-flush}
- 主类用带参数的 `UltiToolsPlugin` 构造函数、又打开了配置自动注册的，JAR 里的配置类现在也会注册，文件写到资源目录。其中有一个校验不通过，模块就不加载。

## 外部插件 {#external-paper-plugins}

主类、`depend: [UltiTools]` 和 `UltiToolsAPI.connect(this)` 都不用改。模块的 `api-version` 和 `/upm` 与外部插件无关。上面各节同样适用，另外还有：

- **注入的 `Plugin` 变成了你自己的插件**，以前是 UltiTools。所以物品和实体上的键（`NamespacedKey`）、数据目录和 `config.yml` 都换了地方，旧数据看起来像丢了。
  - 键：先读新键，没有再读 `ultitools:<键>`，把值写到新键里。
  - 文件：停服备份以后，把 `plugins/UltiTools/` 里属于你的文件搬到 `plugins/<插件名>/`。不要搬整个目录。
- 带 `@ConditionalOnConfig` 的类，现在只有配置里的键是 `true` 时才注册，没有提示。配置从你自己的数据目录读取。{#_7-2-起的注入与服务}
- `UltiToolsAPI.disconnect(this)` 只能在服务器线程调用。{#_7-3-起的断开线程规则}
- 带 `@Transactional` 或 `@ExceptionCatch` 的服务类不能是 `final` 或 `sealed`，也不能只有私有构造函数，否则 `connect` 会失败。
- 不能再注入 `UltiTools` 类型，否则 `connect` 会失败。需要它时，用 `Bukkit.getPluginManager().getPlugin("UltiTools")`。

更多例子见框架的 [7.1 兼容性说明](https://github.com/UltiKits/UltiTools-Reborn/blob/main/compatibility/7.1.md)。

## 重新构建并检查产物 {#rebuild-and-check}

1. 重新构建。模块提高了 `api-version`，版本号要升 [MAJOR](./module-versioning#版本号的选择)。
2. 打开 JAR 检查：`plugin.yml` 里的 `main`、`version`、`api-version` 正确，语言文件在 `messages/` 下，没有把 UltiTools 和 Paper 打进去。语言文件放错地方不会报错。
3. [检查 JAR](./binary-compatibility#check) 用到的方法在你支持的最低版本里都有。

## 备份服务器 {#before-upgrade}

1. 如果用 `/upm update` 更新过模块还没重启，先在 6.x 上重启一次，让更新生效。否则换到 7.x 后会退回不能用的旧 JAR。
2. 停服，把旧的 UltiTools、模块 JAR、配置、世界和数据放在一起备份。数据在 MySQL 里的，数据库也要备份。
3. 给每个还在用的模块准备好 7.x 的 JAR。
4. 检查有没有模块或插件把文件写进了 `plugins/UltiTools/`，7.x 不会自动搬。

## 换到 7.x {#apply-and-recover}

1. 先用备份的副本在测试服上做一遍：执行命令，打开界面，读取旧的物品和数据，看启动日志和 `/ul list`。
2. 正式服停服，替换 `plugins/UltiTools/plugins/` 里的模块 JAR 和 UltiTools 自己的 JAR。每个模块只留一份。
3. 换成[受支持的 Paper 版本](./older-servers#servers)和对应的 Java 启动，等启动完成。首次启动[需要联网](../server/modules#first-start)。

出了问题，只换回旧 JAR 是不够的，因为 7.x 已经改写了数据。要把整个备份一起恢复。

加了自定义附魔、标签或数据包的模块，要改用[早期钩子](./startup-phases)。

## 迁移对照表 {#migration-table}

这张表由框架生成，供搜索用。旧类名的替代写法都在这里，方法的对照见[旧新 API 对照](./upgrading-to-7-api)。

<!-- @include: ../../../.framework-bundle/migration.zh.inc -->

## 旧链接去哪了 {#moved}

| 原来的标题 | 现在的位置 |
|---|---|
| 已删除的公开 API、其他被删除的成员 | [旧新 API 对照](./upgrading-to-7-api){#removed-public-apis .moved-anchor}、[成员](./upgrading-to-7-api#members){#other-removed-members .moved-anchor} |
| 7.1 至 7.18 的行为变化 | [7.x 内升级](./upgrading-within-7){#later-changes .moved-anchor}、[7.1.0](./upgrading-within-7#v7-1){#_7-1-0 .moved-anchor}、[7.2.0](./upgrading-within-7#v7-1){#_7-2-0 .moved-anchor}、[7.3.0](./upgrading-within-7#v7-1){#_7-3-0 .moved-anchor}、[7.4.0](./upgrading-within-7#v7-1){#_7-4-0 .moved-anchor}、[7.5.0](./upgrading-within-7#v7-1){#_7-5-0 .moved-anchor}、[7.6.0](./upgrading-within-7#v7-1){#_7-6-0 .moved-anchor}、[7.7.0](./upgrading-within-7#v7-1){#_7-7-0 .moved-anchor}、[7.7.1](./upgrading-within-7#v7-1){#_7-7-1 .moved-anchor}、[7.7.2](./upgrading-within-7#v7-1){#_7-7-2 .moved-anchor}、[7.7.3](./upgrading-within-7#v7-1){#_7-7-3 .moved-anchor}、[7.7.4](./upgrading-within-7#v7-1){#_7-7-4 .moved-anchor}、[7.8.0](./upgrading-within-7#v7-8){#_7-8-0 .moved-anchor}、[7.9.0](./upgrading-within-7#v7-8){#_7-9-0 .moved-anchor}、[7.10.0](./upgrading-within-7#v7-8){#_7-10-0 .moved-anchor}、[7.10.1](./upgrading-within-7#v7-8){#_7-10-1 .moved-anchor}、[7.11.0](./upgrading-within-7#v7-11){#_7-11-0 .moved-anchor}、[7.12.0](./upgrading-within-7#v7-11){#_7-12-0 .moved-anchor}、[7.12.1](./upgrading-within-7#v7-11){#_7-12-1 .moved-anchor}、[7.12.2](./upgrading-within-7#v7-11){#_7-12-2 .moved-anchor}、[7.13.0](./upgrading-within-7#v7-13){#_7-13-0 .moved-anchor}、[7.13.1](./upgrading-within-7#v7-13){#_7-13-1 .moved-anchor}、[7.14.0](./upgrading-within-7#v7-13){#_7-14-0 .moved-anchor}、[7.14.1](./upgrading-within-7#v7-13){#_7-14-1 .moved-anchor}、[7.15.0](./upgrading-within-7#v7-13){#_7-15-0 .moved-anchor}、[7.15.1](./upgrading-within-7#v7-13){#_7-15-1 .moved-anchor}、[7.15.2](./upgrading-within-7#v7-13){#_7-15-2 .moved-anchor}、[7.16.0](./upgrading-within-7#v7-13){#upgrade-716 .moved-anchor} |
| 7.0 以前的旧标题 | [现有语言文件](#legacy-language-files){#existing-language-files .moved-anchor}、[声明语言](#messages-migration){#declaring-languages-is-deprecated .moved-anchor}、[声明语言已弃用](#messages-migration){#声明语言已弃用 .moved-anchor} |
| 7.1 起的注入身份与数据归属 | [外部插件](#external-paper-plugins){#_7-1-起的注入身份与数据归属 .moved-anchor} |
