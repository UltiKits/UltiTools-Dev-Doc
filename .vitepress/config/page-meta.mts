import { existsSync, readFileSync } from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import type { HeadConfig, PageData } from 'vitepress'

const ORIGIN = 'https://dev.ultikits.com'
const DOCS = fileURLToPath(new URL('../../docs/', import.meta.url))

// Any alpha snapshot label (v<X.Y.Z>-SNAPSHOT). The live label itself is derived
// at injection time (scripts/inject-alpha.mjs).
export const SNAPSHOT_SEGMENT = /(^|\/)v\d+\.\d+\.\d+-SNAPSHOT\//

// `width` counts a Chinese character as 1 and a Latin character as 1/2, which
// is how search results measure a line.
const LANGUAGES = {
    en: { ogLocale: 'en_US', min: 100, max: 160, docs: (version: string) => `UltiTools ${version} docs: `, image: 'social-en.png', alt: 'UltiTools, a Java framework for Paper plugins' },
    zh: { ogLocale: 'zh_CN', min: 40, max: 80, docs: (version: string) => `UltiTools ${version} 文档：`, image: 'social-zh.png', alt: 'UltiTools，用于开发 Paper 插件的 Java 框架' },
}
type Language = keyof typeof LANGUAGES

export function textWidth(text: string, language: Language) {
    if (language === 'en') return text.length
    return [...text].reduce((sum, char) => sum + (char.codePointAt(0)! < 0x2000 ? 0.5 : 1), 0)
}

// Cloudflare Pages serves foo.html with a 308 to /foo, so every address this
// site publishes is the extensionless one a crawler lands on. cleanUrls is not
// used, because it would rewrite every internal link on the site as well.
export const canonical = (url: string) => url.replace(/\.(?:html|md)$/, '').replace(/(^|\/)index$/, '$1')

let permanentRedirects: Set<string> | undefined
function isRedirected(url: string) {
    permanentRedirects ??= new Set(readFileSync(path.join(DOCS, 'public/_redirects'), 'utf8')
        .split(/\r?\n/).map((line) => line.trim().split(/\s+/))
        .filter(([source, , status]) => source.startsWith('/') && status === '301')
        .map(([source]) => source))
    return permanentRedirects.has(`/${url}`)
}

/** Whether search engines may list this address; false for snapshots and permanent redirects. */
export const isIndexed = (url: string) => !SNAPSHOT_SEGMENT.test(url) && !isRedirected(canonical(url))

/** `hreflang` links for a page that exists in both languages, given without its `zh/` prefix. */
export function languageLinks(url: string) {
    return [
        { lang: 'en', url },
        { lang: 'zh', url: `zh/${url}` },
        { lang: 'x-default', url },
    ]
}

/** The sitemap entries VitePress made, without unlisted pages and with the same addresses and language links as the pages. */
export function sitemapItems<T extends { url: string, links?: unknown }>(items: T[]) {
    const indexed = items.filter((item) => isIndexed(item.url)).map((item) => ({ ...item, url: canonical(item.url) }))
    const urls = new Set(indexed.map((item) => item.url))
    return indexed.map(({ links: _, ...item }) => {
        const url = item.url.replace(/^zh\//, '')
        return urls.has(url) && urls.has(`zh/${url}`) ? { ...item, links: languageLinks(url) } : item
    })
}

/** Markdown blocks that read as prose, as plain text. Blocks up to the first section heading come first. */
function proseBlocks(markdown: string) {
    const lines = markdown.replace(/\r/g, '').replace(/^---\n[\s\S]*?\n---\n/, '')
        .replace(/<script\b[\s\S]*?<\/script>|<style\b[\s\S]*?<\/style>|<!--[\s\S]*?-->/g, '').split('\n')
    const lead: string[] = []
    const rest: string[] = []
    let blocks = lead
    let block: string[] = []
    let fence = ''
    let containers = 0
    const close = () => {
        const text = block.join('\n')
        block = []
        // Lists, tables, quotes, snippets and the publication line of a release note are not prose.
        if (!text || /^(?:\s*(?:[-*+]|\d+\.)\s|\s*[|>]|<<<|@\[|!\[|Published: |发布日期：)/.test(text)) return
        const plain = plainText(text)
        if (plain) blocks.push(plain)
    }
    for (const line of lines) {
        const marker = line.match(/^\s*(`{3,}|~{3,})/)?.[1]
        if (fence) {
            if (marker?.startsWith(fence)) fence = ''
        } else if (marker) {
            close()
            fence = marker
        } else if (/^\s*:::/.test(line)) {
            close()
            containers += /^\s*:+\s*$/.test(line) ? -1 : 1
        } else if (containers > 0) {
            continue
        } else if (/^#{1,6}\s/.test(line)) {
            close()
            if (/^##/.test(line)) blocks = rest
        } else if (!line.trim()) {
            close()
        } else {
            block.push(line)
        }
    }
    close()
    return { lead, rest }
}

// Marks a link that sends the reader to another page.
const POINTER = '\x01'

function plainText(markdown: string) {
    const code: string[] = []
    return markdown
        .replace(/(`+)([\s\S]*?[^`])\1(?!`)/g, (_, __, text) => `\0${code.push(text) - 1}\0`)
        .replace(/<Badge\b[^>]*\/>|!\[[^\]]*\]\([^)]*\)/g, '')
        .replace(/<\/?[A-Za-z][^>]*>/g, '')
        .replace(/(\bsee |见\s*)\[/gi, `$1${POINTER}[`)
        .replace(/\[([^\]]*)\]\([^)]*\)/g, '$1')
        .replace(/(\*\*|__)(.+?)\1/g, '$2')
        .replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&amp;/g, '&')
        .replace(/\\([\\`*_{}[\]()#+\-.!<>|])/g, '$1')
        .replace(/\0(\d+)\0/g, (_, index) => code[Number(index)])
        .replace(/\s+/g, ' ')
        .trim()
}

/** One or two sentences from the start of a page, or '' when it has no prose. */
export function describe(markdown: string, language: Language, max = LANGUAGES[language].max) {
    const { min } = LANGUAGES[language]
    const { lead, rest } = proseBlocks(markdown)
    const sentences = (lead.length ? lead : rest.slice(0, 1))
        .flatMap((block) => block.split(language === 'zh' ? /(?<=[。！？])\s*/ : /(?<=[.!?])\s+(?=[^a-z])/))
        // A sentence that introduces the next block says nothing without it.
        .filter((sentence) => !/[:：]$/.test(sentence))
    const glue = language === 'zh' ? '' : ' '
    let text = ''
    for (const marked of sentences) {
        if (text && marked.includes(POINTER)) continue
        const sentence = marked.replaceAll(POINTER, '')
        const longer = text ? text + glue + sentence : sentence
        const width = textWidth(text, language)
        // A very short first sentence is worth extending even when the next one has to be cut.
        if (width >= min || (width > min / 2 && textWidth(longer, language) > max)) break
        text = longer
    }
    return shorten(text, language, max)
}

function shorten(text: string, language: Language, max: number) {
    if (textWidth(text, language) <= max) return text
    let short = ''
    for (const word of text.split(language === 'zh' ? /(?<=[，、；])/ : /(?<=\s)/)) {
        if (textWidth(short + word, language) > max - 1) break
        short += word
    }
    return `${short.replace(/[\s,;:，、；：]+$/, '')}…`
}

/**
 * Title, description and head tags of one page. The tags go into the
 * frontmatter, not through transformHead, so that VitePress also replaces them
 * when a reader follows a link inside the site.
 */
export function pageMeta({ relativePath, filePath, frontmatter, title }: PageData, siteTitles: Record<Language, string>) {
    const language: Language = relativePath.startsWith('zh/') ? 'zh' : 'en'
    const { ogLocale, docs, max, image, alt } = LANGUAGES[language]
    const version = filePath.match(/^archive\/(v[^/]+)\//)?.[1]
    const url = canonical(relativePath)

    const prefix = version ? docs(version.slice(1)) : ''
    const source = readFileSync(path.join(DOCS, filePath), 'utf8')
    const room = max - textWidth(prefix, language)
    const own: string = frontmatter.description || describe(source, language, room)
    // A description written for the current version can be too long once the version is in front of it.
    const description = version ? prefix + shorten(own, language, room) : own

    // An archived page has the same heading as the current one.
    const name = title || siteTitles[language]
    const pageTitle = version ? `${name} (${version})` : name
    const titleTemplate = version && (title ? `:title (${version}) | ${siteTitles[language]}` : `:title (${version})`)

    const meta = (property: string, content: string): HeadConfig => ['meta', { property, content }]
    const head: HeadConfig[] = [
        meta('og:type', frontmatter.layout === 'home' ? 'website' : 'article'),
        meta('og:site_name', siteTitles[language]),
        meta('og:title', pageTitle),
        meta('og:description', description),
        meta('og:image', `${ORIGIN}/${image}`),
        meta('og:image:width', '1200'),
        meta('og:image:height', '630'),
        meta('og:image:alt', alt),
        meta('og:locale', ogLocale),
        ['meta', { name: 'twitter:card', content: 'summary_large_image' }],
    ]
    if (isIndexed(relativePath)) {
        head.push(['link', { rel: 'canonical', href: `${ORIGIN}/${url}` }], meta('og:url', `${ORIGIN}/${url}`))
        const counterpart = language === 'zh' ? filePath.replace('/zh/', '/') : filePath.replace(/^(src|archive\/[^/]+)\//, '$1/zh/')
        if (existsSync(path.join(DOCS, counterpart))) {
            head.push(meta('og:locale:alternate', LANGUAGES[language === 'zh' ? 'en' : 'zh'].ogLocale))
            for (const link of languageLinks(url.replace(/^zh\//, ''))) {
                head.push(['link', { rel: 'alternate', hreflang: link.lang, href: `${ORIGIN}/${link.url}` }])
            }
        }
    }
    return {
        description,
        ...(titleTemplate && { titleTemplate }),
        frontmatter: { ...frontmatter, head: [...(frontmatter.head ?? []), ...head] },
    }
}
