# 发布模块

本页写给模块作者：用 [`ultikits` 命令](./ultikits-cli)把打好的 JAR 发布到 [UltiCloud](https://panel.ultikits.com/)，之后服主就能用 `/upm` 安装它。UltiCloud 只收模块。发布外部插件，或者[也能放进 `plugins/`](./modules-in-plugins) 的模块，见[在插件站上架](./plugin-sites)。

先[安装 CLI 并登录](./ultikits-cli#身份验证)。

## 准备 ultikits.json {#init}

在工程根目录运行一次：

```bash
ultikits init
```

它会问几个问题，然后写出 `ultikits.json`：

```json
{
  "identifyString": "my-module",
  "name": "MyModule",
  "shortDescription": "一句话简介。",
  "categoryId": 1
}
```

| 字段 | 说明 |
|---|---|
| `identifyString` | 模块在 UltiCloud 上的唯一标识，服主安装时就写它。小写字母开头，可以有数字，中间可以用 `.` 或 `-` 隔开，最多 64 个字符。`my-module` 可以，`my_module` 不行 |
| `name` | 显示的名称，最多 128 个字符 |
| `shortDescription` | 简介，最多 200 个字符 |
| `categoryId` | 分类的数字，不加引号 |

分类：`1` 实用工具，`2` 经济，`3` 世界管理，`4` 社交聊天，`5` 权限安全，`6` 游戏玩法。

## 发布前检查 {#before}

- `plugin.yml` 里有整数的 [`api-version`](./module-versioning#按-api-级别选择版本)。UltiCloud 从 JAR 里读它，没有就不能发布。
- `plugin.yml` 里的版本号是 `1.2.0` 这样的三段数字，比以前的都大，包括待上传和已撤回的。
- 测试已经通过，JAR 就是你测过的那一个，大小不超过 50 MiB。

## 发布一个版本 {#publish}

```bash
mvn clean verify
ultikits publish target/MyModule-1.2.0.jar --changelog "修复了传送失败后仍然扣钱的问题"
```

版本号取自 JAR 里的 `plugin.yml`，其余取自 `ultikits.json`。第一次发布时，CLI 会先创建模块。

同时在 GitHub Release 提供下载时，两边要用同一个文件，不要重新构建。

### 参数 {#options}

参数优先于 `ultikits.json`，`ultikits.json` 优先于 `plugin.yml`。

| 参数 | 作用 |
|---|---|
| `--changelog <文字>` | 这个版本的更新说明，最多 5000 个字符 |
| `--module-version <版本>` | 代替 `plugin.yml` 的版本号 |
| `--id <标识>` | 代替 `identifyString` |
| `--name`、`--short-description` | 只在第一次创建模块时有用。以后要改，用 `ultikits modules update` |
| `-y`、`--yes` | 不再询问确认 |
| `--api-url <网址>` | 连接另一个 UltiCloud 服务，只接受 https |

## 版本的三种状态 {#states}

![一个版本的三种状态。上传没有完成时是待上传，可以用同一个 JAR 重试，也可以在开发者中心删除。上传完成后是已发布，不能再换文件，只能撤回。已撤回的版本不能恢复，版本号也不能再用。](./diagrams/module-version-states.svg)

- **待上传**：上传中断或被拒绝。用同一个 JAR 再运行一次相同的命令就会接着传。JAR 已经改过时，先在[开发者中心](https://panel.ultikits.com/developer)删除这个待上传的版本，或者换一个更高的版本号。
- **已发布**：不能再换文件。发现问题，就改好后发布更高的版本。
- **已撤回**：不能恢复，这个版本号和更低的版本号都不能再用。

网络断开、不知道有没有成功时，先运行 `ultikits versions list <标识>`。列表里有这个版本，就是已经发布了。

## 管理模块 {#modules}

| 命令 | 作用 |
|---|---|
| `ultikits modules list` | 列出你的模块 |
| `ultikits modules info my-module` | 查看分类、最新版本和下载量 |
| `ultikits modules create` | 先创建模块，不发布版本。信息取自 `ultikits.json` |
| `ultikits modules update my-module --short-description "新的简介"` | 修改资料。还可以用 `--name`、`--category-id <数字>`，以及 `--description-file <文件>` 设置详细介绍 |
| `ultikits modules delete my-module` | 删除模块，见下文 |
| `ultikits modules restore my-module` | 恢复 30 天内删除的模块 |

创建、修改、删除和恢复需要管理权限。用 `ultikits login` 在浏览器里登录就有。用开发者密钥时，要先在面板上把它换成管理密钥。

### 删除模块 {#delete}

::: danger 模块会立刻下架
删除后，服主马上就搜不到、装不了它。30 天内可以用 `ultikits modules restore` 恢复，面板上没有恢复按钮。之后永久清除。
:::

CLI 会让你再输入一次模块标识。在脚本里要写 `--yes --confirm my-module`。

## 管理版本 {#versions}

```bash
ultikits versions list my-module
```

它列出已发布和已撤回的版本，不包括待上传的。

想确认发布的就是你手上的文件，查询这个版本，再比较 `sha256`：

```bash
curl --fail-with-body 'https://api.ultikits.com/v1/catalogue/modules/my-module/versions/1.2.0'
sha256sum target/MyModule-1.2.0.jar
```

### 撤回版本 {#withdraw}

```bash
ultikits versions withdraw my-module 1.2.0
```

::: danger 撤回不能恢复
服主不能再安装这个版本，已经下载的不受影响。这个版本号和更低的版本号以后都不能发布。
:::

这条命令需要管理权限。在脚本里要写 `--yes --confirm my-module@1.2.0`。

## 在 CI 里发布 {#ci}

推荐在自己的电脑上发布。要在 GitHub Actions 里发布时，用下面的工作流。它取 GitHub Release 里的 JAR 和说明，不重新构建：

```yaml
name: Publish to UltiCloud

on:
  workflow_dispatch:
    inputs:
      tag:
        description: Release tag, for example v1.2.0
        required: true
        type: string

permissions:
  contents: read

jobs:
  publish:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v7
        with:
          persist-credentials: false
      - uses: actions/setup-node@v7
        with:
          node-version: '24'
      - run: npm install -g @ultikits/cli@4.1.1 --ignore-scripts
      - name: Publish the JAR of the release
        env:
          GH_TOKEN: ${{ github.token }}
          ULTIKITS_TOKEN: ${{ secrets.ULTIKITS_TOKEN }}
          TAG: ${{ inputs.tag }}
        run: |
          jar="MyModule-${TAG#v}.jar"
          gh release download "$TAG" --pattern "$jar" --dir release
          notes="$(gh release view "$TAG" --json body --jq .body)"
          ultikits publish "release/$jar" --yes --changelog "$notes"
```

1. 把 `MyModule` 改成你的 JAR 的名字。
2. 在仓库的 Secrets 里新建 `ULTIKITS_TOKEN`，填开发者密钥。不要写进文件。
3. 第一次发布请在自己的电脑上做。只能上传的密钥不能创建模块。
4. 发布 GitHub Release，附上测过的 JAR。然后打开 **Actions > Publish to UltiCloud > Run workflow**，输入标签。

设置了 `ULTIKITS_TOKEN` 时，CLI 用它，不用 `ultikits login` 保存的凭据。

::: warning 不要改成推送时自动发布
加上 `push` 触发器后，合并一次版本号改动就会发布，而发布不能收回。也不要把 <code v-pre>${{ inputs.tag }}</code> 直接写进 `run:`，输入的内容会被当成命令执行。
:::

## 常见错误 {#troubleshooting}

| 错误 | 怎么办 |
|---|---|
| `未登录：请运行 ultikits login…` | 运行 `ultikits login`，在 CI 里设置 `ULTIKITS_TOKEN` |
| `No JAR file specified and none found in ./target/` | 先运行 `mvn clean package` |
| `Multiple JARs in ./target/` | `target/` 里有多个 JAR，在命令里写明路径。不要用 `*.jar` |
| `Missing required fields` | 运行 `ultikits init`，或用参数给出缺少的字段 |
| `invalid_credential` | 密钥写错了或已过期 |
| `role_required` | 这个账号还不是开发者，先在面板上申请 |
| `key_scope_insufficient` | 密钥只能上传。用 `ultikits login` 登录后再做 |
| `upload_api_level_missing`，或 `Set an integer api-version…` | JAR 根目录的 `plugin.yml` 里没有整数 `api-version`。`'1.19'` 这样的写法不行 |
| `upload_jar_invalid` | 文件不是完整的 JAR，重新构建 |

最后两种错误如果是服务器报告的，会留下一个待上传的版本。改好 JAR 后，先在开发者中心删除它，再发布。
