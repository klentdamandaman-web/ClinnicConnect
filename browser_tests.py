"""Browser tests: drives the real web page in Chrome (Playwright) against a running ClinicConnect server and records results.
Usage: python3 test/browser_tests.py   (run build.sh first). Writes results/browser-tests.csv."""
import subprocess, time, os, csv, tempfile
from playwright.sync_api import sync_playwright
PORT = 8098
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
data = os.path.join(tempfile.mkdtemp(), "browser-test-data.txt")
proc = None
def start():
    """Every test starts its own server with a new data file, so tests cannot affect each other."""
    global proc
    stop()
    d = os.path.join(tempfile.mkdtemp(), "browser-test-data.txt")
    proc = subprocess.Popen(["java", "-cp", "out", "clinicconnect.ClinicConnectApp", str(PORT), d], cwd=ROOT, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
    time.sleep(2.0)
def stop():
    global proc
    if proc: proc.terminate(); proc.wait(); proc = None
BASE = "http://localhost:%d" % PORT
rows = []
def test(id_, typ, feature, inp, expected, fn):
    start()
    try: actual = str(fn())
    except Exception as e: actual = "Unexpected %s: %s" % (type(e).__name__, str(e).splitlines()[0][:80])
    rows.append([id_, "Final", "Browser", typ, feature, inp, expected, actual, "PASS" if actual == expected else "FAIL"])
try:
    with sync_playwright() as p:
        b = p.chromium.launch(executable_path="/usr/bin/google-chrome", args=["--no-sandbox"])
        def fresh():
            pg = b.new_page(viewport={"width": 1100, "height": 720}); pg.goto(BASE); pg.wait_for_selector("#l_go"); return pg
        def login(pg, role, u, pw):
            pg.select_option("#l_role", role); pg.fill("#l_user", u); pg.fill("#l_pass", pw); pg.click("#l_go")
        def msg(pg): pg.wait_for_function("document.getElementById('msg').textContent.length > 0"); return pg.inner_text("#msg")
        def t1():
            pg = fresh(); login(pg, "Staff", "staff", "staff123"); pg.wait_for_selector("#staff:not(.hidden)")
            return "panel=" + pg.inner_text("#where").strip("| ").strip()
        test("B-01", "Normal", "Staff login shows the Staff panel", "staff / staff123 as Staff", "panel=Staff Panel", t1)
        def t2():
            pg = fresh(); login(pg, "Staff", "staff", "wrong"); return msg(pg)
        test("B-02", "Invalid", "Bad login shows one message", "wrong password", "Invalid username or password.", t2)
        def t3():
            pg = fresh(); login(pg, "Patient", "patient", "patient123"); pg.wait_for_selector("#patient:not(.hidden)")
            pg.click("button[data-tab=p_form]"); pg.fill("#p_name", "Ana Reyes"); pg.fill("#p_age", "20"); pg.fill("#p_contact", "09171234567"); pg.select_option("#p_sev", "Low"); pg.fill("#p_concern", "Cough")
            pg.click("#p_go"); m = msg(pg); pg.click("button[data-tab=p_hist]"); pg.wait_for_selector(".hcard")
            return m + " | cards=" + str(pg.locator(".hcard").count())
        test("B-03", "Integration", "Patient submits a form and sees the history card", "valid form, then Medical History tab", "Form #1 was submitted. | cards=1", t3)
        def t4():
            pg = fresh(); login(pg, "Patient", "patient", "patient123"); pg.wait_for_selector("#patient:not(.hidden)")
            pg.click("button[data-tab=p_form]"); pg.click("#p_go"); return msg(pg)
        test("B-04", "Invalid", "Empty form shows a message", "click Submit Form with blank fields", "Please fill in the name and concern.", t4)
        def t5():
            pg = fresh(); login(pg, "Staff", "staff", "staff123"); pg.wait_for_selector("#staff:not(.hidden)")
            pg.click("button[data-tab=s_walk]")
            for n, sev in (("Aa", "Low"), ("Bb", "High")):
                pg.fill("#w_name", n); pg.fill("#w_age", "30"); pg.fill("#w_contact", "09171234567"); pg.select_option("#w_sev", sev); pg.fill("#w_concern", "Fever"); pg.click("#w_go"); pg.wait_for_timeout(300)
            pg.click("button[data-tab=s_queue]"); pg.wait_for_selector("#q_walk tbody tr[data-i], #q_online tbody tr[data-i]")
            first = pg.inner_text("#nextBox")
            pg.click("#q_call"); pg.wait_for_function("document.getElementById('msg').textContent.startsWith('Called')"); m = pg.inner_text("#msg")
            pg.wait_for_timeout(400)
            return first.split("|")[0].strip() + " -> " + m
        test("B-05", "Integration", "Call Next serves the High form first", "walk-in Low #1 then High #2; click Call Next Patient", "Next patient: Form #2 -> Called Form #2 (High) Bb", t5)
        def t6():
            pg = fresh(); login(pg, "Staff", "staff", "staff123"); pg.wait_for_selector("#staff:not(.hidden)")
            pg.click("button[data-tab=s_walk]"); pg.fill("#w_name", "Ana Reyes"); pg.fill("#w_age", "30"); pg.fill("#w_contact", "09171234567"); pg.fill("#w_concern", "Cough"); pg.click("#w_go"); pg.wait_for_timeout(300)
            pg.click("button[data-tab=s_all]"); pg.fill("#a_q", "ana"); pg.select_option("#a_field", "Patient Name"); pg.click("#a_go")
            pg.wait_for_function("document.getElementById('a_result').textContent.includes('hash operations')")
            return pg.inner_text("#a_result")
        test("B-06", "Integration", "Search shows method and hash operations", "'ana' in Patient Name", "1 match(es) | method: Hash index lookup | hash operations: 1", t6)
        def t7():
            pg = fresh(); login(pg, "Staff", "staff", "staff123"); pg.wait_for_selector("#staff:not(.hidden)")
            pg.click("button[data-tab=s_med]"); pg.fill("#m_name", "Zinc"); pg.fill("#m_stock", "abc"); pg.click("#m_add"); return msg(pg)
        test("B-07", "Invalid", "Medicine invalid stock shows a message", "stock 'abc'", "Stock must be a whole number.", t7)
        def t8():
            pg = fresh(); login(pg, "Patient", "patient", "patient123"); pg.wait_for_selector("#patient:not(.hidden)")
            return "staffTabsVisible=" + str(pg.locator("#staff").is_visible())
        test("B-08", "Invalid", "Patient does not see the Staff panel", "log in as Patient", "staffTabsVisible=False", t8)
        def t9():
            pg = fresh(); login(pg, "Staff", "staff", "staff123"); pg.wait_for_selector("#staff:not(.hidden)")
            pg.click("button[data-tab=s_walk]"); pg.fill("#w_name", "Bb Cruz"); pg.fill("#w_age", "30"); pg.fill("#w_contact", "09171234567"); pg.fill("#w_concern", "Fever"); pg.select_option("#w_sev", "High"); pg.click("#w_go"); pg.wait_for_timeout(400)
            pg.click("button[data-tab=s_queue]"); pg.wait_for_timeout(300)
            pg.click("#q_call"); pg.wait_for_function("document.getElementById('msg').textContent.startsWith('Called')"); pg.wait_for_timeout(300)
            pg.evaluate("document.getElementById('msg').textContent=''")
            pg.click("#q_undo"); pg.wait_for_function("document.getElementById('msg').textContent.startsWith('Undo')"); m1 = pg.inner_text("#msg"); pg.wait_for_timeout(300)
            waiting = pg.inner_text("#nextBox")
            pg.evaluate("document.getElementById('msg').textContent=''")
            pg.click("#q_redo"); pg.wait_for_function("document.getElementById('msg').textContent.startsWith('Redo')"); m2 = pg.inner_text("#msg")
            return m1 + " | " + m2 + " | back=" + str("Form #1" in waiting)
        test("B-09", "Integration", "Undo and redo buttons work", "walk-in High; Call Next; Undo Last Call; Redo Call", "Undo: Form #1 returned to the queue. | Redo: Form #1 called again. | back=True", t9)
        b.close()
finally:
    stop()
with open(os.path.join(ROOT, "results", "browser-tests.csv"), "w", newline="") as f:
    w = csv.writer(f, quoting=csv.QUOTE_ALL); w.writerow(["ID", "Term", "Level", "Type", "Feature", "Input", "Expected", "Actual", "Status"]); w.writerows(rows)
for r in rows: print(r[0], r[8], r[7] if r[8] != "PASS" else "")
print("passed", sum(r[8] == "PASS" for r in rows), "of", len(rows))
