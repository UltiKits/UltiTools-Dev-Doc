import { defineVersionedConfig } from '@viteplus/versions'
import { withPwa } from '@vite-pwa/vitepress'
import type { PageData } from 'vitepress'

import { pwaConfig } from "./config/pwa.mjs";
import { localeZH } from "./config/locale.zh.mjs";
import { localeEN } from "./config/locale.en.mjs";
import { siteContributor, viteConfig } from "./config/vite.mjs";
import { pageHistory } from "./config/page-history.mjs";
import { markdownConfig } from "./config/markdown.mjs";
import { themeConfig } from "./config/theme.mjs";
import { snapshotVersion } from "./config/sidebar-snapshot.generated.mjs";
import { labelArchiveLocales } from "./config/locale.archive-labels.mjs";
import { dropVersionRoutes } from "./config/version-routes.mjs";
import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'

const locales = { ...localeZH, ...localeEN }

// Any alpha snapshot label (v<X.Y.Z>-SNAPSHOT). The live label itself is derived
// at injection time (scripts/inject-alpha.mjs) and exported as snapshotVersion.
const SNAPSHOT_SEGMENT = /(^|\/)v\d+\.\d+\.\d+-SNAPSHOT\//;
const escapeRegExp = (s: string) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');

export default withPwa(
    // @viteplus/versions 自 2.0.9 起只把 vitepress 写成 peerDependency，依赖树里
    // 只剩根上那一份 1.6.4（2.0.6 曾在 dependencies 里强装一份嵌套的
    // 2.0.0-alpha.16，两份 UserConfig 是不同的名义类型）。那条错误消失了，但
    // defineVersionedConfig 的参数类型 PartialConfigurationType 是对整个
    // UserConfig 做的 DeepPartialType，tsc 仍在下一行报两条错误（2.3.0 实测）：
    //   TS2589 类型实例化过深；
    //   TS2345 rewrites 不兼容：DeepPartialType 把 UserConfig 里
    //          「Record<string, string> | 函数」这个联合映射成了纯对象类型。
    // 两条都出在上游的类型声明里，本文件并不设置 rewrites（由插件自己生成），
    // 运行时不受影响。
    //
    // 用 @ts-expect-error 而不是 as any：前者会在错误消失时自己报
    // 「未使用的指令」，逼人回来删掉；后者会永远沉默。它也只作用于下一行，
    // 本文件其余部分照常被检查。
    // labelArchiveLocales gives archived-version locales the human label of
    // their language, see config/locale.archive-labels.mts. It sits on the same
    // line as defineVersionedConfig, so the directive below covers that line.
    // dropVersionRoutes removes the per-page route table the plugin copies
    // into every versioned nav item, see config/version-routes.mts.
    // @ts-expect-error 上游 DeepPartialType 的两条错误（TS2589、rewrites 的 TS2345）
    dropVersionRoutes(labelArchiveLocales(defineVersionedConfig({
        srcDir: 'docs',
        // PWA 2 从站点配置读取 outDir；绝对路径避免相对 srcDir 再解析一层 docs/。
        outDir: fileURLToPath(new URL('./dist', import.meta.url)),
        lastUpdated: true,
        async transformPageData({ relativePath, filePath, frontmatter }: PageData) {
            if (/(^|\/)guide\/reference\/errors\.md$/.test(relativePath)) {
                frontmatter.outline ??= [2, 2];
            }
            if (!SNAPSHOT_SEGMENT.test(relativePath)) frontmatter.authors ??= [siteContributor];
            // Replaces the date VitePress found: that one is the author date, and
            // in a shallow clone it is the date of the deployed commit.
            return { lastUpdated: (await pageHistory.pageCommit(`docs/${filePath}`))?.time };
        },
        // /api/ is proxied at request time by the Cloudflare Pages Function
        // (functions/api/[[path]].js) and is never a VitePress-rendered page —
        // no docs/src/api/index.md exists or should exist (01-04-PLAN.md D-13/D-14).
        // The dead-link checker resolves a trailing-slash link to "<path>/index",
        // so this ignores exactly that one resolved path and nothing deeper under /api/.
        //
        // The alpha snapshot (e.g. v6.4.0-SNAPSHOT) is alpha's own content, injected at build time
        // (scripts/inject-alpha.mjs). Defects in that content are alpha's own —
        // they're fixed via the framework repo's doc-sync flow, not this site's
        // build — so they must not block a site-class deploy that has nothing to
        // do with the content itself (D-39, 03-CONTEXT.md).
        //
        // VitePress's dead-link checker calls its ignore predicate as
        // ignore(url) — the target URL only, never the linking page
        // (shouldIgnoreDeadLink, node_modules/vitepress/dist/node/
        // chunk-D3CUZ4fa.js). An earlier version of this exemption tried to
        // infer "this link came from SNAPSHOT content" from the URL alone (by
        // checking whether a same-path page existed under
        // docs/archive/v6.3.0-SNAPSHOT/) and claimed in this comment that the
        // result "cannot mask a dead link anywhere else on the site". That
        // claim was false and was caught in code review (03-REVIEW.md CR-01):
        // any absolute link anywhere on the site — latest, or any of the six
        // already-released archived versions — whose target path happened to
        // coincide with a SNAPSHOT-only page (docs/archive/v6.3.0-SNAPSHOT/'s
        // page set diverges from master's by 8 paths as of this writing) would
        // have been silently exempted too, with no CI signal, the moment
        // build:with-alpha ran.
        //
        // The fix moves the provenance into the URL itself instead of trying
        // to infer it: scripts/inject-alpha.mjs now rewrites every absolute
        // body link inside the injected markdown to carry the
        // /v6.3.0-SNAPSHOT/ prefix unconditionally (its own "step 5b", the
        // same technique as its <<< @/../examples/ snippet rewrite, with the
        // same zero-residual assertion). With that in place, a single regex
        // anchored to the SNAPSHOT prefix is exactly scoped by construction —
        // it can only ever match a URL this injection step itself produced —
        // and needs no per-URL filesystem lookup or function predicate.
        // /api/version-wrapper is not a page in this repo and never will be: it is
        // served by functions/api/[[path]].js, which 301s it to the exact
        // VersionWrapper.html of CURRENT_VERSION (D-13). VitePress's dead-link
        // checker runs at build time and cannot see the Pages Function layer, so it
        // reports a link that resolves correctly in production. Ignoring it here is
        // the same escape hatch /api/index already uses one line down, and it keeps
        // D-13's deep link rather than downgrading it to the generic Javadoc index --
        // which matters precisely now, because 6.3.0 is the release that removed
        // VersionWrapper, and a pin to the last release that had it is the only
        // target that still resolves at all.
        // The SNAPSHOT exemption uses the exact label this build injected (none when
        // nothing was injected), not any -SNAPSHOT label: a link from released
        // content to a retired label must still be reported.
        ignoreDeadLinks: [
            /^\/api\/version-wrapper$/,
            /^\/api\/index$/,
            ...(snapshotVersion ? [new RegExp(`^\\/(?:[a-z]{2}\\/)?${escapeRegExp(snapshotVersion)}\\/`)] : []),
        ],
        head: [['link', { rel: 'icon', href: '/favicon.ico' }]],
        // The alpha snapshot is unreleased content injected at build time
        // (scripts/inject-alpha.mjs) — it may change tomorrow, and a reader
        // landing on it from a search result has no way to tell that (D-48,
        // 03-CONTEXT.md), the same direction as Phase 1's D-05 (`/api/*`
        // gets X-Robots-Tag: noindex). vitepress's generateSitemap does
        // `items = await sitemap?.transformItems?.(items) || items` right
        // before writing the stream (node_modules/vitepress/dist/node/
        // chunk-D3CUZ4fa.js, 1.6.4) — item.url is already a full path segment
        // like 'zh/v6.2.4/guide/introduction'. The Chinese archive is served at
        // /{locale}/{version}/..., so the filter has to match the version
        // segment wherever it sits rather than only at the start.
        // This is a new exception, not a continuation of existing behaviour:
        // the six already-released archived versions get neither canonical
        // nor noindex today and are 85% of this sitemap — that's a
        // site-wide SEO decision out of this Phase's scope (03-CONTEXT.md
        // Deferred Ideas), not extended here.
        //
        // Filtering item.url alone is not enough: generateSitemap groups
        // every page sharing the same path across all versions/locales and,
        // when a page has 2+ such siblings, stamps each item with
        // `links: pages2` — the *entire* sibling group, rendered as
        // <xhtml:link rel="alternate"> tags (real-build finding: v6.2.0's
        // own api/ulti-tools-plugin.html item carried an alternate link to
        // v6.3.0-SNAPSHOT/api/ulti-tools-plugin.html even after item.url
        // filtering removed SNAPSHOT's own top-level item). Each surviving
        // item's links array needs the same prefix filter, or SNAPSHOT keeps
        // leaking in through every other version's alternate-language tags.
        //
        // The prefix test has to be locale-aware. Chinese archived pages used to
        // be emitted as `v6.3.0-SNAPSHOT/zh/...`, which a `startsWith('v6.3.0-SNAPSHOT/')`
        // test catches. They are now emitted as `zh/v6.3.0-SNAPSHOT/...`, which it
        // does not: a locale-blind test let 28 Chinese SNAPSHOT <loc> entries into
        // the sitemap (337 -> 365), publishing unreleased content that the filter
        // exists to keep unindexed. Matching the version segment wherever it sits
        // covers both shapes and any locale added later.
        sitemap: {
            hostname: 'https://dev.ultikits.com',
            transformItems: (items) => {
                const redirects = readFileSync(new URL('../docs/public/_redirects', import.meta.url), 'utf8');
                const permanent = new Set(redirects.split(/\r?\n/).map(line => line.trim().split(/\s+/))
                    .filter(([source, , status]) => source.startsWith('/') && status === '301')
                    .map(([source]) => source));

                // Pages serves foo.html with a 308 to /foo, so list the extensionless
                // URL a crawler lands on. Done here rather than with cleanUrls, which
                // would rewrite every internal link on the site as well.
                const canonical = (url: string) => url.replace(/\.html$/, '');

                const include = (url: string) => !SNAPSHOT_SEGMENT.test(url)
                    && !permanent.has(new URL(canonical(url), 'https://dev.ultikits.com').pathname);

                return items
                    .filter((item) => include(item.url))
                    .map((item) => item.links
                        ? { ...item, links: item.links.filter((link) => include(link.url)) }
                        : item
                    )
                    .map((item) => ({
                        ...item,
                        url: canonical(item.url),
                        ...(item.links && { links: item.links.map((link) => ({ ...link, url: canonical(link.url) })) }),
                    }));
            },
        },
        locales,
        markdown: markdownConfig,
        pwa: pwaConfig,
        themeConfig: themeConfig,
        ...viteConfig,
        vite: {
            ...viteConfig.vite,
            resolve: {
                ...viteConfig.vite?.resolve,
                // VitePress's useLangs() lists one language entry per archived
                // version and links to pages that do not exist; every default-theme
                // component that imports it gets this site's version instead
                // (theme/composables/versioned-langs.ts). The pattern matches the
                // relative specifier those components use ('../composables/langs',
                // and './composables/langs' in NotFound.vue) and nothing else.
                alias: [
                    {
                        find: /^\.{1,2}\/composables\/langs(\.js)?$/,
                        replacement: fileURLToPath(new URL('./theme/composables/versioned-langs.ts', import.meta.url)),
                    },
                ],
            },
        },

        versionsConfig: {
            current: 'v7.18.0',
            sources: 'src',
            archive: 'archive',
            // `false`, not an object and not omitted. @viteplus/versions'
            // versionSwitcher() checks exactly this sentinel
            // (dist/index.js: `if(e.versionSwitcher===!1)return;`) to skip
            // auto-injecting its static-label nav group. That group renders
            // VPFlyout with :button="item.text" — a build-time string with no
            // per-page value — so it is structurally incapable of satisfying
            // VER-04 (04-UI-SPEC.md § Version Switcher Contract, "Resolved
            // Implementation Findings"). UtVersionSwitcher.vue, rendered by
            // Layout.vue in the nav bar (desktop) and the screen menu
            // (mobile), replaces it instead.
            versionSwitcher: false
        }
    }), locales))
)
