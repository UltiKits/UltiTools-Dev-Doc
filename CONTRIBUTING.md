# 参与本仓库

**外部贡献者请先看[组织的贡献说明](https://github.com/UltiKits/.github/blob/main/CONTRIBUTING.md)（英文），再看本页。** 那里写了提 PR 前要有一个开着的议题、新功能要先等设计被接受、怎么写明用了 AI，以及 PR 提交以后会怎样。本页写的是本仓库自己的分支、写法和构建要求。

本仓库是 UltiTools 开发文档站的源码：VitePress 站点本身，加上它承载的中英双语文档内容。

这两样东西由不同的流程负责，改动前先确定自己在做哪一类。

## 两类改动

| | 站点 | 内容 |
|---|---|---|
| 改什么 | 站点怎么构建、怎么渲染、怎么被检查 | 页面上写了什么 |
| 文件 | `.vitepress/`、`scripts/`、`.github/workflows/`、`package.json`、`examples/pom.xml`、`AGENTS.md` | `docs/src/**/*.md`、`examples/src/**/*.java` |
| 由谁驱动 | 本仓库自己的规划 | 框架仓库 `UltiTools-Reborn` 的改动 |
| 什么时候做 | 需要时 | 框架改动落地的同一个会话内 |

**归属按改动的目的判断，不按它碰了哪些文件。** 新增一个页面需要往 sidebar 加两行，那两行属于内容类改动；重构 sidebar 机制导致每个页面都要调整，那些页面属于站点类改动。

### 站点类改动

站点类改动走本仓库的规划流程，一个改动一个分支一个 PR。

一条硬性要求：**加门禁的同时要把它抓出来的既有违规修到零**。新门禁在 `master` 上必须是绿的，不能靠豁免清单或延后处理来通过。`scripts/check-container-length.sh` 落地时先修掉了 13 处既有违规才接进 CI，是这条的先例。

### 内容类改动

内容类改动由框架侧驱动。框架仓库每落地一个改变已文档化行为的改动，**在同一个会话内**同步到本仓库。

这个时机是刻意的。隔几周再补写，当时为什么这么改、哪些方案被否掉、要对齐哪一行 javadoc，这些都已经拿不回来了。

框架侧审查结束后，在文档配套 PR 上留一条链接到框架 PR 审查记录的评论。

内容类改动允许连带修改承载它所必需的 sidebar 条目，不允许改动 sidebar 的组织方式。

行文规范见 `AGENTS.md`，它是唯一权威源。

## 分支

`master` 是**已发布**内容，dev.ultikits.com 从它部署。`alpha` 是**未发布**内容，对应框架仓库的 `main`。

文档仓库的默认分支是 `alpha`。用 `gh pr create` 时显式指定目标：未发布内容用 `--base alpha`，站点工具链和正式发布用 `--base master`。指向 `master` 的 PR 不会自动关闭 `Closes` 引用的议题，合并后手动关闭。

不直接推 `master`，也不直接推 `alpha`，一律走 PR。

## `alpha` 上可以写什么

可以写未发布的行为，但必须标出它落地的版本（`自 v6.3.0 起`）。

两件事在 `alpha` 上仍然不许做：

- 新增指向未发布 API 的 `<<< @/../examples/...` 引用。`examples/` 编译的是 Maven Central 上的正式版，这类引用在 `alpha` 上就会让 `examples-ci.yml` 变红。
- 改动 `versionsConfig.current` 或 `examples/pom.xml` 的 `<ultitools.version>`。这两个值与 Maven Central 的最新正式版构成三元等式，由 `scripts/check-version-consistency.sh` 守着，只在发版时一起推进。

正式站构建使用 `master` 的工具链，将 `alpha` 的页面注入为 SNAPSHOT 文档。工具链改动合入 `master` 后，立即同步回 `alpha`。若页面依赖构建脚本、npm 依赖、VitePress 配置、主题组件或 `scripts/alpha-script-pages.txt` 的改动，完成同步后再将页面合入 `alpha`。目标为 `alpha` 的 PR 会运行 `Alpha builds on master's toolchain` 检查，用 `master` 的工具链构建该 PR 的页面。

框架 `main` 的版本号处于正式版与下一 SNAPSHOT 之间时，PR 检查不注入 SNAPSHOT。`Alpha builds on master's toolchain` 此时不验证 PR 页面，只构建 `master` 自身的内容；PR 页面仍通过自身工具链执行构建和链接检查。此回退仅用于 PR 检查，分支推送检查和正式站部署仍要求 SNAPSHOT。

## Framework release preparation (as of v6.3.0)

本节有意只用英文撰写（English-first），与框架仓库发布脚本的英文说明保持一致；其余各节仍为中文。

The framework's release entry point is [`.github/scripts/release.sh`](https://github.com/UltiKits/UltiTools-Reborn/blob/main/.github/scripts/release.sh) in UltiTools-Reborn. Run the following commands from the framework checkout, not this documentation repository. Publication requires an explicit maintainer decision; passing UAT does not authorize a release.

These steps describe the 6.3.0 release. The framework repository no longer has an `alpha` branch: version changes reach `main` through pull requests, and the `alpha` → `main` promotion in step 1 no longer exists.

1. Finalize the framework version as `6.3.0` through a feature PR into `alpha`, including the release metadata, before a single `alpha` → `main` promotion. The promotion is a one-way change to the released-layer source and default-branch workflow registration: it needs its own explicit maintainer decision for that exact `alpha` head, separate from and before the later publication decision. Passing checks alone does not authorize it. Complete the configured checks and use a merge commit, not squash, for the authorized promotion. There is no initial content promotion followed by a second version-bump promotion.
2. Keep japicmp's baseline at the published `6.2.5`, with exactly the removal exclusions registered in the removal ledger. Do not empty the exclusions for the formal release, disable japicmp, skip the registry generator, or substitute an unpublished baseline. Unregistered binary incompatibilities still fail `mvn verify`. Only after Central serves 6.3.0 does the next development cycle advance the baseline and retire the old exclusions.
3. After the final source commit, with a clean `main` equal to `origin/main`, prepare the candidate locally:

   ```bash
   .github/scripts/release.sh --prepare <new-retention-dir>
   ```

   The retention directory must not exist and must be outside the checkout, with an existing parent directory. The script runs `mvn -B clean verify` and retains the primary shaded JAR, flattened POM, sources JAR, javadoc JAR, and a GitHub Packages POM derived from the flattened POM, alongside a release manifest recording source, version, byte sizes and SHA-256 digests. It creates no tag or release.
4. Give independent real-machine UAT the retained JAR and manifest, including the JAR path, semantic version, byte size, SHA-256 and source commit. UAT must accept those retained bytes before any publication. An earlier candidate, incidental build or dry-run hash is not acceptance evidence. A changed source or artifact needs a newly prepared and accepted candidate.

   `--uat-receipt` takes the full JSON gates record, not just a UAT verdict. The binding checks in [`release_artifacts.py`](https://github.com/UltiKits/UltiTools-Reborn/blob/main/.github/scripts/release_artifacts.py) require:

   - `schema: "phase21-gates/1"`, `evidence_state: "observed"`, and `release_authorized: false`; `repo` and `source_head` must match the manifest (the prepared `main` commit), `candidate_sha256` must match the retained primary JAR's SHA-256, and `manifest_sha256` must match the manifest file's SHA-256.
   - A non-empty `gates` array of objects keyed by `gate` (each entry is `{"gate": <name>, "status": ...}`), containing exactly one entry for each of `ci`, `codacy`, `codex-review`, `own-review`, `tests`, `uat`, and `verification`, with no unknown or repeated gate names. Each passing entry has `status: "pass"`, `head` equal to the manifest's `source_head`, and `evidence: {path, sha256}` referencing a retained, non-empty regular file (not a symbolic link) whose bytes match that digest. Relative evidence paths resolve beside the receipt.
   - The only alternative statuses are `status: "not-configured"` for `codacy` with `configured: false`, or `status: "quota-skipped"` for `codacy` or `codex-review` with a truthy `provider_message` and `provider_evidence: {path, sha256}` checked as retained evidence above. These alternatives do not undergo the passing-entry `head` and `evidence` checks. UAT cannot be skipped by this helper.
   - The passing `uat` entry additionally has `artifact_sha256` equal to the manifest's primary JAR SHA-256, `independent: true`, `saw_review_output: false`, and `release_authorized: false`.

   These are the helper's binding checks, not a replacement for the full release-evidence validation or proof of what an evidence file says.
5. After acceptance and the explicit publication decision for that manifest, publish the retained files:

   ```bash
   .github/scripts/release.sh --publish-approved <manifest> \
     --authority-receipt <file> --uat-receipt <file> --notes-file <release-notes>
   ```

   `--authority-receipt` takes a JSON receipt with `schema: "phase21-authority/1"`, `evidence_state: "observed"`, `action: "framework-publish"`, `decision: "publish"`, and a non-blank `question`. Its `human_response: {path, sha256}` must reference retained evidence under the same file and digest rules above; the response must be UTF-8 text containing the non-blank `response_decision_quote` verbatim. The receipt's `repo` and `scope.repo` must match the manifest. The scope must match `source_head`, `product_tree`, `version`, and the manifest file's SHA-256 in `manifest_sha256`; `scope.artifacts` must equal the manifest's ordered list of `{bytes, filename, sha256}`. `scope.destinations` must be exactly `["GitHub", "MavenCentral"]`, and `scope.allowed_actions` exactly `["central-publish", "release", "tag"]`. The helper rejects any nested `approved`, `approval`, `authorized`, `is_approved`, or `granted` key whose value is `true`; an approval flag cannot replace the retained human response.

   The script rechecks the receipts, source, remote, version, tag and retained bytes. It refuses mismatching receipts before any tag or release write, and validates them again immediately before the first publication write. It publishes the retained files to GitHub Release without running Maven, and downloads the release again to compare it with the manifest. The `release: published` event triggers `publish-packages.yml`, which consumes the retained files without rebuilding the product. The GitHub Packages job is not controlled by `PUBLISH_TO_CENTRAL`: it publishes the same primary JAR at `com.ultikits:ultitools-api:6.3.0`, using the retained flattened-POM derivative whose only change is the project's lowercase artifactId. Only the Maven Central job is gated by the repository variable `PUBLISH_TO_CENTRAL` being `true`; it publishes the primary, sources and javadoc JARs and the flattened POM at `com.ultikits:UltiTools-API:6.3.0`, with a detached signature for each of those four files. Each job checks its destination first by comparing the served primary JAR and POM with the manifest (the sources and javadoc JARs are not compared): when both are identical the job is a successful no-op, when both are absent the coordinate is published, and a mismatching, partial or unreadable state is refused. Check the applicable publication jobs and verify the served files against the retained candidate.

The older two-promotion procedure and UAT-after-publication order are not used: the formal version must already be in the one promoted source, and an immutable published coordinate must contain the bytes accepted before publication. Rebuilding after acceptance can change ZIP timestamps and SHA-256 even when the source is unchanged. A standalone `--dry-run` does not retain a candidate; running the script without a mode no longer builds and publishes in one step.

Documentation preparation targets `alpha`; `master` remains the released site. Keep the release promotion in [PR #132](https://github.com/UltiKits/UltiTools-Dev-Doc/pull/132) held until Central serves the formal release and the documentation release checks pass. For a major release only, freeze the old pages, examples and sidebar from one pre-release published `master` commit as described below, before changing the documentation's current version. Do not switch `examples/` or its framework dependency to 6.3.0 until Maven Central actually serves that release.

## 文档发布

发版前，在完整克隆中运行以下命令（`git merge-tree --write-tree` 需要 Git 2.38 或更高版本）：

```bash
git fetch origin
git log --oneline origin/alpha..origin/master
git merge-base --all origin/master origin/alpha
git diff --stat origin/alpha...origin/master
git merge-tree --write-tree origin/master origin/alpha
git rev-parse 'origin/alpha^{tree}'
```

`git log` 没有输出时，`master` 上没有 `alpha` 缺少的提交，不需要同步。有输出时也不一定需要：每次发版合并都会在 `master` 上新增一个合并提交，内容却可能没有变化。同时满足以下条件时，直接开发布 PR：

- `git merge-base --all` 只输出一个提交。
- `git diff --stat` 没有输出，即 `master` 的内容与合并基准一致。
- `git merge-tree` 没有报冲突，输出的树哈希与 `git rev-parse` 的输出相同，即发版合并的结果就是 `alpha` 的内容。

`git log` 有输出且任一条件不满足时，先把 `master` 合进 `alpha`。常见情况是合并冲突，或 `master` 上有合并基准之后的内容改动。例如，只修主题的提交先合进 `alpha`，再用 `cherry-pick` 挑进 `master`，两边内容相同，提交却不同，此时 `git diff --stat` 有输出，仍需同步。站点工具链改动合入 `master` 后立即同步回 `alpha`，不等到发版（见「`alpha` 上可以写什么」）。同步步骤：

- 从最新的 `origin/alpha` 切出分支，运行 `git merge --no-ff origin/master`。解决冲突时，保留 `alpha` 上的下一版内容，同时并入 `master` 上的修复。
- 如果 `package-lock.json` 冲突，不手工合并。先用 `git checkout --ours -- package-lock.json` 取 `alpha` 一侧，再运行 `npm install --package-lock-only` 重新生成锁文件。
- 向 `alpha` 开同步 PR，合并时选择 **Create a merge commit**。不要用 squash 或 rebase，否则 `master` 上的提交不会成为 `alpha` 的祖先。

### 每次发版

1. 去掉 `alpha` 上的预发布措辞，确认上一正式版的 `docs-vPREV` Release 及其附件已发布；上一版不再保留页面时，构建依靠这些附件提供它的 `llms` 文件。
2. 确认 Maven Central 已提供新正式版后，一起推进 `versionsConfig.current` 和 `examples/pom.xml` 的 `<ultitools.version>`。在同一提交把新版本追加到 `scripts/released-doc-versions.json`；必需检查会拒绝清单中没有当前版本的提交。同步更新示例及中英文 `guide/quick-start.md`、`guide/advanced/external-plugin-api.md` 中写明的依赖版本，并把新版本（不带 `v`）加入 `scripts/javadoc-io-index.sh` 的 `BACKFILL_VERSIONS`。
3. 先通过 PR 更新 `alpha`，再由 `alpha` 向 `master` 开发布 PR。发布工作流会创建 `docs-vX.Y.Z` Release。
4. 发布后核对站点和 Release 的 6 个附件。不跟随跳转请求新旧两版的 `/vX.Y.Z/llms-full.txt`，两者都应返回 `200` 和 `text/plain`。

### 大版本发版时归档上一条版本线

站点保留当前正式版、每条旧大版本线的最后一个正式版，以及注入构建提供的 SNAPSHOT。其他正式版可从版本切换器的「更早版本（下载）」进入 [GitHub Releases](https://github.com/UltiKits/UltiTools-Dev-Doc/releases) 下载。次版本和补丁版不切归档、不复制侧栏，也不修改归档侧栏映射或检查脚本。

1. 在发布 PR 合入前，记录上一正式版对应的 `master` 提交：`REF=$(git rev-parse origin/master)`。例如发布 `8.0.0` 时，若 `v7.8.1` 是最后一个 7.x 正式版，则在从 `alpha` 切出的分支运行 `ARCHIVE_REF=$REF bash scripts/archive-version.sh v7.8.1`。脚本从该提交冻结页面和示例，并改写示例引用；不要从 `alpha` 工作区手工复制。脚本拒绝未指定、不在 `origin/master` 上或版本号不匹配的提交。
2. 从同一提交复制中英侧栏，在 `sidebar.en.mts` 和 `sidebar.zh.mts` 新增并导出 `sidebarGuideEN_v781` 和 `sidebarGuideZH_v781`，更新两个语言配置的参数以及 `archive-sidebars.mjs` 的映射。已有旧大版本归档（如 `v6.5.0`）不变。
3. 用 `scripts/check-archive-examples.sh` 检查归档中的引用只使用冻结的示例，且目标文件均存在。检查不验证快照来源，侧栏、页面和示例仍须来自同一正式版提交。

不要手工修改错误码和迁移指南的生成内容引用行。归档时，`--freeze` 只展开脚本识别的四条中英文引用。

改名标题或切分归档后，运行 `npm run build`，再运行 `python3 scripts/check-rendered-anchors.py` 检查构建产物。归档页面中的 `/guide/...#heading` 和 `/zh/guide/...#heading` 仍指向当前版本；`scripts/archive-version.sh` 不会改写这类链接。若链接应指向当前版本，更新片段标识；若应指向历史行为，改为相应归档版本的页面和锚点。只修复链接，不改动归档的 API 行为说明。修改后重新构建并检查。

## 构建

```bash
npm install
npm run build
npm run dev
```

**用 npm，不要用 pnpm。** `package-lock.json` 是唯一可信的锁，它把 `markdown-it` 钉在 14.1.1。Cloudflare Pages 的构建镜像装的是 pnpm 8.7.1，读不懂 lockfileVersion 9.0 的 pnpm 锁文件时会静默降级成无锁安装，把 `markdown-it` 解析到 15.0.0，而 `@nolebase/markdown-it-bi-directional-links` 仍在 import 旧版才有的路径，构建随即失败。

**不要写成 `vitepress build docs`。** 传路径参数会改变 root 并找不到配置文件。裸跑 `npm run build`。

### 框架文档包缓存

构建将验证通过的框架 JAR 缓存在 `.vitepress/cache/framework-bundles/`。正式版 JAR 不会过期；SNAPSHOT 每次构建都会解析 Maven 元数据，只复用时间戳版本匹配的 JAR。需要重新下载时，删除 `.vitepress/cache/framework-bundles/` 后重新构建。`docs-ci.yml` 用 `actions/cache` 按正式版本号缓存该目录，只有 `build` job 保存，其余 job 只恢复。

### 页面的最后更新时间

页脚的时间取页面文件最近一次提交的提交时间，等于 `git log -1 --format=%cI -- <文件>`。Cloudflare Pages 使用浅克隆，`npm run build` 会先运行 `scripts/restore-git-history.mjs` 补全历史；补全失败时构建继续，页面不显示时间。GitHub Actions 的浅克隆不补全，其构建产物不含时间。SNAPSHOT 页面，以及正文从框架 JAR 引入的错误码参考和 7.x 迁移指南，也不显示时间。

### 标题、描述和分享卡片

`.vitepress/config/page-meta.mts` 为每一页生成描述、规范网址、中英互指和分享标签。描述取 frontmatter 里的 `description`；没有时取正文开头的一到两句，跳过表格、列表、提示框和代码。开头的句子说不清这一页讲什么时，手写一句 `description`，英文约 70 到 160 个字符，中文约 40 到 80 个字。归档页的标题和描述自动带上版本号。

`scripts/check-page-metadata.mjs` 检查构建产物：标题和描述不为空、不重复、长度合适，规范网址在站点地图里，中英两页互指，分享图存在。分享图的源文件是 `scripts/social-card.html`。

### 机器易读文档

两种构建都在 `.vitepress/dist/` 为站上保留页面的版本生成单页 Markdown、中英文 `llms.txt` 索引和 `llms-full.txt` 全文。英文地址为 `/<版本>/llms.txt` 和 `/<版本>/llms-full.txt`，中文在前面加 `/zh`。例如 `v7.7.0` 的中文全文地址是 `/zh/v7.7.0/llms-full.txt`；注入构建才生成 `/v7.7.1-SNAPSHOT/llms-full.txt` 这类地址。索引中的单页链接使用站点实际路由，当前版的单页链接不带版本号。

即使正式版的页面已移除，该版本的 `llms.txt` 和 `llms-full.txt` 仍在原地址返回 `200`。构建从对应的 `docs-vX.Y.Z` Release 附件取回文件。旧版本的单页 `.md` 地址与 HTML 页面使用同一套通配跳转规则。

SNAPSHOT 退役后，两个文本文件永久重定向到同一版本号的正式版，保留语言和文件名。例如 `/v7.0.0-SNAPSHOT/llms-full.txt` 指向 `/v7.0.0/llms-full.txt`。如果当前构建没有该 SNAPSHOT，也没有对应正式版，地址返回 404，不回退到当前版。

根 `/llms.txt` 列出构建中的所有版本和语言；根 `/llms-full.txt` 与当前版英文全文相同。CI 在普通构建和注入构建后分别运行 `scripts/check-llms-per-version.mjs`，检查产物是否齐全及页面是否归入正确版本和语言。

## 边界

- 不改 `node_modules/`、`.vitepress/dist/`、`.vitepress/cache/`、`dev-dist/`。
- `docs/archive/` 中提交到仓库的内容仅保留每条旧大版本线的最后一个正式版。快照内容冻结；仅当它使全站门禁无法通过时才做最小修复，且不改动描述 API 行为的文字。归档页面引用的示例由 `scripts/archive-version.sh` 冻结在 `examples-archive/<版本>/`，不再引用 `examples/`。
- 本仓库是 public 的。不提交本地绝对路径、token、凭证。
