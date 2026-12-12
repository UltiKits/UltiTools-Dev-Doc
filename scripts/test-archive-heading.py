"""Run with Python Playwright and Chromium against npm run preview."""
import shutil

from playwright.sync_api import sync_playwright


def check_heading(browser, locale, heading, width):
    page = browser.new_page(viewport={"width": width, "height": 844}, has_touch=True)
    page.goto(f"http://localhost:4173/{locale}v6.5.0/", wait_until="domcontentloaded")
    page.wait_for_function("document.documentElement.style.getPropertyValue('--vp-layout-top-height')")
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
    bottom = page.locator(".VersionNoticeBar, .VPLocalNav").evaluate_all(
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
                page.goto(f"http://localhost:4173{path}", wait_until="domcontentloaded")
                dropdown = page.locator(".VPLocalNavOutlineDropdown")
                dropdown.locator("button[aria-expanded]").tap()
                items = dropdown.locator(".items:not(.flyout-enter-active)")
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
        page.goto(f"http://localhost:4173{path}", wait_until="domcontentloaded")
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


with sync_playwright() as playwright:
    browser = playwright.chromium.launch(executable_path=shutil.which("chromium"))
    failures = []
    for locale in ("", "zh/"):
        failures.extend(check_outline(browser, locale))
        for scheme in ("light", "dark"):
            failures.extend(check_page_width(browser, locale, scheme))
    assert not failures, "\n" + "\n".join(failures)
    check_heading(browser, "zh/", "同步发布", 390)
    check_heading(browser, "zh/", "同步发布", 320)
    check_heading(browser, "", "Synchronous", 390)
    browser.close()
