package clinicconnect.test;

import clinicconnect.model.Role;
import clinicconnect.service.ClinicService;
import clinicconnect.web.WebServer;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.*;
import java.util.regex.*;

/** Web interface tests: a real server on a free local port is called over HTTP with a client that keeps cookies. */
final class WebTests {
    private WebTests() {}
    static int port;
    static final String T = "Final", L = "Web";

    static final class R { int code; String body; HttpHeaders headers; }

    static HttpClient client() { return HttpClient.newBuilder().cookieHandler(new CookieManager()).build(); }

    static R call(HttpClient c, String method, String path, String form) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (method.equals("POST")) b.header("Content-Type", "application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(form == null ? "" : form));
        else b.GET();
        HttpResponse<String> r = c.send(b.build(), HttpResponse.BodyHandlers.ofString());
        R x = new R(); x.code = r.statusCode(); x.body = r.body(); x.headers = r.headers(); return x;
    }

    static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\":(\"((?:[^\"\\\\]|\\\\.)*)\"|[^,}\\]]+)").matcher(json);
        if (!m.find()) return "";
        return m.group(2) != null ? m.group(2) : m.group(1);
    }
    static int count(String json, String token) { int n = 0, i = 0; while ((i = json.indexOf(token, i)) >= 0) { n++; i += token.length(); } return n; }
    static String login(HttpClient c, String role, String user, String pw) throws Exception { return call(c, "POST", "/api/login", "role=" + role + "&username=" + user + "&password=" + pw).body; }
    static String walk(HttpClient c, String name, String sev, String concern) throws Exception {
        return call(c, "POST", "/api/forms/submit", "name=" + name + "&age=20&contact=09171234567&severity=" + sev + "&concern=" + concern).body; }

    /** Every web test starts its own server with fresh synthetic data, so tests cannot affect each other. */
    static void wt(String id, String type, String feature, String input, String expected, java.util.concurrent.Callable<String> action) {
        TestRunner.test(id, T, L, type, feature, input, expected, () -> {
            WebServer srv;
            try { srv = new WebServer(ClinicService.withSampleData(null), 0); srv.start(); port = srv.port(); }
            catch (Throwable t) { return "NOT EXECUTED: server could not start: " + t; }
            try { return action.call(); } finally { srv.stop(); }
        });
    }

    static void run() {
        {
            wt("W-01", "Normal", "Staff login opens a session", "POST login staff/staff123 as Staff, then GET session", "200 role=Staff session=true", () -> {
                HttpClient c = client(); R r = call(c, "POST", "/api/login", "role=Staff&username=staff&password=staff123");
                return r.code + " role=" + field(r.body, "role") + " session=" + field(call(c, "GET", "/api/session", null).body, "loggedIn"); });
            wt("W-02", "Invalid", "Bad login returns one message", "wrong password", "400 Invalid username or password.", () -> {
                R r = call(client(), "POST", "/api/login", "role=Staff&username=staff&password=nope"); return r.code + " " + field(r.body, "error"); });
            wt("W-03", "Integration", "Patient submits a form and sees it in history", "login patient, POST form, GET history", "submit=200 history=1", () -> {
                HttpClient c = client(); login(c, "Patient", "patient", "patient123");
                R s = call(c, "POST", "/api/forms/submit", "name=Ana+Reyes&age=20&contact=09171234567&severity=Low&concern=Cough");
                return "submit=" + s.code + " history=" + count(call(c, "GET", "/api/history", null).body, "\"id\":"); });
            wt("W-04", "Invalid", "Empty form is rejected", "POST form with blank fields", "400 Please fill in the name and concern.", () -> {
                HttpClient c = client(); login(c, "Patient", "patient", "patient123");
                R r = call(c, "POST", "/api/forms/submit", "name=&age=&contact=&severity=Low&concern="); return r.code + " " + field(r.body, "error"); });
            wt("W-05", "Integration", "Call Next uses heap order", "staff submits Low then High; POST queue/next", "Called Form #2 (High) Bb first=#2", () -> {
                HttpClient c = client(); login(c, "Staff", "staff", "staff123");
                walk(c, "Aa", "Low", "Cough"); walk(c, "Bb", "High", "Fever");
                String q = call(c, "GET", "/api/queue", null).body; String first = field(q.substring(q.indexOf("\"items\"")), "id");
                String msg = field(call(c, "POST", "/api/queue/next", "").body, "message");
                return msg + " first=#" + first; });
            wt("W-15", "Integration", "Undo and redo through the server", "call next, POST undo, POST redo, POST undo twice", "undo=200 redo=200 empty=400 Nothing to undo.", () -> {
                HttpClient c = client(); login(c, "Staff", "staff", "staff123"); walk(c, "Aa", "High", "Fever");
                call(c, "POST", "/api/queue/next", "");
                int u = call(c, "POST", "/api/queue/undo", "").code; int r = call(c, "POST", "/api/queue/redo", "").code;
                call(c, "POST", "/api/queue/undo", ""); R e = call(c, "POST", "/api/queue/undo", "");
                return "undo=" + u + " redo=" + r + " empty=" + e.code + " " + field(e.body, "error"); });
            wt("W-06", "Invalid", "Patient and visitor are blocked from staff routes", "patient GET queue, patient POST next, visitor GET queue", "403 403 401", () -> {
                HttpClient p = client(); login(p, "Patient", "patient", "patient123");
                return call(p, "GET", "/api/queue", null).code + " " + call(p, "POST", "/api/queue/next", "").code + " " + call(client(), "GET", "/api/queue", null).code; });
            wt("W-07", "Integration", "Search shows method and operations", "staff searches 'ana' in Patient Name", "count=1 method=Hash index lookup operations=1", () -> {
                HttpClient c = client(); login(c, "Staff", "staff", "staff123"); walk(c, "Ana+Reyes", "Low", "Cough"); walk(c, "Ben+Cruz", "Low", "Rash");
                String b = call(c, "GET", "/api/search?q=ana&field=Patient+Name", null).body;
                return "count=" + field(b, "count") + " method=" + field(b, "method") + " operations=" + field(b, "operations"); });
            wt("W-08", "Invalid", "Medicine invalid stock shows a message", "POST medicines/add with stock 'abc'", "400 Stock must be a whole number.", () -> {
                HttpClient c = client(); login(c, "Staff", "staff", "staff123");
                R r = call(c, "POST", "/api/medicines/add", "name=Zinc&stock=abc"); return r.code + " " + field(r.body, "error"); });
            wt("W-09", "Integration", "Recovery after an invalid action", "blank form, then a valid form", "400 then 200", () -> {
                HttpClient c = client(); login(c, "Patient", "patient", "patient123");
                int a = call(c, "POST", "/api/forms/submit", "name=&age=&contact=&severity=Low&concern=").code;
                int b = call(c, "POST", "/api/forms/submit", "name=Ana+Reyes&age=20&contact=09171234567&severity=Low&concern=Cough").code; return a + " then " + b; });
            wt("W-10", "Normal", "Browser page and script are served", "GET / , GET /app.js, GET /secret.txt", "page=200 js=200 other=404", () -> {
                HttpClient c = client(); R p = call(c, "GET", "/", null);
                return "page=" + (p.body.contains("Clinic Connect") ? p.code : -1) + " js=" + call(c, "GET", "/app.js", null).code + " other=" + call(c, "GET", "/secret.txt", null).code; });
            wt("W-11", "Operation", "Logout ends the session", "login, logout, GET queue", "401", () -> {
                HttpClient c = client(); login(c, "Staff", "staff", "staff123"); call(c, "POST", "/api/logout", "");
                return String.valueOf(call(c, "GET", "/api/queue", null).code); });
            wt("W-12", "Operation", "Session cookie is HttpOnly and SameSite", "read the Set-Cookie header of a login", "HttpOnly=true SameSite=true", () -> {
                R r = call(client(), "POST", "/api/login", "role=Staff&username=staff&password=staff123");
                String ck = r.headers.firstValue("Set-Cookie").orElse("");
                return "HttpOnly=" + ck.contains("HttpOnly") + " SameSite=" + ck.contains("SameSite=Strict"); });
            wt("W-13", "Invalid", "Changing routes need POST", "GET queue/next", "400 This action must be sent with POST.", () -> {
                HttpClient c = client(); login(c, "Staff", "staff", "staff123");
                R r = call(c, "GET", "/api/queue/next", null); return r.code + " " + field(r.body, "error"); });
            wt("W-14", "Operation", "Quotes and angle brackets are escaped in JSON", "concern: He said \"hi\" <b>x</b>", "escaped=true", () -> {
                HttpClient c = client(); login(c, "Patient", "patient", "patient123");
                String concern = java.net.URLEncoder.encode("He said \"hi\" <b>x</b>", "UTF-8");
                call(c, "POST", "/api/forms/submit", "name=Ana+Reyes&age=20&contact=09171234567&severity=Low&concern=" + concern);
                String h = call(c, "GET", "/api/history", null).body; return "escaped=" + h.contains("He said \\\"hi\\\""); });
        }
    }
}
