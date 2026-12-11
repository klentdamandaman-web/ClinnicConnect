package clinicconnect.web;

import clinicconnect.algo.SearchResult;
import clinicconnect.ds.CustomArrayList;
import clinicconnect.ds.CustomHashTable;
import clinicconnect.ds.SinglyLinkedList;
import clinicconnect.model.*;
import clinicconnect.service.ClinicException;
import clinicconnect.service.ClinicService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.concurrent.Executors;

/**
 * Web layer. A small HTTP server built into the JDK serves the browser page (resources under /web) and a JSON API.
 * Each API route reads the form fields, calls one ClinicService method and writes JSON. All rules (validation,
 * role checks, queue order) stay in ClinicService. Requests run on one thread, so the service needs no locks.
 * Sessions: a random token in an HttpOnly cookie maps to an Account in a custom hash table.
 * The server listens on localhost only and uses plain HTTP, so it is for demonstration with synthetic data.
 */
public class WebServer {
    private final ClinicService service;
    private final HttpServer server;
    private final java.util.concurrent.ExecutorService executor;
    private final CustomHashTable<Account> sessions = new CustomHashTable<>();
    private final SecureRandom random = new SecureRandom();

    public WebServer(ClinicService service, int port) throws IOException {
        this.service = service;
        server = HttpServer.create(new InetSocketAddress(InetAddress_loopback(), port), 0);
        server.createContext("/", this::handle);
        executor = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "clinicconnect-web"); t.setDaemon(true); return t; });
        server.setExecutor(executor);
    }

    private static java.net.InetAddress InetAddress_loopback() { return java.net.InetAddress.getLoopbackAddress(); }

    public void start() { server.start(); }
    public void stop() { server.stop(0); executor.shutdownNow(); }
    public int port() { return server.getAddress().getPort(); }

    // ------------------------------------------------------------------ routing

    private void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        try {
            if (path.startsWith("/api/")) api(ex, path);
            else staticFile(ex, path);
        } catch (ClinicException e) {
            int code = e.getMessage() != null && e.getMessage().startsWith("Access denied") ? 403
                     : e.getMessage() != null && e.getMessage().startsWith("Please log in") ? 401 : 400;
            send(ex, code, "application/json", Json.obj().put("ok", false).put("error", e.getMessage()).endObj());
        } catch (RuntimeException e) {
            send(ex, 500, "application/json", Json.obj().put("ok", false).put("error", "Unexpected error: " + e.getClass().getSimpleName()).endObj());
        } finally {
            ex.close();
        }
    }

    private void staticFile(HttpExchange ex, String path) throws IOException {
        String name = path.equals("/") ? "index.html" : path.substring(1);
        if (!(name.equals("index.html") || name.equals("app.js") || name.equals("style.css"))) { send(ex, 404, "text/plain", "Not found"); return; }
        try (InputStream in = WebServer.class.getResourceAsStream("/web/" + name)) {
            if (in == null) { send(ex, 404, "text/plain", "Not found"); return; }
            String type = name.endsWith(".js") ? "application/javascript" : name.endsWith(".css") ? "text/css" : "text/html";
            send(ex, 200, type + "; charset=utf-8", new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private void api(HttpExchange ex, String path) throws IOException {
        boolean post = ex.getRequestMethod().equals("POST");
        CustomHashTable<String> in = params(ex, post);
        Account me = sessionAccount(ex);
        switch (path) {
            case "/api/login": {
                need(post);
                Role role = "Staff".equals(in.get("role")) ? Role.STAFF : Role.PATIENT;
                Account a = service.login(in.get("username"), in.get("password"), role);
                String token = newToken(); sessions.put(token, a);
                ex.getResponseHeaders().add("Set-Cookie", "CCSESSION=" + token + "; Path=/; HttpOnly; SameSite=Strict");
                ok(ex, Json.obj().put("ok", true).put("username", a.getUsername()).put("role", roleLabel(a)).endObj()); return;
            }
            case "/api/register": {
                need(post);
                Account a = service.register(in.get("username"), in.get("password"));
                ok(ex, Json.obj().put("ok", true).put("username", a.getUsername()).endObj()); return;
            }
            case "/api/logout": {
                need(post);
                String t = cookie(ex); if (t != null) sessions.remove(t);
                ex.getResponseHeaders().add("Set-Cookie", "CCSESSION=; Path=/; Max-Age=0; HttpOnly; SameSite=Strict");
                ok(ex, Json.obj().put("ok", true).endObj()); return;
            }
            case "/api/session": {
                Json j = Json.obj().put("ok", true).put("loggedIn", me != null);
                if (me != null) j.put("username", me.getUsername()).put("role", roleLabel(me));
                ok(ex, j.endObj()); return;
            }
            default: break;
        }
        if (me == null) throw new ClinicException("Please log in first.");
        switch (path) {
            case "/api/medicines": ok(ex, Json.obj().put("ok", true).putRaw("items", medicines()).endObj()); return;
            case "/api/clinic": ok(ex, clinicJson()); return;
            case "/api/forms/submit": {
                need(post);
                Severity sev = parseSeverity(in.get("severity"));
                ClinicForm f = service.submitForm(me, in.get("name"), in.get("age"), in.get("contact"), sev, in.get("concern"));
                ok(ex, Json.obj().put("ok", true).put("id", f.getId()).put("message", "Form #" + f.getId() + " was submitted.").endObj()); return;
            }
            case "/api/history": {
                String owner = in.get("owner") == null || in.get("owner").isEmpty() ? me.getUsername() : in.get("owner");
                SinglyLinkedList<ClinicForm> h = service.getHistory(me, owner);
                Json arr = Json.arr();
                for (ClinicForm f : h) arr.add(formJson(f, true));
                ok(ex, Json.obj().put("ok", true).putRaw("items", arr.endArr()).endObj()); return;
            }
            default: break;
        }
        // ---------------------------------------------------------- staff routes
        switch (path) {
            case "/api/queue": {
                CustomArrayList<ClinicForm> q = service.queueInOrder(me);
                Json arr = Json.arr(); int pos = 1;
                for (ClinicForm f : q) arr.add(formJson(f, false, pos++));
                CustomArrayList<ClinicForm> heap = service.heapSnapshot(me);
                Json h = Json.arr();
                for (ClinicForm f : heap) h.add(Json.esc("#" + f.getId() + " " + f.getSeverity().label().charAt(0)));
                Json j = Json.obj().put("ok", true).put("waiting", service.waitingCount()).put("total", service.totalForms())
                        .put("heapValid", service.heapIsValid()).put("undoCount", service.undoCount()).put("redoCount", service.redoCount()).putRaw("items", arr.endArr()).putRaw("heap", h.endArr());
                if (!q.isEmpty()) j.putRaw("next", formJson(q.get(0), false, 1));
                ok(ex, j.endObj()); return;
            }
            case "/api/queue/next": {
                need(post);
                ClinicForm f = service.callNext(me);
                ok(ex, Json.obj().put("ok", true).put("message", "Called Form #" + f.getId() + " (" + f.getSeverity() + ") " + f.getName()).put("id", f.getId()).endObj()); return;
            }
            case "/api/queue/undo": {
                need(post);
                ClinicForm f = service.undoLastCall(me);
                ok(ex, Json.obj().put("ok", true).put("message", "Undo: Form #" + f.getId() + " returned to the queue.").put("id", f.getId()).endObj()); return;
            }
            case "/api/queue/redo": {
                need(post);
                ClinicForm f = service.redoLastCall(me);
                ok(ex, Json.obj().put("ok", true).put("message", "Redo: Form #" + f.getId() + " called again.").put("id", f.getId()).endObj()); return;
            }
            case "/api/forms/severity": {
                need(post);
                service.changeSeverity(me, parseId(in.get("id")), parseSeverity(in.get("severity")));
                ok(ex, Json.obj().put("ok", true).put("message", "Severity updated.").endObj()); return;
            }
            case "/api/forms/delete": {
                need(post);
                service.deleteForm(me, parseId(in.get("id")));
                ok(ex, Json.obj().put("ok", true).put("message", "Form deleted.").endObj()); return;
            }
            case "/api/forms": {
                Json arr = Json.arr();
                for (ClinicForm f : service.allForms(me)) arr.add(formJson(f, false));
                ok(ex, Json.obj().put("ok", true).putRaw("items", arr.endArr()).endObj()); return;
            }
            case "/api/search": {
                SearchResult<ClinicForm> r = service.search(me, in.get("q"), in.get("field"));
                Json arr = Json.arr();
                for (ClinicForm f : r.hits) arr.add(formJson(f, false));
                ok(ex, Json.obj().put("ok", true).put("method", r.method).put("operations", r.operations).put("count", r.hits.size()).putRaw("items", arr.endArr()).endObj()); return;
            }
            case "/api/medicines/add": need(post); service.addMedicine(me, in.get("name"), in.get("stock")); done(ex, "Medicine added."); return;
            case "/api/medicines/update": need(post); service.updateStock(me, in.get("name"), in.get("stock")); done(ex, "Stock updated."); return;
            case "/api/medicines/remove": need(post); service.removeMedicine(me, in.get("name")); done(ex, "Medicine removed."); return;
            case "/api/doctors/add": need(post); service.addDoctor(me, in.get("name"), in.get("specialty"), in.get("schedule"), in.get("status")); done(ex, "Doctor added."); return;
            case "/api/doctors/status": need(post); service.setDoctorStatus(me, in.get("name"), in.get("status")); done(ex, "Doctor status updated."); return;
            case "/api/doctors/remove": need(post); service.removeDoctor(me, in.get("name")); done(ex, "Doctor removed."); return;
            case "/api/clinic/update": need(post); service.setClinic(me, in.get("status"), in.get("hours")); done(ex, "Clinic status updated."); return;
            default: send(ex, 404, "application/json", Json.obj().put("ok", false).put("error", "Unknown route.").endObj());
        }
    }

    // ------------------------------------------------------------------ helpers

    private static String roleLabel(Account a) { return a.getRole() == Role.STAFF ? "Staff" : "Patient"; }

    private static void need(boolean post) { if (!post) throw new ClinicException("This action must be sent with POST."); }
    private void done(HttpExchange ex, String msg) throws IOException { ok(ex, Json.obj().put("ok", true).put("message", msg).endObj()); }
    private void ok(HttpExchange ex, String body) throws IOException { send(ex, 200, "application/json", body); }

    private static int parseId(String s) {
        try { return Integer.parseInt(s == null ? "" : s.trim()); }
        catch (NumberFormatException e) { throw new ClinicException("Please choose a valid form."); }
    }

    private static Severity parseSeverity(String s) {
        if (s == null || s.isEmpty()) return null;
        try { return Severity.fromLabel(s); } catch (IllegalArgumentException e) { return null; }
    }

    private String medicines() {
        Json arr = Json.arr();
        for (Medicine m : service.medicines())
            arr.add(Json.obj().put("name", m.getName()).put("stock", m.getStock()).put("status", m.getStatus()).endObj());
        return arr.endArr();
    }

    private String clinicJson() {
        Json docs = Json.arr();
        for (Doctor d : service.doctors())
            docs.add(Json.obj().put("name", d.getName()).put("specialty", d.getSpecialty()).put("schedule", d.getSchedule()).put("status", d.getStatus()).endObj());
        return Json.obj().put("ok", true).put("status", service.clinic().getStatus()).put("hours", service.clinic().getHours()).putRaw("doctors", docs.endArr()).endObj();
    }

    private String formJson(ClinicForm f, boolean withPosition) { return formJson(f, withPosition, 0); }

    private String formJson(ClinicForm f, boolean withPosition, int position) {
        Json j = Json.obj().put("id", f.getId()).put("severity", f.getSeverity().label()).put("submitted", f.getSubmittedAt())
                .put("name", f.getName()).put("age", f.getAge()).put("contact", f.getContact()).put("concern", f.getConcern())
                .put("source", f.isWalkIn() ? "Walk-in" : "Online").put("account", f.getAccount()).put("status", f.getStatus().toString());
        if (withPosition) j.put("position", service.queuePosition(f));
        else if (position > 0) j.put("position", position);
        return j.endObj();
    }

    private Account sessionAccount(HttpExchange ex) {
        String t = cookie(ex);
        return t == null ? null : sessions.get(t);
    }

    private static String cookie(HttpExchange ex) {
        String h = ex.getRequestHeaders().getFirst("Cookie");
        if (h == null) return null;
        for (String part : h.split(";")) {
            String p = part.trim();
            if (p.startsWith("CCSESSION=")) return p.substring(10);
        }
        return null;
    }

    private String newToken() {
        byte[] b = new byte[24]; random.nextBytes(b);
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }

    /** Reads query-string and form-encoded body fields into a custom hash table. */
    private CustomHashTable<String> params(HttpExchange ex, boolean post) throws IOException {
        CustomHashTable<String> t = new CustomHashTable<>();
        fill(t, ex.getRequestURI().getRawQuery());
        if (post) {
            byte[] body = ex.getRequestBody().readNBytes(20000);
            fill(t, new String(body, StandardCharsets.UTF_8));
        }
        return t;
    }

    private static void fill(CustomHashTable<String> t, String raw) {
        if (raw == null || raw.isEmpty()) return;
        for (String pair : raw.split("&")) {
            int i = pair.indexOf('=');
            if (i <= 0) continue;
            try { t.put(URLDecoder.decode(pair.substring(0, i), "UTF-8"), URLDecoder.decode(pair.substring(i + 1), "UTF-8")); }
            catch (UnsupportedEncodingException | IllegalArgumentException ignored) { }
        }
    }

    private static void send(HttpExchange ex, int code, String type, String body) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", type.contains("charset") ? type : type + "; charset=utf-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        ex.sendResponseHeaders(code, b.length);
        try (OutputStream o = ex.getResponseBody()) { o.write(b); }
    }
}
