package clinicconnect.algo;

import clinicconnect.ds.CustomArrayList;

/** Matches found by a search, plus how many hash-table operations the search needed. */
public class SearchResult<T> {
    public final CustomArrayList<T> hits;
    public final int operations;
    public final String method;
    public SearchResult(CustomArrayList<T> hits, int operations, String method) {
        this.hits = hits; this.operations = operations; this.method = method;
    }
}
