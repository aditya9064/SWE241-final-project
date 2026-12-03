package com.chronoshift.model;

/** Concrete Memento. The payload is package-private, so only GameWorld can read it. */
public final class GameSnapshot implements Memento {
    private final GameState state;
    private final String label;

    GameSnapshot(GameState state, String label) {
        this.state = state;
        this.label = label;
    }

    GameState state() {
        return state;
    }

    @Override
    public String label() {
        return label;
    }

    @Override
    public int moveNumber() {
        return state.moves();
    }
}