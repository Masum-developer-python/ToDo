"""Smoke test: python tests/smoke_test.py  (pip install playwright; playwright install chromium)
৮ পাতা (নিচের আইকন-বার), গ্রাফ ডিফল্ট (মাঝে), কাজ সংরক্ষণ, নৈমিত্তিক পাতা, শুধু-নামাজ মোড, JS ত্রুটি।"""
import asyncio, os, sys
from playwright.async_api import async_playwright
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PAGE = 'file:///' + os.path.join(ROOT, 'app', 'src', 'main', 'assets', 'index.html').replace(os.sep, '/')
MOCK = "window.AndroidBridge={saveData(){},takePending(){return '[]'},listPdfs(){return '[]'}};"
IDX = "Math.round($('pages').scrollLeft/$('pages').clientWidth)"
async def main():
    fails = []
    async with async_playwright() as p:
        b = await p.chromium.launch()
        for q, want, graph in [('?app=1&mode=day', 9, 4), ('?app=1&mode=week&po=1', 6, 2)]:
            pg = await b.new_page(viewport={'width': 360, 'height': 740}); errs = []
            pg.on('pageerror', lambda e: errs.append(str(e))); pg.on('dialog', lambda d: asyncio.ensure_future(d.accept()))
            await pg.add_init_script(MOCK); await pg.goto(PAGE + q); await pg.wait_for_timeout(600)
            n = await pg.evaluate("document.querySelectorAll('#bnav [data-p]').length")
            if n != want: fails.append(f'{q} বোতাম {n}')
            if await pg.evaluate(IDX) != graph: fails.append(q + ' গ্রাফ ডিফল্ট নয়')
            for i in range(n):
                await pg.click(f'#bnav [data-p="{i}"]'); await pg.wait_for_timeout(250)
                if await pg.evaluate(IDX) != i: fails.append(q + f' পাতা {i} খোলেনি')
            await pg.click(f'#bnav [data-p="{graph}"]'); await pg.wait_for_timeout(250)
            for m in ['week', 'month', 'year', 'day']:
                await pg.click('#modeBtn'); await pg.click(f'#modeMenu [data-m={m}]'); await pg.wait_for_timeout(150)
            if await pg.evaluate("$('plot').clientWidth") < 100: fails.append(q + ' গ্রাফ ছোট')
            if 'po=1' not in q:
                await pg.evaluate("$('plus').click()"); await pg.wait_for_timeout(300);  await pg.click('#tySimple'); await pg.fill('#titleIn', 'টেস্ট')
                await pg.click('#repSeg [data-sv=daily]'); await pg.fill('#at', '06:00'); await pg.click('.sbar button:first-child'); await pg.wait_for_timeout(200)
                if await pg.evaluate("db.jobs.filter(j=>j.title==='টেস্ট'&&j.repeat==='daily').length") != 1: fails.append('কাজ সংরক্ষণ হয়নি')
                await pg.evaluate("$('qn').click()"); await pg.wait_for_timeout(250)
                if await pg.evaluate(IDX) != 7: fails.append('নৈমিত্তিক পাতায় যায়নি')
                await pg.evaluate("$('ntOpen').click()")
                if not await pg.evaluate("$('ntdlg').open"): fails.append('নোটিফিকেশন সেটিংস খোলেনি')
            if errs: fails.append(q + ' JS ত্রুটি: ' + '; '.join(errs))
            await pg.close()
        await b.close()
    print('FAIL: ' + ' | '.join(fails) if fails else 'OK'); sys.exit(1 if fails else 0)
asyncio.run(main())
