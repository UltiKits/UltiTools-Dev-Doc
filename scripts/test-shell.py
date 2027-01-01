"""Regression checks against npm run preview, also run from test-archive-heading.py."""
import os
import shutil

from playwright.sync_api import sync_playwright

port = os.getenv("DOCS_PREVIEW_PORT", "4173")
base = f"http://localhost:{port}"


def check_position(page, anchor):
    page.wait_for_function("""id => {
        const target = document.getElementById(id)
        return target && !target.matches('.moved-anchor') && Math.abs(target.getBoundingClientRect().top -
            document.querySelector('.site-header').getBoundingClientRect().bottom - 24) < 2
    }""", arg=anchor, timeout=4000)
    assert page.evaluate("decodeURIComponent(location.hash)") == "#" + anchor


def check_reader(page):
    page.goto(base + "/guide/essentials/data-storage", wait_until="domcontentloaded")
    page.wait_for_selector("#comment", state="attached")
    page.evaluate("scrollTo(0, Math.floor(document.body.scrollHeight * 0.4))")
    y = page.evaluate("scrollY")
    assert y > 1000, "the window must scroll the article"
    page.locator(".toc a[aria-current]").wait_for()
    page.evaluate("""() => {
        const a = document.createElement('a')
        a.href = '/v6.5.0/guide/quick-start.html#create-a-module-metadata-file'
        document.body.append(a)
        a.click()
    }""")
    check_position(page, "create-a-module-metadata-file")
    page.go_back()
    page.wait_for_function("y => Math.abs(scrollY-y)<2", arg=y, timeout=4000)
    page.go_forward()
    check_position(page, "create-a-module-metadata-file")
    page.reload(wait_until="domcontentloaded")
    check_position(page, "create-a-module-metadata-file")
    page.goto(base + "/zh/v6.5.0/guide/advanced/module-eventbus.html#同步发布", wait_until="domcontentloaded")
    check_position(page, "同步发布")
    for _ in range(2):
        page.evaluate("scrollBy(0, 150)")
        page.locator('.toc a[href="#同步发布"]').click()
        check_position(page, "同步发布")


def check_fragments(page):
    path = base + "/guide/essentials/data-storage.html"
    page.goto(path + "#backend-selection", wait_until="domcontentloaded")
    check_position(page, "choosing-a-backend")
    page.goto(path + "#table", wait_until="domcontentloaded")
    page.wait_for_url("**/data/entities.html#table")
    check_position(page, "table")
    # Exercise a valid fragment that is not a CSS selector, with a late image above it.
    page.evaluate("""() => {
        const heading = document.getElementById('column-types')
        heading.id = 'column.types'
        const link = document.createElement('a')
        link.href = '#column.types'
        const image = document.createElement('img')
        image.id = 'late'
        document.querySelector('.vp-doc h1').after(image, link)
        link.click()
    }""")
    check_position(page, "column.types")
    page.evaluate("""async () => {
        const image = document.getElementById('late')
        image.src = "data:image/svg+xml," + encodeURIComponent(
            '<svg xmlns="http://www.w3.org/2000/svg" width="200" height="400"></svg>')
        await image.decode()
    }""")
    page.wait_for_function("document.getElementById('late').height === 400")
    check_position(page, "column.types")


def check_header_focus(page):
    page.goto(base + "/guide/advanced/ioc-container.html", wait_until="domcontentloaded")
    page.wait_for_selector("#comment", state="attached")
    page.locator(".shell-skip").focus()
    page.evaluate("scrollTo(0, 3000)")
    for _ in range(6):
        page.keyboard.press("Tab")
        assert page.locator(".site-header :focus").count() == 1
        assert page.evaluate("scrollY") == 3000, page.evaluate("scrollY")


def check_navigation(page, selector):
    page.goto(base + "/guide/advanced/ioc-container.html", wait_until="domcontentloaded")
    page.wait_for_selector("#comment", state="attached")
    group = page.locator(".rail button").filter(has_text="Release Notes")
    group.click()
    link = page.locator(selector)
    destination = link.evaluate("a => a.href")
    link.press("Enter")
    page.wait_for_url(destination)
    page.wait_for_function('document.querySelector(".rail a[aria-current]")?.href === location.href')
    page.locator(".rail a[aria-current]").wait_for()
    page.keyboard.press("Tab")
    assert page.locator(".shell-skip:focus").count() == 1, page.evaluate("document.activeElement.className")
    assert group.get_attribute("aria-expanded") == "true"


def check_narrow_article(page):
    page.set_viewport_size({"width": 320, "height": 720})
    for path in ("advanced/ioc-container", "essentials/data-storage"):
        page.goto(base + "/guide/" + path + ".html", wait_until="domcontentloaded")
        page.locator(".local-outline").wait_for()
        assert page.locator(".trail > a").evaluate("""a => {
            const range = document.createRange()
            range.selectNodeContents(a)
            return range.getClientRects().length === 1
        }"""), path
        assert page.evaluate("document.documentElement.scrollWidth === innerWidth")
        page.evaluate("scrollTo(0, document.body.scrollHeight)")
        assert page.evaluate("scrollY") > 1000
        page.get_by_role("link", name="Back to top").click()
        page.wait_for_function("scrollY === 0")


def check_menu(page):
    page.set_viewport_size({"width": 320, "height": 720})
    for path in ("/", "/404.html", "/zh/v6.5.0/guide/quick-start.html", "/guide/quick-start.html"):
        page.goto(base + path, wait_until="domcontentloaded")
        trigger = page.locator(".site-menu")
        trigger.press("Enter")
        drawer = page.locator("dialog[open]")
        drawer.wait_for()
        assert page.locator(".site-footer").count() == 1
        for selector in (".UtVersionSwitcher", ".site-locale", ".shell-theme", ".guide-row button",
                         'a[href="/api/"][target="_self"]'):
            assert drawer.locator(selector).first.is_visible(), (path, selector)
        assert page.evaluate("getComputedStyle(document.documentElement).overflowY") == "hidden"
        for _ in range(8):
            page.keyboard.press("Tab")
            assert drawer.evaluate("el => el.contains(document.activeElement)")
            assert page.evaluate("getComputedStyle(document.activeElement).outlineStyle !== 'none'")
        page.keyboard.press("Escape")
        drawer.wait_for(state="hidden")
        assert trigger.evaluate("el => el === document.activeElement")
        if path == "/404.html":
            page.locator(".lost button").press("Enter")
            page.locator(".search-input").wait_for()
            page.keyboard.press("Escape")


def check_static_navigation(browser):
    page = browser.new_page(java_script_enabled=False, viewport={"width": 320, "height": 720})
    page.route("https://**", lambda route: route.abort())
    page.goto(base + "/zh/guide/quick-start.html", wait_until="domcontentloaded")
    assert page.locator('.mast a[href="/api/"][target="_self"]').is_visible()
    assert page.locator(".mast .site-locale").is_visible()
    assert page.locator(".rail .guide-link").last.is_visible()
    assert page.locator(".vp-doc h1").is_visible()
    assert page.evaluate("document.documentElement.scrollWidth === innerWidth")
    page.close()


with sync_playwright() as playwright:
    browser = playwright.chromium.launch(executable_path=shutil.which("chromium"))
    page = browser.new_page(viewport={"width": 1440, "height": 900})
    page.set_default_timeout(6000)
    errors = []
    page.route("https://**", lambda route: route.fulfill(status=200, body=""))
    page.on("pageerror", lambda error: errors.append(str(error)))
    page.on("console", lambda msg: errors.append(msg.text) if "hydration" in msg.text.lower() else None)
    check_reader(page)
    check_fragments(page)
    check_header_focus(page)
    check_navigation(page, '.rail a[href$="/auto-register.html"]')
    check_navigation(page, ".pager-link.next")
    check_narrow_article(page)
    check_menu(page)
    assert not errors, errors
    check_static_navigation(browser)
    browser.close()
