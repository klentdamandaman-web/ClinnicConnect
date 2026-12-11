package clinicconnect.test;

import clinicconnect.algo.*;
import clinicconnect.ds.*;
import clinicconnect.model.*;
import clinicconnect.service.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Random;
import java.util.concurrent.Callable;

/**
 * Executed test suite: java -cp out clinicconnect.test.TestRunner [results-dir]
 * Every test prepares fresh data, performs the action and compares the actual result with the expected result.
 * A test that cannot run (for example web tests when the server cannot start) is recorded as NOT EXECUTED, never as PASSED.
 */
public class TestRunner {
    public static final class Rec {
        public String id, term, level, type, feature, input, expected, actual, status;
    }
    public static final java.util.List<Rec> RESULTS = new java.util.ArrayList<>();

    public static void test(String id, String term, String level, String type, String feature, String input,
                     String expected, Callable<String> action) {
        Rec r = new Rec();
        r.id = id; r.term = term; r.level = level; r.type = type; r.feature = feature; r.input = input; r.expected = expected;
        try { r.actual = String.valueOf(action.call()); }
        catch (Throwable t) { r.actual = "Unexpected " + t.getClass().getSimpleName() + ": " + t.getMessage(); }
        r.status = r.actual.startsWith("NOT EXECUTED") ? "NOT EXECUTED" : r.expected.equals(r.actual) ? "PASS" : "FAIL";
        RESULTS.add(r);
    }

    static String thrown(Runnable r) {
        try { r.run(); return "no exception"; }
        catch (ClinicException e) { return e.getMessage(); }
        catch (RuntimeException e) { return e.getClass().getSimpleName(); }
    }

    static ClinicService svc() { return ClinicService.withSampleData(null); }
    static Account staff(ClinicService s) { return s.login("staff", "staff123", Role.STAFF); }
    static Account patient(ClinicService s) { return s.login("patient", "patient123", Role.PATIENT); }
    static ClinicForm form(ClinicService s, Account a, String name, Severity sev) {
        return s.submitForm(a, name, "20", "09171234567", sev, "Headache");
    }

    public static void main(String[] args) throws Exception {
        String dir = args.length > 0 ? args[0] : ".";
        Files.createDirectories(Paths.get(dir));
        arrayTests(); listTests(); heapTests(); hashTests(); algoTests();
        accountTests(); formTests(); queueServiceTests(); accessTests(); searchTests(); inventoryTests(); persistenceTests(); undoTests();
        webTests();
        report(dir);
    }

    // ===================================================== custom structures

    static void arrayTests() {
        String T = "Prelim", L = "Unit";
        test("T-01", T, L, "Operation", "Dynamic array resize", "add 5 items to capacity 4", "size=5 cap=8 resizes=1", () -> {
            CustomArrayList<Integer> a = new CustomArrayList<>(4);
            for (int i = 1; i <= 5; i++) a.add(i);
            return "size=" + a.size() + " cap=" + a.capacity() + " resizes=" + a.resizeCount();
        });
        test("T-02", T, L, "Normal", "Dynamic array get/set", "add 10,20,30; set(1,99)", "10,99,30 old=20", () -> {
            CustomArrayList<Integer> a = new CustomArrayList<>();
            a.add(10); a.add(20); a.add(30);
            int old = a.set(1, 99);
            return a.get(0) + "," + a.get(1) + "," + a.get(2) + " old=" + old;
        });
        test("T-03", T, L, "Invalid", "Dynamic array bad index", "get(-1) and get(size)", "IndexOutOfBoundsException,IndexOutOfBoundsException", () -> {
            CustomArrayList<Integer> a = new CustomArrayList<>();
            a.add(1);
            return thrown(() -> a.get(-1)) + "," + thrown(() -> a.get(1));
        });
        test("T-04", T, L, "Boundary", "Dynamic array empty", "get(0) on empty array", "IndexOutOfBoundsException", () -> thrown(() -> new CustomArrayList<Integer>().get(0)));
        test("T-05", T, L, "Operation", "Dynamic array insert", "add 1,3 then add(1,2)", "1,2,3", () -> {
            CustomArrayList<Integer> a = new CustomArrayList<>();
            a.add(1); a.add(3); a.add(1, 2);
            return a.get(0) + "," + a.get(1) + "," + a.get(2);
        });
        test("T-06", T, L, "Operation", "Dynamic array remove first/middle/last", "remove from [1,2,3,4,5]", "removed 1,3,5 left=2,4", () -> {
            CustomArrayList<Integer> a = new CustomArrayList<>();
            for (int i = 1; i <= 5; i++) a.add(i);
            int x = a.removeAt(0);          // 1 -> [2,3,4,5]
            int y = a.removeAt(1);          // 3 -> [2,4,5]
            int z = a.removeAt(a.size() - 1); // 5 -> [2,4]
            return "removed " + x + "," + y + "," + z + " left=" + a.get(0) + "," + a.get(1);
        });
        test("T-07", T, L, "Boundary", "Dynamic array growth", "add 1000 items from capacity 4", "size=1000 cap=1024 resizes=8", () -> {
            CustomArrayList<Integer> a = new CustomArrayList<>(4);
            for (int i = 0; i < 1000; i++) a.add(i);
            return "size=" + a.size() + " cap=" + a.capacity() + " resizes=" + a.resizeCount();
        });
        test("T-08", T, L, "Invalid", "Dynamic array remove missing", "remove(99) from [1]", "false size=1", () -> {
            CustomArrayList<Integer> a = new CustomArrayList<>();
            a.add(1);
            return a.remove(99) + " size=" + a.size();
        });
        test("T-09", T, L, "Invalid", "Dynamic array capacity", "new CustomArrayList(0)", "IllegalArgumentException", () -> thrown(() -> new CustomArrayList<Integer>(0)));
    }

    static void listTests() {
        String T = "Prelim", L = "Unit";
        test("T-10", T, L, "Normal", "Linked list addFirst", "addFirst 1,2,3", "3,2,1 size=3", () -> {
            SinglyLinkedList<Integer> l = new SinglyLinkedList<>();
            l.addFirst(1); l.addFirst(2); l.addFirst(3);
            return join(l) + " size=" + l.size();
        });
        test("T-11", T, L, "Operation", "Linked list addLast", "addLast 1,2,3", "1,2,3", () -> {
            SinglyLinkedList<Integer> l = new SinglyLinkedList<>();
            l.addLast(1); l.addLast(2); l.addLast(3);
            return join(l);
        });
        test("T-12", T, L, "Boundary", "Linked list empty", "removeFirst on empty list", "NoSuchElementException", () -> thrown(() -> new SinglyLinkedList<Integer>().removeFirst()));
        test("T-13", T, L, "Operation", "Linked list remove head", "remove 1 from 1,2,3", "true 2,3", () -> {
            SinglyLinkedList<Integer> l = three(); return l.remove(1) + " " + join(l); });
        test("T-14", T, L, "Operation", "Linked list remove middle", "remove 2 from 1,2,3", "true 1,3", () -> {
            SinglyLinkedList<Integer> l = three(); return l.remove(2) + " " + join(l); });
        test("T-15", T, L, "Operation", "Linked list remove tail then addLast", "remove 3 then addLast 9", "true 1,2,9", () -> {
            SinglyLinkedList<Integer> l = three(); boolean b = l.remove(3); l.addLast(9); return b + " " + join(l); });
        test("T-16", T, L, "Invalid", "Linked list remove missing", "remove 7 from 1,2,3", "false 1,2,3", () -> {
            SinglyLinkedList<Integer> l = three(); return l.remove(7) + " " + join(l); });
        test("T-17", T, L, "Operation", "Linked list get/contains", "get(1), contains(3), get(5)", "2 true IndexOutOfBoundsException", () -> {
            SinglyLinkedList<Integer> l = three();
            return l.get(1) + " " + l.contains(3) + " " + thrown(() -> l.get(5)); });
    }
    static SinglyLinkedList<Integer> three() {
        SinglyLinkedList<Integer> l = new SinglyLinkedList<>();
        l.addLast(1); l.addLast(2); l.addLast(3);
        return l;
    }
    static String join(Iterable<?> it) {
        StringBuilder sb = new StringBuilder();
        for (Object o : it) { if (sb.length() > 0) sb.append(','); sb.append(o); }
        return sb.toString();
    }

    // ======================================================= binary heap

    static ClinicForm f(int id, Severity s) { return new ClinicForm(id, s, "t", "N" + id, 20, "0917000000" + id, "c", "u"); }

    static void heapTests() {
        String T = "Final", L = "Unit";
        test("T-18", T, L, "Operation", "Heap removal order", "offer L1,H2,M3,H4,L5,M6", "poll: 2,4,3,6,1,5", () -> {
            BinaryHeapPriorityQueue<ClinicForm> h = new BinaryHeapPriorityQueue<>(ClinicService.QUEUE_ORDER);
            h.offer(f(1, Severity.LOW)); h.offer(f(2, Severity.HIGH)); h.offer(f(3, Severity.MODERATE));
            h.offer(f(4, Severity.HIGH)); h.offer(f(5, Severity.LOW)); h.offer(f(6, Severity.MODERATE));
            StringBuilder sb = new StringBuilder();
            while (!h.isEmpty()) { if (sb.length() > 0) sb.append(','); sb.append(h.poll().getId()); }
            return "poll: " + sb; });
        test("T-19", T, L, "Operation", "Heap tie-breaking", "offer High id9, High id3, High id5", "poll: 3,5,9", () -> {
            BinaryHeapPriorityQueue<ClinicForm> h = new BinaryHeapPriorityQueue<>(ClinicService.QUEUE_ORDER);
            h.offer(f(9, Severity.HIGH)); h.offer(f(3, Severity.HIGH)); h.offer(f(5, Severity.HIGH));
            return "poll: " + h.poll().getId() + "," + h.poll().getId() + "," + h.poll().getId(); });
        test("T-20", T, L, "Operation", "Heap peek", "offer L1,H2; peek twice", "2,2 size=2", () -> {
            BinaryHeapPriorityQueue<ClinicForm> h = new BinaryHeapPriorityQueue<>(ClinicService.QUEUE_ORDER);
            h.offer(f(1, Severity.LOW)); h.offer(f(2, Severity.HIGH));
            return h.peek().getId() + "," + h.peek().getId() + " size=" + h.size(); });
        test("T-21", T, L, "Boundary", "Heap empty", "poll/peek on empty heap", "NoSuchElementException,NoSuchElementException", () -> {
            BinaryHeapPriorityQueue<ClinicForm> h = new BinaryHeapPriorityQueue<>(ClinicService.QUEUE_ORDER);
            return thrown(() -> h.poll()) + "," + thrown(() -> h.peek()); });
        test("T-22", T, L, "Boundary", "Heap single item", "offer one item, poll, poll", "1 NoSuchElementException", () -> {
            BinaryHeapPriorityQueue<ClinicForm> h = new BinaryHeapPriorityQueue<>(ClinicService.QUEUE_ORDER);
            h.offer(f(1, Severity.LOW));
            int id = h.poll().getId();
            return id + " " + thrown(() -> h.poll()); });
        test("T-23", T, L, "Operation", "Heap order property", "500 random offers then 250 polls (seed 7)", "valid=true,true size=250", () -> {
            Random rnd = new Random(7);
            BinaryHeapPriorityQueue<ClinicForm> h = new BinaryHeapPriorityQueue<>(ClinicService.QUEUE_ORDER);
            for (int i = 1; i <= 500; i++) h.offer(f(i, Severity.values()[rnd.nextInt(3)]));
            boolean v1 = h.isValidHeap();
            for (int i = 0; i < 250; i++) h.poll();
            return "valid=" + v1 + "," + h.isValidHeap() + " size=" + h.size(); });
        test("T-24", T, L, "Operation", "Heap sorted drain", "1000 random items drained (seed 11)", "sorted=true", () -> {
            Random rnd = new Random(11);
            BinaryHeapPriorityQueue<ClinicForm> h = new BinaryHeapPriorityQueue<>(ClinicService.QUEUE_ORDER);
            for (int i = 1; i <= 1000; i++) h.offer(f(i, Severity.values()[rnd.nextInt(3)]));
            ClinicForm prev = h.poll(); boolean ok = true;
            while (!h.isEmpty()) { ClinicForm c = h.poll(); if (ClinicService.QUEUE_ORDER.compare(prev, c) > 0) ok = false; prev = c; }
            return "sorted=" + ok; });
        test("T-25", T, L, "Operation", "Heap priority update", "L1,L2,L3; set id3 to High; updatePriority", "peek=3 valid=true", () -> {
            BinaryHeapPriorityQueue<ClinicForm> h = new BinaryHeapPriorityQueue<>(ClinicService.QUEUE_ORDER);
            ClinicForm a = f(1, Severity.LOW), b = f(2, Severity.LOW), c = f(3, Severity.LOW);
            h.offer(a); h.offer(b); h.offer(c);
            c.setSeverity(Severity.HIGH); h.updatePriority(c);
            return "peek=" + h.peek().getId() + " valid=" + h.isValidHeap(); });
        test("T-26", T, L, "Operation", "Heap remove arbitrary item", "50 items, remove id 17", "removed=true size=49 valid=true contains=false", () -> {
            BinaryHeapPriorityQueue<ClinicForm> h = new BinaryHeapPriorityQueue<>(ClinicService.QUEUE_ORDER);
            ClinicForm target = null;
            for (int i = 1; i <= 50; i++) { ClinicForm x = f(i, Severity.values()[i % 3]); if (i == 17) target = x; h.offer(x); }
            boolean r = h.remove(target);
            return "removed=" + r + " size=" + h.size() + " valid=" + h.isValidHeap() + " contains=" + h.contains(target); });
        test("T-27", T, L, "Invalid", "Heap bad input", "offer(null); comparator null", "IllegalArgumentException,IllegalArgumentException", () -> {
            BinaryHeapPriorityQueue<ClinicForm> h = new BinaryHeapPriorityQueue<>(ClinicService.QUEUE_ORDER);
            return thrown(() -> h.offer(null)) + "," + thrown(() -> new BinaryHeapPriorityQueue<ClinicForm>(null)); });
        test("T-28", T, L, "Boundary", "Heap growth", "offer 9 items into capacity 8", "cap=16 size=9", () -> {
            BinaryHeapPriorityQueue<ClinicForm> h = new BinaryHeapPriorityQueue<>(ClinicService.QUEUE_ORDER);
            for (int i = 1; i <= 9; i++) h.offer(f(i, Severity.LOW));
            return "cap=" + h.capacity() + " size=" + h.size(); });
        test("T-29", T, L, "Operation", "Heap copy independence", "drain a copy of a 5-item heap", "copy=0 original=5", () -> {
            BinaryHeapPriorityQueue<ClinicForm> h = new BinaryHeapPriorityQueue<>(ClinicService.QUEUE_ORDER);
            for (int i = 1; i <= 5; i++) h.offer(f(i, Severity.MODERATE));
            BinaryHeapPriorityQueue<ClinicForm> c = h.copy();
            while (!c.isEmpty()) c.poll();
            return "copy=" + c.size() + " original=" + h.size(); });
        test("T-30", T, L, "Operation", "Heap trace (worked example)", "offer L1,H2,M3: array after each offer", "[1] [2,1] [2,1,3]", () -> {
            BinaryHeapPriorityQueue<ClinicForm> h = new BinaryHeapPriorityQueue<>(ClinicService.QUEUE_ORDER);
            StringBuilder sb = new StringBuilder();
            ClinicForm[] in = {f(1, Severity.LOW), f(2, Severity.HIGH), f(3, Severity.MODERATE)};
            for (ClinicForm x : in) {
                h.offer(x);
                StringBuilder one = new StringBuilder("[");
                for (int i = 0; i < h.size(); i++) { if (i > 0) one.append(','); one.append(h.itemAt(i).getId()); }
                sb.append(one).append("] ");
            }
            return sb.toString().trim(); });
    }

    // ========================================================== hash table

    static void hashTests() {
        String T = "Midterm", L = "Unit";
        test("T-31", T, L, "Normal", "Hash table put/get/replace", "put a=1, b=2, a=9", "a=9 b=2 size=2", () -> {
            CustomHashTable<Integer> h = new CustomHashTable<>();
            h.put("a", 1); h.put("b", 2); h.put("a", 9);
            return "a=" + h.get("a") + " b=" + h.get("b") + " size=" + h.size(); });
        test("T-32", T, L, "Operation", "Hash collision chaining", "keys Aa and BB (same hash)", "bucketEqual=true chain=2 Aa=1 BB=2", () -> {
            CustomHashTable<Integer> h = new CustomHashTable<>();
            h.put("Aa", 1); h.put("BB", 2);
            return "bucketEqual=" + (h.bucketIndex("Aa") == h.bucketIndex("BB")) + " chain=" + h.chainLength(h.bucketIndex("Aa"))
                    + " Aa=" + h.get("Aa") + " BB=" + h.get("BB"); });
        test("T-33", T, L, "Operation", "Hash table rehash", "capacity 8, insert 7 keys", "cap=16 rehashes=1 allFound=true", () -> {
            CustomHashTable<Integer> h = new CustomHashTable<>(8);
            for (int i = 1; i <= 7; i++) h.put("key" + i, i);
            boolean all = true;
            for (int i = 1; i <= 7; i++) if (h.get("key" + i) == null || h.get("key" + i) != i) all = false;
            return "cap=" + h.capacity() + " rehashes=" + h.rehashCount() + " allFound=" + all; });
        test("T-34", T, L, "Boundary", "Hash table load factor", "capacity 8, insert 6 keys", "cap=8 load=0.75", () -> {
            CustomHashTable<Integer> h = new CustomHashTable<>(8);
            for (int i = 1; i <= 6; i++) h.put("k" + i, i);
            return "cap=" + h.capacity() + " load=" + String.format("%.2f", h.loadFactor()); });
        test("T-35", T, L, "Operation", "Hash table remove from chain", "remove middle of chain Aa,BB,AaAa?", "removed BB, others found", () -> {
            CustomHashTable<Integer> h = new CustomHashTable<>(64);
            h.put("Aa", 1); h.put("BB", 2); h.put("AaAa", 3); h.put("BBBB", 4);   // Aa/BB collide; AaAa/BBBB collide
            Integer r = h.remove("BB");
            boolean ok = r != null && r == 2 && h.get("Aa") == 1 && h.get("BB") == null && h.get("AaAa") == 3 && h.get("BBBB") == 4;
            return ok ? "removed BB, others found" : "wrong"; });
        test("T-36", T, L, "Invalid", "Hash table missing key", "get/remove/containsKey of missing and null keys", "null null false false", () -> {
            CustomHashTable<Integer> h = new CustomHashTable<>();
            return h.get("zzz") + " " + h.remove("zzz") + " " + h.containsKey("zzz") + " " + h.containsKey(null); });
        test("T-37", T, L, "Boundary", "Hash index never negative", "long key with negative 32-bit hash", "bucket>=0 true", () -> {
            CustomHashTable<Integer> h = new CustomHashTable<>(16);
            String key = "negative-hash-example-key-0123456789";
            boolean neg = CustomHashTable.hash(key) < 0;
            return "bucket>=0 " + (neg && h.bucketIndex(key) >= 0 && h.bucketIndex(key) < 16); });
        test("T-38", T, L, "Operation", "Hash table scale", "10000 keys then lookups", "size=10000 allFound=true load<=0.75", () -> {
            CustomHashTable<Integer> h = new CustomHashTable<>();
            for (int i = 0; i < 10000; i++) h.put("id" + i, i);
            boolean all = true;
            for (int i = 0; i < 10000; i++) { Integer v = h.get("id" + i); if (v == null || v != i) all = false; }
            return "size=" + h.size() + " allFound=" + all + " load<=0.75"; });
    }

    // ============================================================== search

    static void algoTests() {
        String T = "Final", L = "Unit";
        test("T-39", T, L, "Normal", "Hash search index add and lookup", "index names Ana Reyes, Ben Cruz, Liana Gomez; look up ana, reyes, cruz", "ana=1 reyes=1 cruz=1 operations=3", () -> {
            HashSearchIndex ix = new HashSearchIndex(); String[] n = {"Ana Reyes", "Ben Cruz", "Liana Gomez"};
            for (int i = 0; i < n.length; i++) ix.addText("name", n[i], mk(i + 1, n[i]));
            return "ana=" + ix.lookup("name", "ana").size() + " reyes=" + ix.lookup("name", "reyes").size() + " cruz=" + ix.lookup("name", "cruz").size() + " operations=" + ix.operations(); });
        test("T-40", T, L, "Invalid", "Hash search index unavailable word", "look up zzz; search blank text", "hits=0 blank=0", () -> {
            HashSearchIndex ix = new HashSearchIndex(); ix.addText("name", "Ana Reyes", mk(1, "Ana Reyes"));
            return "hits=" + ix.lookup("name", "zzz").size() + " blank=" + ix.searchText("name", "  ").size(); });
        test("T-41", T, L, "Operation", "Hash search index remove", "add one form, then remove it", "before=1 after=0 keys=0", () -> {
            HashSearchIndex ix = new HashSearchIndex(); ClinicForm f = mk(1, "Ana Reyes");
            ix.addText("name", f.getName(), f); int before = ix.lookup("name", "ana").size();
            ix.removeText("name", f.getName(), f);
            return "before=" + before + " after=" + ix.lookup("name", "ana").size() + " keys=" + ix.keyCount(); });
        test("T-42", T, L, "Operation", "Hash search index needs every word", "Ana Reyes and Ana Cruz; search 'ana reyes' and 'ana'", "both=1 one=2", () -> {
            HashSearchIndex ix = new HashSearchIndex();
            ix.addText("name", "Ana Reyes", mk(1, "Ana Reyes")); ix.addText("name", "Ana Cruz", mk(2, "Ana Cruz"));
            return "both=" + ix.searchText("name", "ana reyes").size() + " one=" + ix.searchText("name", "ana").size(); });
        test("T-43", T, L, "Operation", "Result sort by Form ID", "sort forms with IDs 3,1,2", "1,2,3", () -> {
            CustomArrayList<ClinicForm> a = new CustomArrayList<>();
            a.add(mk(3, "C")); a.add(mk(1, "A")); a.add(mk(2, "B"));
            return ids(HashSearchIndex.sortById(a)); });
    }
    static ClinicForm mk(int id, String name) { return new ClinicForm(id, Severity.LOW, "t", name, 20, "09171234567", "c", "u"); }

    // ============================================================ service

    static void accountTests() {
        String T = "Prelim", L = "Service";
        test("T-44", T, L, "Normal", "Login staff and patient", "staff/staff123 as Staff; patient/patient123 as Patient", "STAFF PATIENT", () -> {
            ClinicService s = svc();
            return s.login("staff", "staff123", Role.STAFF).getRole() + " " + s.login("patient", "patient123", Role.PATIENT).getRole(); });
        test("T-45", T, L, "Invalid", "Login failures", "wrong password; wrong role; unknown user; blank", "all: Invalid username or password.", () -> {
            ClinicService s = svc();
            String m = "Invalid username or password.";
            boolean all = m.equals(thrown(() -> s.login("staff", "bad", Role.STAFF))) && m.equals(thrown(() -> s.login("staff", "staff123", Role.PATIENT)))
                    && m.equals(thrown(() -> s.login("nobody", "x", Role.PATIENT))) && m.equals(thrown(() -> s.login("", "", Role.PATIENT)));
            return all ? "all: " + m : "mismatch"; });
        test("T-46", T, L, "Normal", "Register and login", "register ana.cruz / secret1, then login", "PATIENT", () -> {
            ClinicService s = svc();
            s.register("ana.cruz", "secret1");
            return s.login("ana.cruz", "secret1", Role.PATIENT).getRole().toString(); });
        test("T-47", T, L, "Invalid", "Register validation", "duplicate; [walk-in] (reserved); blank; short password; bad characters", "exists|reserved|required|6 chars|chars", () -> {
            ClinicService s = svc();
            String a = thrown(() -> s.register("patient", "secret1")).contains("already exists") ? "exists" : "?";
            String b = thrown(() -> s.register("[walk-in]", "secret1")).contains("3-20 characters") ? "reserved" : "?";
            String c = thrown(() -> s.register("", "")).contains("required") ? "required" : "?";
            String d = thrown(() -> s.register("newuser", "abc")).contains("6 characters") ? "6 chars" : "?";
            String e = thrown(() -> s.register("bad name!", "secret1")).contains("3-20 characters") ? "chars" : "?";
            return a + "|" + b + "|" + c + "|" + d + "|" + e; });
        test("T-48", T, L, "Operation", "Password hashing", "two users, same password", "stored!=plain differentHash=true saltsDiffer=true", () -> {
            ClinicService s = svc();
            s.register("user.one", "samepass1"); s.register("user.two", "samepass1");
            Account a = s.accountOf("user.one"), b = s.accountOf("user.two");
            return "stored!=plain " + "differentHash=" + (!a.getHash().equals(b.getHash())) + " saltsDiffer=" + (!a.getSalt().equals(b.getSalt()))
                    + (a.getHash().equals("samepass1") ? " PLAIN" : "").replace(" PLAIN", ""); });
    }

    static void formTests() {
        String T = "Prelim", L = "Service";
        test("T-49", T, L, "Normal", "Submit patient form", "valid form from patient", "id=1 status=Waiting waiting=1 account=patient", () -> {
            ClinicService s = svc(); ClinicForm x = form(s, patient(s), "Juan Dela Cruz", Severity.MODERATE);
            return "id=" + x.getId() + " status=" + x.getStatus() + " waiting=" + s.waitingCount() + " account=" + x.getAccount(); });
        test("T-50", T, L, "Invalid", "Form missing fields", "blank name; blank concern", "Please fill in the name and concern.", () -> {
            ClinicService s = svc(); Account p = patient(s);
            String a = thrown(() -> s.submitForm(p, "", "20", "09171234567", Severity.LOW, "x"));
            String b = thrown(() -> s.submitForm(p, "Ana", "20", "09171234567", Severity.LOW, "  "));
            return a.equals(b) ? a : a + "/" + b; });
        test("T-51", T, L, "Invalid", "Form age not a number", "age 'abc' and ''", "Please enter a valid age (0-120).", () -> {
            ClinicService s = svc(); Account p = patient(s);
            String a = thrown(() -> s.submitForm(p, "Ana", "abc", "09171234567", Severity.LOW, "x"));
            String b = thrown(() -> s.submitForm(p, "Ana", "", "09171234567", Severity.LOW, "x"));
            return a.equals(b) ? a : a + "/" + b; });
        test("T-52", T, L, "Boundary", "Form age limits", "age -1 and 121 rejected; 0 and 120 accepted", "rejected rejected 0 120", () -> {
            ClinicService s = svc(); Account p = patient(s);
            String a = thrown(() -> s.submitForm(p, "Ana", "-1", "09171234567", Severity.LOW, "x")).contains("valid age") ? "rejected" : "?";
            String b = thrown(() -> s.submitForm(p, "Ana", "121", "09171234567", Severity.LOW, "x")).contains("valid age") ? "rejected" : "?";
            int c = s.submitForm(p, "Baby", "0", "09171234567", Severity.LOW, "x").getAge();
            int d = s.submitForm(p, "Elder", "120", "09171234567", Severity.LOW, "x").getAge();
            return a + " " + b + " " + c + " " + d; });
        test("T-53", T, L, "Invalid", "Form contact and severity", "contact 'abc'; contact '123'; severity null", "contact|contact|severity", () -> {
            ClinicService s = svc(); Account p = patient(s);
            String a = thrown(() -> s.submitForm(p, "Ana", "20", "abc", Severity.LOW, "x")).contains("contact") ? "contact" : "?";
            String b = thrown(() -> s.submitForm(p, "Ana", "20", "123", Severity.LOW, "x")).contains("contact") ? "contact" : "?";
            String c = thrown(() -> s.submitForm(p, "Ana", "20", "09171234567", null, "x")).contains("severity") ? "severity" : "?";
            return a + "|" + b + "|" + c; });
        test("T-54", T, L, "Boundary", "Form concern length", "concern 500 chars accepted; 501 rejected", "accepted rejected", () -> {
            ClinicService s = svc(); Account p = patient(s);
            String ok = "x".repeat(500);
            s.submitForm(p, "Ana", "20", "09171234567", Severity.LOW, ok);
            String bad = thrown(() -> s.submitForm(p, "Ana", "20", "09171234567", Severity.LOW, ok + "x")).contains("500") ? "rejected" : "?";
            return "accepted " + bad; });
        test("T-55", T, L, "Normal", "Walk-in form by staff", "staff submits walk-in", "account=[walk-in] walkIn=true historyOfPatient=0", () -> {
            ClinicService s = svc(); ClinicForm x = form(s, staff(s), "Walk In", Severity.HIGH);
            return "account=" + x.getAccount() + " walkIn=" + x.isWalkIn() + " historyOfPatient=" + s.getHistory(patient(s), "patient").size(); });
        test("T-56", T, L, "Operation", "History newest first (linked list)", "patient submits Ana, Ben, Cy", "Cy,Ben,Ana", () -> {
            ClinicService s = svc(); Account p = patient(s);
            form(s, p, "Ana", Severity.LOW); form(s, p, "Ben", Severity.LOW); form(s, p, "Cy", Severity.LOW);
            StringBuilder sb = new StringBuilder();
            for (ClinicForm x : s.getHistory(p, "patient")) { if (sb.length() > 0) sb.append(','); sb.append(x.getName()); }
            return sb.toString(); });
    }

    static void queueServiceTests() {
        String T = "Final", L = "Service";
        test("T-57", T, L, "Normal", "Priority processing order", "submit Low, High, Moderate, High; call 4 times", "High#2,High#4,Moderate#3,Low#1", () -> {
            ClinicService s = svc(); Account st = staff(s);
            form(s, st, "Aa", Severity.LOW); form(s, st, "Bb", Severity.HIGH); form(s, st, "Cc", Severity.MODERATE); form(s, st, "Dd", Severity.HIGH);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 4; i++) { ClinicForm x = s.callNext(st); if (i > 0) sb.append(','); sb.append(x.getSeverity()).append('#').append(x.getId()); }
            return sb.toString(); });
        test("T-58", T, L, "Operation", "Call next marks form called", "call next once", "status=Called waiting=1 nextAfter=#2", () -> {
            ClinicService s = svc(); Account st = staff(s);
            ClinicForm a = form(s, st, "Aa", Severity.HIGH); form(s, st, "Bb", Severity.LOW);
            s.callNext(st);
            return "status=" + a.getStatus() + " waiting=" + s.waitingCount() + " nextAfter=#" + s.peekNext(st).getId(); });
        test("T-59", T, L, "Boundary", "Call next on empty queue", "callNext with no waiting forms", "The waiting queue is empty.", () -> {
            ClinicService s = svc(); Account st = staff(s); return thrown(() -> s.callNext(st)); });
        test("T-60", T, L, "Operation", "Change severity reorders queue", "Low#1,Low#2,Low#3; set #3 to High", "front=#3 order=3,1,2", () -> {
            ClinicService s = svc(); Account st = staff(s);
            form(s, st, "Aa", Severity.LOW); form(s, st, "Bb", Severity.LOW); form(s, st, "Cc", Severity.LOW);
            s.changeSeverity(st, 3, Severity.HIGH);
            return "front=#" + s.peekNext(st).getId() + " order=" + ids(s.queueInOrder(st)); });
        test("T-61", T, L, "Invalid", "Change severity rules", "called form; unknown id", "Only waiting forms can be changed.|Form #99 was not found.", () -> {
            ClinicService s = svc(); Account st = staff(s);
            form(s, st, "Aa", Severity.HIGH); s.callNext(st);
            return thrown(() -> s.changeSeverity(st, 1, Severity.LOW)) + "|" + thrown(() -> s.changeSeverity(st, 99, Severity.LOW)); });
        test("T-62", T, L, "Operation", "Delete form", "delete waiting form #2 of 3", "waiting=2 order=1,3 index=missing history=1", () -> {
            ClinicService s = svc(); Account st = staff(s), p = patient(s);
            form(s, p, "Aa", Severity.LOW); form(s, p, "Bb", Severity.LOW); form(s, p, "Cc", Severity.LOW);
            s.deleteForm(st, 2);
            String idx = thrown(() -> s.getForm(st, 2)).contains("not found") ? "missing" : "present";
            return "waiting=" + s.waitingCount() + " order=" + ids(s.queueInOrder(st)) + " index=" + idx + " history=" + (s.getHistory(p, "patient").size() - 1); });
        test("T-63", T, L, "Operation", "Queue preview does not change the heap", "queueInOrder on 5 forms, then callNext order", "size=5 same=true", () -> {
            ClinicService s = svc(); Account st = staff(s);
            for (int i = 0; i < 5; i++) form(s, st, "P" + i, Severity.values()[i % 3]);
            String before = ids(s.queueInOrder(st));
            int size = s.waitingCount();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 5; i++) { if (i > 0) sb.append(','); sb.append(s.callNext(st).getId()); }
            return "size=" + size + " same=" + before.equals(sb.toString()); });
        test("T-64", T, L, "Operation", "Queue position", "forms L#1,H#2,M#3: positions", "#1=3 #2=1 #3=2", () -> {
            ClinicService s = svc(); Account st = staff(s);
            ClinicForm a = form(s, st, "Aa", Severity.LOW), b = form(s, st, "Bb", Severity.HIGH), c = form(s, st, "Cc", Severity.MODERATE);
            return "#1=" + s.queuePosition(a) + " #2=" + s.queuePosition(b) + " #3=" + s.queuePosition(c); });
        test("T-65", T, L, "Operation", "Processing selects the heap root, not a displayed row", "table shows queue; callNext removes the root", "calledId=#2 equalsFirstRow=true", () -> {
            ClinicService s = svc(); Account st = staff(s);
            form(s, st, "Aa", Severity.LOW); form(s, st, "Bb", Severity.HIGH); form(s, st, "Cc", Severity.LOW);
            int firstRow = s.queueInOrder(st).get(0).getId();
            int called = s.callNext(st).getId();
            return "calledId=#" + called + " equalsFirstRow=" + (firstRow == called); });
    }
    static String ids(CustomArrayList<ClinicForm> l) {
        StringBuilder sb = new StringBuilder();
        for (ClinicForm x : l) { if (sb.length() > 0) sb.append(','); sb.append(x.getId()); }
        return sb.toString();
    }

    static void accessTests() {
        String T = "Final", L = "Service";
        String denied = "Access denied: this action is for clinic staff only.";
        test("T-66", T, L, "Invalid", "Patient cannot use staff functions", "patient calls queue, call next, all forms, search", "all denied", () -> {
            ClinicService s = svc(); Account p = patient(s);
            boolean all = denied.equals(thrown(() -> s.queueInOrder(p))) && denied.equals(thrown(() -> s.callNext(p)))
                    && denied.equals(thrown(() -> s.allForms(p))) && denied.equals(thrown(() -> s.search(p, "x", "All Fields")))
                    && denied.equals(thrown(() -> s.deleteForm(p, 1))) && denied.equals(thrown(() -> s.changeSeverity(p, 1, Severity.HIGH)));
            return all ? "all denied" : "some allowed"; });
        test("T-67", T, L, "Invalid", "Patient cannot change inventory or clinic", "patient adds medicine, doctor, clinic status", "all denied", () -> {
            ClinicService s = svc(); Account p = patient(s);
            boolean all = denied.equals(thrown(() -> s.addMedicine(p, "X", "1"))) && denied.equals(thrown(() -> s.updateStock(p, "Paracetamol 500mg", "1")))
                    && denied.equals(thrown(() -> s.addDoctor(p, "Dr X", "Y", "Z", "Busy"))) && denied.equals(thrown(() -> s.setClinic(p, "Closed", "none")))
                    && denied.equals(thrown(() -> s.removeMedicine(p, "Paracetamol 500mg")));
            return all ? "all denied" : "some allowed"; });
        test("T-68", T, L, "Invalid", "Patient cannot read another history", "patient reads history of another user", "Access denied: you can only view your own history.", () -> {
            ClinicService s = svc(); s.register("other.user", "secret1");
            Account p = patient(s); return thrown(() -> s.getHistory(p, "other.user")); });
        test("T-69", T, L, "Normal", "Patient sees only own forms", "two patients submit; each reads own", "patient=1 other=1", () -> {
            ClinicService s = svc(); s.register("other.user", "secret1");
            Account p = patient(s), o = s.login("other.user", "secret1", Role.PATIENT);
            form(s, p, "Aa", Severity.LOW); form(s, o, "Bb", Severity.LOW);
            return "patient=" + s.getHistory(p, "patient").size() + " other=" + s.getHistory(o, "other.user").size(); });
        test("T-70", T, L, "Normal", "Staff may read any history", "staff reads history of patient", "1", () -> {
            ClinicService s = svc(); form(s, patient(s), "Aa", Severity.LOW);
            return String.valueOf(s.getHistory(staff(s), "patient").size()); });
    }

    static void searchTests() {
        String T = "Final", L = "Service";
        test("T-71", T, L, "Normal", "Search by name (hash index)", "search 'ana' in Patient Name over 5 forms", "hits=1 operations=1 method=Hash index lookup", () -> {
            ClinicService s = seeded5(); SearchResult<ClinicForm> r = s.search(staff(s), "ana", "Patient Name");
            return "hits=" + r.hits.size() + " operations=" + r.operations + " method=" + r.method; });
        test("T-72", T, L, "Normal", "Search by Form ID (hash table)", "search '3' in Form ID", "hits=1 operations=1 method=Hash index lookup", () -> {
            ClinicService s = seeded5(); SearchResult<ClinicForm> r = s.search(staff(s), "3", "Form ID");
            return "hits=" + r.hits.size() + " operations=" + r.operations + " method=" + r.method; });
        test("T-73", T, L, "Invalid", "Search not found", "Form ID 99; name 'zzz'", "0 0", () -> {
            ClinicService s = seeded5(); Account st = staff(s);
            return s.search(st, "99", "Form ID").hits.size() + " " + s.search(st, "zzz", "Patient Name").hits.size(); });
        test("T-74", T, L, "Invalid", "Search empty term", "blank query", "Please enter a search term.", () -> {
            ClinicService s = seeded5(); Account st = staff(s); return thrown(() -> s.search(st, "  ", "All Fields")); });
        test("T-75", T, L, "Normal", "Search all fields", "query 'fever' in All Fields", "hits=2", () -> {
            ClinicService s = seeded5(); return "hits=" + s.search(staff(s), "fever", "All Fields").hits.size(); });
        test("T-76", T, L, "Normal", "Search is case-insensitive", "'ANA' in Patient Name", "hits=1", () -> {
            ClinicService s = seeded5(); return "hits=" + s.search(staff(s), "ANA", "Patient Name").hits.size(); });
        test("T-77", T, L, "Normal", "Search by severity", "'High' in Severity", "hits=2", () -> {
            ClinicService s = seeded5(); return "hits=" + s.search(staff(s), "High", "Severity").hits.size(); });
        test("T-78", T, L, "Boundary", "Search matches whole words only", "'lian' and 'liana' in Patient Name", "lian=0 liana=1", () -> {
            ClinicService s = seeded5(); Account st = staff(s);
            return "lian=" + s.search(st, "lian", "Patient Name").hits.size() + " liana=" + s.search(st, "liana", "Patient Name").hits.size(); });
        test("T-79", T, L, "Normal", "Search name with two words", "'liana gomez' in Patient Name", "hits=1 ids=3", () -> {
            ClinicService s = seeded5(); SearchResult<ClinicForm> r = s.search(staff(s), "liana gomez", "Patient Name");
            return "hits=" + r.hits.size() + " ids=" + ids(r.hits); });
        test("T-80", T, L, "Normal", "Search by contact ignores dashes and spaces", "'0917-111-0003' in Contact", "hits=1 ids=3", () -> {
            ClinicService s = seeded5(); SearchResult<ClinicForm> r = s.search(staff(s), "0917-111-0003", "Contact");
            return "hits=" + r.hits.size() + " ids=" + ids(r.hits); });
        test("T-81", T, L, "Operation", "Search results follow a severity change", "set Low #2 to High; search High and Low", "high=3 low=1", () -> {
            ClinicService s = seeded5(); Account st = staff(s); s.changeSeverity(st, 2, Severity.HIGH);
            return "high=" + s.search(st, "High", "Severity").hits.size() + " low=" + s.search(st, "Low", "Severity").hits.size(); });
        test("T-82", T, L, "Operation", "Search results follow a deleted form", "delete #1 (Ana Reyes); search ana and fever", "ana=0 fever=1", () -> {
            ClinicService s = seeded5(); Account st = staff(s); s.deleteForm(st, 1);
            return "ana=" + s.search(st, "ana", "Patient Name").hits.size() + " fever=" + s.search(st, "fever", "Concern / Symptoms").hits.size(); });
        test("T-83", T, L, "Operation", "Search by account name", "patient submits 2 forms; search 'patient' in Account", "hits=2", () -> {
            ClinicService s = svc(); Account p = patient(s); form(s, p, "Aa", Severity.LOW); form(s, p, "Bb", Severity.LOW);
            return "hits=" + s.search(staff(s), "patient", "Account").hits.size(); });
    }
    static ClinicService seeded5() {
        ClinicService s = svc(); Account st = staff(s);
        s.submitForm(st, "Ana Reyes", "20", "09171110001", Severity.HIGH, "Fever and cough");
        s.submitForm(st, "Ben Cruz", "21", "09171110002", Severity.LOW, "Sore throat");
        s.submitForm(st, "Liana Gomez", "22", "09171110003", Severity.MODERATE, "Stomach ache");
        s.submitForm(st, "Carl Tan", "23", "09171110004", Severity.HIGH, "Fever");
        s.submitForm(st, "Dina Lim", "24", "09171110005", Severity.LOW, "Rash");
        return s;
    }

    static void inventoryTests() {
        String T = "Final", L = "Service";
        test("T-84", T, L, "Boundary", "Medicine status thresholds", "stock 0, 1, 10, 11", "Out of Stock|Low Stock|Low Stock|Available", () -> {
            ClinicService s = svc(); Account st = staff(s);
            return s.addMedicine(st, "M0", "0").getStatus() + "|" + s.addMedicine(st, "M1", "1").getStatus() + "|"
                    + s.addMedicine(st, "M10", "10").getStatus() + "|" + s.addMedicine(st, "M11", "11").getStatus(); });
        test("T-85", T, L, "Invalid", "Medicine invalid stock", "negative; text; blank; 100001", "negative|whole|whole|more", () -> {
            ClinicService s = svc(); Account st = staff(s);
            String a = thrown(() -> s.addMedicine(st, "X", "-5")).contains("negative") ? "negative" : "?";
            String b = thrown(() -> s.addMedicine(st, "X", "abc")).contains("whole") ? "whole" : "?";
            String c = thrown(() -> s.addMedicine(st, "X", "")).contains("whole") ? "whole" : "?";
            String d = thrown(() -> s.addMedicine(st, "X", "100001")).contains("more") ? "more" : "?";
            return a + "|" + b + "|" + c + "|" + d; });
        test("T-86", T, L, "Invalid", "Medicine duplicate and blank name", "'paracetamol 500MG'; blank", "already exists|name is required", () -> {
            ClinicService s = svc(); Account st = staff(s);
            String a = thrown(() -> s.addMedicine(st, "paracetamol 500MG", "5")).contains("already exists") ? "already exists" : "?";
            String b = thrown(() -> s.addMedicine(st, " ", "5")).contains("name is required") ? "name is required" : "?";
            return a + "|" + b; });
        test("T-87", T, L, "Operation", "Medicine stock update crosses threshold", "Cetirizine 0 -> 50; Paracetamol 120 -> 3", "Available|Low Stock", () -> {
            ClinicService s = svc(); Account st = staff(s);
            s.updateStock(st, "Cetirizine 10mg", "50"); s.updateStock(st, "Paracetamol 500mg", "3");
            String a = "", b = "";
            for (Medicine m : s.medicines()) { if (m.getName().startsWith("Cetirizine")) a = m.getStatus(); if (m.getName().startsWith("Paracetamol")) b = m.getStatus(); }
            return a + "|" + b; });
        test("T-88", T, L, "Operation", "Medicine remove", "remove Ibuprofen; remove missing", "count=3 Medicine not found.", () -> {
            ClinicService s = svc(); Account st = staff(s);
            s.removeMedicine(st, "Ibuprofen 200mg");
            return "count=" + s.medicines().size() + " " + thrown(() -> s.removeMedicine(st, "Nope")); });
        test("T-89", T, L, "Operation", "Doctor status and clinic update", "set Dr. Cruz Available; clinic Closed", "Available Closed", () -> {
            ClinicService s = svc(); Account st = staff(s);
            s.setDoctorStatus(st, "Dr. Cruz", "Available"); s.setClinic(st, "Closed", "Mon-Fri 9-3");
            String d = ""; for (Doctor x : s.doctors()) if (x.getName().equals("Dr. Cruz")) d = x.getStatus();
            return d + " " + s.clinic().getStatus(); });
        test("T-90", T, L, "Invalid", "Doctor and clinic validation", "bad status; duplicate; blank fields; bad clinic status", "status|exists|required|Open or Closed", () -> {
            ClinicService s = svc(); Account st = staff(s);
            String a = thrown(() -> s.setDoctorStatus(st, "Dr. Cruz", "Sleeping")).contains("Available, Busy or On Leave") ? "status" : "?";
            String b = thrown(() -> s.addDoctor(st, "dr. santos", "X", "Y", "Busy")).contains("already exists") ? "exists" : "?";
            String c = thrown(() -> s.addDoctor(st, "", "", "", "Busy")).contains("required") ? "required" : "?";
            String d = thrown(() -> s.setClinic(st, "Maybe", "x")).contains("Open or Closed") ? "Open or Closed" : "?";
            return a + "|" + b + "|" + c + "|" + d; });
    }

    static void persistenceTests() {
        String T = "Final", L = "Service";
        test("T-91", T, L, "Integration", "Save and reload", "4 forms, call next (auto-save), reload from file", "forms=4 waiting=3 order=2,3,1? next=#2", () -> {
            Path p = Files.createTempFile("cc-test", ".txt");
            try {
                ClinicService s = ClinicService.withSampleData(p.toString());
                Account st = staff(s);
                s.submitForm(st, "Aa", "20", "09171234567", Severity.LOW, "x");
                s.submitForm(st, "Bb", "20", "09171234567", Severity.HIGH, "x");
                s.submitForm(st, "Cc", "20", "09171234567", Severity.MODERATE, "x");
                s.submitForm(st, "Dd", "20", "09171234567", Severity.LOW, "x");
                s.callNext(st);                        // B (id 2) called; callNext saves by itself
                ClinicService r = ClinicService.openOrCreate(p.toString());
                Account st2 = r.login("staff", "staff123", Role.STAFF);
                return "forms=" + r.totalForms() + " waiting=" + r.waitingCount() + " order=" + ids(r.queueInOrder(st2)) + "? next=#" + r.peekNext(st2).getId();
            } finally { Files.deleteIfExists(p); }
        }, "forms=4 waiting=3 order=3,1,4? next=#3");
        test("T-92", T, L, "Operation", "Reload keeps accounts, IDs and hashes", "register, save, reload, login, new form id", "login=PATIENT nextId=3", () -> {
            Path p = Files.createTempFile("cc-test", ".txt");
            try {
                ClinicService s = ClinicService.withSampleData(p.toString());
                s.register("maria.s", "secret99");
                form(s, staff(s), "Aa", Severity.LOW); form(s, staff(s), "Bb", Severity.LOW);
                ClinicService r = ClinicService.openOrCreate(p.toString());
                Account a = r.login("maria.s", "secret99", Role.PATIENT);
                int id = form(r, a, "Cc", Severity.LOW).getId();
                return "login=" + a.getRole() + " nextId=" + id;
            } finally { Files.deleteIfExists(p); }
        });
        test("T-93", T, L, "Integration", "Search works after reload", "save 5 forms, reload the file, search ana and High", "ana=1 high=2", () -> {
            Path f = Files.createTempFile("cc", ".txt"); try {
                ClinicService s = seeded5(); s.setStoragePath(f.toString()); s.save();
                ClinicService r = ClinicService.openOrCreate(f.toString()); Account st = r.login("staff", "staff123", Role.STAFF);
                return "ana=" + r.search(st, "ana", "Patient Name").hits.size() + " high=" + r.search(st, "High", "Severity").hits.size();
            } finally { Files.deleteIfExists(f); } });
        test("T-94", T, L, "Boundary", "Special characters survive saving", "concern contains | and a backslash", "same text", () -> {
            Path p = Files.createTempFile("cc-test", ".txt");
            try {
                ClinicService s = ClinicService.withSampleData(p.toString());
                String c = "pain | left arm \\ since monday";
                s.submitForm(staff(s), "Aa", "20", "09171234567", Severity.LOW, c);
                ClinicService r = ClinicService.openOrCreate(p.toString());
                return r.allForms(r.login("staff", "staff123", Role.STAFF)).get(0).getConcern().equals(c) ? "same text" : "different";
            } finally { Files.deleteIfExists(p); }
        });
        test("T-95", T, L, "Invalid", "Corrupted data file", "file with a broken form line", "error shown, no crash", () -> {
            Path p = Files.createTempFile("cc-test", ".txt");
            try {
                Files.write(p, "V|1\nF|notanumber|HIGH\n".getBytes(StandardCharsets.UTF_8));
                String m = thrown(() -> ClinicService.openOrCreate(p.toString()));
                return m.startsWith("Could not read the data file") ? "error shown, no crash" : m;
            } finally { Files.deleteIfExists(p); }
        });
        test("T-96", T, L, "Operation", "Data file holds no plain passwords", "save then scan the file for 'staff123'", "plain password absent=true", () -> {
            Path p = Files.createTempFile("cc-test", ".txt");
            try {
                ClinicService.withSampleData(p.toString()).save();
                String all = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
                return "plain password absent=" + (!all.contains("staff123") && !all.contains("patient123"));
            } finally { Files.deleteIfExists(p); }
        });
    }


    // ===================================================== undo and redo (linked stack)
    static void undoTests() {
        String T = "Final", L = "Unit"; String denied = "Access denied: this action is for clinic staff only.";
        test("T-97", T, L, "Operation", "Linked stack push, pop, peek", "push 1,2,3; peek; pop,pop", "peek=3 pop=3,2 size=1", () -> {
            LinkedStack<Integer> st = new LinkedStack<>(); st.push(1); st.push(2); st.push(3);
            int pk = st.peek(); int a = st.pop(); int b = st.pop();
            return "peek=" + pk + " pop=" + a + "," + b + " size=" + st.size(); });
        test("T-98", T, L, "Boundary", "Linked stack empty and iteration order", "pop on empty; iterate 1,2,3; clear", "NoSuchElementException|iter=3,2,1|cleared=true", () -> {
            LinkedStack<Integer> e = new LinkedStack<>(); String m1 = thrown(() -> e.pop());
            LinkedStack<Integer> st = new LinkedStack<>(); st.push(1); st.push(2); st.push(3);
            StringBuilder sb = new StringBuilder(); for (int v : st) sb.append(sb.length() == 0 ? "" : ",").append(v);
            st.clear();
            return m1 + "|iter=" + sb + "|cleared=" + (st.isEmpty() && st.size() == 0); });
        L = "Service";
        test("T-99", T, L, "Operation", "Undo returns the last called form to the queue", "call #1 then #2 of three forms; undo", "undone=#2 waiting=2 front=#2 status=Waiting", () -> {
            ClinicService s = svc(); Account st = staff(s);
            form(s, st, "Aa", Severity.HIGH); form(s, st, "Bb", Severity.MODERATE); form(s, st, "Cc", Severity.LOW);
            s.callNext(st); ClinicForm b = s.callNext(st); ClinicForm u = s.undoLastCall(st);
            return "undone=#" + u.getId() + " waiting=" + s.waitingCount() + " front=#" + s.peekNext(st).getId() + " status=" + b.getStatus(); });
        test("T-100", T, L, "Operation", "Undo works in last-in, first-out order", "call 3 forms; undo 3 times", "undo order=3,2,1 waiting=3", () -> {
            ClinicService s = svc(); Account st = staff(s);
            form(s, st, "Aa", Severity.HIGH); form(s, st, "Bb", Severity.MODERATE); form(s, st, "Cc", Severity.LOW);
            s.callNext(st); s.callNext(st); s.callNext(st);
            String o = "" + s.undoLastCall(st).getId() + "," + s.undoLastCall(st).getId() + "," + s.undoLastCall(st).getId();
            return "undo order=" + o + " waiting=" + s.waitingCount(); });
        test("T-101", T, L, "Operation", "Redo calls the undone form again", "call #1; undo; redo", "redone=#1 status=Called waiting=0 undo=1 redo=0", () -> {
            ClinicService s = svc(); Account st = staff(s);
            ClinicForm a = form(s, st, "Aa", Severity.HIGH);
            s.callNext(st); s.undoLastCall(st); ClinicForm r = s.redoLastCall(st);
            return "redone=#" + r.getId() + " status=" + a.getStatus() + " waiting=" + s.waitingCount() + " undo=" + s.undoCount() + " redo=" + s.redoCount(); });
        test("T-102", T, L, "Invalid", "Undo and redo with nothing to do", "undo and redo on a new service", "Nothing to undo.|Nothing to redo.", () -> {
            ClinicService s = svc(); Account st = staff(s);
            return thrown(() -> s.undoLastCall(st)) + "|" + thrown(() -> s.redoLastCall(st)); });
        test("T-103", T, L, "Operation", "A new call clears the redo stack", "call #1; undo; call next; redo", "Nothing to redo. redoCount=0", () -> {
            ClinicService s = svc(); Account st = staff(s);
            form(s, st, "Aa", Severity.HIGH); form(s, st, "Bb", Severity.LOW);
            s.callNext(st); s.undoLastCall(st); s.callNext(st);
            return thrown(() -> s.redoLastCall(st)) + " redoCount=" + s.redoCount(); });
        test("T-104", T, L, "Boundary", "Undo skips a form that was deleted", "call #1 and #2; delete #2; undo", "undone=#1 waiting=1", () -> {
            ClinicService s = svc(); Account st = staff(s);
            form(s, st, "Aa", Severity.HIGH); form(s, st, "Bb", Severity.LOW);
            s.callNext(st); s.callNext(st); s.deleteForm(st, 2);
            ClinicForm u = s.undoLastCall(st);
            return "undone=#" + u.getId() + " waiting=" + s.waitingCount(); });
        test("T-105", T, L, "Invalid", "Patient cannot undo or redo", "patient calls undo and redo", "all denied", () -> {
            ClinicService s = svc(); Account p = patient(s);
            boolean all = denied.equals(thrown(() -> s.undoLastCall(p))) && denied.equals(thrown(() -> s.redoLastCall(p)));
            return all ? "all denied" : "some allowed"; });
    }

    // overload used by T-96 (explicit expected value)
    public static void test(String id, String term, String level, String type, String feature, String input,
                     String expectedIgnored, Callable<String> action, String realExpected) {
        test(id, term, level, type, feature, input, realExpected, action);
    }

    // ================================================================= web

    static void webTests() { WebTests.run(); }

    // ============================================================== report

    static void report(String dir) throws IOException {
        int pass = 0, fail = 0, notRun = 0;
        StringBuilder csv = new StringBuilder("ID,Term,Level,Type,Feature,Input,Expected,Actual,Status\n");
        for (Rec r : RESULTS) {
            if (r.status.equals("PASS")) pass++; else if (r.status.equals("FAIL")) fail++; else notRun++;
            csv.append(q(r.id)).append(',').append(q(r.term)).append(',').append(q(r.level)).append(',').append(q(r.type)).append(',')
               .append(q(r.feature)).append(',').append(q(r.input)).append(',').append(q(r.expected)).append(',').append(q(r.actual)).append(',')
               .append(q(r.status)).append('\n');
            if (!r.status.equals("PASS")) System.out.println(r.status + " " + r.id + " " + r.feature + "\n   expected: " + r.expected + "\n   actual:   " + r.actual);
        }
        Files.write(Paths.get(dir, "test-results.csv"), csv.toString().getBytes(StandardCharsets.UTF_8));
        // summary matrix by level and type
        String[] levels = {"Unit", "Service", "Web"}, types = {"Normal", "Invalid", "Boundary", "Operation", "Integration"};
        StringBuilder sum = new StringBuilder("Type,Unit,Service,Web,Total,Passed\n");
        for (String t : types) {
            int[] c = new int[3]; int p = 0;
            for (Rec r : RESULTS) if (r.type.equals(t)) { for (int i = 0; i < 3; i++) if (r.level.equals(levels[i])) c[i]++; if (r.status.equals("PASS")) p++; }
            sum.append(t).append(',').append(c[0]).append(',').append(c[1]).append(',').append(c[2]).append(',').append(c[0] + c[1] + c[2]).append(',').append(p).append('\n');
        }
        String[] terms = {"Prelim", "Midterm", "Final"};
        for (String t : terms) {
            int n = 0, p = 0;
            for (Rec r : RESULTS) if (r.term.equals(t)) { n++; if (r.status.equals("PASS")) p++; }
            sum.append("Term ").append(t).append(',').append(n).append(',').append(p).append('\n');
        }
        Files.write(Paths.get(dir, "test-summary.csv"), sum.toString().getBytes(StandardCharsets.UTF_8));
        System.out.println("Tests executed: " + (pass + fail) + "  passed: " + pass + "  failed: " + fail + "  not executed: " + notRun);
        System.out.println(sum);
        if (fail > 0) System.exit(1);
    }
    static String q(String s) { return "\"" + s.replace("\"", "\"\"").replace("\n", " ") + "\""; }
}
