package com.chronoshift.model;

import java.util.List;
import java.util.Optional;

/** Caretaker: coordinates an Originator with a history and one saved anchor. */
public final class TimelineManager<M extends Memento> {
    private static final int LIMIT = 120;
    private final Originator<M> originator;
    private final MementoHistory<M> history = new MementoHistory<>(LIMIT);
    private M checkpoint;

    public TimelineManager(Originator<M> originator) {
        this.originator = originator;
    }

    public void begin() {
        history.clear();
        record("Arrival");
        checkpoint = history.current();
    }

    public void record(String label) {
        history.push(originator.capture(label));
    }

    public boolean undo() {
        return apply(history.undo());
    }

    public boolean redo() {
        return apply(history.redo());
    }

    public boolean seek(int index) {
        return apply(history.seek(index));
    }

    public void saveCheckpoint() {
        checkpoint = originator.capture("Saved anchor");
    }

    public boolean restoreCheckpoint() {
        if (checkpoint == null) return false;
        originator.restore(checkpoint);
        record("Anchor restored");
        return true;
    }

    private boolean apply(Optional<M> target) {
        target.ifPresent(originator::restore);
        return target.isPresent();
    }

    public int cursor() {
        return history.cursor();
    }

    public List<M> snapshots() {
        return history.snapshots();
    }

    public int checkpointMove() {
        return checkpoint == null ? 0 : checkpoint.moveNumber();
    }

    public boolean canUndo() {
        return history.canUndo();
    }

    public boolean canRedo() {
        return history.canRedo();
    }
}