package com.aeroengines.client.ui;

import org.jetbrains.annotations.Nullable;

/**
 * Where everything is on the table's screen, which takes all of the window: the engine in the middle, what to do on the
 * right, all steps on the left if there is room, the player's things and the drawers at the bottom. Without anything of
 * the game's, so that a test can check that nothing overlaps.
 */
public record Layout(int width, int height) {
    public static final int SLOT = 18, HOOKS = 5, DRAWERS = 21, OWN = 36;
    private static final int PAD = 5, ROW = 4 * SLOT + 4, DOCK = ROW + 2 * PAD;
    private static final int COLUMNS = 7;

    private boolean isWide() {
        return width >= 560;
    }

    private int margin() {
        return width >= 480 && height >= 300 ? 6 : 4;
    }

    /** The bar at the top. */
    public Box top() {
        return new Box(0, 0, width, height >= 300 ? 26 : 20);
    }

    private int dockY() {
        return height - margin() - DOCK;
    }

    /** The player's things. */
    public Box own() {
        return new Box(margin(), dockY(), 9 * SLOT + 2 * PAD, DOCK);
    }

    /** The hooks for the tools, and the drawers. */
    public Box store() {
        float w = COLUMNS * SLOT + 2 * PAD;
        return new Box(width - margin() - w, dockY(), w, DOCK);
    }

    /** The outside of a slot: the hooks first, then the drawers, then the player's things. */
    public Box slot(int index) {
        Box store = store(), own = own();
        if (index < HOOKS) {
            return new Box(store.x() + PAD + index * SLOT, store.y() + PAD, SLOT, SLOT);
        }
        int i = index - HOOKS;
        if (i < DRAWERS) {
            return new Box(store.x() + PAD + i % COLUMNS * SLOT, store.y() + PAD + SLOT + 4 + i / COLUMNS * SLOT, SLOT, SLOT);
        }
        i -= DRAWERS;
        return new Box(own.x() + PAD + i % 9 * SLOT, own.y() + PAD + i / 9 * SLOT + (i >= 27 ? 4 : 0), SLOT, SLOT);
    }

    /** What to do, or what the chosen engine is. */
    public Box card() {
        int w = isWide() ? 164 : width >= 400 ? 142 : 126, y = (int) top().h() + margin();
        return new Box(width - margin() - w, y, w, dockY() - margin() - y);
    }

    /** All steps; null if the window is too narrow. */
    @Nullable
    public Box steps() {
        Box card = card();
        return isWide() ? new Box(margin(), card.y(), 136, card.h()) : null;
    }

    /** Whether there is only room for one row of buttons. */
    public boolean isLow() {
        return card().h() < 170;
    }

    /** Whether the hint has a place of its own, instead of lying across the engine. */
    public boolean hasHintBelow() {
        return store().x() - own().right() - 2 * margin() >= 176;
    }

    /** How to move the hand: between the player's things and the drawers, or as a strip above them. */
    public Box hint() {
        if (hasHintBelow()) {
            float x = own().right() + margin();
            return new Box(x, dockY(), store().x() - margin() - x, DOCK);
        }
        Box card = card();
        return new Box(margin(), dockY() - margin() - 26, card.x() - 2 * margin(), 26);
    }

    /** What is free for the engine. */
    public Box view() {
        Box steps = steps(), card = card();
        float x = steps == null ? 0 : steps.right(), y = top().h();
        return new Box(x, y, card.x() - x, (hasHintBelow() ? dockY() : hint().y()) - y);
    }

    /** Buttons at the bottom of the card, counted from below; side -1 is the left half, 1 the right one, 0 all of it. */
    public Box button(int row, int side) {
        Box card = card();
        float room = card.w() - 12, half = (room - 4) / 2;
        return new Box(card.x() + 6 + (side > 0 ? half + 4 : 0), card.bottom() - 6 - 16 - row * 19, side == 0 ? room : half, 16);
    }

    // ------------------------------------------------------------------ choosing an engine

    /** The kinds of engines, in a row above them. */
    public Box tab(int i, int count) {
        float x = margin(), w = card().x() - margin() - x, each = Math.min(96, (w - (count - 1) * 3) / count);
        return new Box(x + i * (each + 3), top().h() + margin(), each, 16);
    }

    /** Where the engines to choose from are. */
    public Box grid() {
        float y = top().h() + margin() + 16 + 5;
        return new Box(margin(), y, card().x() - 2 * margin(), dockY() - margin() - y);
    }

    private boolean hasNames() {
        return grid().h() >= 2 * 58 && grid().w() >= 5 * 57;
    }

    public int columns() {
        return Math.max(1, (int) ((grid().w() + 4) / (hasNames() ? 57 : 38)));
    }

    public int rows() {
        return Math.max(1, (int) ((grid().h() + 4) / (hasNames() ? 60 : 38)));
    }

    /** One of the engines that are shown. The picture is square; if it is higher than wide, a name goes below. */
    public Box cell(int i) {
        Box grid = grid();
        float w = (grid.w() + 4) / columns() - 4, h = Math.min(hasNames() ? 66 : 40, (grid.h() + 4) / rows() - 4);
        return new Box(grid.x() + i % columns() * (w + 4), grid.y() + i / columns() * (h + 4), w, h);
    }

    // ------------------------------------------------------------------ plates

    /**
     * Where flat plates stand in for places that the model has nothing for: upgrades, and engines of other mods.
     *
     * @param count how many plates there are
     */
    public Box plate(int i, int count) {
        Box v = view();
        int size = 52, space = 8;
        int columns = Math.max(1, Math.min(count, (int) (v.w() - space) / (size + space))), rows = (count + columns - 1) / columns;
        while (rows * (size + space) + space > v.h() && size > 14) {
            size -= 2;
            columns = Math.max(1, Math.min(count, (int) (v.w() - space) / (size + space)));
            rows = (count + columns - 1) / columns;
        }
        int inRow = Math.min(columns, count - i / columns * columns);
        return new Box(v.x() + (v.w() - inRow * (size + space) + space) / 2 + i % columns * (size + space),
            v.bottom() - (rows - i / columns) * (size + space), size, size);
    }

    /** The middle of a hole of a plate: they go round its edge, from the top left corner. */
    public static float[] hole(Box plate, int hole, int holes) {
        float in = Math.max(4, plate.w() / 7), side = plate.w() - 2 * in, along = 4 * side * hole / holes;
        int edge = (int) (along / side);
        float rest = along - edge * side, x = plate.x() + in, y = plate.y() + in;
        return switch (edge) {
            case 0 -> new float[]{x + rest, y};
            case 1 -> new float[]{x + side, y + rest};
            case 2 -> new float[]{x + side - rest, y + side};
            default -> new float[]{x, y + side - rest};
        };
    }
}
