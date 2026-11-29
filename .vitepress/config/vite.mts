import {UserConfig} from "vitepress";
import {GitChangelog, GitChangelogMarkdownSection} from "@nolebase/vitepress-plugin-git-changelog/vite";
import {groupIconVitePlugin} from "vitepress-plugin-group-icons";
import llmstxt from "vitepress-plugin-llms";
import {archiveLocaleSearchPlugin} from "./archive-locale-search.mjs";

const viteConfig: UserConfig = {
    vite: {
        plugins: [
            GitChangelog({
                repoURL: () => 'https://github.com/UltiKits/UltiTools-Dev-Doc',
            }),
            GitChangelogMarkdownSection(),
            groupIconVitePlugin(),
            archiveLocaleSearchPlugin(),
            llmstxt({
                generateLLMsTxt: false,
                generateLLMsFullTxt: false,
                excludeIndexPage: false,
                injectLLMHint: false,
            }),
        ],
        css: {
            preprocessorOptions: {
                scss: {
                    api: 'modern-compiler',
                },
            },
        },
        ssr: {
            noExternal: [
                '@nolebase/vitepress-plugin-highlight-targeted-heading',
                '@nolebase/vitepress-plugin-inline-link-preview',
                '@nolebase/vitepress-plugin-git-changelog',
            ],
        }
    }
}

export { viteConfig }
