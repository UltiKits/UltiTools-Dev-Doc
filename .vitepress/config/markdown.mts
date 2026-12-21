import {MarkdownOptions} from "vitepress";
import {tabsMarkdownPlugin} from "vitepress-plugin-tabs";
import {InlineLinkPreviewElementTransform} from "@nolebase/vitepress-plugin-inline-link-preview/markdown-it";
import {groupIconMdPlugin} from "vitepress-plugin-group-icons";

const markdownConfig: MarkdownOptions = {
    image: {
        lazyLoad: true
    },
    config(md) {
        // Javadoc is served outside VitePress. A target delegates clicks to the browser.
        md.core.ruler.push("javadoc-links", state => {
            for (const block of state.tokens) {
                for (const token of block.children ?? []) {
                    if (token.type === "link_open" && token.attrGet("href")?.startsWith("/api/") && !token.attrGet("target")) {
                        token.attrSet("target", "_self")
                    }
                }
            }
        })
        md.use(tabsMarkdownPlugin)
        md.use(InlineLinkPreviewElementTransform)
        md.use(groupIconMdPlugin)
    }
}

export { markdownConfig }
