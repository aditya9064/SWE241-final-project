package com.chronoshift.model;

import java.util.List;

/** Immutable world state: the payload stored inside a {@link GameSnapshot}. */
public record GameState(
        int room,
        Position player,
        boolean keyCollected,
        boolean hasKey,
        boolean accessGranted,
        boolean complete,
        int moves,
        int facing,
        int turn,
        List<Move> recording,
        List<Echo> echoes) {
    public GameState {
        recording = List.copyOf(recording);
        echoes = List.copyOf(echoes);
    }
}