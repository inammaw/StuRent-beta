"""Check the iPhone install hint, OAuth handoff and Android association without real accounts."""
import os
import subprocess
from urllib.parse import urlsplit, parse_qs
from playwright.sync_api import sync_playwright, expect

url = os.getenv("CAMBUZZ_TEST_URL", "http://127.0.0.1:3096")
server = None
if "CAMBUZZ_TEST_URL" not in os.environ:
    server = subprocess.Popen(["node", "server.mjs"], env=dict(os.environ,
        PORT="3096", HOST="127.0.0.1", ORIGIN=url, STURENT_TEST_FIXTURES="0"))
try:
    with sync_playwright() as pw:
        browser = (pw.webkit.launch() if os.getenv("WEBKIT") else
                   pw.chromium.launch(executable_path="/usr/bin/chromium"))
        for device in ("Safari", "CamBuzzIOS/1.0", "Android"):
            opts = dict(pw.devices["Pixel 5" if device == "Android" else "iPhone 13"])
            opts.pop("default_browser_type", None)
            if device == "CamBuzzIOS/1.0":
                opts["user_agent"] += " " + device
            page = browser.new_page(**opts, service_workers="block")
            page.set_default_timeout(12000)
            errors = []
            page.on("pageerror", lambda exc: errors.append(str(exc)))
            def mock(route):
                if route.request.url.endswith("/settings"):
                    route.fulfill(json={"external":{"google":True}})
                else:
                    route.fulfill(status=200, content_type="text/html", body="Mock identity provider")
            page.route("**/*.supabase.co/**", mock)
            page.goto(url)
            expect(page.locator(".welcome-copy")).to_be_visible()
            # Exercise the same navigation origin and proxy settings as the app.
            manifest, association = page.evaluate("""async () => Promise.all(
                ['/manifest.webmanifest', '/.well-known/assetlinks.json'].map(async path => {
                    const response = await fetch(path);
                    if (!response.ok || response.redirected) throw Error(path);
                    return response.json();
                })
            )""")
            assert manifest["display"] == "standalone"
            assert association[0]["target"]["package_name"] == "app.cambuzz.campus"
            assert page.locator('link[rel="apple-touch-icon"]').evaluate("el => el.href") == url + "/icon-192.png"
            if device == "Safari":
                page.locator(".install-help summary").click()
                expect(page.locator(".install-help p")).to_be_visible()
            else:
                expect(page.locator(".install-help")).to_have_count(0)
            assert page.evaluate("document.documentElement.scrollWidth <= innerWidth")
            page.get_by_role("button", name="Sign in", exact=True).click()
            with page.expect_request("**/auth/v1/authorize?**") as req:
                page.get_by_role("button", name="Continue with Google").click()
            params = parse_qs(urlsplit(req.value.url).query)
            if device == "CamBuzzIOS/1.0":
                assert params["redirect_to"] == ["app.cambuzz.campus://auth/finish"]
                assert params["code_challenge_method"][0].lower() == "s256"
            else:
                assert params["redirect_to"] == [url + "/"]
            assert not errors, errors
            print("PASS", device, flush=True)
            page.close()
        browser.close()
finally:
    if server:
        server.terminate()
        server.wait()
