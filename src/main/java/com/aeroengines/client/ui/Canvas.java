package com.aeroengines.client.ui;

/** What the table's screen is drawn on: the game, or a picture that tools/ScreenPreview makes. Y grows downwards. */
public interface Canvas {
    /** Heights of letters that there are [pixels of the monitor]: they are only sharp at the size that they were made for. */
    int[] HEIGHTS = {8, 10, 13, 15, 19, 23, 26, 30, 38, 46};

    /** The one that comes nearest. */
    static int height(float pixels) {
        int best = HEIGHTS[0];
        for (int height : HEIGHTS) {
            if (Math.abs(height - pixels) <= Math.abs(best - pixels)) {
                best = height;
            }
        }
        return best;
    }

    /** The size of one pixel of the monitor. */
    float pixel();

    /** Four corners in order, either way round, each with a colour of its own (ARGB). */
    void quad(float ax, float ay, int a, float bx, float by, int b, float cx, float cy, int c, float dx, float dy, int d);

    /** @param y of the line that the letters stand on */
    void text(String text, float x, float y, float size, boolean bold, int colour);

    float width(String text, float size, boolean bold);

    /** The picture of an item, or of whatever else this canvas knows. */
    void icon(Object what, float x, float y, float size);
}
