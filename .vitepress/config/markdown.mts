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
            { scope: "storage.modifier.import.java", settings: { foreground: fg } },
            { scope: "storage.type.annotation.java, punctuation.definition.annotation.java", settings: { foreground: annotation } },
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
        md.renderer.rules.table_open = (tokens, i, options, env, self) => {
            const headers = []
            for (let j = i + 1; j < tokens.length && tokens[j].type !== "thead_close"; j++) {
                if (tokens[j].type === "inline") headers.push(tokens[j].content)
            }
            const name = headers.join(", ") || (env.localeIndex === "zh" ? "表格" : "Table")
            return `<div class="table-scroll" role="group" aria-label="${md.utils.escapeHtml(name)}">`
                + self.renderToken(tokens, i, options)
        }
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

        // VitePress strips the bracketed title while rendering a fence. Keep it
        // in the fallback bar when scripting is off and all panels are visible.
        const fence = md.renderer.rules.fence!
        md.renderer.rules.fence = (...args) => {
            const title = args[0][args[1]].info.match(/\[(.*)\]/)?.[1]
            const html = fence(...args)
            return title ? html.replace(/<span class="lang">[^<]*<\/span>/,
                () => `<span class="lang" v-pre>${md.utils.escapeHtml(title)}</span>`) : html
        }
    }
}

export { markdownConfig }
