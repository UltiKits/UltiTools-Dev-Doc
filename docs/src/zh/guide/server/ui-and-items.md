# 界面与物品运维

本页写给服主。它说明对话框面板的资源包、下载失败时怎么办，以及插件欠玩家的物品怎样处理。开发者请看[界面](../advanced/ui-service)和[物品](../essentials/items)。

## 对话框面板 {#panel}

UltiTools 可以把插件的对话框画成带底板和按钮的面板。它需要一个资源包，只对 Java 版 26.3 的玩家有效，自 v7.19.0 起也包括 26.4 和 26.4.1。装了 ViaVersion 时，看玩家自己的客户端版本。下面的玩家看到的是普通对话框，功能相同：

- 使用基岩版或其他版本的玩家。所以服务器是更旧的 Minecraft 版本时，使用同版本客户端的玩家看到的是普通对话框。
- 拒绝下载，或下载失败的玩家。UltiTools 不会因此踢人。

服务器第一次显示对话框或整页界面以后，玩家下次进服会收到下载询问。单独显示的表单不算，所以只用表单的服务器（例如只有登录插件）不会询问。在线的玩家要重新进服。

### 设置 {#settings}

设置写在 `plugins/UltiTools/config.yml` 里。改完执行 `/ul reload`，再让玩家重新进服。

自 v7.17.0 起，UltiTools 启动时会把缺少的 `dialog-panel` 设置补进已有的文件。补的是默认值，原有的行不变。请直接修改文件里已有的行，不要再贴一节。例如设置[颜色](#colors)时，把 `colors: {}` 这一行换掉。更早的版本不会补写，没有这一节时把它加到文件末尾。

```yaml
dialog-panel:
  mode: "auto"
  self-host: true
  url: ""
  controls: "auto"
  controls-url: ""
  animations: true
```

| 设置 | 作用 |
|---|---|
| `mode` | 面板包。`"auto"` 询问玩家下载，`"merged"` 表示你已经把它合进自己的资源包，`"off"` 关闭面板 |
| `self-host` | 是否从游戏端口下载。`false` 时直接用 GitHub |
| `url` | 面板包的镜像地址，写了就只从这里下载 |
| `controls`、`controls-url` | [控件包](#controls-pack)的模式和镜像地址 |
| `animations` | `false` 关闭淡入和加载动画，不要加引号 |

`"off"` 要加引号。模式写错时，日志有一条警告，对应的包会关闭。镜像地址玩家看得到，不要写进密码。镜像上要放原样的 ZIP 文件。

如果你把这一节写在一行里（例如 `dialog-panel: {mode: "off"}`），或用了带点的键（例如 `dialog-panel.mode: "off"`），UltiTools 不会补写，每次启动记一条警告，你的设置照常生效。改成上面这种分行缩进的写法，警告就会消失。

### 下载来源 {#sources}

![正式版的面板包下载顺序。从游戏服务器下载失败后尝试 GitHub，再失败则使用普通对话框。](../advanced/layout/pack-delivery.svg)

默认从玩家进服的地址和端口下载，失败后自动改用 GitHub，玩家不用再点一次同意。快照版没有 GitHub 备用地址。

| 情况 | 做法 |
|---|---|
| 使用 Velocity、BungeeCord 或 PROXY 协议 | 不用设置，正式版直接用 GitHub |
| 线路或高防只允许游戏流量 | 设 `self-host: false` |
| 使用 frp 等隧道，全服看起来是同一个地址 | 会共用 4 个下载名额，超出的改用 GitHub |
| 玩家打不开 GitHub | 自建镜像，填写 `url` 和 `controls-url` |

同一地址连续有 3 名玩家下载不到时，这个地址暂时不再使用。重启服务器，或之后有人下载成功，就会恢复。

### 下载限额 {#download-limits}

游戏端口最多同时处理 32 个下载，每个 IPv4 地址或 IPv6 /64 网段最多 4 个，总速度不超过 10 Mbit/s。两个包合计约 2.1 MB。玩家装上以后，客户端大约多占 200 MB 内存。

### 隐私 {#privacy}

从游戏端口下载用的是明文 HTTP，请求里有玩家名和 UUID，沿途的网络设备看得到。需要加密时，给两个包都配置 HTTPS 镜像。

### 什么时候关闭面板 {#turn-off}

遇到下面的情况，请设 `mode: "off"`：

- 服务器资源包替换了默认字体。
- 代理把旧客户端伪装成 26.3 或更新的版本。
- 别的插件看到玩家拒绝任何资源包就踢人。也可以把两个包都合进自己的资源包，`mode` 和 `controls` 都设为 `"merged"`。

全服强制使用资源包时，UltiTools 不再追加下载询问，请用 `"merged"` 或 `"off"`。

## 合并到自己的资源包 {#merged}

1. 解压与 UltiTools 版本对应的面板包。7.18.0 和 7.19.0 用 [`ultitools-dialog-panel-3.zip`](https://github.com/UltiKits/UltiTools-Reborn/releases/download/v7.18.0/ultitools-dialog-panel-3.zip)。
2. 把整个 `assets/ultitools` 目录复制进去，替换旧的，保留授权文件。
3. 更新下载地址和摘要，设 `mode: "merged"`。

升级 UltiTools 时面板包可能有新版本，要重新合并。旧包缺少新字体，确认框里的字会看不清。框架检查不了你的资源包，所以每次启动和重载都会提示一次，已经合并好就不用管。

## 控件包 {#controls-pack}

控件包让图形边缘更平滑，并让输入框跟随页面颜色。没有它时，输入框是深色的，其他都正常。

它会替换原版的着色器，可能和其他资源包冲突：

| `controls` | 作用 |
|---|---|
| `"auto"` | 默认。服务器有它不认识的着色器包时跳过 |
| `"on"` | 你确认过不冲突，始终发送 |
| `"merged"` | 已经合进自己的包。做法见[合并控件包](#merged-controls) |
| `"off"` | 不使用。出现画面异常时选它，并让玩家重新进服 |

### 合并控件包 {#merged-controls}

v7.18.0 及以前，把 `controls/` 目录和 `pack.mcmeta` 里对应的覆盖层条目复制进自己的包。自 v7.19.0 起，控件包改名为 `ultitools-dialog-controls-2.zip`，多了一个给 Java 版 26.4 用的目录。它在你用的 UltiTools 版本的 GitHub 发布页上。合并的步骤：

1. 把 `controls/` 和 `controls_26_4/` 两个目录都复制到你的包的最上层。里面的着色器不要移到 `assets/minecraft/shaders/`，每种客户端只能用自己的那一套。
2. 把它的 `pack.mcmeta` 里 `overlays.entries` 的两个条目都复制到你的 `pack.mcmeta`。
3. 确认你的 `pack.mcmeta` 里 `pack` 下面的 `min_format` 和 `max_format` 包括 97.1 到 104.0。

你的包还有资源包格式 64 或更低的覆盖层时，`overlays.entries` 的每个条目，包括这两个，可能还要写 `formats`。这种情况没有测试过。

设置了 `controls-url` 时，更新到 7.19.0 后要把那里的文件换成新的。玩家用不了旧文件，输入框会一直是深色。使用默认设置时什么都不用做。

没有合并新包之前，26.3 的玩家看到的不变。26.4 的玩家看到深色的输入框、带锯齿的曲线和小号的加载动画。想在合并之前让所有人都不用平滑控件，就设 `controls: "off"`。

### 和其他资源包的冲突 {#controls-conflicts}

检查冲突时，看其他包的 `assets/minecraft/shaders/core/` 里有没有 `text`、`position_tex_color` 或 `gui`。界面倍率 1 到 4 时有平滑效果。使用控件包时，短动画可能跳动；网络延迟很高时，选中的颜色可能显示错。

## 插件的图片 {#images}

插件可以给页面加图片。玩家直接从插件作者的网站下载，一次最多 8 个包、合计 16,000,000 字节。

```yaml
dialog-panel:
  images:
    disabled: ["module:Star Bay"]
    merged: ["plugin:Harbor"]
```

名字照日志里的写，空格和大小写都要一样。`disabled` 不再下载这个来源的图片。`merged` 表示你已经把它生成的 `assets/uti_…` 目录合进自己的包，不占下载名额。列表格式写错时，所有图片都会关闭。

`mode: "merged"` 时不再下载任何图片，要把需要的都合进去，并逐个写进 `merged`。

## 下载失败 {#failed-downloads}

- 图片没下载到，显示占位图。让玩家重新进服再试。
- 3 名玩家都下载失败，框架暂停这个来源，直到重启或换地址。
- 页面上的字变成方框，多半是别的插件替换了资源包。让玩家重新打开页面，并请那个插件的作者改用 `addResourcePack`。
- 连续三次画不出来，面板会关闭到下次重启。日志里有原因。

页面内容太大时，框架改用文字版，日志指出是哪个插件。这要由插件作者修改。

## 界面颜色 {#colors}

在 `dialog-panel.colors` 里改颜色。颜色要加引号，执行 `/ul reload` 后，下次打开时生效。

```yaml
dialog-panel:
  colors:
    panel: "#203040"
    primary: "#4A86FF"
```

| 键 | 对话框里的作用 | 整页界面里对应的颜色 |
|---|---|---|
| `panel` | 底板 | `background` |
| `button` | 普通按钮 | `surface` |
| `danger-button` | 危险按钮 | 没有 |
| `border` | 边框 | `border` |
| `default` | 普通按钮左侧的色条 | `border` |
| `text` | 正文 | `text` |
| `secondary` | 摘要 | `muted` |
| `detail` | 按钮右侧的小字 | `muted` |
| `primary` | 主要操作、开关、提交按钮 | `accent` |
| `success` | 成功 | `success` |
| `warning` | 警告 | `warning` |
| `status` | 状态文字 | `warning` |
| `danger` | 危险 | `danger` |
| `danger-status` | 危险操作的状态、表单错误 | `danger` |
| `info` | 信息 | `info` |

只要有一项写对了，没有指定颜色的整页界面就改成深色底，再套用你的颜色。一项都没有时，它们是浅色的。两个键对应同一种颜色时，用表里靠前的那个。插件自己指定的颜色不受影响。

## 物品名的语言 {#item-names}

自 v7.17.0 起，插件可以按玩家的语言显示 Minecraft 的物品名。第一次用到某种语言时，服务器从 `piston-meta.mojang.com` 和 `resources.download.minecraft.net` 下载一次，存到 `plugins/UltiTools/item-names`。语言文件约 0.6 MB，另有约 1 MB 的文件清单。没有插件用到时不下载。

平时不用管，下载完成前显示英文。下面的设置会在启动时自动补进已有的 `config.yml`：

```yaml
item-names:
  enabled: true
```

- 不想让服务器下载时，改成 `false` 并执行 `/ul reload`。物品名会一直是英文。
- 下载失败时，日志有一条警告，最早 10 分钟后再试。
- 服务器连不上 Mojang 时，可以自己把 Minecraft 的语言文件放进 `plugins/UltiTools/item-names/custom`，文件名用小写，例如 `zh_cn.json`，再执行 `/ul reload`。
- 更换 Minecraft 版本后会重新下载，旧版本的文件不会自动删除。

## 欠玩家的物品 {#owed-items}

玩家不在线或背包满了时，插件可以把物品存下来，等他下次进服或重生时再发。平时不用管。服务器在发放途中崩溃时，没有人知道玩家拿到了没有，要由你决定。

自 v7.18.0 起，在游戏里执行 `/ul owed` 打开这些发放的列表：

![待发物品页面，显示七条发放中的五条。每一行有玩家、物品和开始时间](./ui-and-items/owed-items.webp)

1. 点一条发放，查看玩家、物品、哪个插件、原因和服务器。
2. 问清玩家有没有拿到，并确认列出的服务器不是还在发放。
3. 点下面两个按钮中的一个，再确认。

| 按钮 | 作用 | 风险 |
|---|---|---|
| `重新发放` | 玩家立即或在下次进服时收到物品 | 玩家其实已经拿到时，会拿到两份 |
| `作废` | 玩家不会收到这些物品 | 玩家其实没有拿到时，就一份都没有了。作废后不能恢复 |

这台服务器还在发放时，没有这两个按钮。打开以后记录变了，就什么都不做，重新显示列表。有没有对话框资源包都能用。

下面的命令作用相同，控制台也能用：

| 命令 | 作用 |
|---|---|
| `/ul owed list` | 列出结果不明的发放：玩家、物品、哪个插件、原因、时间和服务器 |
| `/ul owed redeliver <id>` | 再发一次 |
| `/ul owed void <id>` | 作废，不再发放 |

只有管理员（OP）能打开页面，只有管理员（OP）和控制台能执行命令，没有新的权限。后两条命令会先显示记录，再给你一条带确认码的命令。从面板或 RCON 执行时，结果显示在服务器控制台。

- 记录存在 UltiTools 自己的表 `ultitools_owed_items` 里。已经完成的记录 30 天后，在服务器启动时删除。
- 降回 7.9.0 或更早的版本时，没有发放的物品留在这个表里，不会丢。再装上 7.10.0 或更高版本后继续发放。
- 几台服务器共用一个数据库时，玩家进入哪台，就由哪台发放。各服背包不互通的，不要共用数据库。
- 跨服同步背包、登录前隐藏背包的插件，可能在发放之后换掉整个背包，物品会丢。

## 日志里的提示 {#log-messages}

| 日志 | 含义 |
|---|---|
| `A manual (plugin-induced) save has been detected …` | 插件添加合成配方前保存了玩家数据。可以忽略 |
| `The server has not responded for 10 seconds!`，发生在卸载模块或断开插件时 | 服务器在等插件保存界面里的物品，不是崩溃。请检查那个插件的数据库 |
| `Unsupported panel layout for …` | 某个插件的文字放不进面板，或者悬停文字太多，改用了普通外观。这要由插件作者处理 |
| `Something other than UltiTools changed … of a chest screen` | 另一个插件整理或移动了菜单里的物品，界面已经还原。请检查日志里这名玩家的物品，并让那个插件跳过这些界面 |

自动合成器在插件更换配方后不工作时，执行 `/minecraft:reload`。
