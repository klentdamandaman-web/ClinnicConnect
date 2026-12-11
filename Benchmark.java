package clinicconnect.test;

import clinicconnect.algo.HashSearchIndex;
import clinicconnect.ds.*;
import clinicconnect.model.*;
import clinicconnect.service.ClinicService;
import java.nio.file.*;
import java.util.*;

/** java -cp out clinicconnect.test.Benchmark [dir]: synthetic data, 15 trials, median of System.nanoTime. */
public class Benchmark {
    static final int[] SIZES = {100, 500, 1000, 5000, 10000, 50000};
    static final int TRIALS = 15;
    static volatile long sink;

    static ClinicForm f(int id, Random r) { return new ClinicForm(id, Severity.values()[r.nextInt(3)], "t", "Name" + id, 20, "09171234567", "c", "u"); }
    static long median(long[] a) { Arrays.sort(a); return a[a.length / 2]; }

    public static void main(String[] args) throws Exception {
        String dir = args.length > 0 ? args[0] : ".";
        Files.createDirectories(Paths.get(dir));
        StringBuilder raw = new StringBuilder("Operation,N,Trial,Nanoseconds\n"), sum = new StringBuilder("Operation,N,MedianNs\n");
        String[] ops = {"Form ID lookup - hash table", "Form ID lookup - sequential scan (baseline)", "Next patient - heap poll+offer", "Next patient - sequential scan (baseline)",
                        "Heap insert (per item, build N)", "Queue ordering - heap drain (N polls)", "Dynamic array append (per item)",
                        "Name search - hash index", "Name search - sequential scan (baseline)", "Index build - hash index (per form)"};
        for (int n : SIZES) {
            Random rnd = new Random(42);
            CustomArrayList<ClinicForm> arr = new CustomArrayList<>();
            CustomHashTable<ClinicForm> ht = new CustomHashTable<>();
            BinaryHeapPriorityQueue<ClinicForm> heap = new BinaryHeapPriorityQueue<>(ClinicService.QUEUE_ORDER);
            for (int i = 1; i <= n; i++) { ClinicForm x = f(i, rnd); arr.add(x); ht.put(String.valueOf(i), x); heap.offer(x); }
            HashSearchIndex ix = new HashSearchIndex();
            for (ClinicForm x : arr) ix.addText("name", x.getName(), x);
            int reps = Math.max(1, 200000 / n);
            for (String op : ops) {
                long[] t = new long[TRIALS];
                for (int k = 0; k < TRIALS + 2; k++) {            // two warm-up trials are discarded
                    long start = System.nanoTime();
                    switch (op) {
                        case "Form ID lookup - hash table": for (int q = 0; q < reps; q++) sink += ht.get(String.valueOf(n - q % n)).getId(); break;
                        case "Form ID lookup - sequential scan (baseline)": { int target = n; for (int q = 0; q < Math.min(reps, 50); q++) { int cnt = 0; for (ClinicForm x : arr) { cnt++; if (x.getId() == target) break; } sink += cnt; } } break;
                        case "Next patient - heap poll+offer": for (int q = 0; q < reps; q++) { ClinicForm x = heap.poll(); heap.offer(x); } break;
                        case "Next patient - sequential scan (baseline)": for (int q = 0; q < Math.min(reps, 50); q++) { ClinicForm best = arr.get(0); for (ClinicForm x : arr) if (ClinicService.QUEUE_ORDER.compare(x, best) < 0) best = x; sink += best.getId(); } break;
                        case "Heap insert (per item, build N)": { BinaryHeapPriorityQueue<ClinicForm> h = new BinaryHeapPriorityQueue<>(ClinicService.QUEUE_ORDER); for (ClinicForm x : arr) h.offer(x); } break;
                        case "Queue ordering - heap drain (N polls)": { BinaryHeapPriorityQueue<ClinicForm> c = heap.copy(); while (!c.isEmpty()) sink += c.poll().getId(); } break;
                        case "Name search - hash index": for (int q = 0; q < reps; q++) sink += ix.searchText("name", "name" + (n - q % n)).size(); break;
                        case "Name search - sequential scan (baseline)": { String target = "name" + n; for (int q = 0; q < Math.min(reps, 50); q++) { int hits = 0; for (ClinicForm x : arr) if (x.getName().equalsIgnoreCase(target)) hits++; sink += hits; } } break;
                        case "Index build - hash index (per form)": { HashSearchIndex b2 = new HashSearchIndex(); for (ClinicForm x : arr) b2.addText("name", x.getName(), x); } break;
                        default: { CustomArrayList<ClinicForm> a = new CustomArrayList<>(); for (ClinicForm x : arr) a.add(x); }
                    }
                    long el = System.nanoTime() - start;
                    long div;
                    switch (op) {
                        case "Form ID lookup - hash table": case "Next patient - heap poll+offer": case "Name search - hash index": div = reps; break;
                        case "Form ID lookup - sequential scan (baseline)": case "Next patient - sequential scan (baseline)": div = Math.min(reps, 50); break;
                        case "Heap insert (per item, build N)": case "Dynamic array append (per item)": case "Index build - hash index (per form)": div = n; break;
                        default: div = 1;
                    }
                    if (k >= 2) { t[k - 2] = Math.max(1, el / div); raw.append('"').append(op).append("\",").append(n).append(',').append(k - 1).append(',').append(t[k - 2]).append('\n'); }
                }
                sum.append('"').append(op).append("\",").append(n).append(',').append(median(t)).append('\n');
            }
            System.out.println("done n=" + n);
        }
        Files.write(Paths.get(dir, "benchmark-raw.csv"), raw.toString().getBytes());
        Files.write(Paths.get(dir, "benchmark-summary.csv"), sum.toString().getBytes());
        System.out.println(sum);
    }
}
