package com.chronoshift.model;

/** Creates mementos of its own state and restores itself from them. */
public interface Originator<M extends Memento> {
    M capture(String label);

    void restore(M memento);
}