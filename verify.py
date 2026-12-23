"""Run with Python Playwright, Chromium and Node 24."""
import os
import subprocess
import tempfile
import time
from playwright.sync_api import sync_playwright, expect

url = 'http://127.0.0.1:3062'
with tempfile.TemporaryDirectory() as tmp, sync_playwright() as pw:
    env = dict(os.environ, DB=tmp+'/test.sqlite', PORT='3062', ORIGIN=url, DEMO='1')
    server = subprocess.Popen(['node', 'server.mjs'], env=env)
    try:
        browser = pw.chromium.launch(executable_path='/usr/bin/chromium')
        assert server.poll() is None
        def invite(college):
            return subprocess.check_output(['node','server.mjs','invite',college],env=env,text=True).strip()

        def api(page, action, data=None, status=200):
            response = page.request.post(url+'/api/'+action, data=data, headers={'Origin':url}) if data is not None else page.request.get(url+'/api/'+action)
            assert response.status==status, (action,response.status,response.text()[:80])
            return response.json()

        def click(page,command):
            page.locator('[data-do="'+command+'"]').first.click(timeout=4000)

        def student(name,college,width):
            page=browser.new_page(viewport={'width':width,'height':900})
            page.set_default_timeout(5500)
            page.goto(url)
            expect(page.locator('.hero')).to_be_visible()
            assert page.evaluate('document.body.scrollWidth<=innerWidth')
            click(page,'page Events')
            page.locator('.open').first.click()
            page.get_by_text('RSVP',exact=True).click()
            expect(page.get_by_text('Cancel RSVP')).to_be_visible()
            click(page,'close')
            click(page,'profile')
            click(page,'register')
            code=invite(college)
            for field,value in dict(invite=code,name=name,email=name+'@example.test',password='only-for-tests').items():
                page.locator('[name='+field+']').fill(value)
            page.locator('#register button').click()
            expect(page.locator('.college')).to_contain_text(college)
            assert page.context.cookies()[0]['httpOnly']
            return page,code

        a,code=student('Alex','College A',1280)
        b,_=student('Bea','College A',390)
        c,_=student('Cam','College B',360)
        guest=browser.new_page()
        api(guest,'register',dict(invite=code,email='other@example.test',password='only-for-tests',name='Other'),400)
        api(guest,'post',{},401)
        assert guest.request.post(url+'/api/login',data={},headers={'Origin':'https://example.test'}).status==403
        assert 'content-security-policy' in guest.request.get(url).headers
        for kind in ['Clubs','Events','Market','Hive']:
            click(a,'page '+kind)
            click(a,'create '+kind)
            a.locator('[name=title]').fill('Campus '+kind)
            a.locator('[name=tag]').fill('Sports')
            a.locator('[name=body]').fill('Student meetup')
            if kind!='Hive':
                a.locator('[name=place]').fill('Hall')
            if kind=='Events':
                a.locator('[name=start]').fill('2035-01-01T15:00')
            a.locator('#post button').click()
            expect(a.locator('dialog')).not_to_be_visible()
        state=api(a,'state')
        assert len(state['posts'])==4
        club=next(p['id'] for p in state['posts'] if p['kind']=='Clubs')
        uid=state['me']
        assert not api(c,'state')['posts']
        api(c,'message',dict(peer=uid,body='hello'),403)
        api(c,'mark',dict(post=club,kind='join',active=True),404)
        api(b,'delete',dict(post=club),403)
        api(b,'message',dict(post=club,body='hello'),403)
        b.reload()
        click(b,'page Clubs')
        click(b,'detail '+str(club))
        click(b,'join '+str(club))
        click(b,'room '+str(club))
        b.locator('#message input').fill('Hello team')
        b.locator('#message button').click()
        expect(b.locator('#history')).to_contain_text('Hello team')
        assert api(a,'state')['messages'][0]['body']=='Hello team'
        assert not api(b,'mark',dict(post=club,kind='join',active=False))['messages']
        click(b,'page Inbox')
        click(b,'dm '+str(uid))
        b.locator('#message input').fill('Hi Alex')
        b.locator('#message button').click()
        expect(b.locator('#history')).to_contain_text('Hi Alex')
        bid=api(b,'state')['me']
        api(a,'message',dict(peer=bid,body='Hi Bea'))
        expect(b.locator('#history')).to_contain_text('Hi Bea',timeout=9000)
        assert not api(c,'state')['messages']
        api(a,'delete',dict(post=club))
        api(b,'logout',{})
        assert api(b,'state')=={}
        assert api(b,'login',dict(email='Bea@example.test',password='only-for-tests'))['me']==bid
        print('PASS: layouts, demo RSVP, registration, publishing, club membership, live replies, session and college boundaries')
        browser.close()
    finally:
        server.terminate()
        server.wait()
