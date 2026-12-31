package com.aeroengines.client.ui;

/** A piece of the screen. */
public record Box(float x, float y, float w, float h) {
    public boolean has(double px, double py) {
        return px >= x && py >= y && px < x + w && py < y + h;
    }

    public float right() {
        return x + w;
    }

    public float bottom() {
        return y + h;
    }

    public float midX() {
        return x + w / 2;
    }

    public float midY() {
        return y + h / 2;
    }

    public Box in(float by) {
        return new Box(x + by, y + by, w - 2 * by, h - 2 * by);
    }
}
