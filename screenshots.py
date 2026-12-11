"""Starts ClinicConnect on a free port with synthetic data and captures the browser screens with Chrome (Playwright).
Usage: python3 test/screenshots.py   (run build.sh first; needs Python Playwright and Chrome)"""
import subprocess, time, os, sys, json, tempfile, urllib.request, urllib.parse, http.cookiejar
from playwright.sync_api import sync_playwright
PORT = 8099
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "results", "shots")
os.makedirs(OUT, exist_ok=True)
data = os.path.join(tempfile.mkdtemp(), "demo-data.txt")
proc = subprocess.Popen(["java", "-cp", "out", "clinicconnect.ClinicConnectApp", str(PORT), data], cwd=ROOT, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
time.sleep(2.5)
BASE = "http://localhost:%d" % PORT

class Api:
    def __init__(self):
        self.jar = http.cookiejar.CookieJar()
        self.op = urllib.request.build_opener(urllib.request.ProxyHandler({}), urllib.request.HTTPCookieProcessor(self.jar))
    def post(self, path, **kw):
        r = self.op.open(urllib.request.Request(BASE + path, data=urllib.parse.urlencode(kw).encode(), method="POST"))
        return json.loads(r.read())
try:
    st = Api(); st.post("/api/login", role="Staff", username="staff", password="staff123")
    demo = Api(); demo.post("/api/login", role="Patient", username="patient", password="patient123")
    Api().post("/api/register", username="maria.santos", password="secret12")
    mar = Api(); mar.post("/api/login", role="Patient", username="maria.santos", password="secret12")
    F = lambda a, n, age, c, sev, con: a.post("/api/forms/submit", name=n, age=age, contact=c, severity=sev, concern=con)
    F(demo, "Rico Mendoza", "34", "09171230001", "Low", "Mild cough for two days")
    F(st, "Lea Ramos", "22", "09171230002", "High", "Chest pain and shortness of breath")
    F(demo, "Paolo Reyes", "19", "09171230003", "Moderate", "High fever since last night")
    F(st, "Nina Cruz", "45", "09171230004", "Low", "Skin rash on both arms")
    F(mar, "Maria Santos", "21", "09171230005", "Moderate", "Persistent headache and dizziness")
    F(st, "Carlo Diaz", "60", "09171230006", "High", "Severe abdominal pain")
    st.post("/api/queue/next")
    F(mar, "Maria Santos", "21", "09171230005", "Low", "Follow-up: sore throat")
    with sync_playwright() as p:
        b = p.chromium.launch(executable_path="/usr/bin/google-chrome", args=["--no-sandbox"])
        def page():
            pg = b.new_page(viewport={"width": 1100, "height": 720}); pg.goto(BASE); pg.wait_for_selector("#l_go"); return pg
        pg = page(); pg.fill("#l_user", ""); pg.screenshot(path=OUT + "/web_login.png")
        pg.select_option("#l_role", "Patient"); pg.fill("#l_user", "maria.santos"); pg.fill("#l_pass", "secret12"); pg.click("#l_go"); pg.wait_for_selector("#patient:not(.hidden)")
        for tab, name in (("p_med", "patient_medicine"), ("p_doc", "patient_doctor"), ("p_form", "patient_form"), ("p_hist", "patient_history")):
            pg.click("button[data-tab=%s]" % tab); pg.wait_for_timeout(400)
            if tab == "p_form":
                pg.fill("#p_name", "Maria Santos"); pg.fill("#p_age", "21"); pg.fill("#p_contact", "09171230005"); pg.select_option("#p_sev", "Moderate"); pg.fill("#p_concern", "Persistent headache and dizziness")
            pg.screenshot(path=OUT + "/web_%s.png" % name)
        pg.close()
        pg = page(); pg.select_option("#l_role", "Staff"); pg.fill("#l_user", "staff"); pg.fill("#l_pass", "staff123"); pg.click("#l_go"); pg.wait_for_selector("#staff:not(.hidden)"); pg.wait_for_timeout(500)
        pg.click("#q_walk tbody tr:nth-child(1)"); pg.wait_for_timeout(200); pg.screenshot(path=OUT + "/web_staff_queue.png", full_page=True)
        pg.click("button[data-tab=s_all]"); pg.fill("#a_q", "fever"); pg.click("#a_go"); pg.wait_for_timeout(500); pg.screenshot(path=OUT + "/web_staff_search.png")
        pg.click("button[data-tab=s_walk]"); pg.wait_for_timeout(300)
        pg.fill("#w_name", "Joel Bautista"); pg.fill("#w_age", "27"); pg.fill("#w_contact", "09171230007"); pg.select_option("#w_sev", "Low"); pg.fill("#w_concern", "Twisted ankle")
        pg.screenshot(path=OUT + "/web_staff_walkin.png")
        pg.click("button[data-tab=s_med]"); pg.wait_for_timeout(400); pg.click("#m_table tbody tr:nth-child(2)"); pg.screenshot(path=OUT + "/web_staff_medicine.png")
        pg.click("button[data-tab=s_doc]"); pg.wait_for_timeout(400); pg.screenshot(path=OUT + "/web_staff_doctors.png")
        b.close()
    print("screenshots saved to", OUT)
finally:
    proc.terminate()
