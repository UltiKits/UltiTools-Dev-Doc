import { readFileSync, writeFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { pathToFileURL } from 'node:url';

const { KNOWN_VERSIONS } = await import(pathToFileURL(resolve('.vitepress/config/version-pages.generated.mjs')).href);
const file = '.vitepress/dist/404.html';
const html = readFileSync(file, 'utf8');
if (!html.includes('</head>')) throw new Error(`Missing closing head in ${file}`);

const versions = JSON.stringify(KNOWN_VERSIONS.filter((version) => /^v\d+\.\d+\.\d+(?:-SNAPSHOT)?$/.test(version)));
const start = '<script id="version-404-fallback">';
const script = `${start}
  (() => {
    const match = ${String(/^\/(zh\/)?(v\d+\.\d+\.\d+(?:-SNAPSHOT)?)(?:\/(.*))?$/)}.exec(location.pathname);
    if (!match || ${versions}.includes(match[2])) return;
    const rest = match[3] || '';
    if (rest.startsWith('/') || rest.includes('\\\\')) return;
    location.replace('/' + (match[1] || '') + rest + location.search + location.hash);
  })();
</script>`;
const clean = html.replace(/<script id="version-404-fallback">[\s\S]*?<\/script>/, '');
// VitePress ships an empty app container for 404s. Keep both home links
// available when the browser cannot execute the client-side router.
const fallback = '<noscript id="lost-links"><main class="lost"><div>404</div><h1>Page not found / 找不到这个页面</h1><section><a href="/">Home</a><a href="/zh/">中文首页</a></section></main></noscript>';
const page = clean.includes('id="lost-links"') ? clean : clean.replace('</body>', fallback + '</body>');
writeFileSync(file, page.replace('</head>', `${script}</head>`));
