package clinicconnect.web;

/** Tiny JSON writer (no libraries). Values are escaped, so user text cannot break the page or the response. */
final class Json {
    private final StringBuilder sb = new StringBuilder();
    private boolean first = true;

    static String esc(String s) {
        StringBuilder o = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': o.append("\\\""); break;
                case '\\': o.append("\\\\"); break;
                case '\n': o.append("\\n"); break;
                case '\r': o.append("\\r"); break;
                case '\t': o.append("\\t"); break;
                default: if (c < 0x20) o.append(String.format("\\u%04x", (int) c)); else o.append(c);
            }
        }
        return o.append('"').toString();
    }

    static Json obj() { Json j = new Json(); j.sb.append('{'); return j; }
    static Json arr() { Json j = new Json(); j.sb.append('['); return j; }

    private void sep() { if (!first) sb.append(','); first = false; }
    Json put(String k, String v) { sep(); sb.append(esc(k)).append(':').append(v == null ? "null" : esc(v)); return this; }
    Json put(String k, int v) { sep(); sb.append(esc(k)).append(':').append(v); return this; }
    Json put(String k, boolean v) { sep(); sb.append(esc(k)).append(':').append(v); return this; }
    Json putRaw(String k, String raw) { sep(); sb.append(esc(k)).append(':').append(raw); return this; }
    Json add(String raw) { sep(); sb.append(raw); return this; }
    String end(char close) { return sb.toString() + close; }
    String endObj() { return end('}'); }
    String endArr() { return end(']'); }
}
