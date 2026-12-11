package clinicconnect.ds;

import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * Custom resizable (dynamic) array. Elements are stored in a plain Object[]
 * whose length is the capacity; {@code size} counts the slots in use.
 * When the array is full, capacity doubles and every element is copied over
 * (amortized O(1) append, O(n) for the single resizing step).
 */
public class CustomArrayList<T> implements Iterable<T> {
    private static final int DEFAULT_CAPACITY = 4;

    private Object[] data;
    private int size;
    private int resizeCount;

    public CustomArrayList() { this(DEFAULT_CAPACITY); }

    public CustomArrayList(int initialCapacity) {
        if (initialCapacity < 1) throw new IllegalArgumentException("Capacity must be at least 1.");
        data = new Object[initialCapacity];
    }

    public int size() { return size; }
    public int capacity() { return data.length; }
    public int resizeCount() { return resizeCount; }
    public boolean isEmpty() { return size == 0; }

    /** Appends at the end. O(1) amortized, O(n) when a resize is needed. */
    public void add(T item) {
        ensureCapacity();
        data[size++] = item;
    }

    /** Inserts at an index and shifts later elements right. O(n). */
    public void add(int index, T item) {
        if (index < 0 || index > size) throw new IndexOutOfBoundsException("Index " + index + ", size " + size);
        ensureCapacity();
        for (int i = size; i > index; i--) data[i] = data[i - 1];
        data[index] = item;
        size++;
    }

    @SuppressWarnings("unchecked")
    public T get(int index) {
        checkIndex(index);
        return (T) data[index];
    }

    public T set(int index, T item) {
        checkIndex(index);
        T old = get(index);
        data[index] = item;
        return old;
    }

    /** Removes the element at an index and closes the gap. O(n). */
    public T removeAt(int index) {
        checkIndex(index);
        T old = get(index);
        for (int i = index; i < size - 1; i++) data[i] = data[i + 1];
        data[--size] = null;
        return old;
    }

    /** Removes the first element that is the same object or equals the target. */
    public boolean remove(T target) {
        int i = indexOf(target);
        if (i < 0) return false;
        removeAt(i);
        return true;
    }

    public int indexOf(T target) {
        for (int i = 0; i < size; i++) {
            Object o = data[i];
            if (o == target || (o != null && o.equals(target))) return i;
        }
        return -1;
    }

    public boolean contains(T target) { return indexOf(target) >= 0; }

    public void clear() {
        for (int i = 0; i < size; i++) data[i] = null;
        size = 0;
    }

    private void ensureCapacity() {
        if (size < data.length) return;
        Object[] bigger = new Object[data.length * 2];
        for (int i = 0; i < size; i++) bigger[i] = data[i];
        data = bigger;
        resizeCount++;
    }

    private void checkIndex(int index) {
        if (index < 0 || index >= size) throw new IndexOutOfBoundsException("Index " + index + ", size " + size);
    }

    @Override public Iterator<T> iterator() {
        return new Iterator<T>() {
            int next = 0;
            @Override public boolean hasNext() { return next < size; }
            @SuppressWarnings("unchecked")
            @Override public T next() {
                if (next >= size) throw new NoSuchElementException();
                return (T) data[next++];
            }
        };
    }
}
