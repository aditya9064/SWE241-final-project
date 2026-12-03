package com.chronoshift.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Generic linear undo/redo history of mementos. Knows nothing about the game. */
public final class MementoHistory<M extends Memento> {
    private final int limit;
    private final List<M> items = new ArrayList<>();
    private int cursor = -1;

    public MementoHistory(int limit) {
        this.limit = limit;
    }

    public void clear() {
        items.clear();
        cursor = -1;
    }

    /** Pushing discards any redo branch. */
    public void push(M memento) {
        if (cursor + 1 < items.size()) items.subList(cursor + 1, items.size()).clear();
        items.add(memento);
        if (items.size() > limit) items.remove(0);
        cursor = items.size() - 1;
    }

    public Optional<M> seek(int index) {
        if (index < 0 || index >= items.size() || index == cursor) return Optional.empty();
        cursor = index;
        return Optional.of(items.get(cursor));
    }

    public Optional<M> undo() {
        return seek(cursor - 1);
    }

    public Optional<M> redo() {
        return seek(cursor + 1);
    }

    public M current() {
        return items.get(cursor);
    }

    public int cursor() {
        return cursor;
    }

    public List<M> snapshots() {
        return List.copyOf(items);
    }

    public boolean canUndo() {
        return cursor > 0;
    }

    public boolean canRedo() {
        return cursor + 1 < items.size();
    }
}