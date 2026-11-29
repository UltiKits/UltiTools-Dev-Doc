import { parse, postprocess, preprocess } from 'micromark';

export function absoluteBodyLinks(markdown) {
  const links = [];
  const containers = [];
  for (const [phase, token] of postprocess(parse().document().write(preprocess()(markdown, undefined, true)))) {
    if (token.type === 'link' || token.type === 'image') {
      if (phase === 'enter') containers.push(token.type);
      else containers.pop();
    } else if (phase === 'enter' && token.type === 'resourceDestinationString' && containers.at(-1) === 'link') {
      const { start: { offset: start }, end: { offset: end } } = token;
      const url = markdown.slice(start, end);
      if (/^\/(?!\/)/.test(url)) links.push({ url, start, end });
    }
  }
  return links;
}

export function unversionedPageLink(url) {
  const [pathname] = url.split(/[?#]/, 1);
  const locale = /^\/zh(?:\/|$)/.test(pathname) ? '/zh' : '';
  const path = pathname.slice(locale.length);
  // The API proxy and explicit version links are outside the archive rewrite.
  if (/^\/(?:api(?:\/|$)|v\d+\.\d+\.\d+(?:-SNAPSHOT)?(?:[/.]|$))/.test(path)) return;
  const key = (path.replace(/\.(?:html|md)$/, '').replace(/\/$/, '') || '/index');
  return { locale, path, key: `${locale}${key}`, suffix: url.slice(pathname.length) };
}

export function pageKeys(pages) {
  return new Set(pages.flatMap((page) => [
    `/${page}`,
    ...(page.endsWith('/index') ? [`/${page.slice(0, -'/index'.length)}`] : []),
  ]));
}
