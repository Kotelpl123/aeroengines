package com.aeroengines.client.ui;

import com.aeroengines.client.ui.Motion.Circle;
import com.aeroengines.client.ui.Motion.Push;
import com.aeroengines.client.ui.Motion.Rub;
import com.aeroengines.client.ui.Motion.Turn;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Moves the mouse as a hand would, and as it would not. */
class MotionTest {
    /** Round the middle, clockwise on the screen, in so many small moves. Returns how far round that was. */
    private static float round(Circle circle, double turns, int moves, float rx, float ry) {
        float sum = 0;
        circle.grab(rx, 0);
        for (int i = 1; i <= moves; i++) {
            double a = 2 * Math.PI * turns * i / moves;
            sum += circle.move((float) (rx * Math.cos(a)), (float) (ry * Math.sin(a)));
        }
        return sum;
    }

    @Test
    void oneTurnIsOneTurnFromWhereverItIsSeen() {
        float turn = (float) (2 * Math.PI);
        assertEquals(turn, round(Circle.flat(), 1, 40, 30, 30), 1e-3);
        assertEquals(-2 * turn, round(Circle.flat(), -2, 80, 30, 30), 1e-3);
        assertEquals(turn, round(Circle.flat(), 1, 40, 50, 12), 1e-3, "an egg is a circle too");
        // tilted away, and turned on the screen
        Circle aslant = new Circle(20, 3, 4, -7);
        assertTrue(aslant.openness() > 0.2 && aslant.openness() < 0.5, "seen aslant: " + aslant.openness());
        assertEquals(turn, round(aslant, 1, 60, 30, 30), 1e-3);
        // from behind, clockwise is the other way
        Circle behind = new Circle(-1, 0, 0, -1);
        assertTrue(behind.openness() < 0);
        assertEquals(-turn, round(behind, 1, 40, 30, 30), 1e-3);
    }

    @Test
    void theHandleFollowsTheHand() {
        Circle circle = new Circle(20, 3, 4, -7);
        // a point on the first axis, then one on the second
        circle.grab(40, 6);
        assertEquals(0, circle.angle(), 1e-4);
        circle.grab(8, -14);
        assertEquals(Math.PI / 2, circle.angle(), 1e-4);
    }

    @Test
    void jumpsAndTheVeryMiddleDoNotTurnAnything() {
        Circle circle = Circle.flat();
        circle.grab(30, 0);
        assertEquals(0, circle.move(-30, 1), "right across");
        circle.grab(30, 0);
        assertEquals(0, circle.move(1, 1), "in the middle");
        assertEquals(0, circle.move(0, 30), "out of it again, somewhere else");
        assertTrue(circle.move(-5, 30) > 0);
    }

    @Test
    void aPistonGoesInAlongItsBoreAndTheEndIsStiff() {
        Push push = new Push(100, 100, 0, 2, 80, 1);
        assertFalse(push.move(100, 140));
        assertEquals(0.5, push.progress(), 1e-4);
        assertFalse(push.move(110, 180), "not all the way yet");
        assertTrue(push.isStiff() && push.progress() < 1);
        assertTrue(push.move(100, 100 + 80 * 1.2f));
        assertEquals(1, push.progress());
        assertFalse(push.hasSlipped());
        // off to the side, or pulled back out
        Push slips = new Push(0, 0, 1, 0, 80, 1);
        slips.move(40, 60);
        assertFalse(slips.hasSlipped());
        slips.move(40, 120);
        assertTrue(slips.hasSlipped());
        slips.move(-30, 0);
        assertFalse(slips.hasSlipped());
        assertEquals(0, slips.progress());
        slips.move(-60, 0);
        assertTrue(slips.hasSlipped());
    }

    @Test
    void threeRingsAreThreePushes() {
        Push push = new Push(0, 0, 0, 1, 60, 3);
        assertFalse(push.move(0, 90));
        assertEquals(1, push.done());
        assertFalse(push.move(0, 95), "held down it does not count again");
        assertFalse(push.move(0, 60));
        assertEquals(0, push.progress(), "the next one is still at the top");
        push.move(0, 5);
        assertFalse(push.move(0, 90));
        assertEquals(2, push.done());
        push.move(0, 0);
        assertTrue(push.move(0, 90));
    }

    @Test
    void oilHasToBeSpread() {
        Rub rub = new Rub(100);
        assertFalse(rub.move(0, 0, true));
        assertFalse(rub.move(500, 0, true), "one jump is not rubbing");
        assertTrue(rub.progress() < 0.31);
        rub.lift();
        float before = rub.progress();
        rub.move(0, 0, true);
        assertEquals(before, rub.progress(), "put down somewhere else");
        rub.move(20, 0, false);
        rub.move(40, 0, false);
        assertEquals(before, rub.progress(), "beside the place");
        boolean done = false;
        for (int i = 0; i < 20 && !done; i++) {
            done = rub.move(i % 2 * 20, 0, true);
        }
        assertTrue(done);
    }

    @Test
    void fingersGoBothWaysAndNoFurther() {
        float turn = (float) (2 * Math.PI);
        Turn fingers = new Turn(0, 0, 0.15f, 2, 0, false);
        fingers.by(turn);
        assertEquals(0.075, fingers.torque(), 1e-5);
        fingers.by(-turn / 2);
        assertEquals(0.0375, fingers.torque(), 1e-5);
        fingers.by(5 * turn);
        assertEquals(0.15f, fingers.torque());
        fingers.by(-9 * turn);
        assertEquals(0, fingers.torque());
    }

    @Test
    void aRatchetGoesBackFreelyAndTheWrenchClicks() {
        float turn = (float) (2 * Math.PI);
        Turn spanner = new Turn(0.15f, 0.15f, 1.6f, 1, 1, false);
        for (int i = 0; i < 4; i++) {
            spanner.by(turn / 4);
            spanner.by(-turn / 4);
        }
        assertEquals(1, spanner.torque(), 1e-4, "four quarters");
        spanner.by(turn / 4);
        assertTrue(spanner.torque() > 1.2, "nothing stops a spanner");
        Turn wrench = new Turn(0.15f, 0.15f, 1.6f, 1, 1, true);
        int clicks = 0;
        for (int i = 0; i < 110; i++) {
            clicks += wrench.by(turn / 100) ? 1 : 0;
        }
        assertEquals(1, clicks);
        assertEquals(1, wrench.torque(), "it slips for a while after the click");
        for (int i = 0; i < 20; i++) {
            wrench.by(turn / 100);
        }
        assertTrue(wrench.torque() > 1.05, "but whoever goes on breaks it all the same");
        Turn undo = new Turn(1, 0.15f, 1.6f, 1, -1, true);
        undo.by(turn / 2);
        assertEquals(1, undo.torque(), "the wrong way round");
        undo.by(-turn / 2);
        assertEquals(0.575, undo.torque(), 1e-4);
        undo.by(-turn);
        assertEquals(0.15f, undo.torque());
    }
}
