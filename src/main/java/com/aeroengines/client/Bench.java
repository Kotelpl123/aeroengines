package com.aeroengines.client;

import com.aeroengines.assembly.AssemblyTableBlockEntity;
import com.aeroengines.assembly.AssemblyTableBlockEntity.Need;
import com.aeroengines.assembly.EngineAssembly;
import com.aeroengines.assembly.Fastener;
import com.aeroengines.client.ui.Box;
import com.aeroengines.client.ui.Layout;
import com.aeroengines.client.ui.Motion;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/** Where everything on the engine is seen on the table's screen, and what is under the hand. */
final class Bench {
    /** As near as this to a hole or to the middle of a place, it is meant [pixels]. */
    private static final float NEAR_HOLE = 9, NEAR_PLACE = 14;
    /** How long the way of a part into its place is made [pixels]. */
    private static final float SHORTEST = 46, LONGEST = 130;
    /** How large the bolts on flat plates are [pixels]. */
    static final float FLAT_BOLT = 4.5f;

    /** A place of the current step, and a hole of it unless that is negative. */
    record Target(int place, int hole) {
    }

    /** Which holes are meant. */
    interface Holes {
        boolean test(int place, int hole);
    }

    /** Which places are meant. */
    interface Places {
        boolean test(int place);
    }

    /**
     * The way of a part into its place.
     *
     * @param x,y    where it begins, and
     * @param dx,dy  which way it goes, for
     * @param length this many pixels, which are
     * @param travel this far on the engine [blocks]
     */
    record Way(float x, float y, float dx, float dy, float length, float travel) {
        float toX() {
            return x + dx * length;
        }

        float toY() {
            return y + dy * length;
        }

        /** Whether a hand there has the part at the beginning of its way. */
        boolean begins(float px, float py) {
            float along = (px - x) * dx + (py - y) * dy, aside = Math.abs((px - x) * dy - (py - y) * dx);
            return Math.hypot(px - x, py - y) < 26 || along > -26 && along < 0.6f * length && aside < 24;
        }

        /** How far this point is from the way. */
        float away(float px, float py) {
            float along = Math.clamp((px - x) * dx + (py - y) * dy, 0, length);
            return (float) Math.hypot(px - x - dx * along, py - y - dy * along);
        }
    }

    TableCamera camera = new TableCamera();
    Layout layout = new Layout(320, 240);
    AssemblyTableBlockEntity table;
    @Nullable
    EngineScene scene;
    /** The step being done; null while there is no engine. */
    @Nullable
    EngineAssembly.Step now;
    private boolean flat;
    /** Holes and places that something else is in front of, as far as has been looked, and which is looked at next. */
    private final Set<Target> covered = new HashSet<>();
    private int lookNext;

    void update(AssemblyTableBlockEntity table, Layout layout) {
        this.table = table;
        this.layout = layout;
        scene = EngineScene.of(table);
        now = table.current();
        flat = now != null && (scene == null || !table.isWorkedOn() || now.fasteners() > 0 && scene.row() == null);
    }

    void newStep() {
        covered.clear();
    }

    /** Whether the places of this step are shown as flat plates: upgrades, and engines without a model of their own. */
    boolean isFlat() {
        return flat;
    }

    Box plate(int place) {
        return layout.plate(place, now.places());
    }

    /** Where a point of the engine is seen; its z grows towards the eye. */
    Vector3f see(Vector3f at) {
        Vector3f seen = camera.see(at.x, at.y, at.z);
        Box v = layout.view();
        return seen.add(v.midX(), v.midY(), 0);
    }

    /** Which way a direction of the engine is seen, y downwards. */
    private Vector3f seen(Vector3f way) {
        Vector3f v = camera.rotation().transform(new Vector3f(way));
        v.y = -v.y;
        return v;
    }

    // ------------------------------------------------------------------ holes

    /** x, y, z of the foot of a bolt and the way it sticks out; null on flat plates. */
    float @Nullable [] bolt(int place, int hole) {
        return flat || scene == null || scene.row() == null ? null : Arrays.copyOfRange(scene.row().at()[place], hole * 6, hole * 6 + 6);
    }

    /** Where a hole is on the screen: x, y, radius of a bolt's head, and how near it is; null if it cannot be seen. */
    float @Nullable [] hole(int place, int hole) {
        if (flat) {
            float[] at = Layout.hole(plate(place), hole, now.fasteners());
            return new float[]{at[0], at[1], FLAT_BOLT, 0};
        }
        float[] at = bolt(place, hole);
        if (at == null || camera.facing(at[3], at[4], at[5]) < 0.05f) {
            return null;
        }
        Vector3f seen = see(new Vector3f(at[0], at[1], at[2]));
        return new float[]{seen.x, seen.y, scene.row().size() * camera.zoom(), seen.z};
    }

    /** Two axes across a bolt, the second a quarter turn anticlockwise from the first for whoever looks at its head. */
    static Vector3f[] across(float[] bolt) {
        Vector3f out = new Vector3f(bolt[3], bolt[4], bolt[5]), a = new Vector3f(1, 0, 0).rotate(new Quaternionf().rotationTo(0, 0, 1, out.x, out.y, out.z));
        return new Vector3f[]{a, new Vector3f(out).cross(a)};
    }

    /** The circle in which a hand turns a bolt. */
    Motion.Circle circle(int place, int hole) {
        float[] bolt = bolt(place, hole);
        if (bolt == null) {
            return Motion.Circle.flat();
        }
        Vector3f[] axes = across(bolt);
        return circle(axes[0], axes[1]);
    }

    /**
     * Aslant it is hard to see which way round is which, and a small movement turns things a long way: then the hand goes
     * round as if it were seen straight on.
     */
    private Motion.Circle circle(Vector3f a, Vector3f b) {
        Vector3f sa = seen(a), sb = seen(b);
        Motion.Circle circle = new Motion.Circle(sa.x, sa.y, sb.x, sb.y);
        return Math.abs(circle.openness()) < 0.4f ? Motion.Circle.flat() : circle;
    }

    /** The visible hole nearest to this point that is meant; null if there is none near enough. */
    @Nullable
    Target hole(float x, float y, Holes meant) {
        if (now == null || !layout.view().has(x, y)) {
            return null;
        }
        float surface = flat || scene == null ? 0 : surface(x, y);
        Target best = null;
        double least = Double.MAX_VALUE;
        for (int place = 0; place < now.places(); place++) {
            for (int hole = 0; hole < now.fasteners() && table.isPartIn(place); hole++) {
                float[] at = meant.test(place, hole) ? hole(place, hole) : null;
                if (at == null) {
                    continue;
                }
                double away = Math.hypot(at[0] - x, at[1] - y);
                // what is hidden behind another part is not meant
                boolean hidden = !flat && at[3] < (surface - 0.06f) * camera.zoom() - 8 * at[2] - 4;
                if (away < least && away < Math.max(NEAR_HOLE, at[2] * 1.4) && !hidden) {
                    least = away;
                    best = new Target(place, hole);
                }
            }
        }
        return best;
    }

    private float surface(float x, float y) {
        Box v = layout.view();
        return scene.surface(camera.under(x - v.midX(), y - v.midY()), camera.towardsEye());
    }

    // ------------------------------------------------------------------ places

    /** Where the sign of a place is on the screen; null if the model has nothing for it. */
    float @Nullable [] middle(int place) {
        if (flat) {
            Box p = plate(place);
            return new float[]{p.midX(), p.midY()};
        }
        Vector3f at = outside(place);
        if (at == null) {
            return null;
        }
        Vector3f seen = see(at);
        return new float[]{seen.x, seen.y};
    }

    /** The point of the model that stands for a place: towards the outside of the part, where it can be seen. */
    @Nullable
    private Vector3f outside(int place) {
        float[] box = scene == null ? null : scene.box(place);
        if (box == null) {
            return null;
        }
        Vector3f at = new Vector3f((box[0] + box[3]) / 2, (box[1] + box[4]) / 2, (box[2] + box[5]) / 2);
        float dx = at.x - 0.5f, dy = at.y - 0.5f, off = (float) Math.sqrt(dx * dx + dy * dy);
        if (off > 0.03f) {
            float across = (box[3] - box[0]) / 2 / Math.max(1e-3f, Math.abs(dx / off)), up = (box[4] - box[1]) / 2 / Math.max(1e-3f, Math.abs(dy / off));
            float reach = 0.7f * Math.min(across, up);
            at.add(dx / off * reach, dy / off * reach, 0);
        }
        return at;
    }

    /** The place nearest to this point that is meant: its sign, or else the parts of the model that belong to it. */
    int place(float x, float y, Places meant) {
        if (now == null || !layout.view().has(x, y)) {
            return -1;
        }
        int best = -1;
        double least = Double.MAX_VALUE;
        if (!flat) {
            Box v = layout.view();
            Vector3f from = camera.under(x - v.midX(), y - v.midY()), eye = camera.towardsEye();
            float nearest = Float.NEGATIVE_INFINITY;
            for (EngineParts.Piece piece : scene.parts.pieces) {
                if (scene.step(piece) == table.step() && meant.test(scene.place(piece)) && EngineMesh.meets(from, eye, piece.box())) {
                    float at = piece.mesh().pick(from, eye, piece.from(), piece.to());
                    if (at > nearest) {
                        nearest = at;
                        best = scene.place(piece);
                    }
                }
            }
            if (best >= 0) {
                return best;
            }
        }
        for (int place = 0; place < now.places(); place++) {
            if (!meant.test(place)) {
                continue;
            }
            if (flat && plate(place).has(x, y)) {
                return place;
            }
            float[] at = middle(place);
            double away = at == null ? Double.MAX_VALUE : Math.hypot(at[0] - x, at[1] - y) + (isCovered(place, -1) ? NEAR_PLACE / 2 : 0);
            if (away < NEAR_PLACE && away < least) {
                least = away;
                best = place;
            }
        }
        return best;
    }

    /** How a part gets to its place; null if the model has nothing for it. */
    @Nullable
    Way way(int place) {
        if (flat) {
            Box p = plate(place);
            return new Way(p.midX(), p.midY() - 48, 0, 1, 48, 0);
        }
        EngineParts.Fit fit = scene == null ? null : scene.fit(place);
        if (fit == null) {
            float[] at = middle(place);
            return at == null ? null : new Way(at[0], at[1] - 60, 0, 1, 60, 0);
        }
        Vector3f to = see(fit.centre()), way = seen(fit.in());
        float natural = 2 * fit.along() + 0.12f, l = (float) Math.hypot(way.x, way.y), dx = 0, dy = 1, length = 70, travel = natural;
        if (l > 0.25f) {
            dx = way.x / l;
            dy = way.y / l;
            length = Mth.clamp(natural * camera.zoom() * l, SHORTEST, LONGEST);
            // it has to begin where it can be seen
            Box v = layout.view().in(10);
            float room = Math.min(dx > 0.01f ? (to.x - v.x()) / dx : dx < -0.01f ? (to.x - v.right()) / dx : LONGEST, dy > 0.01f ? (to.y - v.y()) / dy : dy < -0.01f ? (to.y - v.bottom()) / dy : LONGEST);
            length = Math.max(SHORTEST, Math.min(length, room));
            travel = length / (camera.zoom() * l);
        }
        return new Way(to.x - dx * length, to.y - dy * length, dx, dy, length, travel);
    }

    /** Which of these places a hand with a part is nearest to; negative if there are none. */
    int nearest(float x, float y, Places meant) {
        int best = -1;
        float least = Float.MAX_VALUE;
        for (int place = 0; now != null && place < now.places(); place++) {
            Way way = meant.test(place) ? way(place) : null;
            if (way != null) {
                float away = way.away(x, y) + (isCovered(place, -1) ? 40 : 0);
                if (away < least) {
                    least = away;
                    best = place;
                }
            }
        }
        return best;
    }

    /** Whether a hand with a part has come up to this place. */
    boolean isBy(int place, float x, float y) {
        Way way = layout.view().has(x, y) ? way(place) : null;
        return way != null && way.away(x, y) < 30 && !isCovered(place, -1);
    }

    /** The middle of what lies under a part, and the circle in which it is turned. */
    float[] face(int place) {
        EngineParts.Fit fit = scene == null || flat ? null : scene.fit(place);
        if (fit == null) {
            return middle(place);
        }
        Vector3f at = see(fit.at(fit.along()));
        return new float[]{at.x, at.y};
    }

    Motion.Circle circle(int place) {
        EngineParts.Fit fit = scene == null || flat ? null : scene.fit(place);
        return fit == null ? Motion.Circle.flat() : circle(fit.u(), fit.v());
    }

    /** Where the hand would be if it held what lies at a place at its first axis: which way on the screen that is [rad]. */
    float markAngle(int place) {
        EngineParts.Fit fit = scene == null || flat ? null : scene.fit(place);
        if (fit == null) {
            return -Mth.HALF_PI;
        }
        Vector3f u = seen(fit.u());
        return (float) Math.atan2(u.y, u.x);
    }

    /** 1 if a hand that goes clockwise on the screen also does so for whoever looks at the face of this place, −1 if not. */
    float side(int place) {
        return circle(place).openness() < 0 ? -1 : 1;
    }

    /** How far from its middle a place reaches on the screen. */
    float reach(int place) {
        EngineParts.Fit fit = scene == null || flat ? null : scene.fit(place);
        return fit == null ? 26 : Mth.clamp(Math.min(fit.ru(), fit.rv()) * camera.zoom(), 22, 60);
    }

    // ------------------------------------------------------------------ what is hidden

    /** Whether something else is in front of this hole, or of the place if the hole is negative. */
    boolean isCovered(int place, int hole) {
        return covered.contains(new Target(place, hole));
    }

    /** A hole of the row, a little above the surface. */
    private static Vector3f above(EngineParts.Row row, int place, int hole) {
        float[] at = row.at()[place];
        int i = hole * 6;
        float up = 2 * row.size();
        return new Vector3f(at[i] + at[i + 3] * up, at[i + 1] + at[i + 4] * up, at[i + 2] + at[i + 5] * up);
    }

    private boolean isFree(@Nullable Vector3f point, Vector3f eye) {
        return point == null || scene.surface(point, eye) < 0.02f;
    }

    /** Finds out what is hidden. That takes time, so each picture sees to a few of the holes only. */
    void lookBehind() {
        if (now == null || flat) {
            covered.clear();
            return;
        }
        int each = now.fasteners() + 1, all = now.places() * each;
        Vector3f eye = camera.towardsEye();
        for (int k = 0; k < Math.min(6, all); k++) {
            lookNext = (lookNext + 1) % all;
            int place = lookNext / each, hole = lookNext % each - 1;
            Target target = new Target(place, hole);
            if (table.isPartIn(place) != hole >= 0 || isFree(hole < 0 ? outside(place) : above(scene.row(), place, hole), eye)) {
                covered.remove(target);
            } else {
                covered.add(target);
            }
        }
    }

    /** Whether the work at a place can be done from where the camera is. */
    boolean isInSight(int place, int hole) {
        if (now == null || flat || place < 0) {
            return true;
        }
        Box v = layout.view().in(4);
        for (float[] at : needed(place, hole)) {
            if (at == null || !v.has(at[0], at[1])) {
                return false;
            }
        }
        if (hole >= 0) {
            float[] at = hole(place, hole);
            Target there = hole(at[0], at[1], (p, h) -> true);
            return there != null && there.place() == place && there.hole() == hole;
        }
        return true;
    }

    /** What has to be seen for the work at a place: a hole, the middle of what is oiled, or both ends of a part's way. */
    private float[][] needed(int place, int hole) {
        if (hole >= 0) {
            return new float[][]{hole(place, hole)};
        }
        Way way = table.need(place) == Need.OIL ? null : way(place);
        if (way == null) {
            return new float[][]{middle(place)};
        }
        float[] from = {way.x(), way.y()}, to = {way.toX(), way.toY()};
        // what is to come out is taken hold of where it sits
        return table.isPartIn(place) ? new float[][]{from, to, middle(place)} : new float[][]{from, to};
    }

    // ------------------------------------------------------------------ the camera

    /** All of the engine. */
    void whole(boolean atOnce) {
        if (scene != null) {
            Box v = layout.view();
            int strip = table.isFinished() && table.places() > 0 ? Math.round(v.bottom() - plate(0).y()) : 0; // for the upgrades
            camera.whole(scene.parts.box, Math.round(v.w()), Math.round(v.h()), strip, atOnce);
        }
    }

    /** Goes to where the work at a place is, so that the next hole can be seen, or the way of the part that comes next. */
    void show(int place, int hole) {
        float[] box = scene == null || flat || place < 0 ? null : scene.box(place);
        if (box == null) {
            whole(false);
            return;
        }
        Box v = layout.view();
        int w = Math.round(v.w()), h = Math.round(v.h());
        // near enough to work, but not so near that there is no telling where on the engine this is
        float own = TableCamera.fit(box, w, h), all = TableCamera.fit(scene.parts.box, w, h);
        float zoom = Math.min(900, hole >= 0 ? Math.min(own * 0.8f, Math.max(all * 3, own * 0.45f)) : Math.min(own * 0.55f, Math.max(all * 2, own * 0.25f)));
        camera.follow(hole >= 0 ? towardsHole(place, hole, box, zoom) : towardsPart(place, box, zoom));
    }

    /** What would be so if the camera were there. */
    private <T> T from(TableCamera there, Supplier<T> what) {
        TableCamera here = camera;
        camera = there;
        try {
            return what.get();
        } finally {
            camera = here;
        }
    }

    /** A camera that looks this way, moved aside if what is needed would be outside the picture. */
    private TableCamera aimed(float[] way, float[] box, float zoom, int place, int hole) {
        TableCamera there = TableCamera.still(way, box, zoom);
        Box v = layout.view().in(24);
        return from(there, () -> {
            for (int i = 0; i < 2; i++) { // how long the way of a part is depends on where it is
                float x0 = 0, x1 = 0, y0 = 0, y1 = 0;
                for (float[] at : needed(place, hole)) {
                    if (at != null) {
                        x0 = Math.max(x0, v.x() - at[0]);
                        x1 = Math.max(x1, at[0] - v.right());
                        y0 = Math.max(y0, v.y() - at[1]);
                        y1 = Math.max(y1, at[1] - v.bottom());
                    }
                }
                there.pan(x0 - x1, y0 - y1);
            }
            return there;
        });
    }

    /** From where a hole can be seen, and as many of the others as possible. */
    private TableCamera towardsHole(int place, int hole, float[] box, float zoom) {
        float[] row = scene.row().at()[place];
        float nx = row[hole * 6 + 3], ny = row[hole * 6 + 4], nz = row[hole * 6 + 5];
        TableCamera best = null;
        int most = -1;
        for (float[] aside : TableCamera.ASIDE) {
            TableCamera there = aimed(camera.way(nx, ny, nz, aside), box, zoom, place, hole);
            Vector3f eye = there.towardsEye();
            int seen = from(there, () -> isInSight(place, hole)) ? 93 : 0, others = Math.min(now.fasteners(), 8);
            for (int k = 1; k < others && seen > 0; k++) {
                int i = (hole + k * Math.max(1, now.fasteners() / others)) % now.fasteners();
                boolean faces = row[i * 6 + 3] * eye.x + row[i * 6 + 4] * eye.y + row[i * 6 + 5] * eye.z > 0.1f;
                seen += faces && isFree(above(scene.row(), place, i), eye) ? 1 : 0;
            }
            if (seen > most) {
                most = seen;
                best = there;
            }
            if (seen >= 92 + others) {
                break;
            }
        }
        return most > 0 ? best : search(box, zoom, place, hole, new Vector3f(nx, ny, nz), best);
    }

    /** From where a part can be seen going in: from the side, but not so much that its place is hidden. */
    private TableCamera towardsPart(int place, float[] box, float zoom) {
        EngineParts.Fit fit = scene.fit(place);
        Vector3f out = fit == null ? new Vector3f(-0.9f, 0.3f, -0.4f) : new Vector3f(fit.in()).negate();
        TableCamera best = null;
        float most = Float.NEGATIVE_INFINITY;
        for (float[] aside : TableCamera.FROM_THE_SIDE) {
            float[] way = camera.way(out.x, out.y, out.z, aside);
            TableCamera there = aimed(way, box, zoom, place, -1);
            Vector3f eye = there.towardsEye();
            float slant = eye.dot(out), worth = (from(there, () -> isInSight(place, -1)) ? 5 : 0) + (isFree(outside(place), eye) ? 1 : 0)
                - 2 * Math.abs(slant - 0.5f) - (slant < 0 ? 1 : 0) - Math.abs(way[1] - 0.35f) * 0.3f;
            if (worth > most) {
                most = worth;
                best = there;
            }
        }
        return most > 1 ? best : search(box, zoom, place, -1, out, best);
    }

    /** All the way round, for a place that is seen from few sides; the more straight on, the better. */
    private TableCamera search(float[] box, float zoom, int place, int hole, Vector3f out, TableCamera otherwise) {
        List<float[]> ways = new ArrayList<>();
        for (int i = 0; i < 24; i++) {
            for (int k = -4; k <= 4; k++) {
                ways.add(new float[]{i * Mth.TWO_PI / 24, k * 0.35f});
            }
        }
        ways.sort(Comparator.comparingDouble(way -> -TableCamera.towardsEye(way).dot(out)));
        for (float near : new float[]{1, 1.7f, 0.6f}) {
            for (float[] way : ways) {
                TableCamera there = aimed(way, box, zoom * near, place, hole);
                if (from(there, () -> isInSight(place, hole))) {
                    return there;
                }
            }
        }
        return otherwise;
    }

    /** The hole to see to next at this place; negative if there is none. */
    int nextHole(int place, EngineScene.Torque torque) {
        Need need = table.need(place);
        if (now == null || need != Need.FASTENER && need != Need.SPIN && need != Need.TIGHTEN) {
            return -1;
        }
        int cross = need == Need.TIGHTEN ? table.nextCrosswise(place) : -1;
        for (int i = 0; i < now.fasteners() && cross < 0; i++) {
            float t = torque.at(place, i);
            if (need == Need.FASTENER ? t < 0 : t < (need == Need.SPIN ? Fastener.HAND : now.fastener().low)) {
                cross = i;
            }
        }
        return cross;
    }
}
