package clinicconnect.ds;

/**
 * Custom hash table with String keys and separate chaining.
 * Hash rule: h = 31*h + c over every character; bucket = floorMod(h, capacity).
 * Before an insertion would push the load factor above 0.75, the table doubles
 * its capacity and re-inserts every entry (rehashing).
 */
public class CustomHashTable<V> {
    public static final double MAX_LOAD = 0.75;

    private static final class Entry<V> {
        final String key;
        V value;
        Entry<V> next;
        Entry(String key, V value, Entry<V> next) { this.key = key; this.value = value; this.next = next; }
    }

    private Entry<V>[] buckets;
    private int size;
    private int rehashCount;

    public CustomHashTable() { this(8); }

    @SuppressWarnings("unchecked")
    public CustomHashTable(int initialCapacity) {
        if (initialCapacity < 1) throw new IllegalArgumentException("Capacity must be at least 1.");
        buckets = (Entry<V>[]) new Entry[initialCapacity];
    }

    public int size() { return size; }
    public int capacity() { return buckets.length; }
    public int rehashCount() { return rehashCount; }
    public double loadFactor() { return (double) size / buckets.length; }

    public static int hash(String key) {
        int h = 0;
        for (int i = 0; i < key.length(); i++) h = 31 * h + key.charAt(i);
        return h;
    }

    public int bucketIndex(String key) { return Math.floorMod(hash(key), buckets.length); }

    /** Inserts or replaces. Returns the previous value or null. */
    public V put(String key, V value) {
        if (key == null) throw new IllegalArgumentException("Key must not be null.");
        int b = bucketIndex(key);
        for (Entry<V> e = buckets[b]; e != null; e = e.next) {
            if (e.key.equals(key)) { V old = e.value; e.value = value; return old; }
        }
        if ((double) (size + 1) / buckets.length > MAX_LOAD) {
            rehash();
            b = bucketIndex(key);
        }
        buckets[b] = new Entry<>(key, value, buckets[b]);
        size++;
        return null;
    }

    public V get(String key) {
        if (key == null) return null;
        for (Entry<V> e = buckets[bucketIndex(key)]; e != null; e = e.next) {
            if (e.key.equals(key)) return e.value;
        }
        return null;
    }

    public boolean containsKey(String key) {
        if (key == null) return false;
        for (Entry<V> e = buckets[bucketIndex(key)]; e != null; e = e.next) {
            if (e.key.equals(key)) return true;
        }
        return false;
    }

    public V remove(String key) {
        if (key == null) return null;
        int b = bucketIndex(key);
        Entry<V> prev = null;
        for (Entry<V> e = buckets[b]; e != null; prev = e, e = e.next) {
            if (e.key.equals(key)) {
                if (prev == null) buckets[b] = e.next; else prev.next = e.next;
                size--;
                return e.value;
            }
        }
        return null;
    }

    /** Number of entries chained in one bucket. */
    public int chainLength(int bucket) {
        int n = 0;
        for (Entry<V> e = buckets[bucket]; e != null; e = e.next) n++;
        return n;
    }

    public CustomArrayList<String> keys() {
        CustomArrayList<String> out = new CustomArrayList<>(Math.max(4, size));
        for (Entry<V> head : buckets) for (Entry<V> e = head; e != null; e = e.next) out.add(e.key);
        return out;
    }

    public void clear() {
        for (int i = 0; i < buckets.length; i++) buckets[i] = null;
        size = 0;
    }

    @SuppressWarnings("unchecked")
    private void rehash() {
        Entry<V>[] old = buckets;
        buckets = (Entry<V>[]) new Entry[old.length * 2];
        for (Entry<V> head : old) {
            for (Entry<V> e = head; e != null; ) {
                Entry<V> next = e.next;
                int b = Math.floorMod(hash(e.key), buckets.length);
                e.next = buckets[b];
                buckets[b] = e;
                e = next;
            }
        }
        rehashCount++;
    }
}
