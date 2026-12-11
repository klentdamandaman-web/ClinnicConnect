"""Draws the benchmark charts from results/benchmark-summary.csv (matplotlib). Usage: python3 test/charts.py"""
import csv, os, collections
import matplotlib; matplotlib.use("Agg")
import matplotlib.pyplot as plt
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__))); R = os.path.join(ROOT, "results")
b = collections.defaultdict(dict)
for r in csv.DictReader(open(os.path.join(R, "benchmark-summary.csv"))): b[r["Operation"]][int(r["N"])] = int(r["MedianNs"])
N = sorted(next(iter(b.values())))
C1, C2 = "#00796b", "#e65100"
def chart(fname, title, a, la, bb, lb, ylabel="Median time per operation (ns)"):
    fig, ax = plt.subplots(figsize=(6.4, 3.8), dpi=150)
    ax.plot(N, [b[a][n] for n in N], "-o", color=C1, lw=2, ms=5, label=la)
    ax.plot(N, [b[bb][n] for n in N], "-s", color=C2, lw=2, ms=5, label=lb)
    ax.set_xscale("log"); ax.set_yscale("log"); ax.set_xlabel("Number of forms (N)"); ax.set_ylabel(ylabel); ax.set_title(title, fontsize=11)
    ax.grid(True, which="major", alpha=.3); ax.spines[["top", "right"]].set_visible(False)
    ax.set_xticks(N); ax.set_xticklabels(["{:,}".format(n) for n in N], fontsize=8)
    ax.legend(frameon=False, fontsize=9); fig.tight_layout(); fig.savefig(os.path.join(R, fname)); plt.close(fig)
chart("chart_lookup.png", "Form ID lookup", "Form ID lookup - hash table", "Hash table (O(1) average)", "Form ID lookup - sequential scan (baseline)", "Sequential scan baseline (O(n))")
chart("chart_next.png", "Selecting the next patient", "Next patient - heap poll+offer", "Heap poll and offer (O(log n))", "Next patient - sequential scan (baseline)", "Sequential scan baseline (O(n))")
chart("chart_insert.png", "Insertion cost per item", "Heap insert (per item, build N)", "Heap insert (O(log n))", "Dynamic array append (per item)", "Array append (O(1) amortized)")
chart("chart_search.png", "Searching by patient name", "Name search - hash index", "Hash index (O(1) average)", "Name search - sequential scan (baseline)", "Sequential scan baseline (O(n))")
print("charts saved")
