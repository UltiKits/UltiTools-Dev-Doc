"""Run with Python Playwright and Chromium against npm run preview."""
import os
import runpy
import shutil
from pathlib import Path

from playwright.sync_api import sync_playwright

port = os.getenv("DOCS_PREVIEW_PORT", "4173")


def check_home_examples(browser):
    page = browser.new_page(java_script_enabled=False)
    for locale in ("", "zh/"):
        page.goto(f"http://localhost:{port}/{locale}")
        shots = page.locator(".home .panels a")
        assert shots.count() == 3
        assert "3,420" in shots.first.locator("img").get_attribute("alt")
        for link in shots.all():
            assert link.evaluate("a => a.href === a.querySelector('img').src && a.innerText.trim()")
        images = page.locator(".home img")
        assert images.count() == 6
        for image in images.all():
            image.evaluate("img => img.decode()")
            assert image.is_visible() and image.get_attribute("alt")
        snippets = page.locator(".home pre code")
        assert snippets.count() == 6
        for snippet, token in zip(snippets.all(), (
            "PlayerShop", "Node.target", "writeTransaction", "toggles.define",
            "@Placeholder", "assertEquals",
        )):
            assert snippet.is_visible() and token in snippet.text_content(), token
        video = page.locator(".home video")
        assert video.count() == int(locale == "zh/")
        if locale:
            assert video.evaluate("""v => v.controls && v.defaultMuted && !v.autoplay &&
                v.paused && v.preload === 'none' && v.poster && v.getAttribute('aria-label')""")
            response = page.request.get(video.evaluate("v => v.src"))
            assert response.ok and response.body()[4:8] == b"ftyp"
    page.close()


def check_table_scroll(browser):
    page = browser.new_page(viewport={"width": 320, "height": 844})
    page.route("https://**", lambda route: route.abort())
    page.goto(f"http://localhost:{port}/guide/essentials/data-storage.html")
    page.evaluate("document.fonts.ready")
    tables = page.locator("main .vp-doc .table-scroll")
    wide = tables.evaluate_all("els => els.findIndex(el => el.scrollWidth > el.clientWidth)")
    assert wide >= 0, "Expected a wide table at 320px"
    table = tables.nth(wide)
    page.wait_for_function("el => el.tabIndex === 0", arg=table.element_handle())
    table.focus()
    page.keyboard.press("ArrowRight")
    # Setting scrollLeft in a script also works with overflow:hidden.
    page.wait_for_function("el => el.scrollLeft > 0", arg=table.element_handle(), timeout=3000)
    print("Wide table after ArrowRight:", table.evaluate("el => el.scrollLeft"))
    assert table.get_attribute("role") and table.get_attribute("aria-label")
    assert tables.evaluate_all("els => els.every(el => el.scrollWidth > el.clientWidth || el.tabIndex < 0)")
    page.close()


def check_code_width(browser):
    page = browser.new_page()
    page.route("https://**", lambda route: route.abort())
    for locale in ("", "zh/"):
        for version in ("", "v6.5.0/"):
            path = f"/{locale}{version}guide/quick-start.html"
            page.goto(f"http://localhost:{port}{path}", wait_until="domcontentloaded")
            blocks = page.locator(".vp-doc div[class*='language-'] pre")
            block = blocks.first
            block.locator("code").evaluate("code => code.textContent = 'x'.repeat(200)")
            page.evaluate("document.fonts.ready")
            for width in (320, 390, 768):
                page.set_viewport_size({"width": width, "height": 844})
                actual = page.evaluate("document.documentElement.scrollWidth")
                if actual > width:
                    yield f"{path} at {width}px: document width {actual}px"
                if not block.evaluate("""pre => {
                    pre.scrollLeft = 10
                    return pre.scrollLeft > 0 && ['auto', 'scroll'].includes(getComputedStyle(pre).overflowX)
                }"""):
                    yield f"{path} at {width}px: no scrollable long line"
    page.close()


def check_title_width(browser):
    for font in (14, 16, 20):
        page = browser.new_page()
        page.route("https://**", lambda route: route.abort())
        # Media queries use the browser default font size, independent of page CSS.
        session = page.context.new_cdp_session(page)
        session.send("Page.setFontSizes", {"fontSizes": {"standard": font}})
        for locale in ("", "zh/"):
            for version in ("", "v6.5.0/"):
                path = f"/{locale}{version}guide/advanced/ioc-container.html"
                page.goto(f"http://localhost:{port}{path}", wait_until="domcontentloaded")
                bars = page.locator(".vp-code-block-title-bar")
                bars.first.wait_for()
                page.evaluate("document.fonts.ready")
                for width in (590, 600, 620, 639, 640, 650, 700, 799, 801):
                    page.set_viewport_size({"width": width, "height": 844})
                    assert page.evaluate("matchMedia('(min-width: 40rem)').matches") == (width >= 40 * font)
                    actual = page.evaluate("document.documentElement.scrollWidth")
                    case = f"{path} at {width}px with {font}px default"
                    if actual > width:
                        yield f"{case}: document width {actual}px"
                    mismatch = bars.evaluate_all("""bars => {
                        for (const bar of bars) {
                            const title = bar.getBoundingClientRect()
                            const code = bar.nextElementSibling.getBoundingClientRect()
                            if (title.left !== code.left || title.right !== code.right)
                                return [title.left, title.right, code.left, code.right]
                        }
                    }""")
                    if mismatch:
                        yield f"{case}: title {mismatch[:2]}, code {mismatch[2:]}"
                # Simulate a later theme default to check that both margins are explicit.
                page.add_style_tag(content="""
                    .vp-code-block-title-bar, .vp-doc div[class*="language-"] {
                        margin-inline: -24px;
                    }
                """)
                if not bars.evaluate_all("""bars => bars.every(bar =>
                    [bar, bar.nextElementSibling].every(el => {
                        const style = getComputedStyle(el)
                        return style.marginLeft === '0px' && style.marginRight === '0px'
                    }))"""):
                    yield f"{case}: later theme margins overrode the wide layout"
        page.close()


def check_outline_tap(browser):
    page = browser.new_page(viewport={"width": 390, "height": 844}, has_touch=True)
    page.route("https://**", lambda route: route.abort())
    for locale in ("", "zh/"):
        for version in ("", "v6.5.0/"):
            path = f"/{locale}{version}guide/quick-start.html"
            page.goto(f"http://localhost:{port}{path}", wait_until="domcontentloaded")
            dropdown = page.locator(".local-outline")
            button = dropdown.locator("summary")
            button.tap()
            dropdown.locator(".items").wait_for()
            link = dropdown.locator(".outline-link").nth(3)
            expected = link.evaluate("link => link.href")
            box = link.locator("bdi").bounding_box()
            page.touchscreen.tap(box["x"] + box["width"] / 2, box["y"] + box["height"] / 2)
            page.wait_for_url(expected)
            if dropdown.evaluate("el => el.open"):
                yield f"{path}: reached {expected} but outline stayed open"
    page.close()


def check_heading(browser, locale, heading, width):
    page = browser.new_page(viewport={"width": width, "height": 844}, has_touch=True)
    page.goto(f"http://localhost:{port}/{locale}v6.5.0/", wait_until="domcontentloaded")
    page.wait_for_selector(".VersionNoticeBar")
    page.locator(".VPNavBarSearchButton").tap()
    page.locator(".search-input").fill(heading)
    page.locator(".result").filter(has_text=heading).first.tap()
    page.wait_for_url("**/module-eventbus.html#*")
    target = page.locator(f".vp-doc #{heading.lower()}")
    target.wait_for()
    # Wait for the initial scroll and any subsequent frame callbacks to settle.
    page.wait_for_function("window.scrollY > 0")
    page.wait_for_timeout(500)
    top = target.bounding_box()["y"]
    bottom = page.locator(".VersionNoticeBar, .site-header").evaluate_all(
        "els => Math.max(...els.map(el => el.getBoundingClientRect().bottom))"
    )
    assert bottom <= top < 844, f"{heading} at {width}px: heading top {top}, header bottom {bottom}"
    page.close()


def blocked_entries(items):
    return items.evaluate("""panel => {
        panel.scrollTop = 0
        const links = [...panel.querySelectorAll('.outline-link')]
        if (!links.length) return ['missing outline']
        return links.filter(link => {
            const rect = link.getBoundingClientRect()
            if (rect.bottom > panel.getBoundingClientRect().bottom)
                panel.scrollTop += rect.height
            const {x, y, width, height} = link.getBoundingClientRect()
            return !link.contains(document.elementFromPoint(x + width / 2, y + height / 2))
        }).map(link => link.hash)
    }""")


def check_outline(browser, locale):
    page = browser.new_page(has_touch=True)
    page.route("https://**", lambda route: route.abort())
    for version in ("", "v6.5.0/"):
        for guide in ("quick-start", "advanced/ioc-container", "advanced/module-eventbus"):
            path = f"/{locale}{version}guide/{guide}.html"
            for width in (360, 390, 430):
                page.set_viewport_size({"width": width, "height": 844})
                page.goto(f"http://localhost:{port}{path}", wait_until="domcontentloaded")
                dropdown = page.locator(".local-outline")
                dropdown.locator("summary").tap()
                items = dropdown.locator(".items")
                items.wait_for()
                if blocked := blocked_entries(items):
                    yield f"{path} at {width}px: blocked {blocked}"
                if width == 390:
                    # Rotate without reopening the outline or reloading the page.
                    page.set_viewport_size({"width": 844, "height": 390})
                    page.evaluate("() => new Promise(r => requestAnimationFrame(() => requestAnimationFrame(r)))")
                    if blocked := blocked_entries(items):
                        yield f"{path} after rotation: blocked {blocked}"
    page.close()


def check_page_width(browser, locale, scheme):
    page = browser.new_page(color_scheme=scheme)
    page.route("https://**", lambda route: route.abort())
    for version in ("", "v6.5.0/"):
        path = f"/{locale}{version}guide/introduction.html"
        page.goto(f"http://localhost:{port}{path}", wait_until="domcontentloaded")
        page.locator(".VPTeamMembersItem").first.wait_for()
        page.evaluate("document.fonts.ready")
        for width, font in ((320, 16), (390, 16), (768, 16), (320, 24)):
            page.set_viewport_size({"width": width, "height": 844})
            page.evaluate("size => document.documentElement.style.fontSize = size", f"{font}px")
            case = f"{path} {scheme} {width}px at {font}px root"
            actual = page.evaluate("document.documentElement.scrollWidth")
            if actual > width:
                yield f"{case}: document width {actual}px"
            grid = page.locator(".VPTeamMembers > .container")
            fits, rows = grid.evaluate("""grid => {
                const bounds = grid.getBoundingClientRect()
                const cards = [...grid.querySelectorAll('.VPTeamMembersItem')]
                    .map(card => card.getBoundingClientRect())
                return [cards.length === 4 && cards.every(card =>
                    card.width > 0 && card.height > 0 &&
                    card.left >= bounds.left && card.right <= bounds.right),
                    new Set(cards.map(card => card.top)).size]
            }""")
            if not fits or (width < 768 and rows < 2):
                yield f"{case}: four cards fit={fits}, rows={rows}"
    page.close()


def check_release_discussions(browser):
    page = browser.new_page()
    page.route("https://**", lambda route: route.abort())
    for path in ("guide/release-notes/7.12.0", "guide/release-notes/7.12.1",
                 "zh/guide/release-notes/7.12.1", "guide/quick-start"):
        page.goto(f"http://localhost:{port}/{path}", wait_until="domcontentloaded")
        widget = page.locator("#comment")
        if "release-notes" in path:
            assert widget.evaluate("el => [el.mapping, el.term, el.strict]") == ["specific", path, "1"]
        else:
            assert widget.evaluate("el => el.mapping") == "pathname"
    page.close()


with sync_playwright() as playwright:
    browser = playwright.chromium.launch(executable_path=shutil.which("chromium"))
    check_home_examples(browser)
    check_table_scroll(browser)
    check_release_discussions(browser)
    failures = list(check_outline_tap(browser))
    for locale in ("", "zh/"):
        failures.extend(check_outline(browser, locale))
        for scheme in ("light", "dark"):
            failures.extend(check_page_width(browser, locale, scheme))
    assert not failures, "\n" + "\n".join(failures)
    check_heading(browser, "zh/", "同步发布", 390)
    check_heading(browser, "zh/", "同步发布", 320)
    check_heading(browser, "", "Synchronous", 390)
    code_failures = list(check_code_width(browser))
    code_failures.extend(check_title_width(browser))
    assert not code_failures, "\n" + "\n".join(code_failures)
    browser.close()

for script in ("test-navbar.py", "test-shell.py"):
    runpy.run_path(str(Path(__file__).with_name(script)), run_name="__main__")
