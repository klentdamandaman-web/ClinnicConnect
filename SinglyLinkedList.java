package clinicconnect.ds;

import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * Custom singly linked list with head and tail references. Used to keep each
 * patient's form history with the newest form at the head, so traversing from
 * the head already gives newest-first order.
 */
public class SinglyLinkedList<T> implements Iterable<T> {
    private static final class Node<T> {
        T value;
        Node<T> next;
        Node(T value) { this.value = value; }
    }

    private Node<T> head, tail;
    private int size;

    public int size() { return size; }
    public boolean isEmpty() { return size == 0; }

    /** Inserts at the head. O(1). */
    public void addFirst(T value) {
        Node<T> n = new Node<>(value);
        n.next = head;
        head = n;
        if (tail == null) tail = n;
        size++;
    }

    /** Inserts at the tail. O(1) because the tail reference is kept. */
    public void addLast(T value) {
        Node<T> n = new Node<>(value);
        if (tail == null) { head = tail = n; }
        else { tail.next = n; tail = n; }
        size++;
    }

    public T removeFirst() {
        if (head == null) throw new NoSuchElementException("List is empty.");
        T v = head.value;
        head = head.next;
        if (head == null) tail = null;
        size--;
        return v;
    }

    /** Removes the first node holding the target (same object or equals). O(n). */
    public boolean remove(T target) {
        Node<T> prev = null, cur = head;
        while (cur != null) {
            if (cur.value == target || (cur.value != null && cur.value.equals(target))) {
                if (prev == null) head = cur.next; else prev.next = cur.next;
                if (cur == tail) tail = prev;
                size--;
                return true;
            }
            prev = cur;
            cur = cur.next;
        }
        return false;
    }

    public T get(int index) {
        if (index < 0 || index >= size) throw new IndexOutOfBoundsException("Index " + index + ", size " + size);
        Node<T> cur = head;
        for (int i = 0; i < index; i++) cur = cur.next;
        return cur.value;
    }

    public boolean contains(T target) {
        for (T v : this) if (v == target || (v != null && v.equals(target))) return true;
        return false;
    }

    public void clear() { head = tail = null; size = 0; }

    @Override public Iterator<T> iterator() {
        return new Iterator<T>() {
            Node<T> cur = head;
            @Override public boolean hasNext() { return cur != null; }
            @Override public T next() {
                if (cur == null) throw new NoSuchElementException();
                T v = cur.value;
                cur = cur.next;
                return v;
            }
        };
    }
}
