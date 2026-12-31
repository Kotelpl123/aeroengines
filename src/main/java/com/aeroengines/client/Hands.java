package com.aeroengines.client;

import com.aeroengines.ModRegistry;
import com.aeroengines.assembly.AssemblyTableBlockEntity;
import com.aeroengines.assembly.AssemblyTableBlockEntity.Need;
import com.aeroengines.assembly.EngineAssembly;
import com.aeroengines.assembly.Fastener;
import com.aeroengines.assembly.TableAction;
import com.aeroengines.assembly.TableAction.Kind;
import com.aeroengines.assembly.Tool;
import com.aeroengines.assembly.ToolItem;
import com.aeroengines.client.Bench.Target;
import com.aeroengines.client.ui.Layout;
import com.aeroengines.client.ui.Motion;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The player's hands at the assembly table. Every part is carried to its place and pushed in, every gasket turned until it
 * fits, every bolt screwed in with the fingers and then tightened with a tool: all of it by moving the mouse. The table
 * is told only when something is done.
 */
final class Hands {
    enum Act {
        NONE,
        /** A part, gasket or ring on its way in. */
        PUSH,
        /** Turning a gasket until its holes are where they should be. */
        ALIGN,
        /** Oiling. */
        RUB,
        /** Turning a bolt with the fingers. */
        SPIN,
        /** Turning it with a tool: to the right with the left button, to the left with the right one. */
        TOOL,
        /** Pulling something out. */
        PULL,
        TURN_ENGINE, MOVE_ENGINE,
        /** Something went wrong: the button has to be let go first. */
        DEAD
    }

    /** What the hands need of the screen. */
    interface Screen {
        ItemStack held();

        void send(TableAction action);

        void play(SoundEvent sound, float pitch, float volume);

        void warn(String key, Object... with);
    }

    /** Movements of the mouse until a place is oiled [pixels]. */
    private static final float OILED = 150;
    /** A gasket has to be this near to how it should lie [rad]. */
    private static final float FITS = 0.1f;
    /** Pulled this far away without being turned, a loose bolt comes out [pixels]. */
    private static final float OUT = 60;
    /** How long an impact driver takes [s]. */
    private static final float IMPACT = 0.4f;
    /** On its way over the engine the hand does not stop at every bolt: it has to stay this long over one [s]. */
    private static final float STAY = 0.09f;
    /** A bolt that is in no further than this comes out when the hand goes away with it. */
    private static final float LOOSE = 0.12f * Fastener.HAND;
    /** Turned in this far, the last bit of the way is not worth talking about. */
    private static final float NEARLY = 0.97f * Fastener.HAND;
    /** How long to wait for the table's answer [ms]. */
    private static final long PATIENCE = 900;

    /** A drop of oil: where it is and how fast it falls. */
    static final class Drop {
        float x, y, fall, age;
    }

    private final Screen screen;
    private final Bench bench;

    Act act = Act.NONE;
    /** Where the hand is at work; the place is negative if it is not. */
    int place = -1, hole = -1;
    /** The pointer. */
    float x, y;
    private boolean left, right, middle;
    /** The left button has been pressed on something to carry or to do, so that the hand goes on to whatever it meets. */
    private boolean busy;
    /** The hole that the hand has been over for a while, and which way it has been going lately. */
    @Nullable
    private Target staysAt;
    private float stays, goesX, goesY;
    /** Whether anything has been done since the left button was pressed. */
    boolean used;
    /** The left button was pressed here with nothing in the hand, or only with bolts like the one under it. */
    private boolean bare;

    @Nullable
    Motion.Push push;
    @Nullable
    Bench.Way way;
    @Nullable
    private Motion.Circle circle;
    @Nullable
    private Motion.Turn turn;
    private int sign;
    /** How far the hand has gone round: with a gasket either way, with a bolt inwards [rad]. */
    private float round;
    private float sinceTick, pressedX, pressedY;
    /** The way that the engine is turned may still become pulling out what is at this place. */
    private int maybePull = -1;

    /** A gasket that lies in its place but not yet the right way round, and how far it still has to go [rad]. */
    int laid = -1;
    float off;
    private final Map<Integer, Motion.Rub> rubs = new HashMap<>();
    final List<Drop> drops = new ArrayList<>();
    private float sinceDrop;

    /** Where work was begun and has to go on, and which place the pointer or the hand is about just now. */
    int focus = -1, shown = -1;

    /** What was sent to the table, until its answer is there: how tight a fastener is, and until when to believe it [ms]. */
    private final Map<Target, float[]> believed = new HashMap<>();
    private final Map<Target, Long> believedUntil = new HashMap<>();
    /** Places that something was put into: what they looked like before, and how long to wait for a change [ms]. */
    private final Map<Integer, long[]> waiting = new HashMap<>();
    /** The part of this place is a bolt itself, and will be turned as soon as it is in. */
    private int thenSpin = -1;

    /** The engine and the step that all of this is about. */
    @Nullable
    ResourceLocation engine;
    int step = -1;

    Hands(Screen screen, Bench bench) {
        this.screen = screen;
        this.bench = bench;
    }

    private AssemblyTableBlockEntity table() {
        return bench.table;
    }

    /**
     * Keeps up with the table, which can change between any two movements of the mouse: the bolt that is being turned may
     * not be there any more. True if there is another step now, or another engine.
     */
    boolean follow(AssemblyTableBlockEntity table, Layout layout) {
        bench.update(table, layout);
        if (Objects.equals(engine, table.engine()) && step == table.step()) {
            return false;
        }
        engine = table.engine();
        step = table.step();
        bench.newStep();
        newStep();
        return true;
    }

    /** Before anything is done by hand. */
    private void keepUp() {
        if (bench.table != null) {
            follow(bench.table, bench.layout);
        }
    }

    // ------------------------------------------------------------------ what is there

    /** How tight a fastener is, as far as is known here. */
    float torque(int place, int hole) {
        if ((act == Act.SPIN || act == Act.TOOL) && place == this.place && hole == this.hole) {
            return turn.torque();
        }
        Target target = new Target(place, hole);
        float[] sent = believed.get(target);
        return sent != null && Util.getMillis() < believedUntil.get(target) ? sent[0] : table().torque(place, hole);
    }

    private void believe(int place, int hole, float torque) {
        Target target = new Target(place, hole);
        believed.put(target, new float[]{torque});
        believedUntil.put(target, Util.getMillis() + PATIENCE);
    }

    private long looks(int place) {
        return table().step() * 1_000_000L + table().done(place) * 1000L + table().partAt(place).getCount();
    }

    /** Whether the table has not answered yet to the last thing put into this place. */
    boolean isWaiting(int place) {
        long[] w = waiting.get(place);
        return w != null && w[0] == looks(place) && Util.getMillis() < w[1];
    }

    /** Whether what is held goes into this place now. */
    boolean takes(int place) {
        return table().wants(place, screen.held()) && !isWaiting(place);
    }

    private boolean isPushed(int place) {
        Need need = table().need(place);
        return (need == Need.BEFORE || need == Need.PART) && takes(place);
    }

    /** Whether there is something at this place that a hand can pull out. */
    boolean isLoose(int place) {
        if (bench.now == null || isWaiting(place)) {
            return false;
        }
        if (table().partAt(place).isEmpty()) {
            return table().done(place) > 0 && !bench.now.before().isEmpty();
        }
        for (int i = 0; i < bench.now.fasteners(); i++) {
            if (torque(place, i) >= 0) {
                return false; // a part that is a bolt itself is turned out
            }
        }
        return true;
    }

    /** Where a part would go from here: negative if none is held, or it does not fit anywhere. */
    int aim() {
        if (act == Act.PUSH) {
            return place;
        }
        return act == Act.NONE && laid < 0 && !screen.held().isEmpty() && !(screen.held().getItem() instanceof ToolItem) ? bench.nearest(x, y, this::isPushed) : -1;
    }

    /**
     * Finds out which place all of this is about: the one under the hand, or else where work was begun and has to be
     * finished, unless what is held is of no use there but is somewhere else.
     */
    void attend() {
        AssemblyTableBlockEntity table = table();
        if (focus < 0 || focus >= table.places() || table.need(focus) == Need.NOTHING) {
            focus = table.firstOpen();
        }
        if (act != Act.PUSH && place >= 0 && place < table.places()) {
            focus = place;
        } else if (laid >= 0) {
            focus = laid;
        }
        Target over = over();
        int aim = aim();
        shown = over != null ? over.place() : aim >= 0 && (act == Act.PUSH || !isUsefulAt(focus) || bench.isBy(aim, x, y)) ? aim : focus;
        if (shown < 0 && table.places() > 0) {
            shown = 0; // all is done here: it has been opened again
        }
    }

    private boolean isUsefulAt(int place) {
        return table().wants(place, screen.held()) || table().need(place) == Need.SPIN;
    }

    /** Turns the engine to that place, or shows all of it if there is nothing left to do. */
    void show() {
        keepUp();
        attend();
        int at = focus < 0 ? -1 : shown;
        bench.show(at, at < 0 ? -1 : bench.nextHole(at, this::torque));
    }

    /** The hole or place under the hand that something can be done to with what is held; null if there is none. */
    @Nullable
    Target over() {
        if (bench.now == null) {
            return null;
        }
        if (act != Act.NONE) {
            return place >= 0 ? new Target(place, hole) : null;
        }
        ItemStack held = screen.held();
        if (held.getItem() instanceof ToolItem item) {
            if (item.tool == Tool.OIL_CAN) {
                int at = bench.place(x, y, p -> table().need(p) == Need.OIL);
                return at < 0 ? null : new Target(at, -1);
            }
            return bench.now.fastener().isTurnedBy(item.tool) ? bench.hole(x, y, (p, h) -> torque(p, h) >= Fastener.HAND - 1e-3f) : null;
        }
        Target bolt = bench.hole(x, y, (p, h) -> torque(p, h) >= 0 || isHoleFor(held, p));
        if (bolt != null) {
            return bolt;
        }
        if (held.isEmpty()) {
            int at = bench.place(x, y, p -> isLoose(p) || table().need(p) != Need.NOTHING && !table().isPartIn(p));
            return at < 0 ? null : new Target(at, -1);
        }
        return null;
    }

    private boolean isHoleFor(ItemStack held, int place) {
        return table().need(place) == Need.FASTENER && table().wants(place, held);
    }

    /** How far the gasket's or part's push has come [blocks from its place]. */
    float away() {
        if (act == Act.PUSH && way != null) {
            return way.travel() * (1 - push.progress());
        }
        return act == Act.PULL && way != null ? way.travel() * push.progress() : 0;
    }

    float oiled(int place) {
        Motion.Rub rub = rubs.get(place);
        return rub == null ? 0 : rub.progress();
    }

    /** Which way the hand is round the bolt that it turns [rad], anticlockwise from its first axis. */
    float handAngle() {
        return circle == null ? 0 : circle.angle();
    }

    boolean isBusy() {
        return act != Act.NONE && act != Act.TURN_ENGINE && act != Act.MOVE_ENGINE;
    }

    /** What the hand holds, or did when it began, is something to carry on with. */
    boolean isUseful() {
        ItemStack held = screen.held();
        if (laid >= 0) {
            return true;
        }
        for (int p = 0; bench.now != null && p < bench.now.places(); p++) {
            // not where it has just been put, even if the table has not answered yet
            boolean full = table().need(p) == Need.FASTENER;
            for (int h = 0; full && h < bench.now.fasteners(); h++) {
                full = torque(p, h) >= 0;
            }
            if (!full && takes(p)) {
                return true;
            }
            for (int h = 0; h < bench.now.fasteners() && bench.now.fastener().isTurnedBy(held); h++) {
                if (torque(p, h) >= 0 && torque(p, h) < bench.now.fastener().low) {
                    return true;
                }
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ the mouse

    /** Something was taken out of a slot, and the button is still held. */
    void carry() {
        left = busy = true;
        used = bare = false;
        act = Act.NONE;
    }

    /** A button is pressed with the pointer over the engine. */
    void press(int button, boolean shift) {
        keepUp();
        pressedX = x;
        pressedY = y;
        if (button == 2) {
            middle = true;
            if (act == Act.NONE) {
                act = Act.MOVE_ENGINE;
            }
            return;
        }
        if (button == 1) {
            right = true;
            if (act == Act.NONE && !loosen()) {
                act = shift ? Act.MOVE_ENGINE : Act.TURN_ENGINE;
            }
            return;
        }
        if (button != 0 || act != Act.NONE) {
            return;
        }
        left = true;
        used = false;
        bare = screen.held().isEmpty();
        busy = true;
        maybePull = -1;
        if (shift || !(bare ? takeHold() : reach(true))) {
            busy = false;
            act = shift ? Act.MOVE_ENGINE : Act.TURN_ENGINE;
        }
    }

    void move(float toX, float toY) {
        keepUp();
        float dx = toX - x, dy = toY - y;
        x = toX;
        y = toY;
        goesX = 0.2f * goesX + dx;
        goesY = 0.2f * goesY + dy;
        if (bench.now == null) {
            return;
        }
        switch (act) {
            case NONE -> {
                if (left && busy) {
                    reach(false);
                }
            }
            case TURN_ENGINE -> {
                if (maybePull >= 0) {
                    pullOrTurn();
                } else {
                    bench.camera.turn(dx, dy);
                }
            }
            case MOVE_ENGINE -> bench.camera.pan(dx, dy);
            case PUSH -> pushOn();
            case PULL -> pullOn();
            case ALIGN -> align();
            case RUB -> rub(dx, dy);
            case SPIN -> spin();
            case TOOL -> useTool();
            case DEAD -> {
            }
        }
    }

    /** A button is let go. */
    void release(int button) {
        keepUp();
        if (button == 2) {
            middle = false;
            if (act == Act.MOVE_ENGINE && !left && !right) {
                act = Act.NONE;
            }
            return;
        }
        boolean was = button == 0 ? left : right;
        if (button == 0) {
            left = busy = false;
        } else if (button == 1) {
            right = false;
        }
        boolean mine = switch (act) {
            case TOOL -> (button == 0) == sign > 0;
            case TURN_ENGINE, MOVE_ENGINE -> !left && !right && !middle;
            case DEAD -> !left && !right;
            default -> button == 0;
        };
        if (!was || !mine) {
            return;
        }
        switch (act) {
            case SPIN, TOOL -> tell();
            case PUSH -> screen.play(SoundEvents.ITEM_FRAME_REMOVE_ITEM, 0.8f, 0.4f); // it slips out again
            case RUB -> rubs.get(place).lift();
            default -> {
            }
        }
        stop();
    }

    private void stop() {
        act = Act.NONE;
        place = hole = -1;
        push = null;
        way = null;
        turn = null;
        circle = null;
        maybePull = -1;
        thenSpin = -1;
    }

    /** What the hand was doing is over, but the button is still held: on to the next thing that it meets. */
    private void next() {
        stop();
        used = true;
    }

    /** Every picture: what goes on without the mouse being moved. */
    void tick(float seconds) {
        for (Drop drop : drops) {
            drop.age += seconds;
            drop.fall += 260 * seconds;
            drop.y += drop.fall * seconds;
        }
        drops.removeIf(drop -> drop.age > 0.7f);
        EngineAssembly.Step now = bench.now;
        if (now == null || place >= now.places()) {
            stop();
            laid = -1;
            return;
        }
        if (laid >= 0 && !(laid < now.places() && table().need(laid) == Need.BEFORE && takes(laid))) {
            if (act == Act.ALIGN) {
                stop();
            }
            laid = -1; // the gasket is not in the hand any more
        }
        if ((act == Act.SPIN || act == Act.TOOL) && table().torque(place, hole) < 0 && !believed.containsKey(new Target(place, hole))) {
            stop(); // somebody else has taken it out
        }
        if (act == Act.PUSH && !isPushed(place)) {
            stop();
        }
        if (thenSpin >= 0 && act == Act.NONE && left && busy && table().torque(thenSpin, 0) >= 0) {
            int at = thenSpin;
            thenSpin = -1;
            startSpin(at, 0);
        }
        if (act == Act.TOOL && ToolItem.is(screen.held(), Tool.IMPACT_DRIVER)) {
            impact(seconds);
        }
        if (act == Act.NONE && left && busy) {
            Target at = over();
            stays = at != null && at.equals(staysAt) ? stays + seconds : 0;
            staysAt = at;
            reach(false);
        } else {
            staysAt = null;
        }
    }

    /** The table has gone on to another step. */
    private void newStep() {
        focus = -1;
        believed.clear();
        waiting.clear();
        rubs.clear();
        laid = -1;
        if (act != Act.TURN_ENGINE && act != Act.MOVE_ENGINE) {
            stop();
        }
    }

    // ------------------------------------------------------------------ bringing things

    /** Does what the held thing is for, if there is a place for it here. */
    private boolean reach(boolean pressed) {
        ItemStack held = screen.held();
        if (held.isEmpty()) {
            // the fingers go on to the next bolt
            Target bolt = bench.hole(x, y, (p, h) -> torque(p, h) >= 0 && torque(p, h) < Fastener.HAND - 1e-3f);
            return bolt != null && isMeant(bolt, pressed) && startSpin(bolt.place(), bolt.hole());
        }
        if (held.getItem() instanceof ToolItem item) {
            return item.tool == Tool.OIL_CAN ? oil(pressed) : tighten(item.tool, pressed);
        }
        if (laid >= 0) {
            float[] at = bench.face(laid);
            if (at != null && pressed && Math.hypot(at[0] - x, at[1] - y) < 90) {
                startAlign();
                return true;
            }
            return false;
        }
        // a hand with bolts in it can turn out more of them, but only if it is put on them
        boolean another = pressed && bench.now.fastener().item() != null && held.is(bench.now.fastener().item());
        Target target = bench.hole(x, y, (p, h) -> torque(p, h) < 0 ? isHoleFor(held, p) : torque(p, h) < Fastener.HAND + (another ? 1e-3f : -1e-3f));
        if (target != null) {
            if (!isMeant(target, pressed)) {
                return false;
            }
            if (torque(target.place(), target.hole()) < 0) {
                screen.send(new TableAction(Kind.SCREW_IN, target.place(), target.hole()));
                believe(target.place(), target.hole(), 0);
                used = true;
            } else {
                bare = another;
            }
            return startSpin(target.place(), target.hole());
        }
        int at = -1;
        Bench.Way there = null;
        for (int p = 0; p < bench.now.places(); p++) {
            Bench.Way way = isPushed(p) ? bench.way(p) : null;
            // not where it only passes by: it has to go the way of the part
            if (way != null && way.begins(x, y) && (pressed || goesX * way.dx() + goesY * way.dy() > 0.7 * Math.hypot(goesX, goesY) + 0.5)
                && (there == null || Math.hypot(way.x() - x, way.y() - y) < Math.hypot(there.x() - x, there.y() - y))) {
                there = way;
                at = p;
            }
        }
        if (there != null) {
            startPush(at, there);
            return true;
        }
        if (pressed) {
            int under = bench.place(x, y, p -> true);
            if (under >= 0 && !takes(under)) {
                complain(under, held);
            }
        }
        return false;
    }

    private boolean isMeant(Target target, boolean pressed) {
        return pressed || target.equals(staysAt) && stays >= STAY;
    }

    /** Whether something has been sent that the table has not answered yet. */
    private boolean isAnswerDue() {
        return waiting.keySet().stream().anyMatch(this::isWaiting)
            || believed.keySet().stream().anyMatch(t -> Util.getMillis() < believedUntil.get(t) && Math.abs(believed.get(t)[0] - table().torque(t.place(), t.hole())) > 0.01f);
    }

    /** Why this does not go there. */
    private void complain(int at, ItemStack held) {
        if (isAnswerDue()) {
            return; // it may be quite right in a moment
        }
        Need need = table().need(at);
        if (need == Need.NOTHING) {
            screen.warn("place_done");
        } else if (table().isFinished()) {
            screen.warn("wrong_upgrade", held.getHoverName());
        } else {
            screen.warn("wrong", table().example(at).getHoverName());
        }
    }

    private void startPush(int at, Bench.Way there) {
        act = Act.PUSH;
        place = at;
        hole = -1;
        way = there;
        // as far in as the hand is already
        float along = Math.max(0, (x - there.x()) * there.dx() + (y - there.y()) * there.dy());
        push = new Motion.Push(x - along * there.dx(), y - along * there.dy(), there.dx(), there.dy(), there.length(), isRing() ? EngineScene.RINGS : 1);
        // a gasket is never the right way round at first
        float some = 0.9f + 1.3f * ((at * 7 + table().step() * 5) % 10) / 10f;
        off = (at + table().step()) % 2 == 0 ? some : -some;
        screen.play(SoundEvents.ITEM_FRAME_ADD_ITEM, 1.3f, 0.35f);
    }

    private boolean isRing() {
        return screen.held().is(ModRegistry.PISTON_RING.get());
    }

    private void pushOn() {
        int done = push.done();
        boolean stiff = push.isStiff(), in = push.move(x, y);
        if (push.done() > done && !in) {
            screen.play(SoundEvents.ITEM_FRAME_PLACE, 1.6f, 0.5f);
        }
        if (!stiff && push.isStiff()) {
            screen.play(SoundEvents.PISTON_CONTRACT, 1.9f, 0.12f);
        }
        if (in) {
            int at = place;
            if (table().need(at) == Need.BEFORE && !isRing() && !bench.isFlat()) {
                laid = at;
                startAlign();
                screen.play(SoundEvents.WOOL_PLACE, 1.5f, 0.4f);
            } else {
                put(at);
                next();
                thenSpin = table().need(at) == Need.PART && bench.now.fastener() == Fastener.THREAD ? at : -1;
            }
        } else if (push.hasSlipped()) {
            screen.play(SoundEvents.ITEM_FRAME_REMOVE_ITEM, 0.8f, 0.4f);
            stop();
        }
    }

    private void put(int at) {
        focus = at;
        waiting.put(at, new long[]{looks(at), Util.getMillis() + PATIENCE});
        screen.send(new TableAction(Kind.PUT, at, -1));
    }

    private void startAlign() {
        act = Act.ALIGN;
        place = laid;
        hole = -1;
        push = null;
        way = null;
        circle = bench.circle(laid);
        round = 0;
        float[] at = bench.face(laid);
        circle.grab(x - at[0], y - at[1]);
    }

    private void align() {
        float[] at = bench.face(place);
        float by = circle.move(x - at[0], y - at[1]);
        float before = off;
        off = Motion.wrap(off + by);
        // it falls into place on the way past, unless it is whirled round
        boolean past = before * off < 0 && Math.abs(by) < 0.35f;
        round += Math.abs(by);
        sinceTick += Math.abs(by);
        if (sinceTick > 0.5f) {
            sinceTick = 0;
            screen.play(SoundEvents.WOOL_STEP, 1.5f, 0.25f);
        }
        if ((past || Math.abs(off) < FITS) && round > 0.2f) {
            screen.play(SoundEvents.WOODEN_BUTTON_CLICK_ON, 1.6f, 0.4f);
            int done = place;
            laid = -1;
            put(done);
            next();
        }
    }

    // ------------------------------------------------------------------ oil

    private boolean oil(boolean pressed) {
        ItemStack can = screen.held();
        int at = -1;
        float least = Float.MAX_VALUE;
        for (int p = 0; p < bench.now.places(); p++) {
            float[] to = table().need(p) == Need.OIL && !isWaiting(p) ? bench.middle(p) : null;
            float away = to == null ? Float.MAX_VALUE : (float) Math.hypot(to[0] - x, to[1] - y);
            if (away < least && away < bench.reach(p) + 8) {
                least = away;
                at = p;
            }
        }
        if (at < 0) {
            return false;
        }
        if (ToolItem.oil(can) <= 0) {
            if (pressed || used) {
                screen.warn("no_oil");
                act = Act.DEAD;
            }
            return pressed;
        }
        act = Act.RUB;
        place = at;
        hole = -1;
        rubs.computeIfAbsent(at, p -> new Motion.Rub(OILED)).move(x, y, true);
        return true;
    }

    private void rub(float dx, float dy) {
        Motion.Rub rub = rubs.get(place);
        float[] at = bench.middle(place);
        if (rub == null || at == null) {
            stop();
            return;
        }
        double away = Math.hypot(at[0] - x, at[1] - y);
        boolean on = away < bench.reach(place) + 8;
        sinceDrop += on ? (float) Math.hypot(dx, dy) : 0;
        if (sinceDrop > 14) {
            sinceDrop = 0;
            Drop drop = new Drop();
            drop.x = x;
            drop.y = y;
            drops.add(drop);
            screen.play(SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, 0.7f, 0.5f);
        }
        if (rub.move(x, y, on)) {
            int done = place;
            rubs.remove(done);
            put(done);
            next();
        } else if (away > bench.reach(place) + 45) {
            rub.lift();
            stop();
        }
    }

    // ------------------------------------------------------------------ bolts

    private boolean startSpin(int atPlace, int atHole) {
        float[] at = bench.hole(atPlace, atHole);
        if (at == null) {
            return false;
        }
        float is = torque(atPlace, atHole);
        act = Act.SPIN;
        place = atPlace;
        hole = atHole;
        circle = bench.circle(place, hole);
        circle.grab(x - at[0], y - at[1]);
        turn = new Motion.Turn(is, 0, Fastener.HAND, Fastener.HAND_TURNS, 0, false);
        sign = 1;
        round = 0;
        pressedX = x;
        pressedY = y;
        return true;
    }

    private void spin() {
        float[] at = bench.hole(place, hole);
        if (at == null) {
            tell();
            stop();
            return;
        }
        float by = circle.move(x - at[0], y - at[1]), before = turn.torque();
        turn.by(by);
        round += by;
        tick(by, 1.1f, SoundEvents.CHAIN_STEP, 1.7f, 0.25f);
        if (by > 0 && before < turn.torque() && turn.torque() >= Fastener.HAND - 1e-4f) {
            screen.play(SoundEvents.CHAIN_PLACE, 1.7f, 0.4f);
            tell();
            next();
            return;
        }
        if (turn.torque() < LOOSE && round < 0.4f && Math.hypot(x - at[0], y - at[1]) > OUT + 2 * at[2]) {
            if (bare) {
                // it comes out with the fingers
                screen.send(new TableAction(Kind.TURN, place, hole, 0, null));
                screen.send(new TableAction(Kind.TAKE_OUT, place, hole));
                believed.remove(new Target(place, hole));
                waiting.put(place, new long[]{looks(place), Util.getMillis() + 200});
                next();
                busy = false;
            } else {
                stop();
            }
        }
    }

    /** Sounds of something that is turned. */
    private void tick(float by, float every, SoundEvent sound, float pitch, float volume) {
        sinceTick += Math.abs(by);
        if (sinceTick > every) {
            sinceTick = 0;
            screen.play(sound, pitch, volume);
        }
    }

    /** Tells the table how tight the bolt in the hand has become. */
    private void tell() {
        float to = turn == null ? 0 : act == Act.SPIN && turn.torque() > NEARLY ? Fastener.HAND : turn.torque();
        if (turn != null && to != table().torque(place, hole)) {
            screen.send(new TableAction(Kind.TURN, place, hole, to, null));
            believe(place, hole, to);
            used = true;
        }
    }

    private boolean tighten(Tool tool, boolean pressed) {
        Fastener kind = bench.now.fastener();
        Target bolt = bench.hole(x, y, (p, h) -> torque(p, h) >= 0 && (pressed || torque(p, h) < kind.low));
        if (bolt == null || !isMeant(bolt, pressed)) {
            return false;
        }
        Need need = table().need(bolt.place());
        if (!kind.isTurnedBy(tool)) {
            if (pressed) {
                screen.warn("wrong_tool", ModRegistry.TOOLS.get(kind.tools.getFirst()).toStack().getHoverName());
            }
            return false;
        }
        if (need == Need.FASTENER || torque(bolt.place(), bolt.hole()) < Fastener.HAND - 1e-3f || need == Need.SPIN && !areAllIn(bolt.place())) {
            if (pressed && !isAnswerDue()) {
                screen.warn(need == Need.FASTENER ? "all_first" : "fingers_first");
            }
            return false;
        }
        return startTool(bolt, tool, 1);
    }

    private boolean areAllIn(int place) {
        for (int i = 0; i < bench.now.fasteners(); i++) {
            if (torque(place, i) < Fastener.HAND - 1e-3f) {
                return false;
            }
        }
        return true;
    }

    private boolean loosen() {
        if (bench.now == null || !(screen.held().getItem() instanceof ToolItem item) || !bench.now.fastener().isTurnedBy(item.tool)) {
            return false;
        }
        Target bolt = bench.hole(x, y, (p, h) -> torque(p, h) > Fastener.HAND + 1e-3f);
        return bolt != null && startTool(bolt, item.tool, -1);
    }

    private boolean startTool(Target bolt, Tool tool, int way) {
        float[] at = bench.hole(bolt.place(), bolt.hole());
        if (at == null) {
            return false;
        }
        Fastener kind = bench.now.fastener();
        float is = torque(bolt.place(), bolt.hole());
        act = Act.TOOL;
        place = bolt.place();
        hole = bolt.hole();
        sign = way;
        circle = bench.circle(place, hole);
        circle.grab(x - at[0], y - at[1]);
        turn = new Motion.Turn(is, Fastener.HAND, kind.breaks, kind.turns, way, tool.clicks());
        return true;
    }

    private void useTool() {
        float[] at = bench.hole(place, hole);
        if (at == null || ToolItem.is(screen.held(), Tool.IMPACT_DRIVER)) {
            return;
        }
        float before = turn.torque(), by = circle.move(x - at[0], y - at[1]);
        if (turn.by(by)) {
            screen.play(SoundEvents.LEVER_CLICK, 1.9f, 0.8f); // that is what a torque wrench is for
        }
        boolean free = by * sign < 0;
        tick(by, free ? 0.22f : 0.45f, SoundEvents.CHAIN_STEP, free ? 2 : 1.1f + 0.4f * turn.torque(), free ? 0.15f : 0.35f);
        if (turn.torque() >= bench.now.fastener().breaks) {
            boolean own = bench.now.fastener() == Fastener.THREAD;
            screen.send(new TableAction(Kind.TURN, place, hole, turn.torque(), null));
            stop();
            act = Act.DEAD;
            screen.warn(own ? "stripped_part" : "stripped");
        } else if (sign < 0 && before > turn.torque() && turn.torque() <= Fastener.HAND) {
            tell();
            stop();
            act = Act.DEAD; // the fingers do the rest
        }
    }

    /** It turns by itself for as long as the button is held. */
    private void impact(float seconds) {
        turn.by(sign * seconds / IMPACT * bench.now.fastener().turns * 2 * (float) Math.PI);
        sinceTick += seconds;
        if (sinceTick > 0.06f) {
            sinceTick = 0;
            screen.play(SoundEvents.CHAIN_HIT, 1.4f, 0.4f);
        }
        boolean over = sign > 0 ? turn.torque() >= 1 : turn.torque() <= Fastener.HAND;
        if (over) {
            screen.send(new TableAction(Kind.TURN, place, hole, sign > 0 ? 1 : Fastener.HAND, null));
            believe(place, hole, sign > 0 ? 1 : Fastener.HAND);
            next();
            if (sign < 0) {
                act = Act.DEAD;
            }
        }
    }

    // ------------------------------------------------------------------ taking out

    /** An empty hand takes hold of a bolt or a loose part. */
    private boolean takeHold() {
        if (bench.now == null) {
            return false;
        }
        Target bolt = bench.hole(x, y, (p, h) -> torque(p, h) >= 0);
        if (bolt != null) {
            if (torque(bolt.place(), bolt.hole()) > Fastener.HAND + 1e-3f) {
                screen.warn("loosen_first");
                return false;
            }
            return startSpin(bolt.place(), bolt.hole());
        }
        int at = bench.place(x, y, this::isLoose);
        if (at < 0) {
            int held = bench.place(x, y, p -> !table().partAt(p).isEmpty());
            if (held >= 0 && table().need(held) == Need.NOTHING && !table().isFinished()) {
                screen.warn("loosen_first");
            }
            return false;
        }
        maybePull = at;
        return false;
    }

    /** Along the way that the part goes, it comes out; any other way, the engine is turned. */
    private void pullOrTurn() {
        float mx = x - pressedX, my = y - pressedY, far = (float) Math.hypot(mx, my);
        if (far < 5) {
            return;
        }
        int at = maybePull;
        maybePull = -1;
        Bench.Way there = isLoose(at) ? bench.way(at) : null;
        if (there == null || -(mx * there.dx() + my * there.dy()) < 0.6f * far) {
            bench.camera.turn(mx, my);
            return;
        }
        act = Act.PULL;
        busy = false;
        place = at;
        hole = -1;
        way = there;
        push = new Motion.Push(pressedX, pressedY, -there.dx(), -there.dy(), there.length(), 1);
        screen.play(SoundEvents.ITEM_FRAME_REMOVE_ITEM, 0.9f, 0.4f);
        pullOn();
    }

    private void pullOn() {
        if (push.move(x, y)) {
            screen.send(new TableAction(Kind.TAKE_OUT, place, -1));
            waiting.put(place, new long[]{looks(place), Util.getMillis() + PATIENCE});
            stop();
            used = true;
        } else if (push.hasSlipped()) {
            stop();
        }
    }

    @Nullable
    Component gauge() {
        if (act != Act.TOOL && act != Act.SPIN) {
            return null;
        }
        return Component.translatable(AssemblyScreen.KEY + "torque", Math.round(turn.torque() * bench.now.fastener().newtonMetres), bench.now.fastener().newtonMetres);
    }
}
