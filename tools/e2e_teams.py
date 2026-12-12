"""দল: ব্যাজ, দলে ঢোকার ঘোষণা, কুইজে লাইভ স্কোর ও শেষ ফল।"""
import json, sys, os, time, urllib.request
from playwright.sync_api import sync_playwright
BASE = sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8099"
SHOTS = sys.argv[2] if len(sys.argv) > 2 else "/tmp/shots"
os.makedirs(SHOTS, exist_ok=True)
def ctl(c):
    return json.loads(urllib.request.urlopen(urllib.request.Request(BASE + "/ctl", data=c.encode("utf-8"), method="POST"), timeout=10).read().decode("utf-8"))
fails = 0
def check(n, c):
    global fails
    print(("ok   " if c else "FAIL ") + n)
    if not c: fails += 1
code = ctl("start দল পরীক্ষা")["code"]
with sync_playwright() as p:
    b = p.chromium.launch(executable_path="/usr/bin/google-chrome", args=["--no-sandbox"])
    pages = []; errs = []
    for name in ["রিয়া", "সুমি"]:
        ctx = b.new_context(viewport={"width": 390, "height": 844}, device_scale_factor=2, is_mobile=True, has_touch=True)
        pg = ctx.new_page(); pg.on("pageerror", lambda e: errs.append(str(e)))
        pg.goto(BASE + "/?c=" + code)
        pg.wait_for_selector("#sheet:not([hidden])")
        pg.fill("#nameIn", name); pg.keyboard.press("Enter"); pg.wait_for_selector(".tab.on")
        pages.append(pg)
    check("no badge before teams exist", all(pg.locator(".tbadge").count() == 0 for pg in pages))
    ctl("teams 2 0")
    snap = ctl("tsnap")
    check("2 teams with one student each", len(snap["teams"]) == 2 and all(t["c"] == 1 for t in snap["teams"]))
    for pg in pages: pg.wait_for_selector(".tbadge")
    check("each student sees a team badge", all("তোমার দল" in pg.locator(".tbadge").inner_text() for pg in pages))
    check("splash announces team", all(pg.locator("#tsplash:not([hidden])").count() == 1 for pg in pages))
    pages[0].screenshot(path=f"{SHOTS}/t1_splash.png")
    pages[0].locator("#tsplash").click()
    check("splash dismissible", pages[0].locator("#tsplash:not([hidden])").count() == 0)
    # কুইজ: দুজনেই সঠিক উত্তর (১,১,০), তারপর প্রকাশ
    ctl("quiz all 60")
    for pg in pages:
        pg.wait_for_selector(".opt")
        for q, o in [(0, 1), (1, 1), (2, 0)]:
            pg.locator(f'.opt[data-q="{q}"][data-o="{o}"]').click()
    check("no scoreboard before reveal", all(pg.locator(".tboard").count() == 0 for pg in pages))
    ctl("reveal")
    for pg in pages: pg.wait_for_selector(".tboard")
    check("live board has 2 rows", pages[0].locator(".tboard .row").count() == 2)
    check("board marks own team", pages[0].locator(".tboard .row.me").count() == 1)
    pages[0].screenshot(path=f"{SHOTS}/t2_board.png")
    b0 = ctl("tsnap")["board"]
    check("both teams scored 3/3 points", all(x["p"] == 3 and x["a"] == 100 for x in b0))
    ctl("quizend")
    for pg in pages: pg.wait_for_selector(".rhero")
    check("final board under result card", pages[0].locator(".tboard h4").inner_text().startswith("🏆"))
    pages[0].screenshot(path=f"{SHOTS}/t3_final.png")
    ctl("teamsclear")
    pages[0].wait_for_function("document.querySelectorAll('.tboard').length === 0")
    check("clearing teams removes board and badge", pages[0].locator(".tbadge").count() == 0)
    check("no page errors", not errs)
    if errs: print(errs)
    b.close()
print("\nALL PASSED" if fails == 0 else f"\n{fails} FAILED")
sys.exit(1 if fails else 0)
