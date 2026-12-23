"""Exercise the production build with isolated browser storage."""
import os
import subprocess
import time
import urllib.request
from playwright.sync_api import sync_playwright, expect

url = 'http://127.0.0.1:3062'
env = dict(os.environ, PORT='3062', HOST='127.0.0.1', ORIGIN=url, DEMO='1')
server = subprocess.Popen(['node', 'server.mjs'], env=env)
try:
    for _ in range(80):
        if server.poll() is not None:
            raise RuntimeError('Server failed to start')
        try:
            urllib.request.urlopen(url).close()
            break
        except OSError:
            time.sleep(.1)
    with sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path='/usr/bin/chromium')
        for width in (1280, 390, 360):
            page = browser.new_page(viewport={'width':width,'height':860},
                                    reduced_motion='reduce' if width==360 else 'no-preference')
            page.set_default_timeout(6000)
            errors = []
            page.on('pageerror', lambda error: errors.append(str(error)))
            page.goto(url)
            expect(page.locator('.hero')).to_be_visible()
            assert page.evaluate('document.documentElement.scrollWidth<=innerWidth')
            assert page.request.get(url+'/api/state').status == 401

            def click(text):
                page.get_by_role('button', name=text, exact=True).first.click()

            def close():
                page.keyboard.press('Escape')

            click('Account')
            click('Edit profile')
            page.locator('[name=bio]').fill('Photography and music')
            page.locator('[name=course]').fill('Private major')
            page.locator('[name=coursePrivate]').select_option('yes')
            click('Save profile')
            expect(page.locator('main')).not_to_contain_text('Private major')
            expect(page.locator('main')).to_contain_text('Photography and music')
            click('My Hive')
            click('View post')
            page.get_by_label('Comment',exact=True).fill('Great idea')
            click('Comment')
            expect(page.locator('dialog')).to_contain_text('Great idea')
            click('Reply')
            page.get_by_label('Comment',exact=True).fill('Thread reply')
            click('Comment')
            expect(page.locator('blockquote')).to_contain_text('Thread reply')
            close()
            click('Events')
            click('Calendar')
            expect(page.get_by_label('Choose date')).to_be_visible()
            page.locator('.open').first.click()
            click('RSVP')
            click('Cancel RSVP')
            click('Remind me in app · 30 min')
            expect(page.locator('dialog')).to_contain_text('Remove reminder')
            close()
            click('Save')
            click('Account')
            click('Saved posts')
            expect(page.locator('.card')).to_have_count(1)
            click('Clubs')
            page.locator('.open').first.click()
            click('Join club')
            click('Club chat')
            page.get_by_label('Message',exact=True).fill('See you there')
            click('Send')
            expect(page.locator('#history')).to_contain_text('See you there')
            click('Marketplace')
            expect(page.get_by_role('button', name='Buy', exact=True)).to_be_visible()
            expect(page.get_by_role('button', name='Sell', exact=True)).to_be_visible()
            click('Sell')
            expect(page.get_by_text('Manage the items, rentals and services', exact=False)).to_be_visible()
            click('Buy')
            expect(page.get_by_label('Sort marketplace')).to_be_visible()
            page.locator('.open').first.click()
            page.once('dialog', lambda dialog: dialog.accept('I would like this item'))
            click('Request to acquire')
            expect(page.locator('dialog')).to_contain_text('pending')
            close()
            click('List item')
            for field,value in dict(title='Calculus',place='Library',body='First edition').items():
                page.locator('[name='+field+']').fill(value)
            page.locator('[name=tag]').select_option('Textbooks')
            page.locator('[name=image]').set_input_files('static/icon-192.png')
            click('Publish')
            expect(page.locator('main')).to_contain_text('Calculus')
            page.locator('.open').filter(has_text='Calculus').click()
            expect(page.locator('dialog img[src^="data:"]')).to_be_visible()
            close()
            page.locator('.open').filter(has_text='Calculus').click()
            click('Edit')
            page.locator('[name=status]').select_option('Reserved')
            click('Publish')
            expect(page.locator('main')).to_contain_text('Reserved')
            click('Messages')
            page.locator('.thread').filter(has_text='Arjun').click()
            click('Reply')
            page.get_by_label('Message',exact=True).fill('Yes!')
            click('Send')
            expect(page.locator('#history')).to_contain_text('Yes!')
            page.evaluate('navigator.serviceWorker.ready.then(() => true)')
            page.context.set_offline(True)
            page.reload()
            expect(page.locator('#history')).to_contain_text('Yes!')
            click('Marketplace')
            click('Sell')
            expect(page.locator('main')).to_contain_text('Calculus')
            page.context.set_offline(False)
            click('Account')
            click('Sign out')
            click('Sign in')
            expect(page.locator('[name=email]')).to_be_visible()
            close()
            click('Join with invite')
            expect(page.locator('[name=password]')).to_be_visible()
            assert not errors,errors
            page.close()
        browser.close()
        print('PASS: mobile, desktop, demo, offline reload, chat, events, clubs, marketplace, auth forms and anonymous boundary')
finally:
    server.terminate()
    server.wait()
