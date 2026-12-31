package com.aeroengines.client;

import com.aeroengines.ModRegistry;
import com.aeroengines.assembly.AssemblyTableBlockEntity;
import com.aeroengines.assembly.AssemblyTableBlockEntity.Need;
import com.aeroengines.assembly.Fastener;
import com.aeroengines.assembly.ToolItem;
import com.aeroengines.client.Hands.Act;
import com.aeroengines.client.ui.Box;
import com.aeroengines.client.ui.Layout;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * DEV ONLY (left out of the jar): works at the assembly table as a player does, with nothing but the mouse. It shows that
 * an engine can be put together, and taken apart, by hand from beginning to end.
 */
public final class RobotHand {
    private enum Now {
        /** There is another movement to come. */
        MORE,
        /** This was the last one. */
        DONE,
        /** Nothing to do until the next tick. */
        WAIT
    }

    private interface Phase {
        Now run();
    }

    /** Where it works: the screen in the game, or something that stands in for it. */
    interface Desk {
        AssemblyTableBlockEntity table();

        Bench bench();

        Hands hands();

        Layout layout();

        List<Slot> slots();

        ItemStack held();

        /** The pointer goes there [pixels of the layout]. */
        void move(float x, float y);

        void button(float x, float y, int button, boolean down);

        /** The key that shows the next place. */
        void show();
    }

    private final Desk desk;
    private final Deque<Phase> phases = new ArrayDeque<>();
    /** What there has been no picture of yet. */
    private final Set<Act> unseen;
    private float x, y;
    /** The last movements, to find out what went wrong. */
    final Deque<String> trace = new ArrayDeque<>();
    /** Why it cannot go on; null while it can. */
    @Nullable
    public String trouble;
    /** Something worth a picture; to be cleared by whoever takes it. */
    @Nullable
    public String moment;
    public int moves, clicks;
    private int still, looks;
    /** The engine was only turned: nothing on the table changes with that. */
    private boolean changedByLook;

    RobotHand(Desk desk, boolean pictures) {
        this.desk = desk;
        unseen = pictures ? EnumSet.allOf(Act.class) : EnumSet.noneOf(Act.class);
        x = desk.layout().width() / 2f;
        y = 60;
    }

    /** At the real screen, stopping for pictures. */
    public RobotHand(AssemblyScreen screen) {
        this(new AtScreen(screen), true);
        screen.robot = true;
    }

    private record AtScreen(AssemblyScreen screen) implements Desk {
        @Override
        public AssemblyTableBlockEntity table() {
            return screen.getMenu().table;
        }

        @Override
        public Bench bench() {
            return screen.bench();
        }

        @Override
        public Hands hands() {
            return screen.hands();
        }

        @Override
        public Layout layout() {
            return screen.layout();
        }

        @Override
        public List<Slot> slots() {
            return screen.getMenu().slots;
        }

        @Override
        public ItemStack held() {
            return screen.held();
        }

        @Override
        public void move(float x, float y) {
            float per = screen.scaleOfMouse();
            screen.scripted(() -> screen.mouseMoved(x / per, y / per));
        }

        @Override
        public void button(float x, float y, int button, boolean down) {
            float per = screen.scaleOfMouse();
            screen.scripted(() -> {
                if (down) {
                    screen.mouseClicked(x / per, y / per, button);
                } else {
                    screen.mouseReleased(x / per, y / per, button);
                }
            });
        }

        @Override
        public void show() {
            screen.scripted(() -> screen.keyPressed(GLFW.GLFW_KEY_F, 0, 0));
        }
    }

    private AssemblyTableBlockEntity table() {
        return desk.table();
    }

    private Bench bench() {
        return desk.bench();
    }

    private Hands hands() {
        return desk.hands();
    }

    // ------------------------------------------------------------------ the mouse

    private void go(float toX, float toY) {
        x = toX;
        y = toY;
        moves++;
        desk.move(x, y);
        trace.add(String.format(Locale.ROOT, "%.0f %.0f %s%d", x, y, hands().act, hands().place) + (hands().push == null ? "" : String.format(Locale.ROOT, " %.2f", hands().push.progress())));
        if (trace.size() > 34) {
            trace.poll();
        }
    }

    private void button(int button, boolean down) {
        clicks += down ? 1 : 0;
        desk.button(x, y, button, down);
    }

    private void then(Phase phase) {
        phases.add(phase);
    }

    private void press(int button) {
        then(() -> {
            button(button, true);
            return Now.DONE;
        });
    }

    private void release(int button) {
        then(() -> {
            button(button, false);
            return Now.DONE;
        });
    }

    private void rest(int ticks) {
        int[] left = {ticks};
        then(() -> left[0]-- > 0 ? Now.WAIT : Now.DONE);
    }

    /** Moves there in this many steps; the place is looked up when it sets out. */
    private void move(int steps, Supplier<float[]> to) {
        float[][] way = new float[2][];
        int[] i = {0};
        then(() -> {
            if (i[0]++ == 0) {
                way[0] = new float[]{x, y};
                way[1] = to.get();
                if (way[1] == null) {
                    trouble = "nowhere to go";
                    return Now.WAIT;
                }
            }
            float part = i[0] / (float) steps;
            go(way[0][0] + (way[1][0] - way[0][0]) * part, way[0][1] + (way[1][1] - way[0][1]) * part);
            picture();
            return i[0] >= steps ? Now.DONE : Now.MORE;
        });
    }

    /** Circles round a point until this holds. Clockwise on the screen if by is positive [rad]. */
    private void circle(Supplier<float[]> middle, float radius, Supplier<Float> by, Supplier<Boolean> until) {
        float[] angle = {0};
        int[] count = {0};
        then(() -> {
            if (until.get()) {
                return Now.DONE;
            }
            if (count[0]++ > 700) {
                trouble = "turning without end";
                return Now.WAIT;
            }
            float[] at = middle.get();
            angle[0] += by.get();
            go(at[0] + radius * (float) Math.cos(angle[0]), at[1] + radius * (float) Math.sin(angle[0]));
            picture();
            return Now.MORE;
        });
    }

    /** Stops for a picture the first time that something is half done. */
    private void picture() {
        Hands hands = hands();
        boolean half = switch (hands.act) {
            case PUSH, PULL -> hands.push.progress() > 0.45f && hands.push.progress() < 0.9f;
            case ALIGN -> Math.abs(hands.off) < 0.8f;
            case RUB -> hands.oiled(hands.place) > 0.5f;
            case SPIN -> hands.torque(hands.place, hands.hole) > 0.4f * Fastener.HAND;
            case TOOL -> hands.torque(hands.place, hands.hole) > 0.7f;
            default -> false;
        };
        if (half && unseen.remove(hands.act)) {
            moment = hands.act.name().toLowerCase(Locale.ROOT);
        }
    }

    private void click(Supplier<Box> box) {
        move(2, () -> new float[]{box.get().midX(), box.get().midY()});
        press(0);
        release(0);
        rest(5);
    }

    // ------------------------------------------------------------------ work

    /** Goes on with the work for a tick. False when there is nothing left to do, or no way to go on. */
    public boolean work(int movesAtOnce, boolean apart) {
        for (int i = 0; i < movesAtOnce && trouble == null; i++) {
            if (moment != null) {
                return true;
            }
            if (phases.isEmpty()) {
                if (hands().isBusy()) {
                    trouble = "the hand is still busy: " + hands().act;
                } else if (apart ? !planApart() : !plan()) {
                    return false;
                }
                if (trouble != null) {
                    break;
                }
                long before = signature();
                then(() -> {
                    if (signature() != before || changedByLook) {
                        changedByLook = false;
                        still = 0;
                        return Now.DONE;
                    }
                    if (++still > 30) {
                        trouble = "nothing has changed";
                    }
                    return Now.WAIT;
                });
            }
            Now now = phases.peek().run();
            if (now == Now.DONE) {
                phases.poll();
            } else if (now == Now.WAIT) {
                break;
            }
        }
        if (trouble != null) {
            int p = hands().focus;
            trouble += " (" + (table().current() == null ? "" : table().current().parts()) + ", step " + table().step() + ", place " + p + ", " + table().need(p) + ", held " + desk.held() + ", " + hands().act
                + String.format(Locale.ROOT, ", off %.2f, side %.0f, openness %.2f, at %.0f %.0f, view %s, way %s, face %s)", hands().off, bench().side(Math.max(p, 0)), bench().circle(Math.max(p, 0)).openness(), x, y, desk.layout().view(), p < 0 ? null : bench().way(p), p < 0 ? "" : java.util.Arrays.toString(bench().face(p)));
        }
        return trouble == null;
    }

    /** Changes with everything that is done to the engine, and with the pointer's contents. */
    private long signature() {
        AssemblyTableBlockEntity table = table();
        long sum = table.step() * 31L + table.partsInside() + (table.engine() == null ? 7 : 0);
        for (int p = 0; p < table.places(); p++) {
            sum = sum * 31 + table.done(p) * 100L + table.partAt(p).getCount();
            for (int h = 0; bench().now != null && h < bench().now.fasteners(); h++) {
                sum = sum * 31 + Math.round(table.torque(p, h) * 1000);
            }
        }
        return sum * 31 + desk.held().getCount();
    }

    @Nullable
    private Slot find(Predicate<ItemStack> what) {
        return desk.slots().stream().filter(s -> !s.getItem().isEmpty() && what.test(s.getItem())).findFirst().orElse(null);
    }

    private float[] middle(Slot slot) {
        Box box = desk.layout().slot(slot.index);
        return new float[]{box.midX(), box.midY()};
    }

    /** Lays down what is held: on its hook, with others like it, or in an empty slot. */
    private void putAway() {
        ItemStack held = desk.held();
        Slot free = desk.slots().stream().filter(s -> s.mayPlace(held) && (s.getItem().isEmpty() || ItemStack.isSameItemSameComponents(s.getItem(), held)
            && s.getItem().getCount() + held.getCount() <= held.getMaxStackSize())).min(Comparator.comparingInt(s -> s.index < Layout.HOOKS ? 0 : s.getItem().isEmpty() ? 2 : 1)).orElse(null);
        if (free == null) {
            trouble = "no room for it";
            return;
        }
        move(3, () -> middle(free));
        press(0);
        release(0);
        rest(2);
    }

    /** Takes something from its slot, with the button held from then on. False if there is none. */
    private boolean take(Predicate<ItemStack> what) {
        Slot from = find(what);
        if (from == null) {
            trouble = "there is none";
            return false;
        }
        move(3, () -> middle(from));
        press(0);
        return true;
    }

    private void look() {
        then(() -> {
            desk.show();
            return Now.DONE;
        });
        rest(14);
        then(() -> {
            moves++;
            return Now.DONE;
        });
    }

    private boolean plan() {
        AssemblyTableBlockEntity table = table();
        if (!table.isWorkedOn()) {
            return false;
        }
        if (waits()) {
            return true;
        }
        hands().attend();
        int p = hands().focus; // what the screen is about
        Need need = table.need(p);
        ItemStack held = desk.held();
        boolean right = need == Need.SPIN ? !(held.getItem() instanceof ToolItem) : table.wants(p, held);
        if (!held.isEmpty() && !right) {
            putAway();
            return true;
        }
        int hole = bench().nextHole(p, table::torque);
        if (!bench().isInSight(p, hole)) {
            // the pointer has to be away from the engine, so that the key is about this place
            move(1, () -> new float[]{3, 3});
            look();
            looks++;
            if (looks > 2) {
                trouble = "it cannot be seen";
            }
            then(() -> {
                changedByLook = true;
                return Now.DONE;
            });
            return true;
        }
        looks = 0;
        boolean fromSlot = held.isEmpty() && need != Need.SPIN;
        if (fromSlot && !take(s -> table.wants(p, s))) {
            return true;
        }
        switch (need) {
            case BEFORE, PART -> push(p, fromSlot);
            case OIL -> {
                Supplier<float[]> at = () -> bench().middle(p);
                move(5, at);
                if (!fromSlot) {
                    press(0);
                }
                int[] i = {0};
                then(() -> {
                    float[] to = at.get();
                    if (!isAtWork(Act.RUB) && i[0] > 3 || i[0]++ > 80) {
                        return Now.DONE;
                    }
                    go(to[0] + 14 * (float) Math.sin(i[0] * 1.3), to[1] + 8 * (float) Math.cos(i[0] * 1.9));
                    picture();
                    return Now.MORE;
                });
                release(0);
            }
            case FASTENER, SPIN -> {
                move(5, () -> bench().hole(p, hole));
                if (!fromSlot) {
                    press(0);
                } else {
                    rest(4);
                }
                circle(() -> bench().hole(p, hole), 17, () -> 0.4f, () -> hands().torque(p, hole) >= Fastener.HAND - 1e-3f);
                release(0);
            }
            case TIGHTEN -> {
                move(5, () -> bench().hole(p, hole));
                if (!fromSlot) {
                    press(0);
                } else {
                    rest(4);
                }
                circle(() -> bench().hole(p, hole), 19, () -> 0.3f, () -> !isAtWork(Act.TOOL) || hands().torque(p, hole) >= 0.99f);
                release(0);
            }
            case NOTHING -> trouble = "nothing to do";
        }
        return true;
    }

    private boolean isAtWork(Act act) {
        return hands().act == act;
    }

    private void push(int p, boolean fromSlot) {
        int strokes = table().example(p).is(ModRegistry.PISTON_RING.get()) ? EngineScene.RINGS : 1;
        Supplier<float[]> start = () -> {
            Bench.Way way = bench().way(p);
            return new float[]{way.x() - 2 * way.dx(), way.y() - 2 * way.dy()};
        };
        move(8, start);
        if (!fromSlot) {
            press(0);
        }
        for (int i = 0; i < strokes; i++) {
            move(12, () -> {
                Bench.Way way = bench().way(p);
                float far = way.length() * 1.2f + 34;
                return new float[]{way.x() + way.dx() * far, way.y() + way.dy() * far};
            });
            if (i < strokes - 1) {
                move(6, start);
            }
        }
        circle(() -> bench().face(Math.max(hands().laid, 0)), 24, () -> -Math.signum(hands().off) * bench().side(Math.max(hands().laid, 0)) * (Math.abs(hands().off) > 0.4f ? 0.25f : 0.06f), () -> !isAtWork(Act.ALIGN));
        release(0);
    }

    /** Looks what has become of the last thing it did, if that cannot be seen yet. */
    private boolean waits() {
        for (int p = 0; p < table().places(); p++) {
            if (hands().isWaiting(p)) {
                int place = p;
                then(() -> hands().isWaiting(place) ? Now.WAIT : Now.DONE);
                then(() -> {
                    changedByLook = true;
                    return Now.DONE;
                });
                return true;
            }
        }
        return false;
    }

    /** Undoes the step that has been opened again: every bolt with the tool, then with the fingers, then the parts. */
    private boolean planApart() {
        AssemblyTableBlockEntity table = table();
        if (bench().now == null || table.isClear()) {
            if (!desk.held().isEmpty()) {
                putAway();
                return true;
            }
            return false;
        }
        Fastener kind = bench().now.fastener();
        for (int p = 0; p < table.places(); p++) {
            for (int h = 0; h < bench().now.fasteners(); h++) {
                float t = table.torque(p, h);
                if (t < 0) {
                    continue;
                }
                int place = p, hole = h;
                boolean tool = t > Fastener.HAND + 1e-3f;
                ItemStack held = desk.held();
                if (!held.isEmpty() && !(tool ? kind.isTurnedBy(held) : kind.item() != null && held.is(kind.item()) && held.getCount() < held.getMaxStackSize())) {
                    putAway();
                    return true;
                }
                if (!bench().isInSight(p, h)) {
                    bench().show(p, h);
                    rest(14);
                    then(() -> {
                        changedByLook = true;
                        return Now.DONE;
                    });
                    looks++;
                    if (looks > 3) {
                        trouble = "it cannot be seen";
                    }
                    return true;
                }
                looks = 0;
                if (tool) {
                    if (held.isEmpty()) {
                        if (take(kind::isTurnedBy)) {
                            release(0); // a click: it stays in the hand
                        }
                        return true;
                    }
                    move(5, () -> bench().hole(place, hole));
                    press(1);
                    circle(() -> bench().hole(place, hole), 19, () -> -0.3f, () -> !isAtWork(Act.TOOL));
                    release(1);
                } else {
                    move(5, () -> bench().hole(place, hole));
                    press(0);
                    circle(() -> bench().hole(place, hole), 17, () -> -0.4f, () -> hands().torque(place, hole) <= 0);
                    move(4, () -> new float[]{x + 60, y - 60});
                    release(0);
                }
                return true;
            }
        }
        if (!desk.held().isEmpty()) {
            putAway();
            return true;
        }
        for (int p = 0; p < table.places(); p++) {
            if (hands().isLoose(p)) {
                int place = p;
                if (!bench().isInSight(p, -1)) {
                    bench().show(p, -1);
                    rest(14);
                }
                move(5, () -> bench().middle(place));
                press(0);
                move(12, () -> {
                    Bench.Way way = bench().way(place);
                    return new float[]{x - way.dx() * way.length() * 1.3f, y - way.dy() * way.length() * 1.3f};
                });
                release(0);
                return true;
            }
        }
        if (waits()) {
            return true;
        }
        trouble = "nothing comes loose";
        return true;
    }

    /** Opens the list of parts. */
    public void openList() {
        Box card = desk.layout().card();
        go(card.right() - 20, card.y() + 12);
        button(0, true);
        button(0, false);
    }

    /** The tab with the gearboxes, above what there is to choose from. */
    public void openGearboxes() {
        Box tab = desk.layout().tab(AssemblyScreen.Group.GEARBOX.ordinal(), AssemblyScreen.Group.values().length);
        go(tab.midX(), tab.midY());
        button(0, true);
        button(0, false);
    }

    /** The buttons at the bottom of the card: 1 for the right one, which opens the step before again. */
    public void pressButton(int side) {
        click(() -> desk.layout().button(0, side));
    }
}
