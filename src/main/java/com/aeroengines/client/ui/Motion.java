package com.aeroengines.client.ui;

/**
 * What a hand does with the mouse while it puts an engine together: circling, pushing and rubbing. Only numbers, all in
 * pixels of the screen with y downwards, so that tests can move the mouse about.
 */
public final class Motion {
    private Motion() {
    }

    /**
     * Going round a point, as when turning a bolt. The circle lies in a plane of the engine, which may be seen aslant.
     */
    public static final class Circle {
        /** Nearer to the middle than this, there is no telling which way the hand goes. */
        private static final float DEAD = 4;
        /** No hand is that quick: the mouse has jumped. */
        private static final float MOST = 1.6f;

        private final float ax, ay, bx, by, det;
        private boolean known;
        private float angle;

        /**
         * @param ax,ay how the plane's first axis is seen, and
         * @param bx,by the second one, which is a quarter turn anticlockwise from it for whoever looks at the bolt's head
         */
        public Circle(float ax, float ay, float bx, float by) {
            this.ax = ax;
            this.ay = ay;
            this.bx = bx;
            this.by = by;
            det = ax * by - ay * bx;
        }

        /** Looked at straight on. */
        public static Circle flat() {
            return new Circle(1, 0, 0, -1);
        }

        /** Whether the plane is seen well enough to work in: 1 is straight on, 0 from the edge; negative from behind. */
        public float openness() {
            float size = Math.max(ax * ax + ay * ay, bx * bx + by * by);
            return size < 1e-9f ? 0 : -det / size;
        }

        /** Where the hand is round the middle [rad], anticlockwise from the first axis; what it was if that cannot be told. */
        public float angle() {
            return angle;
        }

        /** Puts the hand somewhere without turning anything. */
        public void grab(float dx, float dy) {
            known = false;
            move(dx, dy);
        }

        /**
         * The hand goes to this point, seen from the middle.
         *
         * @return how far clockwise that was [rad]
         */
        public float move(float dx, float dy) {
            if (dx * dx + dy * dy < DEAD * DEAD || Math.abs(det) < 1e-9f) {
                known = false;
                return 0;
            }
            float a = (dx * by - dy * bx) / det, b = (ax * dy - ay * dx) / det;
            float now = (float) Math.atan2(b, a);
            float by = known ? wrap(angle - now) : 0;
            known = true;
            angle = now;
            return Math.abs(by) > MOST ? 0 : by;
        }
    }

    /** The same angle between −π and π. */
    public static float wrap(float angle) {
        double turns = angle / (2 * Math.PI);
        return (float) ((turns - Math.rint(turns)) * 2 * Math.PI);
    }

    /** Pushing something along a line, once or several times over; the last bit of the way is stiff. */
    public static final class Push {
        /** From here on [share of the way] it goes hard: twice as far for the hand. */
        private static final float STIFF = 0.82f;
        /** This far from the line, or back from its beginning, it slips off [pixels]. */
        private static final float ASIDE = 75, BACK = 40;

        private final float x, y, dx, dy, length;
        private final int strokes;
        private int done;
        private boolean back;
        private float raw, aside;

        /**
         * @param x,y     where the hand has taken hold
         * @param dx,dy   which way it has to go
         * @param length  how far [pixels]
         * @param strokes how many times
         */
        public Push(float x, float y, float dx, float dy, float length, int strokes) {
            float size = (float) Math.hypot(dx, dy);
            this.x = x;
            this.y = y;
            this.dx = dx / size;
            this.dy = dy / size;
            this.length = length;
            this.strokes = strokes;
        }

        /** The hand goes to this point. True when all is in. */
        public boolean move(float toX, float toY) {
            float mx = toX - x, my = toY - y;
            raw = (mx * dx + my * dy) / length;
            aside = Math.abs(mx * dy - my * dx);
            if (back && raw < 0.3f) {
                back = false;
            }
            if (!back && done < strokes && along(raw) >= 1) {
                done++;
                back = true;
            }
            return done >= strokes;
        }

        private static float along(float raw) {
            return raw < STIFF ? raw : STIFF + (raw - STIFF) / 2;
        }

        /** How far the piece in the hand is in, 0 to 1. */
        public float progress() {
            return done >= strokes ? 1 : back ? 0 : Math.max(0, Math.min(1, along(raw)));
        }

        public boolean isStiff() {
            return !back && raw > STIFF;
        }

        /** How many pieces are in. */
        public int done() {
            return done;
        }

        public boolean hasSlipped() {
            return done < strokes && (aside > ASIDE + 0.3f * length || raw * length < -BACK);
        }
    }

    /** Rubbing something, such as oil, into a place. */
    public static final class Rub {
        /** One movement of the mouse counts for no more than this [pixels]. */
        private static final float MOST = 30;

        private final float needed;
        private float done, x, y;
        private boolean known;

        public Rub(float needed) {
            this.needed = needed;
        }

        /** @param on whether the hand is over the place. True when it is done. */
        public boolean move(float toX, float toY, boolean on) {
            if (known && on) {
                done += Math.min(MOST, (float) Math.hypot(toX - x, toY - y));
            }
            known = on;
            x = toX;
            y = toY;
            return done >= needed;
        }

        /** Lifts the hand; what is done stays done. */
        public void lift() {
            known = false;
        }

        public float progress() {
            return Math.min(1, done / needed);
        }
    }

    /** A bolt being turned, by hand or with a tool. */
    public static final class Turn {
        /** How far round a clicking wrench goes on without doing anything once it has clicked [rad]. */
        private static final float CLICK = 0.7f;

        private final float perRadian, from, to;
        private final boolean ratchet, clicks;
        private float torque, clicked;
        private boolean hasClicked;

        /**
         * @param torque  how tight it is
         * @param from,to between which torques it can be turned like this
         * @param turns   how many turns there are between them, or to a torque of 1 if that comes first
         * @param sign    1 if clockwise counts, −1 if anticlockwise, 0 for both: a tool with a ratchet goes back freely
         * @param clicks  whether it says when the torque is right
         */
        public Turn(float torque, float from, float to, float turns, int sign, boolean clicks) {
            this.torque = torque;
            this.from = from;
            this.to = to;
            this.clicks = clicks && sign > 0;
            ratchet = sign != 0;
            perRadian = (Math.min(1, to) - from) / (turns * 2 * (float) Math.PI) * (sign < 0 ? -1 : 1);
            this.hasClicked = torque >= 1;
        }

        /** Turns clockwise by this much. True if the wrench has clicked just now. */
        public boolean by(float clockwise) {
            float change = clockwise * Math.abs(perRadian);
            if (ratchet && change * perRadian < 0) {
                return false;
            }
            if (clicks && hasClicked && clicked < CLICK && torque >= 1) {
                clicked += clockwise;
                return false;
            }
            float before = torque;
            torque = Math.max(from, Math.min(to, torque + change));
            if (clicks && !hasClicked && before < 1 && torque >= 1) {
                torque = 1;
                hasClicked = true;
                return true;
            }
            return false;
        }

        public float torque() {
            return torque;
        }
    }
}
