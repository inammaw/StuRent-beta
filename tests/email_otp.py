"""Exercise email OTP with intercepted Supabase endpoints and no outbound email."""
from playwright.sync_api import sync_playwright, expect
from browser import chromium_executable
import sys

def check(browser, url):
    for action in ('Sign in', 'password signup'):
        page = browser.new_page(viewport={'width': 360, 'height': 800}, service_workers='block')
        page.set_default_timeout(8000)
        page.clock.install()
        page.add_init_script("localStorage.setItem('visited','1')")
        errors, calls = [], []
        page.on('pageerror', lambda e: errors.append(str(e)))
        email = 'student@example.invalid'
        def mock(route):
            req = route.request
            path = req.url.split('?')[0].split('/')[-1]
            if path == 'settings':
                return route.fulfill(json={'external': {}})
            if path in ('claim_admin','platform_access'):
                return route.fulfill(json=False)
            body = req.post_data_json
            calls.append((path, body))
            if path == 'verify':
                if body['token'] != '012345':
                    return route.fulfill(status=403, json={'code':'otp_expired','msg':'Expired'})
                return route.fulfill(json={'access_token':'fixture','refresh_token':'fixture','token_type':'bearer',
                                           'expires_in':3600,'user':{'id':'student','email':email}})
            return route.fulfill(json={'id':'student','email':email} if path=='signup' else {})
        page.route('**/*.supabase.co/**', mock)
        page.route('**/api/state*',lambda r:r.fulfill(json={'enroll':True,'application':{
            'status':'new','colleges':[{'id':'1','name':'QA College'}]}}))
        page.goto(url,wait_until='domcontentloaded')
        def click(name):
            page.get_by_role('button',name=name,exact=True).first.click()
        click('Sign in' if action=='Sign in' else 'Create account')
        page.get_by_label('Email',exact=True).fill(email)
        if action=='password signup':
            expect(page.get_by_role('button',name='Email me a code')).to_have_count(0)
            click('Send verification code')
            assert not calls
            page.get_by_label('Password',exact=True).fill('test-only-password')
            page.get_by_label('Confirm password',exact=True).fill('not-the-same-password')
            click('Send verification code')
            expect(page.locator('dialog [role=alert]')).to_contain_text('Passwords do not match')
            assert not calls
            page.get_by_label('Confirm password',exact=True).fill('test-only-password')
            page.locator('dialog button.primary').click()
        else:
            click('Email me a code')
        code = page.get_by_label('Email code')
        expect(code).to_be_visible()
        if action!='password signup':
            assert calls[0][0]=='otp' and calls[0][1]['create_user'] is False
        else:
            assert calls[0][0]=='signup' and calls[0][1]['password']=='test-only-password'
        assert page.evaluate('document.documentElement.scrollWidth<=innerWidth')
        code.fill('999999')
        click('Verify code')
        expect(page.locator('dialog [role=alert]')).to_contain_text('Invalid or expired')
        expect(page.get_by_role('button',name='Resend in',exact=False)).to_be_disabled()
        page.clock.fast_forward(61000)
        click('Resend code')
        expect(page.locator('dialog [role=status]').last).to_contain_text('New code requested')
        assert calls[-1][0]==('resend' if action=='password signup' else 'otp')
        expect(code).to_have_value('')
        code.fill('012345')
        click('Verify code')
        expect(page.get_by_text('Join your college',exact=True)).to_be_visible()
        assert calls[-1][1]['type']=='email' and calls[-1][1]['email']==email
        assert not errors, errors
        page.close()
        print('PASS',action,flush=True)

if __name__ == '__main__':
    with sync_playwright() as pw:
        browser=pw.chromium.launch(executable_path=chromium_executable())
        check(browser,sys.argv[1])
        browser.close()
