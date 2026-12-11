package clinicconnect.ds;

import java.util.Iterator;
import java.util.NoSuchElementException;

/** Custom last-in, first-out stack built on its own linked nodes. */
public class LinkedStack<T> implements Iterable<T> {
    private static final class Node<T> {
        final T value;
        final Node<T> below;
        Node(T value, Node<T> below) { this.value = value; this.below = below; }
    }

    private Node<T> top;
    private int size;

    public void push(T value) { top = new Node<>(value, top); size++; }

    /** Removes and returns the top item. Throws if the stack is empty. */
    public T pop() {
        if (top == null) throw new NoSuchElementException("Stack is empty.");
        T v = top.value;
        top = top.below;
        size--;
        return v;
    }

    public T peek() {
        if (top == null) throw new NoSuchElementException("Stack is empty.");
        return top.value;
    }

    public boolean isEmpty() { return top == null; }
    public int size() { return size; }
    public void clear() { top = null; size = 0; }

    /** Iterates from the top (newest) to the bottom (oldest). */
    @Override public Iterator<T> iterator() {
        return new Iterator<T>() {
            Node<T> cur = top;
            @Override public boolean hasNext() { return cur != null; }
            @Override public T next() {
                if (cur == null) throw new NoSuchElementException();
                T v = cur.value;
                cur = cur.below;
                return v;
            }
        };
    }
}
