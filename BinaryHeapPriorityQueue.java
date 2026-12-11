package clinicconnect.ds;

import java.util.Comparator;
import java.util.NoSuchElementException;

/**
 * Custom array-based binary min-heap used as a priority queue. The item that
 * the comparator ranks first sits at index 0 (the root). For index i the
 * children are 2i+1 and 2i+2 and the parent is (i-1)/2.
 *
 * offer: append at the end, then sift up.          O(log n)
 * poll : move the last item to the root, sift down. O(log n)
 * peek : read index 0.                              O(1)
 * updatePriority/remove: find the item (O(n)), then re-sift (O(log n)).
 */
public class BinaryHeapPriorityQueue<T> {
    private Object[] heap;
    private int size;
    private final Comparator<? super T> order;

    public BinaryHeapPriorityQueue(Comparator<? super T> order) {
        this(order, 8);
    }

    public BinaryHeapPriorityQueue(Comparator<? super T> order, int initialCapacity) {
        if (order == null) throw new IllegalArgumentException("A comparator is required.");
        if (initialCapacity < 1) throw new IllegalArgumentException("Capacity must be at least 1.");
        this.order = order;
        this.heap = new Object[initialCapacity];
    }

    public int size() { return size; }
    public boolean isEmpty() { return size == 0; }
    public int capacity() { return heap.length; }

    public void offer(T item) {
        if (item == null) throw new IllegalArgumentException("Null items are not allowed.");
        if (size == heap.length) grow();
        heap[size] = item;
        siftUp(size);
        size++;
    }

    @SuppressWarnings("unchecked")
    public T peek() {
        if (size == 0) throw new NoSuchElementException("Priority queue is empty.");
        return (T) heap[0];
    }

    @SuppressWarnings("unchecked")
    public T poll() {
        if (size == 0) throw new NoSuchElementException("Priority queue is empty.");
        T root = (T) heap[0];
        size--;
        heap[0] = heap[size];       // last item replaces the root
        heap[size] = null;
        if (size > 0) siftDown(0);
        return root;
    }

    /** Removes a specific item (same object). Returns false if it is not in the heap. */
    @SuppressWarnings("unchecked")
    public boolean remove(T item) {
        int i = indexOfItem(item);
        if (i < 0) return false;
        size--;
        if (i == size) { heap[size] = null; return true; }
        heap[i] = heap[size];
        heap[size] = null;
        // The moved item may need to go up or down.
        siftUp(i);
        siftDown(i);
        return true;
    }

    /** Call after the item's ranking fields changed, to restore heap order. */
    public boolean updatePriority(T item) {
        int i = indexOfItem(item);
        if (i < 0) return false;
        siftUp(i);
        siftDown(i);
        return true;
    }

    public boolean contains(T item) { return indexOfItem(item) >= 0; }

    /** Item stored at a heap index (level order). Used by the heap view. */
    @SuppressWarnings("unchecked")
    public T itemAt(int index) {
        if (index < 0 || index >= size) throw new IndexOutOfBoundsException("Index " + index + ", size " + size);
        return (T) heap[index];
    }

    /** Independent copy that can be drained without touching this heap. */
    public BinaryHeapPriorityQueue<T> copy() {
        BinaryHeapPriorityQueue<T> c = new BinaryHeapPriorityQueue<>(order, Math.max(1, heap.length));
        for (int i = 0; i < size; i++) c.heap[i] = heap[i];
        c.size = size;
        return c;
    }

    /** Verifies the heap-order property for every parent and child. Used by tests. */
    @SuppressWarnings("unchecked")
    public boolean isValidHeap() {
        for (int i = 1; i < size; i++) {
            if (order.compare((T) heap[(i - 1) / 2], (T) heap[i]) > 0) return false;
        }
        return true;
    }

    public void clear() {
        for (int i = 0; i < size; i++) heap[i] = null;
        size = 0;
    }

    @SuppressWarnings("unchecked")
    private void siftUp(int i) {
        T item = (T) heap[i];
        while (i > 0) {
            int parent = (i - 1) / 2;
            T p = (T) heap[parent];
            if (order.compare(item, p) >= 0) break;
            heap[i] = p;
            i = parent;
        }
        heap[i] = item;
    }

    @SuppressWarnings("unchecked")
    private void siftDown(int i) {
        T item = (T) heap[i];
        while (true) {
            int left = 2 * i + 1;
            if (left >= size) break;
            int right = left + 1;
            int best = left;
            if (right < size && order.compare((T) heap[right], (T) heap[left]) < 0) best = right;
            if (order.compare((T) heap[best], item) >= 0) break;
            heap[i] = heap[best];
            i = best;
        }
        heap[i] = item;
    }

    private int indexOfItem(T item) {
        for (int i = 0; i < size; i++) if (heap[i] == item) return i;
        return -1;
    }

    private void grow() {
        Object[] bigger = new Object[heap.length * 2];
        for (int i = 0; i < size; i++) bigger[i] = heap[i];
        heap = bigger;
    }
}
