"""Exercise an exchange at narrow mobile width with two synthetic campus members."""
import os
import subprocess
from playwright.sync_api import sync_playwright, expect
from browser import chromium_executable

url = "http://127.0.0.1:3089"
server = subprocess.Popen(["node", "server.mjs"], env=dict(
    os.environ, HOST="127.0.0.1", PORT="3089", ORIGIN=url, STURENT_TEST_FIXTURES="1"))
try:
    with sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path=chromium_executable())
        page = browser.new_page(viewport={"width":320,"height":740}, reduced_motion="reduce",
                                service_workers="block")
        page.set_default_timeout(15000)
        page.on("dialog", lambda d: d.accept())
        page.goto(url)
        def click(name):
            page.get_by_role("button", name=name, exact=True).first.click()
        def switch(who):
            page.evaluate("""who=>{
              const campus = JSON.parse(sessionStorage.demo);
              campus.me = who;
              sessionStorage.demo = JSON.stringify(campus);
            }""",who)
            page.goto(url + "#/Hive")
            page.reload()
            click("Marketplace")
            click("Requests")
            page.locator(".requestrow").first.click()
        click("Marketplace")
        page.locator(".market-options summary").click()
        page.get_by_label("Available only").check()
        page.locator(".market-options summary").click()
        expect(page.locator(".market-card .copy strong").first).to_be_in_viewport(ratio=1)
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth")
        page.locator(".open").first.click()
        click("Request to acquire")
        expect(page.locator(".market-request")).to_contain_text("pending")
        buyer,owner = page.evaluate("""()=>{
          const s=JSON.parse(sessionStorage.demo);
          return [s.me,s.posts.find(p=>p.id===s.requests[0].post_id).owner]
        }""")
        switch(owner)
        click("Accept")
        click("Complete exchange")
        expect(page.locator(".market-request")).to_contain_text("Exchange complete")
        switch(buyer)
        click("Rate 4 out of 5")
        expect(page.locator(".seller-score")).to_contain_text("4.0")
        expect(page.get_by_label("Rate 4 out of 5")).to_have_count(0)
        browser.close()
        print("PASS marketplace mobile layout, filters, request, exchange and rating")
finally:
    server.terminate()
    server.wait()
