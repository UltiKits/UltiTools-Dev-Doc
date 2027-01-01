# 安装、更新和排查模块

本页写给服主，说明怎样用 `/upm` 安装、更新和卸载模块，以及模块没有启动时怎么查。命令可以由管理员（OP）或控制台执行。

## 首次启动 {#first-start}

UltiTools 第一次启动时要下载运行库，服务器要能访问 `maven-central.storage-download.googleapis.com`。下载过一次，以后就不用了。

下载失败时，日志里可能只有一句 `Error resolving libraries`。请检查网络。要换镜像，就在启动服务器前设置环境变量 `PAPER_DEFAULT_CENTRAL_REPOSITORY`，值是镜像的地址。

## 用 /upm 管理模块 {#upm}

| 命令 | 作用 |
|---|---|
| `/upm list` | 列出可以安装的模块 |
| `/upm versions <标识符>` | 列出一个模块的各个版本 |
| `/upm install <标识符> [版本]` | 安装模块。不写版本就装能用的最新版 |
| `/upm check` | 查看哪些模块有更新 |
| `/upm update <模块名>` | 更新一个模块，`/upm update all` 更新全部 |
| `/upm uninstall <模块名>` | 卸载模块 |
| `/upm pending` | 查看还没生效的变更，以及上次启动的结果 |
| `/upm revoke <模块名>` | 撤销一个还没生效的变更，或取消下载 |

安装、更新和卸载都在**下次重启**时才生效。重启之前，原来的模块照常运行，`/ul reload` 也不会让变更生效。

::: danger 卸载带自定义附魔的模块前先备份世界
服务器保存区块时，物品上的这些附魔会永久消失，装回模块也不会恢复。模块带来的配方、进度和物品分类也会没有。
:::

- 同一个模块只保留最后一次请求的变更。例如先更新再卸载，重启后就是卸载。
- 不想卸载了，用 `/upm revoke <模块名>`，或者用 `/upm install` 安装正在运行的那个版本。
- `/upm update` 不会装更旧的版本。要降级，用 `/upm install <标识符> <版本>` 写明版本。新版本转换过数据时，执行命令后先停服，[恢复数据](./data-storage#step-backups)，再启动。
- 手动放进模块目录的 JAR 也能卸载，不需要先加载。
- 通过 RCON 执行时，结果显示在服务器控制台里。

### 模块的名称 {#upm-names}

- `install` 和 `versions` 只能写标识符。在控制台执行 `/upm list`，每个模块下面的安装命令里就有它。
- `update`、`uninstall` 和 `revoke` 可以写标识符，也可以写 `/ul list` 里显示的名称。

标识符就是模块 `plugin.yml` 里的 `identify-string`，可能和名称不同。两种都不分大小写。

更新、卸载或撤销时，有几个模块都符合，命令什么也不做，只列出它们。换成其中一个独有的名称或标识符再试。两个模块的名称和标识符都分不开时，停服后到模块目录里手动删除 JAR。

### 重启时发生了什么 {#restart}

重启时，UltiTools 先卸载，再安装和更新，然后才加载模块。新版本没能启动，就自动换回旧版本。新安装的模块没能启动，它的 JAR 会被移走。结果可以用 `/upm pending` 查看，详细原因在启动日志里。

自 v7.17.0 起，更新时已经开始转换旧数据的，换回旧版本要多做一步：

- 数据在 SQLite 或 JSON 里：这个模块先停用。再重启一次，UltiTools 会恢复更新前的数据，然后换回旧版本。
- 数据在 MySQL 里：只会换回旧 JAR。下次启动时它如果拒绝加载，说明数据已经转换过。停服，用你自己的备份恢复数据库，再启动。

**等启动完成后再停服。** 中途停止，下次启动时会撤回还没确认的安装和更新。

| 出现的情况 | 怎么处理 |
|---|---|
| 安装时提示已有同名文件 | UltiTools 不会覆盖它。移走或删除这个文件，再安装一次 |
| 更新时提示有几个副本 | 模块目录里有同一模块的几个 JAR。只留一个，重启后再更新 |
| 卸载后模块还在 | 排队以后 JAR 被替换或改名了，UltiTools 不会删它。再执行一次 `/upm uninstall` |
| 提示某项变更需要手动处理 | 看启动日志里列出的文件。备份在服务器目录的 `.ultikits/upm-transactions/` 里。这种变更不能用 `/upm revoke` 撤销 |
| 提示模块目录和事务目录不在同一个文件系统 | `plugins` 和服务器目录要在同一块磁盘上，不能单独挂载 |
| 断电或系统崩溃之后 | 最近一次变更可能没记下来，用 `/upm pending` 核对 |

::: danger 日志提示无法清除卸载记录时
先恢复 `.ultikits/upm-transactions/` 的写权限，并用 `/upm pending` 确认卸载已经不在清单里，再放回 JAR。否则下次启动会把它再删一次。
:::

日志提示无法读取某个变更的记录时，也先恢复读取权限，用 `/upm pending` 核对后再重试。

## 更换 UltiTools {#upgrade}

1. 停服，备份 `plugins/UltiTools/` 和数据库。
2. 换上新的 UltiTools JAR，旧的删掉。
3. 启动，用 `/ul list` 看有没有模块没起来。

升级前看一下你跨过的版本：

| 新版本 | 要做的事 |
|---|---|
| 7.10.0 | 设置了 MySQL 却连不上时，UltiTools 不会启动。先确认能连上 |
| 7.10.1 | UltiTools 用 SSL 发邮件的，`email.smtp.host` 要写邮件服务器证书上的域名 |
| 7.13.1 | 邮件服务器用自签名证书的，要先导入 Java，见 [7.13.1 发布说明](../release-notes/7.13.1#可能需要你调整的地方) |
| 7.14.0 | 开始自动保存数据副本，大约要占数据大小 5 倍的磁盘空间。见[数据快照](./data-storage#data-snapshots) |
| 7.15.0 | 玩家进服时可能多一次下载资源包的询问。别的插件可能因此踢出玩家。不需要就[关闭面板](./ui-and-items#turn-off) |
| 7.16.0 | 自己提供面板资源包下载的，要同时更新那份资源包 |
| 7.17.0 | 启动时会把缺少的 `dialog-panel` 和 `item-names` 设置补进 `config.yml`。要改就改已有的行，不要再贴一节，见[界面设置](./ui-and-items#settings) |
| 7.17.0 | 更新模块时可能要转换旧数据。SQLite 和 JSON 会先[另存一份](./data-storage#step-backups)，要留出磁盘空间。MySQL 要自己先备份 |
| 7.18.0 | 第一次启动会把缺少的设置全部补进 `config.yml`。要改就改已有的行，不要再贴一节，见[恢复默认与留空](./configuration#empty-values) |

从 6.x 升级要更换所有模块，见 [UltiTools 6.x 迁移](../advanced/upgrading-to-7#before-upgrade)。

## 模块没有启动 {#not-started}

用 `/ul list` 查看没有启动的模块和插件，以及原因 <Badge type="info" text="7.13+" />：

```text
HelloModule 1.0.0
StatsPlugin 2.1.0（已连接的外部插件）
没有起来的（1）：
  Shop 1.0.0（Shop-1.0.0.jar）
    原因：[ULTI-6003] 模块 'Shop' 需要 Vault，但它没有安装或没有启用；该模块未加载。
    怎么修：先把原因里点名的模块或插件装好、启动成功，再重启服务器。
```

| 现象 | 常见原因 |
|---|---|
| 更新了 JAR，但没有变化 | 模块目录里还有旧的 JAR。日志里有 `ULTI-6021`，只留一个 |
| `ULTI-6020` | 模块需要更新的 UltiTools。升级 UltiTools，或者换用旧版的模块 |
| `ULTI-6011` | 模块和这个 UltiTools 版本不兼容。换用对应版本的模块 |
| `ULTI-6003` | 缺少它需要的插件或模块 |

完整的错误在 `logs/latest.log` 里。

::: warning 把日志发给别人之前
先删掉里面的密码和地址。UltiTools 会遮住一部分，但不是所有写法都认得出来。
:::

用脚本读取 `/ul list` 时，只读 `<名称> <版本>` 格式的行。其他行以后可能会变。

更换 JAR 后要完整重启服务器。不要用服务器的 `/reload` 或插件管理器重载 UltiTools。`/ul reload` 只重读配置和消息。

## 自定义内容的记录 {#custom-content}

有些模块会往游戏里加附魔、标签和数据包。启动日志里有一行写明每个模块加了多少：

```text
模块 'MyModule' 本次启动往游戏里加入了自定义内容：附魔 1 个，标签改动 2 处，数据包 1 个。
```

UltiTools 把这些内容记在 `plugins/UltiTools/bootstrap/contributions.json` 里。你移走模块以后，它会在下次启动时提醒你少了什么。

- 不要修改这个文件，也不要修改 `plugins/UltiTools/bootstrap/datapacks/` 里的 ZIP。它们是自动生成的。
- 文件损坏时，UltiTools 会把它改名留存，再重新记录。这之前已经移走的模块不会再有提醒。
- 模块没能启动，但附魔还在，是正常的：附魔在模块启动之前就加好了。不想要就移走 JAR 再重启。
- 用 `/datapack disable` 关掉的模块数据包，在模块启动失败又恢复以后可能会重新打开。
