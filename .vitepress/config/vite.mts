import {UserConfig} from "vitepress";
import {GitChangelog, GitChangelogMarkdownSection} from "@nolebase/vitepress-plugin-git-changelog/vite";
import {groupIconVitePlugin} from "vitepress-plugin-group-icons";
import llmstxt from "vitepress-plugin-llms";
import { pageHistory } from "./page-history.mjs";

const repoURL = 'https://github.com/UltiKits/UltiTools-Dev-Doc';

// The only contributor the site names. transformPageData in config.mts lists
// this name on every released page.
export const siteContributor = 'Ling Bao';

// The plugin's own data covers every commit of every page: the names of all
// authors and co-authors, and avatar URLs that contain a hash of their email
// address. This version publishes only the last commit of each page, dated like
// the page footer, and the one contributor above.
function pageChangelog() {
    let data: Promise<string> | undefined;

    async function build() {
        const commits = (await pageHistory.allPageCommits('docs')).map(({ file, commit }) => ({
            paths: [file.slice('docs/'.length)],
            hash: commit.hash,
            date_timestamp: commit.time,
            message: commit.subject,
        }));
        const authors = [{
            name: siteContributor,
            url: 'https://github.com/wisdommen',
            avatarUrl: 'https://github.com/wisdommen.png',
        }];
        // The fields every commit shares are added in the browser, so that the
        // theme script does not repeat them. The plugin builds the commit link.
        return `const shared = ${JSON.stringify({ repo_url: repoURL, authors: [] })};
export default {
    commits: ${JSON.stringify(commits)}.map((commit) => ({ ...shared, ...commit })),
    authors: ${JSON.stringify(authors)},
};`;
    }

    return {
        ...GitChangelog({ repoURL }),
        buildStart: undefined,
        configureServer: undefined,
        load(id: string) {
            return id.startsWith('\0virtual:nolebase-git-changelog') ? data ??= build() : null;
        },
    };
}

const viteConfig: UserConfig = {
    vite: {
        plugins: [
            pageChangelog(),
            GitChangelogMarkdownSection(),
            groupIconVitePlugin(),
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
