"""Run with Python Playwright and Chromium against npm run preview."""
import os
import shutil
from playwright.sync_api import sync_playwright

port = os.getenv("DOCS_PREVIEW_PORT", "4173")


def check_navbar(browser, locale, scheme, color):
    page = browser.new_page(color_scheme=scheme)
    page.route("https://**", lambda route: route.abort())
    page.goto(f"http://localhost:{port}/{locale}guide/introduction.html", wait_until="domcontentloaded")
    page.evaluate("document.fonts.ready")
    nav = page.locator(".mast")
    button = nav.locator(".VPNavBarSearchButton")
    for width in (960, 1024, 1120, 1200, 1280, 1440, 1920):
        page.set_viewport_size({"width": width, "height": 900})
        page.mouse.move(0, 0)
        title = nav.locator(".site-brand").bounding_box()
        switcher = nav.locator(".UtVersionSwitcher").bounding_box()
        gap = switcher["x"] - title["x"] - title["width"]
        links = nav.locator(".shell-links").bounding_box()
        search_gap = button.bounding_box()["x"] - links["x"] - links["width"]
        background = button.evaluate("el => getComputedStyle(el).backgroundColor")
        button.hover()
        hover = button.evaluate("el => getComputedStyle(el).backgroundColor")
        overflow = nav.evaluate("""el => Math.max(el.scrollWidth - el.clientWidth,
            document.documentElement.scrollWidth - innerWidth)""")
        expected_gap = 12 if width < 1120 else 16 if width < 1360 else 20
        expected_bg = "rgba(0, 0, 0, 0)" if width < 1120 else color
        if (abs(gap - expected_gap) > 0.5 or search_gap < expected_gap - 0.5
                or background != expected_bg or hover != expected_bg or overflow
                or page.locator(".site-header").bounding_box()["height"] != 64
                or button.locator(".text").is_visible() != (width >= 1120)):
            yield (f"{locale or 'en'} {scheme} {width}px: gap={gap}, search_gap={search_gap}, "
                   f"bg={background}, hover={hover}, overflow={overflow}")
    page.close()


with sync_playwright() as playwright:
    browser = playwright.chromium.launch(executable_path=shutil.which("chromium"))
    failures = []
    for locale in ("", "zh/"):
        failures.extend(check_navbar(browser, locale, "light", "rgb(244, 247, 252)"))
        failures.extend(check_navbar(browser, locale, "dark", "rgb(17, 31, 54)"))
    browser.close()
    assert not failures, "\n" + "\n".join(failures)
