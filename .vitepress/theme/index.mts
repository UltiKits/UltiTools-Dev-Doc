import DefaultTheme from "vitepress/theme"
import { EnhanceAppContext, useData, useRoute } from 'vitepress'

import { NolebaseInlineLinkPreviewPlugin, } from '@nolebase/vitepress-plugin-inline-link-preview/client'
import { NolebaseGitChangelogPlugin } from '@nolebase/vitepress-plugin-git-changelog/client'
// @ts-ignore
import GitChangelogClientOnly from './components/GitChangelogClientOnly.vue'

import { enhanceAppWithTabs } from 'vitepress-plugin-tabs/client'
import giscusTalk from 'vitepress-plugin-comment-with-giscus'
import vitepressBackToTop from 'vitepress-plugin-back-to-top'
import vitepressNprogress from 'vitepress-plugin-nprogress'
import imageViewer from 'vitepress-plugin-image-viewer';

import 'vitepress-plugin-back-to-top/dist/style.css'
import 'vitepress-plugin-nprogress/lib/css/index.css'
import '@nolebase/vitepress-plugin-highlight-targeted-heading/client/style.css'
import '@nolebase/vitepress-plugin-inline-link-preview/client/style.css'
import '@nolebase/vitepress-plugin-git-changelog/client/style.css'
import 'virtual:group-icons.css'
import 'viewerjs/dist/viewer.min.css';
import './styles/main.css'

import Layout from './Layout.vue'
// @ts-ignore
import DeveloperHome from "./components/home/DeveloperHome.vue"

// noinspection JSUnusedGlobalSymbols
export default {
    ...DefaultTheme,
    Layout,
    enhanceApp: (ctx: EnhanceAppContext) => {
        // This object replaces DefaultTheme.enhanceApp, which is where VitePress
        // registers the global Badge component; run it first or every <Badge>
        // renders as an empty comment node.
        DefaultTheme.enhanceApp?.(ctx)
        ctx.app.provide('DeveloperHome', DeveloperHome)
        vitepressNprogress(ctx)
        enhanceAppWithTabs(ctx.app)
        vitepressBackToTop()
        ctx.app.use(NolebaseInlineLinkPreviewPlugin)
        ctx.app.use(NolebaseGitChangelogPlugin)
        // 必须在 use(NolebaseGitChangelogPlugin) 之后：这一行按同名覆盖插件注册
        // 的全局组件，把 changelog 整块移出服务端渲染。理由与实测见
        // components/GitChangelogClientOnly.vue 的头注释。GitChangelogMarkdownSection
        // 往每个 markdown 里插的是字面量 <NolebaseGitChangelog />，所以覆盖点
        // 就是这个名字。
        ctx.app.component('NolebaseGitChangelog', GitChangelogClientOnly);
    },
    setup() {
        // Get frontmatter and route
        const { frontmatter } = useData();
        const route = useRoute();

        imageViewer(route);

        // The one giscus setup for the whole site (Layout.vue used to run a second
        // one). A fixed `lang` computed here would
        // stay at the first page's language after an in-app locale switch. The
        // plugin instead re-reads <html lang> through `locales` every time it
        // re-creates the widget, which it does on every route change.
        // Giscus strips the final dot suffix from pathname, including patch numbers.
        // Its plugin spreads the options again on navigation, so use live getters.
        const term = () => route.path.replace(/^\//, '').replace(/\.html$/, '');
        const releaseNote = () => /(^|\/)guide\/release-notes\/\d+\.\d+\.\d+$/.test(term());
        // Configuration from https://giscus.app/
        giscusTalk({
            repo: 'UltiKits/UltiTools-Dev-Doc',
            repoId: 'R_kgDOKHynCA',
            category: 'General',
            categoryId: 'DIC_kwDOKHynCM4Cb4Le',
            get mapping(): 'specific' | 'pathname' { return releaseNote() ? 'specific' : 'pathname' },
            get term() { return term() },
            get strict(): '1' | '0' { return releaseNote() ? '1' : '0' },
            inputPosition: 'top',
            lang: 'en',
            locales: { 'zh-CN': 'zh-CN', 'en-US': 'en' },
            lightTheme: 'light',
            darkTheme: 'transparent_dark',
        }, {
            frontmatter, route
        },
            true
        );
    }
}
