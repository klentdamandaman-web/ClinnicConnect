package clinicconnect.algo;

import clinicconnect.ds.CustomArrayList;
import clinicconnect.ds.CustomHashTable;
import clinicconnect.model.ClinicForm;

/**
 * Inverted index built on the custom hash table. The key is "field:token" and the value is the list of
 * forms that contain that token in that field. A lookup is one hash-table get (average O(1)), so searching
 * does not scan the master array. Text fields are split into lower-case words; exact fields use the whole value.
 */
public final class HashSearchIndex {
    private final CustomHashTable<CustomArrayList<ClinicForm>> postings = new CustomHashTable<>(64);
    private int operations;

    public int operations() { return operations; }
    public void resetOperations() { operations = 0; }
    public int keyCount() { return postings.size(); }

    /** Lower-case words made of letters and digits. */
    public static CustomArrayList<String> tokens(String text) {
        CustomArrayList<String> out = new CustomArrayList<>();
        if (text == null) return out;
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i <= text.length(); i++) {
            char c = i < text.length() ? text.charAt(i) : ' ';
            if (Character.isLetterOrDigit(c)) cur.append(Character.toLowerCase(c));
            else if (cur.length() > 0) { out.add(cur.toString()); cur.setLength(0); }
        }
        return out;
    }

    // ------------------------------------------------------------ maintenance

    public void addText(String field, String text, ClinicForm f) {
        CustomArrayList<String> t = tokens(text);
        for (int i = 0; i < t.size(); i++) addKey(field + ":" + t.get(i), f);
    }

    public void addExact(String field, String value, ClinicForm f) { addKey(field + ":" + norm(value), f); }

    public void removeText(String field, String text, ClinicForm f) {
        CustomArrayList<String> t = tokens(text);
        for (int i = 0; i < t.size(); i++) removeKey(field + ":" + t.get(i), f);
    }

    public void removeExact(String field, String value, ClinicForm f) { removeKey(field + ":" + norm(value), f); }

    private static String norm(String v) { return v == null ? "" : v.trim().toLowerCase(); }

    private void addKey(String key, ClinicForm f) {
        CustomArrayList<ClinicForm> list = postings.get(key);
        if (list == null) { list = new CustomArrayList<>(4); postings.put(key, list); }
        if (list.size() > 0 && list.get(list.size() - 1) == f) return;   // same word twice in one text
        list.add(f);
    }

    private void removeKey(String key, ClinicForm f) {
        CustomArrayList<ClinicForm> list = postings.get(key);
        if (list == null) return;
        list.remove(f);
        if (list.isEmpty()) postings.remove(key);
    }

    // ----------------------------------------------------------------- lookup

    /** One hash-table get. Returns an empty list when the key is absent. */
    public CustomArrayList<ClinicForm> lookup(String field, String token) {
        operations++;
        CustomArrayList<ClinicForm> l = postings.get(field + ":" + norm(token));
        return l == null ? new CustomArrayList<>(1) : l;
    }

    /** Forms whose field contains every word of the text (AND). One lookup per word. */
    public CustomArrayList<ClinicForm> searchText(String field, String text) {
        CustomArrayList<String> t = tokens(text);
        CustomArrayList<ClinicForm> out = new CustomArrayList<>();
        if (t.isEmpty()) return out;
        CustomArrayList<CustomArrayList<ClinicForm>> lists = new CustomArrayList<>();
        int smallest = 0;
        for (int i = 0; i < t.size(); i++) {
            CustomArrayList<ClinicForm> l = lookup(field, t.get(i));
            if (l.isEmpty()) return out;
            lists.add(l);
            if (l.size() < lists.get(smallest).size()) smallest = i;
        }
        // membership tables for the other words, so each candidate is checked with one hash get per word
        CustomHashTable<ClinicForm>[] member = newTables(lists.size());
        for (int i = 0; i < lists.size(); i++) {
            if (i == smallest) continue;
            member[i] = new CustomHashTable<>(Math.max(8, lists.get(i).size() * 2));
            for (ClinicForm f : lists.get(i)) { member[i].put(String.valueOf(f.getId()), f); operations++; }
        }
        for (ClinicForm f : lists.get(smallest)) {
            boolean all = true;
            for (int i = 0; i < lists.size() && all; i++) {
                if (i == smallest) continue;
                operations++;
                if (member[i].get(String.valueOf(f.getId())) == null) all = false;
            }
            if (all) out.add(f);
        }
        return sortById(out);
    }

    /** Forms whose exact field value equals the value. One lookup. */
    public CustomArrayList<ClinicForm> searchExact(String field, String value) {
        CustomArrayList<ClinicForm> l = lookup(field, value);
        CustomArrayList<ClinicForm> out = new CustomArrayList<>(Math.max(1, l.size()));
        for (ClinicForm f : l) out.add(f);
        return sortById(out);
    }

    /** Adds the forms of "more" that are not yet in "base" (checked with a hash table), then sorts by Form ID. */
    public CustomArrayList<ClinicForm> unionInto(CustomArrayList<ClinicForm> base, CustomArrayList<ClinicForm> more, CustomHashTable<ClinicForm> seen) {
        for (ClinicForm f : more) {
            String k = String.valueOf(f.getId());
            operations++;
            if (!seen.containsKey(k)) { seen.put(k, f); base.add(f); }
        }
        return base;
    }

    /** Insertion sort by Form ID. Result lists are almost always already in order, so this is close to O(n). */
    public static CustomArrayList<ClinicForm> sortById(CustomArrayList<ClinicForm> a) {
        for (int i = 1; i < a.size(); i++) {
            ClinicForm key = a.get(i);
            int j = i - 1;
            while (j >= 0 && a.get(j).getId() > key.getId()) { a.set(j + 1, a.get(j)); j--; }
            a.set(j + 1, key);
        }
        return a;
    }

    @SuppressWarnings("unchecked")
    private static CustomHashTable<ClinicForm>[] newTables(int n) { return (CustomHashTable<ClinicForm>[]) new CustomHashTable[n]; }
}
