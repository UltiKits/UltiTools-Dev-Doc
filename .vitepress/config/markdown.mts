import {MarkdownOptions} from "vitepress";
import {tabsMarkdownPlugin} from "vitepress-plugin-tabs";
import {InlineLinkPreviewElementTransform} from "@nolebase/vitepress-plugin-inline-link-preview/markdown-it";
import {groupIconMdPlugin} from "vitepress-plugin-group-icons";

// Use the same TextMate scopes in both themes, including embedded languages.
function syntax(type: "light" | "dark", [fg, bg, keyword, annotation, string, number, fn, comment]: string[]) {
    return {
        name: `docs-${type}`, type, fg, bg,
        settings: [
            { settings: { foreground: fg, background: bg } },
            { scope: "keyword, storage", settings: { foreground: keyword } },
            { scope: "constant, entity.name.type, entity.name.tag, meta.annotation, support.type", settings: { foreground: annotation } },
            { scope: "string", settings: { foreground: string } },
            { scope: "constant.numeric", settings: { foreground: number } },
            { scope: "entity.name.function, support.function", settings: { foreground: fn } },
            { scope: "comment", settings: { foreground: comment } },
        ],
    }
}

const markdownConfig: MarkdownOptions = {
    theme: {
        light: syntax("light", ["#244064", "#f6f9fe", "#963981", "#185bbf", "#0c694c", "#914400", "#6e47ac", "#536680"]),
        dark: syntax("dark", ["#e0e9f9", "#0a1222", "#e6a4ff", "#89bbff", "#90dfbd", "#ffc393", "#ffe19c", "#91a6c3"]),
    },
    image: {
        lazyLoad: true
    },
    config(md) {
        // Move keyboard scrolling to the viewport around the native table.
        md.renderer.rules.table_open = (tokens, i, options, _env, self) =>
            '<div class="table-scroll" tabindex="0">' + self.renderToken(tokens, i, options)
        md.renderer.rules.table_close = () => '</table></div>\n'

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
