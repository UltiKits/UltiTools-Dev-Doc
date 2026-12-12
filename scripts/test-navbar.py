"""Run with Python Playwright and Chromium against npm run preview."""
import shutil

from playwright.sync_api import sync_playwright


def check_navbar(browser, locale, scheme, color):
    page = browser.new_page(color_scheme=scheme)
    page.route("https://**", lambda route: route.abort())
    page.goto(f"http://localhost:4173/{locale}guide/introduction.html", wait_until="domcontentloaded")
    page.evaluate("document.fonts.ready")
    nav = page.locator(".VPNavBar.has-sidebar")
    button = nav.locator(".VPNavBarSearchButton")
    # VitePress adds 2rem of inline padding before the desktop search button.
    expected_search_gap = page.evaluate("2 * parseFloat(getComputedStyle(document.documentElement).fontSize)")
    for width in (960, 1024, 1280, 1440, 1920):
        page.set_viewport_size({"width": width, "height": 900})
        page.mouse.move(0, 0)
        title = nav.locator(".VPNavBarTitle a > span").bounding_box()
        switcher = nav.locator(".nav-version-switcher").bounding_box()
        gap = switcher["x"] - title["x"] - title["width"]
        search_gap = button.bounding_box()["x"] - switcher["x"] - switcher["width"]
        background = button.evaluate("el => getComputedStyle(el).backgroundColor")
        button.hover()
        hover = button.evaluate("el => getComputedStyle(el).backgroundColor")
        overflow = nav.evaluate("""el => Math.max(el.scrollWidth - el.clientWidth,
            document.documentElement.scrollWidth - innerWidth)""")
        if (abs(gap - 16) > 0.5 or abs(search_gap - expected_search_gap) > 0.5
                or background != color or hover != color or overflow):
            yield (f"{locale or 'en'} {scheme} {width}px: gap={gap}, search_gap={search_gap}, "
                   f"bg={background}, hover={hover}, overflow={overflow}")
    page.close()


with sync_playwright() as playwright:
    browser = playwright.chromium.launch(executable_path=shutil.which("chromium"))
    failures = []
    for locale in ("", "zh/"):
        failures.extend(check_navbar(browser, locale, "light", "rgba(142, 150, 170, 0.14)"))
        failures.extend(check_navbar(browser, locale, "dark", "rgba(101, 117, 133, 0.16)"))
    browser.close()
    assert not failures, "\n" + "\n".join(failures)
