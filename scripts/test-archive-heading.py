"""Run with Python Playwright and Chromium against npm run preview."""
import runpy
import shutil
from pathlib import Path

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


with sync_playwright() as playwright:
    browser = playwright.chromium.launch(executable_path=shutil.which("chromium"))
    check_heading(browser, "zh/", "同步发布", 390)
    check_heading(browser, "zh/", "同步发布", 320)
    check_heading(browser, "", "Synchronous", 390)
    browser.close()

# PR #475 may land after this change. Reuse the running preview when it does.
navbar = Path(__file__).with_name("test-navbar.py")
if navbar.is_file():
    runpy.run_path(str(navbar), run_name="__main__")
