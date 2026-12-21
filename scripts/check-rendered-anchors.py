import sys
from html.parser import HTMLParser
from pathlib import Path
from urllib.parse import unquote, urljoin, urlsplit


ORIGIN = 'https://dev.ultikits.com'


class Page(HTMLParser):
    def __init__(self, html):
        super().__init__()
        self.anchors = set()
        self.links = set()
        self.unrouted = []
        self.feed(html)
        self.close()

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        self.anchors.add(attrs.get('id'))
        if tag == 'a':
            self.anchors.add(attrs.get('name'))
            href = attrs.get("href") or ""
            if href.startswith("/api/") and not attrs.get("target"):
                self.unrouted.append((self.getpos()[0], href))
        if tag in ('a', 'area') and '#' in (href := attrs.get('href') or ''):
            self.links.add((self.getpos()[0], href))


def redirects(root):
    file = root / '_redirects'
    if not file.is_file():
        return []
    return [parts[:2] for line in file.read_text(encoding='utf-8').splitlines()
            if (parts := line.split()) and parts[0].startswith('/') and len(parts) >= 2]


def resolve(route, pages, rules):
    visited = set()
    while route not in visited:
        visited.add(route)
        for source, target in rules:
            if route == source:
                break
            prefix = source.removesuffix('*')
            if source.endswith('/*') and route.startswith(prefix):
                target = target.replace(':splat', route[len(prefix):])
                break
        else:
            title = route.rstrip('/')
            candidates = (route, title + '.html', title + '/index.html')
            for candidate in candidates:
                if candidate in pages:
                    return candidate
            return None if route.startswith('/api/') else ''
        url = urlsplit(urljoin(ORIGIN, target))
        if url.netloc != urlsplit(ORIGIN).netloc:
            return None
        route = unquote(url.path)
    return ''


def check(root):
    pages = {'/' + file.relative_to(root).as_posix(): Page(file.read_text(encoding='utf-8'))
             for file in sorted(root.rglob('*.html'))}
    if not pages:
        print(f'check-rendered-anchors: no rendered HTML in {root}', file=sys.stderr)
        return 1
    rules = redirects(root)
    destinations = {}
    checked, broken = 0, 0
    for source, page in pages.items():
        for line, href in page.unrouted:
            broken += 1
            print(f'{source.lstrip("/")}:{line}: {href} (Javadoc needs a target to bypass the router)', file=sys.stderr)
        for line, href in sorted(page.links):
            url = urlsplit(urljoin(ORIGIN + source, href))
            if url.netloc != urlsplit(ORIGIN).netloc or url.scheme not in ('http', 'https'):
                continue
            route = unquote(url.path)
            fragment = unquote(url.fragment.split(':~:', 1)[0])
            if not fragment:
                continue
            if route not in destinations:
                destinations[route] = resolve(route, pages, rules)
            target = destinations[route]
            if target is None or (not target and (root / route.lstrip('/')).is_file()):
                continue
            checked += 1
            if not target or (fragment not in pages[target].anchors and fragment.lower() != 'top'):
                broken += 1
                print(f'{source.lstrip("/")}:{line}: {href} (missing {"anchor in " + target if target else "page"})', file=sys.stderr)
    print(f'check-rendered-anchors: {len(pages)} HTML pages, {checked} anchor links, {broken} broken')
    return int(broken != 0)


if __name__ == '__main__':
    sys.exit(check(Path(sys.argv[1] if len(sys.argv) > 1 else '.vitepress/dist')))
