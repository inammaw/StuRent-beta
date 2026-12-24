"""A committed chat message must not be resent after a failed state refresh."""
import os
import subprocess
from playwright.sync_api import sync_playwright, expect

url = "http://127.0.0.1:3085"
server = subprocess.Popen(["node","server.mjs"], env=dict(
    os.environ, PORT="3085", HOST="127.0.0.1", ORIGIN=url, STURENT_TEST_FIXTURES="0"))
try:
    with sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path="/usr/bin/chromium")
        page = browser.new_page(service_workers="block")
        page.set_default_timeout(15000)
        page.route_web_socket("**/*.supabase.co/**", lambda route: None)
        errors, writes = [], []
        page.on("pageerror", lambda e: errors.append(str(e)))
        def auth(route):
            path=route.request.url.split("?")[0].split("/")[-1]
            if path=="settings":
                return route.fulfill(json={"external":{}})
            if path=="claim_admin":
                return route.fulfill(json=False)
            if path=="token":
                return route.fulfill(json={"access_token":"fixture","refresh_token":"fixture",
                    "expires_in":3600,"token_type":"bearer","user":{"id":"one","email":"a@example.invalid"}})
            route.abort()
        restricted = browser.new_page(service_workers="block")
        restricted.on("pageerror", lambda e: errors.append(str(e)))
        restricted.route("**/*.supabase.co/**", auth)
        restricted.add_init_script("""
            for (const key of ['localStorage','sessionStorage']) {
              Object.defineProperty(window,key,{get(){throw new DOMException('disabled','SecurityError')}})
            }
        """)
        restricted.goto(url)
        expect(restricted.get_by_role("button", name="Sign in", exact=True).first).to_be_visible(timeout=15000)
        restricted.close()
        assert not errors, errors
        print("PASS: sign-in available with browser storage disabled")
        state=dict(me="one",hive="QA",admin=False,demo=False,people=[
            dict(id="one",name="Test"),dict(id="two",name="Lee")],
            posts=[],activity=[],marks=[],requests=[],messages=[
                dict(id="a",sender="two",recipient="one",body="Hello",seen=True,time=1000)])
        def save(route):
            writes.append(route.request.url)
            state["messages"].append(dict(id="b",sender="one",recipient="two",body="On my way",time=2000))
            route.fulfill(json={"ok":True})
        def snapshot(route):
            if writes and not recovered:
                return route.fulfill(status=503,body="Temporary outage",content_type="text/plain")
            route.fulfill(json=state)
        recovered=False
        page.route("**/*.supabase.co/**",auth)
        page.route("**/api/state*",snapshot)
        page.route("**/api/message",save)
        page.goto(url)
        def click(name):
            page.get_by_role("button",name=name,exact=True).first.click()
        click("Sign in")
        page.get_by_label("Email",exact=True).fill("a@example.invalid")
        page.get_by_label("Password",exact=True).fill("fixture-only-password")
        page.locator("dialog button.primary").click()
        click("Messages")
        page.locator(".thread").filter(has_text="Lee").click()
        message=page.get_by_label("Message",exact=True)
        message.fill("On my way")
        click("Send")
        expect(page.locator(".sync-warning")).to_be_visible()
        expect(message).to_have_value("")
        expect(page.get_by_role("button", name="Retry",exact=True)).to_have_count(0)
        recovered=True
        page.locator(".sync-warning").click()
        expect(page.locator("#history")).to_contain_text("On my way")
        expect(page.locator(".sync-warning")).to_have_count(0)
        assert len(writes)==1 and not errors,(writes,errors)
        browser.close()
        print("PASS post-save outage, draft reset and recovery without duplicate send")
finally:
    server.terminate()
    server.wait()
