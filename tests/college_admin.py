"""Exercise public requests, college selection and main-admin workflows using local fixtures."""
import os
import subprocess
from playwright.sync_api import sync_playwright, expect
from browser import chromium_executable

url = 'http://127.0.0.1:3095'
server = subprocess.Popen(['node','server.mjs'], env=dict(os.environ, PORT='3095',
    HOST='127.0.0.1',ORIGIN=url,STURENT_TEST_FIXTURES='0'))
try:
    with sync_playwright() as pw:
        browser=pw.chromium.launch(executable_path=chromium_executable())
        for role in ('applicant','owner','campus'):
            page=browser.new_page(viewport={'width':360 if role!='campus' else 1180,'height':840},service_workers='block')
            page.set_default_timeout(10000)
            errors, actions, requests = [], [], []
            page.on("pageerror", lambda e:errors.append(str(e)))
            page.on("dialog",lambda d:d.accept())
            page.route_web_socket("**/*.supabase.co/**",lambda r:None)
            colleges=[dict(id='east',name='City College of Technology',city='East',status='open',pending=2,students=4),
                      dict(id='west',name='City College of Technology',city='West',status='open',pending=0,students=6)]
            queue=[dict(id='req',name='South Institute',city='South',contact='new@example.invalid',
                        website='https://south.example.edu',submitted='2026-01-01')]
            def auth(route):
                req=route.request
                path=req.url.split('?')[0].split('/')[-1]
                if path=='settings':return route.fulfill(json={'external':{}})
                if path=='claim_admin':return route.fulfill(json=False)
                if path=='platform_access':return route.fulfill(json=role=='owner')
                if path=='token':
                    return route.fulfill(json=dict(access_token='fixture',refresh_token='fixture',
                        expires_in=3600,token_type='bearer',user=dict(id='one',email='test@example.invalid')))
                if path=='request_college':
                    requests.append(req.post_data_json)
                    return route.fulfill(status=204)
                if path=='college_control':
                    assert role=='owner'
                    body=req.post_data_json
                    op,args=body['op'],body['args']
                    actions.append(op)
                    if op=='overview':return route.fulfill(json=dict(colleges=colleges,requests=queue,audit=[]))
                    if op=='approve':
                        assert args.pop('request')==queue.pop()['id']
                        colleges.append(dict(**args,id='south',status='open',pending=0,students=0))
                        return route.fulfill(json={'id':'south'})
                    if op=='create':
                        colleges.append(dict(**args,id='new',status='open',pending=0,students=0))
                    if op=='reserve':
                        colleges[-1].update(reserved=args['email'],expires='2030-01-01')
                    if op=='candidates':return route.fulfill(json=[dict(id='member',display_name='Jay',username='jay123')])
                    if op=='appoint':
                        assert args==dict(college='new',student='member')
                        colleges[-1].update(admin='Jay',adminId='member',email='jay@example.invalid',until='2030-01-01',reserved=None)
                    if op=='paused':colleges[-1]['status']='paused'
                    return route.fulfill(json={'id':'new'})
                return route.fulfill(json=[])
            page.route("**/*.supabase.co/**",auth)
            state=dict(enroll=True,application=dict(status='new',colleges=colleges)) if role=='applicant' else dict(
              me='one',hive='East',admin=True,demo=False,people=[dict(id='one',name='Jay')],posts=[],marks=[],activity=[],messages=[],requests=[])
            page.route("**/api/state*",lambda r:r.fulfill(json=state))
            page.goto(url)
            def click(name):
                page.get_by_role("button",name=name,exact=True).first.click()
            def fill(key,value):
                page.locator('[name='+key+']').first.fill(value)
            def fits():
                assert page.evaluate('document.documentElement.scrollWidth<=innerWidth')
            try:
                if role=='applicant':
                    click('Create account')
                    page.locator('.auth-dialog .college-link').click()
                    fill('college_name','North College')
                    fill('city_name','Kochi')
                    fill('site','https://college.example.edu')
                    page.locator('[aria-labelledby=request-title] input[name=email]').fill('contact@example.invalid')
                    click('Submit request')
                    expect(page.get_by_text('Request received.',exact=False)).to_be_visible()
                    click('Done')
                    assert requests[0]['college_name']=='North College'
                    page.keyboard.press('Escape')
                click('Sign in')
                expect(page.locator('.auth-dialog .college-link')).to_be_visible()
                page.locator('.auth-dialog input[name=email]').fill('test@example.invalid')
                page.locator('.auth-dialog input[name=password]').fill('fixture-only-password')
                page.locator('.auth-dialog button.primary').click()
                if role=='applicant':
                    picker=page.locator('select[name=college]')
                    expect(picker).to_have_value('')
                    picker.select_option('west')
                    expect(picker).to_have_value('west')
                    expect(picker.locator('option:checked')).to_contain_text('West')
                    assert picker.evaluate('(el)=>new FormData(el.form).get("college")')=='west'
                    fits()
                elif role=='owner':
                    click('Main admin')
                    page.get_by_role('button', name='Requests 1').click()
                    click('Review request')
                    expect(page.locator('.platform input[name=name]')).to_have_value('South Institute')
                    click('Approve and create')
                    expect(page.locator('.platform')).to_contain_text('Administrator needed')
                    expect(page.locator('.platform')).to_contain_text('South Institute')
                    click('Add college')
                    fill('name','North College')
                    fill('city','Kochi')
                    click('Create college')
                    page.locator('.platform input[type=email]').fill('admin@example.invalid')
                    click('Reserve role')
                    expect(page.locator('.platform')).to_contain_text('Reserved for admin@example.invalid')
                    click('Find members')
                    page.locator('.platform select').select_option('member')
                    click('Appoint now')
                    expect(page.locator('.platform')).to_contain_text('Term ends')
                    click('Renew for one year')
                    expect(page.locator('.platform')).to_contain_text('Term renewed')
                    click('Pause admissions')
                    expect(page.locator('.platform')).to_contain_text('New registrations paused')
                    assert actions.count('appoint')==2
                    fits()
                else:
                    expect(page.get_by_role("button",name="Campus admin")).to_be_visible()
                    expect(page.get_by_role("button",name="Main admin")).to_have_count(0)
                assert not errors,errors
                print('PASS college management',role,flush=True)
            except Exception:
                print(errors,page.locator('body').inner_text()[-650:])
                raise
            finally:
                page.close()
        browser.close()
finally:
    server.terminate()
    server.wait()
