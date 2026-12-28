"""Smoke test: python tests/smoke_test.py  (pip install playwright; playwright install chromium)
গ্রাফ চার মোড, কাজ যোগ ফর্ম (বোতামে পুনরাবৃত্তি), নৈমিত্তিক/আয়-খরচ, টুলবার ⋯ মেনু, নোটিফিকেশন সেটিংস, শুধু-নামাজ মোড, JS ত্রুটি।"""
import asyncio, os, sys
from playwright.async_api import async_playwright
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PAGE = 'file:///' + os.path.join(ROOT, 'app', 'src', 'main', 'assets', 'index.html').replace(os.sep, '/')
MOCK = "window.AndroidBridge={saveData(){},takePending(){return '[]'},listPdfs(){return '[]'}};"
async def main():
    fails = []
    async with async_playwright() as p:
        b = await p.chromium.launch()
        for q in ['?app=1&mode=week', '?app=1&mode=week&po=1']:
            pg = await b.new_page(viewport={'width': 360, 'height': 740}); errs = []
            pg.on('pageerror', lambda e: errs.append(str(e))); pg.on('dialog', lambda d: asyncio.ensure_future(d.accept()))
            await pg.add_init_script(MOCK); await pg.goto(PAGE + q); await pg.wait_for_timeout(500)
            for m in ['day', 'week', 'month', 'year']:
                await pg.evaluate(f"$('mode').value='{m}';render()")
            if await pg.evaluate("$('plot').clientWidth") < 100: fails.append(q + ' গ্রাফ ছোট')
            await pg.click('#moreBtn')
            if await pg.evaluate("document.querySelectorAll('#moreTools button').length") < 6: fails.append(q + ' ⋯ মেনু খালি')
            if 'po=1' not in q:
                await pg.click('#moreBtn'); await pg.click('#plus'); await pg.click('#tySimple')
                await pg.fill('#titleIn', 'টেস্ট'); await pg.click('#repSeg [data-sv=daily]'); await pg.fill('#at', '06:00')
                await pg.click('.sbar button:first-child'); await pg.wait_for_timeout(200)
                if await pg.evaluate("db.jobs.filter(j=>j.title==='টেস্ট'&&j.repeat==='daily').length") != 1: fails.append('কাজ সংরক্ষণ হয়নি')
                await pg.evaluate("$('ntOpen').click()")
                if not await pg.evaluate("$('ntdlg').open"): fails.append('নোটিফিকেশন সেটিংস খোলেনি')
            if errs: fails.append(q + ' JS ত্রুটি: ' + '; '.join(errs))
            await pg.close()
        await b.close()
    print('FAIL: ' + ' | '.join(fails) if fails else 'OK'); sys.exit(1 if fails else 0)
asyncio.run(main())
