package com.chronoshift.model;

/** Narrow interface: everything a caretaker or the UI may know about a saved state. */
public interface Memento {
    String label();

    int moveNumber();
}