package com.aeroengines.sim;

import java.util.ArrayList;
import java.util.List;

/** Which pieces a pipe is drawn with, by the sides it has arms on. */
public final class PipeShape {
    /** The sides, in the order in which the game numbers them. */
    public static final int DOWN = 0, UP = 1, NORTH = 2, SOUTH = 3, WEST = 4, EAST = 5;

    /** As they are modelled: straight from down to up, the elbow from up to east, the arm up, the hub in the middle. */
    public enum Kind {
        STRAIGHT, ELBOW, HUB, ARM
    }

    /** A piece turned the way blockstate files do it: round X first, then round Y [degrees]. */
    public record Piece(Kind kind, int x, int y) {
    }

    private static final int[][] UP_TO = {{180, 0}, {0, 0}, {90, 0}, {90, 180}, {90, 270}, {90, 90}};
    private static final int[] ROUND = {EAST, SOUTH, WEST, NORTH};

    private PipeShape() {
    }

    /**
     * @param pipes  a bit for each side with an arm to another pipe, or to an open end
     * @param engine whether there is an arm to an engine: that one is drawn with the engine, and ends in the middle
     */
    public static List<Piece> of(int pipes, boolean engine) {
        if (!engine && Integer.bitCount(pipes) == 2) {
            for (int side = DOWN; side <= WEST; side += 2) {
                if (pipes == (3 << side)) {
                    return List.of(turned(Kind.STRAIGHT, side + 1));
                }
            }
            for (int i = 0; i < 4; i++) {
                int to = 1 << ROUND[i];
                if (pipes == (1 << UP | to)) {
                    return List.of(new Piece(Kind.ELBOW, 0, 90 * i));
                }
                if (pipes == (1 << DOWN | to)) {
                    return List.of(new Piece(Kind.ELBOW, 180, 90 * i));
                }
                if (pipes == (1 << ROUND[(i + 3) % 4] | to)) {
                    return List.of(new Piece(Kind.ELBOW, 90, 90 * i));
                }
            }
        }
        List<Piece> pieces = new ArrayList<>();
        pieces.add(new Piece(Kind.HUB, 0, 0));
        for (int side = 0; side < 6; side++) {
            if ((pipes & 1 << side) != 0) {
                pieces.add(turned(Kind.ARM, side));
            }
        }
        return pieces;
    }

    private static Piece turned(Kind kind, int side) {
        return new Piece(kind, UP_TO[side][0], UP_TO[side][1]);
    }
}
