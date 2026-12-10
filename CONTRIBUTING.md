# 参与本仓库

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

`master` 是**已发布**内容，dev.ultikits.com 从它部署。`alpha` 是**未发布**内容，对应框架仓库的 `alpha`。

两者的默认分支都指向已发布那一层，所以 `gh pr create` 不带 `--base` 会开到错的分支。**始终显式写 `--base alpha`。**

不直接推 `master`，也不直接推 `alpha`，一律走 PR。

## `alpha` 上可以写什么

可以写未发布的行为，但必须标出它落地的版本（`自 v6.3.0 起`）。

两件事在 `alpha` 上仍然不许做：

- 新增指向未发布 API 的 `<<< @/../examples/...` 引用。`examples/` 编译的是 Maven Central 上的正式版，这类引用在 `alpha` 上就会让 `examples-ci.yml` 变红。
- 改动 `versionsConfig.current` 或 `examples/pom.xml` 的 `<ultitools.version>`。这两个值与 Maven Central 的最新正式版构成三元等式，由 `scripts/check-version-consistency.sh` 守着，只在发版归档时一起推进。

正式站构建使用 `master` 的工具链，将 `alpha` 的页面注入为 SNAPSHOT 文档。若页面依赖构建脚本、npm 依赖、VitePress 配置、主题组件或 `scripts/alpha-script-pages.txt` 的改动，先把工具链改动合入 `master`，立即同步回 `alpha`，再将页面合入 `alpha`。目标为 `alpha` 的 PR 会运行 `Alpha builds on master's toolchain` 检查，用 `master` 的工具链构建该 PR 的页面。

## Framework release preparation (as of v6.3.0)

本节有意只用英文撰写（English-first），与框架仓库发布脚本的英文说明保持一致；其余各节仍为中文。

The framework's release entry point is [`.github/scripts/release.sh`](https://github.com/UltiKits/UltiTools-Reborn/blob/alpha/.github/scripts/release.sh) in UltiTools-Reborn. Run the following commands from the framework checkout, not this documentation repository. Publication requires an explicit maintainer decision; passing UAT does not authorize a release.

1. Finalize the framework version as `6.3.0` through a feature PR into `alpha`, including the release metadata, before a single `alpha` → `main` promotion. The promotion is a one-way change to the released-layer source and default-branch workflow registration: it needs its own explicit maintainer decision for that exact `alpha` head, separate from and before the later publication decision. Passing checks alone does not authorize it. Complete the configured checks and use a merge commit, not squash, for the authorized promotion. There is no initial content promotion followed by a second version-bump promotion.
2. Keep japicmp's baseline at the published `6.2.5`, with exactly the removal exclusions registered in the removal ledger. Do not empty the exclusions for the formal release, disable japicmp, skip the registry generator, or substitute an unpublished baseline. Unregistered binary incompatibilities still fail `mvn verify`. Only after Central serves 6.3.0 does the next development cycle advance the baseline and retire the old exclusions.
3. After the final source commit, with a clean `main` equal to `origin/main`, prepare the candidate locally:

   ```bash
   .github/scripts/release.sh --prepare <new-retention-dir>
   ```

   The retention directory must not exist and must be outside the checkout, with an existing parent directory. The script runs `mvn -B clean verify` and retains the primary shaded JAR, flattened POM, sources JAR, javadoc JAR, and a GitHub Packages POM derived from the flattened POM, alongside a release manifest recording source, version, byte sizes and SHA-256 digests. It creates no tag or release.
4. Give independent real-machine UAT the retained JAR and manifest, including the JAR path, semantic version, byte size, SHA-256 and source commit. UAT must accept those retained bytes before any publication. An earlier candidate, incidental build or dry-run hash is not acceptance evidence. A changed source or artifact needs a newly prepared and accepted candidate.

   `--uat-receipt` takes the full JSON gates record, not just a UAT verdict. The binding checks in [`release_artifacts.py`](https://github.com/UltiKits/UltiTools-Reborn/blob/alpha/.github/scripts/release_artifacts.py) require:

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

Documentation preparation targets `alpha`; `master` remains the released site. Keep the release promotion in [PR #132](https://github.com/UltiKits/UltiTools-Dev-Doc/pull/132) held until Central serves the formal release and the documentation release checks pass. Freeze the old pages, examples and sidebar from one pre-release published `master` commit as described below, before changing the documentation's current version. Do not switch `examples/` or its framework dependency to 6.3.0 until Maven Central actually serves that release.

## 发版归档

发版时把上一个正式版的文档切成 `docs/archive/<版本>/`。**用脚本，不要手工 `cp -r`**，也不要从 `alpha` 的工作区切：`alpha` 已经带着下一个版本的页面和示例，从那里切出来的 v6.2.5 归档会含有 6.3.0 才有的页面。

脚本从**同一个提交**读取页面和示例（`git archive`），复制到 `docs/archive/<版本>/`，把页面引用的每个示例冻结到 `examples-archive/<版本>/`（不是 Maven 模块，不编译），并把归档页面里的 `<<< @/../examples/` 改写为 `<<< @/../examples-archive/<版本>/`。原因：`examples/` 随每次发版变化，归档页面如果继续引用它，就会在归档之后被改写。v6.2.4 的归档实测有 78 个示例文件，其中 11 个在切出之后已经变了。

发版前先运行 `git fetch origin`。如果 `git log --oneline origin/alpha..origin/master` 有输出，说明 `master` 上有 `alpha` 没有的提交，需要先把 `master` 合进 `alpha`。例如，只修主题的提交先合进 `alpha`，再用 `cherry-pick` 挑进 `master`，两边内容相同，提交却不同。用 `git merge-tree --write-tree origin/master origin/alpha` 预查发版合并时，如果报冲突，也先按以下步骤同步：

- 从最新的 `origin/alpha` 切出分支，运行 `git merge --no-ff origin/master`。解决冲突时，保留 `alpha` 上的下一版内容，同时并入 `master` 上的修复。
- 如果 `package-lock.json` 冲突，不手工合并。先用 `git checkout --ours -- package-lock.json` 取 `alpha` 一侧，再运行 `npm install --package-lock-only` 重新生成锁文件。
- 向 `alpha` 开同步 PR，合并时选择 **Create a merge commit**。不要用 squash 或 rebase，否则 `master` 上的提交不会成为 `alpha` 的祖先。

按下面四步依次执行，没有第二条路径：

1. 在发版的 `alpha` → `master` 合并**之前**记下提交：`REF=$(git rev-parse origin/master)`。合并之后 `master` 已经带着新版本的页面，再取就晚了。
2. 在从 `alpha` 切出的分支上，用这个提交切归档：`ARCHIVE_REF=$REF bash scripts/archive-version.sh v6.2.5`。没有设置 `ARCHIVE_REF` 以退出码 2 拒绝；不在 `origin/master` 上的提交、`examples/pom.xml` 或 `versionsConfig.current` 与归档版本不一致的提交，都会被拒绝；中途失败会清掉已写入的部分，可以直接重试。
3. 从**同一个提交**取 sidebar 快照：`sidebarGuide*_v625` 的字面量来自 `git show $REF:.vitepress/config/sidebar.en.mts` 和 `sidebar.zh.mts`，不要从 `alpha` 的 sidebar 复制。同时手工更新两处版本清单：`scripts/javadoc-io-index.sh` 的 `BACKFILL_VERSIONS`，以及 `scripts/check-sidebar-links.sh` 里各个 sidebar 常量的版本参数。
4. 确认 Maven Central 已实际提供新正式版后，最后才推进版本三元等式：`versionsConfig.current`、`examples/pom.xml` 的 `<ultitools.version>`、示例源码。Central 尚未提供该版本时，保留原值，不提前切换示例。同一步把页面里写死的依赖版本改成新正式版：`guide/quick-start.md` 的 Maven 与 Gradle 片段、`guide/advanced/external-plugin-api.md` 的 Maven 片段，中英各一份。可以用 `grep -rn "<version>6\.\|UltiTools-API:6\." docs/src` 查残留。

脚本不改 `.vitepress/config*`、sidebar 常量、两处版本清单和 `examples/pom.xml`，这些是第 3、4 步的手工部分。`docs-ci.yml` 的 `archive-examples` job 运行 `scripts/check-archive-examples.sh`：`docs/archive/` 下出现任何 `<<< @/../examples/` 引用，或 `examples-archive/` 引用指向不存在的文件，都会变红。这个 job 只检查引用，检查不出归档页面的内容是否来自正确的提交，所以第 1、2 步的顺序靠本节保证。

## 构建

```bash
npm install
npm run build
npm run dev
```

**用 npm，不要用 pnpm。** `package-lock.json` 是唯一可信的锁，它把 `markdown-it` 钉在 14.1.1。Cloudflare Pages 的构建镜像装的是 pnpm 8.7.1，读不懂 lockfileVersion 9.0 的 pnpm 锁文件时会静默降级成无锁安装，把 `markdown-it` 解析到 15.0.0，而 `@nolebase/markdown-it-bi-directional-links` 仍在 import 旧版才有的路径，构建随即失败。

**不要写成 `vitepress build docs`。** 传路径参数会改变 root 并找不到配置文件。裸跑 `npm run build`。

### 机器易读文档

两种构建都在 `.vitepress/dist/` 生成单页 Markdown，以及每个版本和语言的 `llms.txt` 索引、`llms-full.txt` 全文。英文地址为 `/<版本>/llms.txt` 和 `/<版本>/llms-full.txt`，中文在前面加 `/zh`。例如当前版中文全文是 `/zh/v7.1.0/llms-full.txt`；注入构建才提供 `/v7.2.0-SNAPSHOT/llms-full.txt` 这类 SNAPSHOT 地址。索引中的单页链接使用站点实际路由，当前版的单页链接不带版本号。

SNAPSHOT 退役后，两个文本文件永久重定向到同一版本号的正式版，保留语言和文件名。例如 `/v7.0.0-SNAPSHOT/llms-full.txt` 指向 `/v7.0.0/llms-full.txt`。如果当前构建没有该 SNAPSHOT，也没有对应正式版，地址返回 404，不回退到当前版。

根 `/llms.txt` 列出构建中的所有版本和语言；根 `/llms-full.txt` 与当前版英文全文相同。CI 在普通构建和注入构建后分别运行 `scripts/check-llms-per-version.mjs`，检查产物是否齐全及页面是否归入正确版本和语言。

## 边界

- 不改 `node_modules/`、`.vitepress/dist/`、`.vitepress/cache/`、`dev-dist/`。
- 不手改 `docs/archive/`。那是发版时由版本化机制切分的历史快照，内容冻结；仅当它使全站门禁无法通过时才做最小修复，且不改动描述 API 行为的文字。归档页面引用的示例由 `scripts/archive-version.sh` 冻结在 `examples-archive/<版本>/`，不再引用 `examples/`。
- 本仓库是 public 的。不提交本地绝对路径、token、凭证。
