package clinicconnect.test;

import clinicconnect.algo.*;
import clinicconnect.ds.*;
import clinicconnect.model.*;
import clinicconnect.service.ClinicService;

/** Prints the worked examples used in Chapter 4 so they can be reproduced: java -cp out clinicconnect.test.TraceDemo */
public class TraceDemo {
    static String heap(BinaryHeapPriorityQueue<ClinicForm> h) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < h.size(); i++) { if (i > 0) sb.append(", "); ClinicForm f = h.itemAt(i); sb.append('#').append(f.getId()).append(f.getSeverity().label().charAt(0)); }
        return sb.append(']').toString();
    }
    public static void main(String[] a) {
        System.out.println("== Dynamic array (initial capacity 4)");
        CustomArrayList<String> arr = new CustomArrayList<>(4);
        for (String s : new String[]{"F1", "F2", "F3", "F4", "F5"}) {
            arr.add(s);
            System.out.println("add " + s + " -> size=" + arr.size() + " capacity=" + arr.capacity() + " resizes=" + arr.resizeCount());
        }
        System.out.println("== Heap offers: #1 Low, #2 High, #3 Moderate, #4 High, #5 Low, #6 Moderate");
        BinaryHeapPriorityQueue<ClinicForm> h = new BinaryHeapPriorityQueue<>(ClinicService.QUEUE_ORDER);
        Severity[] sv = {Severity.LOW, Severity.HIGH, Severity.MODERATE, Severity.HIGH, Severity.LOW, Severity.MODERATE};
        for (int i = 0; i < 6; i++) {
            h.offer(new ClinicForm(i + 1, sv[i], "t", "N" + (i + 1), 20, "09171234567", "c", "u"));
            System.out.println("offer #" + (i + 1) + " -> " + heap(h));
        }
        System.out.println("== Heap polls");
        while (!h.isEmpty()) { ClinicForm f = h.poll(); System.out.println("poll -> #" + f.getId() + " " + f.getSeverity() + "   heap now " + heap(h)); }
        System.out.println("== Hash search index: index the names of five forms");
        String[] names = {"Ana Reyes", "Ben Cruz", "Liana Gomez", "Carl Tan", "Dina Lim"};
        HashSearchIndex ix = new HashSearchIndex();
        for (int i = 0; i < names.length; i++) {
            ClinicForm f = new ClinicForm(i + 1, Severity.LOW, "t", names[i], 20, "09171234567", "c", "u");
            ix.addText("name", names[i], f);
            CustomArrayList<String> t = HashSearchIndex.tokens(names[i]);
            StringBuilder k = new StringBuilder();
            for (int j = 0; j < t.size(); j++) { if (j > 0) k.append(", "); k.append("name:").append(t.get(j)); }
            System.out.println("add #" + (i + 1) + " '" + names[i] + "' -> keys " + k + "   (index keys now " + ix.keyCount() + ")");
        }
        System.out.println("== Hash search for 'ana' in Patient Name");
        ix.resetOperations();
        CustomArrayList<ClinicForm> hit = ix.searchText("name", "ana");
        System.out.println("lookup key name:ana -> " + hit.size() + " form(s): #" + hit.get(0).getId() + " ; hash operations=" + ix.operations() + " ; 'Liana Gomez' is not returned because its key is name:liana");
        ix.resetOperations();
        hit = ix.searchText("name", "liana gomez");
        System.out.println("search 'liana gomez' -> " + hit.size() + " form(s): #" + hit.get(0).getId() + " ; hash operations=" + ix.operations() + " (2 lookups, 1 insert into the membership table, 1 membership check)");
        System.out.println("== Undo and redo with two linked stacks");
        LinkedStack<String> undo = new LinkedStack<>(), redo = new LinkedStack<>();
        undo.push("#2"); System.out.println("call #2 -> undo=" + stackStr(undo) + " redo=" + stackStr(redo));
        undo.push("#4"); System.out.println("call #4 -> undo=" + stackStr(undo) + " redo=" + stackStr(redo));
        String u = undo.pop(); redo.push(u); System.out.println("undo -> " + u + " back to heap; undo=" + stackStr(undo) + " redo=" + stackStr(redo));
        String r = redo.pop(); undo.push(r); System.out.println("redo -> " + r + " called again; undo=" + stackStr(undo) + " redo=" + stackStr(redo));
        u = undo.pop(); redo.push(u); undo.clear(); redo.clear(); System.out.println("undo then a new call clears redo -> redo=" + stackStr(redo));
        System.out.println("== Hash collision");
        CustomHashTable<Integer> ht = new CustomHashTable<>(8);
        ht.put("Aa", 1); ht.put("BB", 2);
        System.out.println("hash(Aa)=" + CustomHashTable.hash("Aa") + " hash(BB)=" + CustomHashTable.hash("BB") + " bucket=" + ht.bucketIndex("Aa") + "," + ht.bucketIndex("BB") + " chain=" + ht.chainLength(ht.bucketIndex("Aa")));
        System.out.println("== Hash rehash (capacity 8): insert key1..key7");
        CustomHashTable<Integer> h2 = new CustomHashTable<>(8);
        for (int i = 1; i <= 7; i++) { h2.put("key" + i, i); System.out.println("put key" + i + " -> size=" + h2.size() + " capacity=" + h2.capacity() + " load=" + String.format("%.3f", h2.loadFactor()) + " rehashes=" + h2.rehashCount()); }
    }
    static String stackStr(LinkedStack<String> st) { StringBuilder b = new StringBuilder("["); for (String v : st) b.append(b.length() > 1 ? ", " : "").append(v); return b.append("] (top first)").toString(); }
}
