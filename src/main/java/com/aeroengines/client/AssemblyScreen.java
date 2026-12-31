package com.aeroengines.client;

import com.aeroengines.AeroEngines;
import com.aeroengines.EngineBuild;
import com.aeroengines.ModRegistry;
import com.aeroengines.assembly.AssemblyMenu;
import com.aeroengines.assembly.AssemblyTableBlockEntity;
import com.aeroengines.assembly.AssemblyTableBlockEntity.Need;
import com.aeroengines.assembly.EngineAssembly;
import com.aeroengines.assembly.Fastener;
import com.aeroengines.assembly.TableAction;
import com.aeroengines.assembly.TableAction.Kind;
import com.aeroengines.assembly.Tool;
import com.aeroengines.assembly.ToolItem;
import com.aeroengines.client.Hands.Act;
import com.aeroengines.client.ui.Board;
import com.aeroengines.client.ui.Board.Gesture;
import com.aeroengines.client.ui.Board.Look;
import com.aeroengines.client.ui.Board.Row;
import com.aeroengines.client.ui.Board.State;
import com.aeroengines.client.ui.Box;
import com.aeroengines.client.ui.Layout;
import com.aeroengines.client.ui.Paint;
import com.aeroengines.gearbox.GearboxBlock;
import com.aeroengines.gearbox.GearboxItem;
import com.aeroengines.item.EngineItem;
import com.aeroengines.mount.EngineCrane;
import com.aeroengines.mount.Lifting;
import com.aeroengines.item.PartItem;
import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.GearboxSpec;
import com.aeroengines.sim.EngineSpec.Family;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * The assembly table's screen, over all of the window: the engine in the middle, where {@link Hands} work on it, what to do
 * on the right, the player's things and the drawers below. Nothing is done here for the player, only shown.
 */
public final class AssemblyScreen extends AbstractContainerScreen<AssemblyMenu> implements Hands.Screen {
    static final String KEY = "screen.aeroengines.";
    /** The engine that was looked at last, for the next time a table is opened. */
    @Nullable
    private static ResourceLocation remembered;

    /** Kinds of engines, for the tabs above them. Tests are for an {@link EngineSpec}, or a {@link GearboxSpec}. */
    enum Group {
        ALL(spec -> true),
        PISTON(engine(spec -> spec.family == Family.PISTON)),
        JET(engine(spec -> spec.family == Family.JET || spec.family == Family.PULSEJET || spec.family == Family.RAMJET)),
        SHAFT(engine(spec -> spec.family == Family.TURBOSHAFT || spec.family == Family.ELECTRIC)),
        ROCKET(engine(spec -> spec.family == Family.ROCKET || spec.family == Family.SOLID || spec.family == Family.ION)),
        GEARBOX(made -> made instanceof GearboxSpec);

        private final Predicate<Object> has;

        Group(Predicate<Object> has) {
            this.has = has;
        }

        private static Predicate<Object> engine(Predicate<EngineSpec> is) {
            return made -> made instanceof EngineSpec spec && is.test(spec);
        }
    }

    /** What a part of the engine needs, and how much of it. */
    private record Wanted(Ingredient ingredient, int count) {
    }

    private record Button(Box box, Component text, Look look, boolean active, Runnable press) {
    }

    /** How to move the hand now. */
    private record Hint(Gesture gesture, Component title, Component text, boolean warning) {
    }

    private Layout layout = new Layout(320, 240);
    /** Pixels of the monitor to one of the layout, and pixels of the layout to one of the game's screen. */
    private float scale = 1, per = 1;
    private final Bench bench = new Bench();
    private final Hands hands = new Hands(this, bench);

    private final List<RecipeHolder<EngineAssembly>> engines = new ArrayList<>();
    @Nullable
    private RecipeHolder<EngineAssembly> chosen;
    private Group group = Group.ALL;
    private int engineRow, listRow;
    private boolean listing;
    private List<Button> buttons = List.of();

    /** The slot that what is held was taken from while the button is still down; negative if none. */
    private int source = -1;
    private boolean sourceLeft;
    /** The press of this button went to the slots. */
    private int slotButton = -1;
    /** The slot that was clicked last, and whether the pointer has been elsewhere since. */
    @Nullable
    private Slot clicked;
    private boolean wandered;

    private boolean cameraSet, seen;
    @Nullable
    private ResourceLocation lastEngine;
    private int lastStep = -1;
    /** Something went wrong: what, and until when to say so [ms]. */
    @Nullable
    private Component warning;
    private long warnUntil, lastFrame;

    public AssemblyScreen(AssemblyMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    // ------------------------------------------------------------------ set-up

    @Override
    protected void init() {
        Window window = minecraft.getWindow();
        int game = (int) window.getGuiScale();
        // the screen holds more than others do, so that it may be drawn a step smaller
        scale = game >= 3 && window.getHeight() / game < 330 ? game - 1 : game;
        per = game / scale;
        layout = new Layout((int) (window.getWidth() / scale), (int) (window.getHeight() / scale));
        imageWidth = layout.width();
        imageHeight = layout.height();
        super.init();
        leftPos = topPos = 0;
        for (int i = 0; i < menu.slots.size(); i++) {
            Box box = layout.slot(i);
            menu.place(i, (int) box.x() + 1, (int) box.y() + 1);
        }
        cameraSet = false;
        engines.clear();
        engines.addAll(minecraft.level.getRecipeManager().getAllRecipesFor(ModRegistry.ENGINE_ASSEMBLY.get()));
        engines.sort(Comparator.comparingInt((RecipeHolder<EngineAssembly> r) -> order(r.value())).thenComparing(r -> r.id().toString()));
        if (chosen == null) {
            chosen = engines.stream().filter(r -> r.id().equals(remembered)).findFirst().orElse(engines.isEmpty() ? null : engines.getFirst());
        }
    }

    /** What is made: an {@link EngineSpec}, a {@link GearboxSpec}, or null for something of another mod. */
    @Nullable
    private static Object made(EngineAssembly assembly) {
        return assembly.result().getItem() instanceof EngineItem item ? item.spec() : assembly.result().getItem() instanceof GearboxItem box ? box.spec() : null;
    }

    private static String id(Object made) {
        return made instanceof EngineSpec spec ? spec.id : ((GearboxSpec) made).id;
    }

    private static String model(@Nullable Object made) {
        return made instanceof EngineSpec spec ? spec.model : made instanceof GearboxSpec box ? box.model : "";
    }

    private static int order(EngineAssembly assembly) {
        Object made = made(assembly);
        return made instanceof EngineSpec spec ? EngineSpec.ALL.indexOf(spec) : made instanceof GearboxSpec box ? 1000 + GearboxSpec.ALL.indexOf(box) : Integer.MAX_VALUE;
    }

    private List<RecipeHolder<EngineAssembly>> choice() {
        return engines.stream().filter(e -> group == Group.ALL || group.has.test(made(e.value()))).toList();
    }

    private boolean isEngineHeld() {
        ItemStack held = held();
        return !held.isEmpty() && engines.stream().anyMatch(e -> e.value().result().is(held.getItem()));
    }

    // ------------------------------------------------------------------ what the hands need

    /** While the slots are drawn, the pointer is empty for them: what it holds is drawn differently. */
    @Nullable
    private ItemStack hidden;

    @Override
    public ItemStack held() {
        return hidden == null ? menu.getCarried() : hidden;
    }

    @Override
    public void send(TableAction action) {
        PacketDistributor.sendToServer(action);
    }

    @Override
    public void play(SoundEvent sound, float pitch, float volume) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    @Override
    public void warn(String key, Object... with) {
        warning = Component.translatable(KEY + key, with);
        warnUntil = Util.getMillis() + 3000;
        play(SoundEvents.NOTE_BLOCK_BASS.value(), 0.8f, 0.5f);
    }

    // ------------------------------------------------------------------ the mouse

    @Nullable
    private Slot slotAt(float x, float y) {
        for (Slot slot : menu.slots) {
            if (layout.slot(slot.index).has(x, y)) {
                return slot;
            }
        }
        return null;
    }

    private boolean isDock(float x, float y) {
        return layout.own().has(x, y) || layout.store().has(x, y);
    }

    @Override
    protected boolean hasClickedOutside(double x, double y, int left, int top, int button) {
        return false; // there is no outside
    }

    private void moveTo(double x, double y) {
        seen = true;
        hands.move((float) x * per, (float) y * per);
        if (source >= 0 && !layout.slot(source).has(hands.x, hands.y)) {
            sourceLeft = true;
        }
        wandered |= clicked != null && !layout.slot(clicked.index).has(hands.x, hands.y);
    }

    @Override
    public void mouseMoved(double x, double y) {
        if (robot && !scripted) {
            return;
        }
        moveTo(x, y);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (robot && !scripted) {
            return true;
        }
        moveTo(x, y);
        float px = hands.x, py = hands.y;
        AssemblyTableBlockEntity table = menu.table;
        if (table == null) {
            return false;
        }
        for (Button b : buttons) {
            if (b.box.has(px, py)) {
                if (b.active && button == 0) {
                    play(SoundEvents.UI_BUTTON_CLICK.value(), 1, 0.25f);
                    b.press.run();
                }
                return true;
            }
        }
        if (isDock(px, py)) {
            if (hands.isBusy() || slotButton >= 0) {
                return true;
            }
            boolean empty = held().isEmpty();
            Slot slot = slotAt(px, py);
            if (button == 0 && !empty && slot != null && slot == clicked && wandered) {
                // back where it came from: however quick that was, it is no double click
                slotClicked(slot, slot.index, 0, ClickType.PICKUP);
                clicked = null;
                return true;
            }
            clicked = slot;
            wandered = false;
            slotButton = button;
            super.mouseClicked(px, py, button);
            if (button == 0 && empty && slot != null && !held().isEmpty()) {
                source = slot.index;
                sourceLeft = false;
                hands.carry();
            }
            return true;
        }
        if (table.engine() == null) {
            int at = engineAt(px, py);
            if (button == 0 && isEngineHeld() && layout.grid().has(px, py)) {
                send(new TableAction(Kind.LOAD));
            } else if (button == 0 && at >= 0) {
                chosen = choice().get(at);
                remembered = chosen.id();
                listRow = 0;
                play(SoundEvents.UI_BUTTON_CLICK.value(), 1.2f, 0.2f);
            }
            return true;
        }
        if (layout.view().has(px, py)) {
            hands.press(button, hasShiftDown());
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (robot && !scripted) {
            return true;
        }
        moveTo(x, y);
        if (slotButton >= 0 && source < 0) {
            super.mouseDragged(hands.x, hands.y, button, dx * per, dy * per); // spreads a stack over the slots
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (robot && !scripted) {
            return true;
        }
        moveTo(x, y);
        boolean wasBusy = hands.isBusy(), wasEmpty = held().isEmpty();
        hands.release(button); // first, as the table must hear of it while the tool is still in the hand
        if (button == slotButton) {
            slotButton = -1;
            super.mouseReleased(hands.x, hands.y, button);
        }
        if (button == 0 && source >= 0) {
            letGo(wasBusy);
            source = -1;
        } else if (button == 0 && !wasBusy && !wasEmpty && isDock(hands.x, hands.y) && hands.used) {
            // what was pulled out of the engine is let go over a slot
            Slot slot = slotAt(hands.x, hands.y);
            if (slot != null) {
                slotClicked(slot, slot.index, 0, ClickType.PICKUP);
            }
        }
        hands.used = false;
        return true;
    }

    /** What was dragged out of a slot is let go of. */
    private void letGo(boolean wasBusy) {
        if (held().isEmpty()) {
            return;
        }
        Slot over = slotAt(hands.x, hands.y);
        if (!wasBusy && over != null) {
            if (over.index != source || sourceLeft) {
                slotClicked(over, over.index, 0, ClickType.PICKUP);
            }
            return; // a click on a slot: it stays in the hand
        }
        if (menu.table != null && menu.table.engine() == null && isEngineHeld() && layout.grid().has(hands.x, hands.y)) {
            send(new TableAction(Kind.LOAD));
            return;
        }
        if (menu.table != null && menu.table.engine() != null && (hands.used || wasBusy) && hands.isUseful()) {
            return; // there is more to do with it
        }
        Slot from = menu.slots.get(source);
        ItemStack there = from.getItem();
        if (there.isEmpty() || ItemStack.isSameItemSameComponents(there, held()) && there.getCount() + held().getCount() <= there.getMaxStackSize()) {
            slotClicked(from, from.index, 0, ClickType.PICKUP);
        }
    }

    @Override
    public boolean mouseScrolled(double x, double y, double byX, double byY) {
        AssemblyTableBlockEntity table = menu.table;
        float px = (float) x * per, py = (float) y * per;
        int by = -(int) Math.signum(byY);
        if (table == null) {
            return false;
        }
        if (layout.card().has(px, py)) {
            listRow = Math.max(0, listRow + by);
        } else if (table.engine() == null) {
            engineRow = Math.max(0, engineRow + by);
        } else if (layout.view().has(px, py)) {
            bench.camera.zoom(byY, px - layout.view().midX(), py - layout.view().midY());
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        AssemblyTableBlockEntity table = menu.table;
        if (table != null && table.engine() != null) {
            if (key == GLFW.GLFW_KEY_F) {
                hands.show();
                return true;
            }
            if (key == GLFW.GLFW_KEY_HOME) {
                bench.whole(false);
                return true;
            }
        }
        return super.keyPressed(key, scan, modifiers);
    }

    /** Nothing goes to the other hand from here: that is the key F as well, and it would be gone from the screen. */
    @Override
    protected void slotClicked(@Nullable Slot slot, int index, int button, ClickType type) {
        if (type != ClickType.SWAP || button != Inventory.SLOT_OFFHAND) {
            super.slotClicked(slot, index, button, type);
        }
    }

    // ------------------------------------------------------------------ every picture

    /** Keeps up with what happens on the table. */
    private void follow() {
        AssemblyTableBlockEntity table = menu.table;
        ResourceLocation was = lastEngine;
        int before = lastStep;
        hands.follow(table, layout);
        lastEngine = table.engine();
        lastStep = table.step();
        if (table.engine() == null) {
            hands.shown = -1;
        } else if (!cameraSet || !table.engine().equals(was)) {
            bench.whole(true);
            cameraSet = true;
        } else if (table.isFinished() && before != table.step()) {
            bench.whole(false); // to make room for the upgrades
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        AssemblyTableBlockEntity table = menu.table;
        if (table == null) {
            return;
        }
        if (!seen) {
            moveTo(mouseX, mouseY);
        }
        long now = Util.getMillis();
        float seconds = Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        follow();
        hands.tick(seconds);
        if (table.engine() != null) {
            hands.attend();
        }
        bench.camera.glide(seconds);
        bench.lookBehind();
        buttons = buttons(table);

        ItemStack held = menu.getCarried();
        g.pose().pushPose();
        g.pose().last().pose().scale(1 / per, 1 / per, 1);
        List<Component> tooltip;
        hidden = held;
        menu.setCarried(ItemStack.EMPTY);
        try {
            super.render(g, (int) hands.x, (int) hands.y, partialTick);
        } finally {
            menu.setCarried(held);
            hidden = null;
        }
        GuiCanvas c = new GuiCanvas(g, font, scale);
        art(c).held();
        tooltip = held.isEmpty() ? tooltip(table) : null;
        g.pose().popPose();
        int x = Math.round(hands.x / per), y = Math.round(hands.y / per);
        if (tooltip != null) {
            g.renderComponentTooltip(font, tooltip, x, y);
        }
        if (!hands.isBusy()) {
            renderTooltip(g, x, y);
        }
    }

    private static float time() {
        return Util.getMillis() % 3_600_000 / 1000f;
    }

    private BenchArt art(GuiCanvas c) {
        return new BenchArt(c, bench, hands, held(), time());
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBg(g, partialTick, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
    }

    @Override
    protected void renderSlotHighlight(GuiGraphics g, Slot slot, int mouseX, int mouseY, float partialTick) {
    }

    /** The contents of a slot, with the count in the letters of this screen. */
    @Override
    protected void renderSlotContents(GuiGraphics g, ItemStack stack, Slot slot, @Nullable String count) {
        if (stack.isEmpty()) {
            if (slot instanceof AssemblyMenu.ToolSlot hook) {
                g.renderFakeItem(ModRegistry.TOOLS.get(hook.tool()).toStack(), slot.x, slot.y);
                g.fill(RenderType.guiGhostRecipeOverlay(), slot.x, slot.y, slot.x + 16, slot.y + 16, 0xC814171A);
            }
            return;
        }
        g.renderItem(stack, slot.x, slot.y);
        g.renderItemDecorations(font, stack, slot.x, slot.y, "");
        if (stack.getCount() > 1) {
            GuiCanvas c = new GuiCanvas(g, font, scale);
            String text = String.valueOf(stack.getCount());
            Paint.toRight(c, text, slot.x + 16.6f, slot.y + 16.1f, 7, true, 0xF0000000);
            Paint.toRight(c, text, slot.x + 16, slot.y + 15.5f, 7, true, Paint.TEXT);
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        AssemblyTableBlockEntity table = menu.table;
        GuiCanvas c = new GuiCanvas(g, font, scale);
        g.fill(0, 0, layout.width() + 2, layout.height() + 2, 0xFF15171A);
        Board.backdrop(c, layout);
        g.flush();
        if (table.engine() == null) {
            engines(c);
        } else {
            clip(layout.view());
            BenchArt art = art(c);
            art.engine(hands.shown);
            if (bench.now != null) {
                if (bench.isFlat()) {
                    art.plates();
                }
                art.signs(hands.shown);
            }
            g.flush();
            RenderSystem.disableScissor();
        }
        top(c, table);
        dock(c, table);
        card(c, table);
        if (layout.steps() != null && table.assembly() != null) {
            List<String> names = new ArrayList<>(table.assembly().steps().stream().map(s -> s.name().getString()).toList());
            Board.steps(c, layout.steps(), text("steps").getString(), names, table.step(), time());
        }
        Hint hint = hint(table);
        Board.hint(c, layout.hint(), hint.gesture, hint.title.getString(), hint.text.getString(), hint.warning, time());
        g.flush();
    }

    /** Nothing is drawn outside this box from now on. */
    private void clip(Box box) {
        int x = Math.round(box.x() * scale), y = Math.round(box.y() * scale), w = Math.round(box.w() * scale), h = Math.round(box.h() * scale);
        RenderSystem.enableScissor(x, minecraft.getWindow().getHeight() - y - h, w, h);
    }

    private static Component text(String key, Object... with) {
        return Component.translatable(KEY + key, with);
    }

    private void top(GuiCanvas c, AssemblyTableBlockEntity table) {
        EngineAssembly assembly = table.assembly();
        if (assembly == null) {
            Board.top(c, layout, title.getString(), "", 0, 0, -1, "");
            return;
        }
        Board.top(c, layout, assembly.result().getHoverName().getString(), model(made(assembly)), table.step() + (table.isFinished() ? 0 : table.stepProgress()),
            assembly.steps().size(), table.quality(), text("quality").getString());
    }

    /** The slots; those that hold what is needed now are marked. */
    private void dock(GuiCanvas c, AssemblyTableBlockEntity table) {
        Paint.panel(c, layout.own());
        Paint.panel(c, layout.store());
        boolean looking = table.isWorkedOn() && held().isEmpty() && !hands.isBusy();
        Slot over = slotAt(hands.x, hands.y);
        for (Slot slot : menu.slots) {
            boolean wanted = looking && !slot.getItem().isEmpty() && table.need(hands.shown) != Need.NOTHING && table.wants(hands.shown, slot.getItem());
            Board.slot(c, layout.slot(slot.index), wanted, slot == over);
        }
    }

    // ------------------------------------------------------------------ buttons

    private List<Button> buttons(AssemblyTableBlockEntity table) {
        List<Button> all = new ArrayList<>();
        if (table.engine() == null) {
            Group[] groups = Group.values();
            for (Group one : groups) {
                all.add(new Button(layout.tab(one.ordinal(), groups.length), text("group_" + one.name().toLowerCase(Locale.ROOT)), group == one ? Look.CHOSEN : Look.PLAIN, true, () -> {
                    group = one;
                    engineRow = 0;
                    List<RecipeHolder<EngineAssembly>> here = choice();
                    if (!here.isEmpty() && !here.contains(chosen)) {
                        chosen = here.getFirst(); // the button must not begin what is not in sight
                    }
                }));
            }
            boolean load = isEngineHeld();
            all.add(new Button(layout.button(0, 0), text(load ? "load" : "begin"), Look.MAIN, load || chosen != null, () -> {
                if (load) {
                    send(new TableAction(Kind.LOAD));
                } else if (chosen != null) {
                    send(new TableAction(Kind.BEGIN, -1, -1, 0, chosen.id()));
                    listing = false;
                }
            }));
            return all;
        }
        Box card = layout.card();
        float half = (card.w() - 15) / 2;
        for (int i = 0; i < 2; i++) {
            boolean list = i == 1;
            all.add(new Button(new Box(card.x() + 6 + i * (half + 3), card.y() + 6, half, 14), text(list ? "parts" : "work"), listing == list ? Look.CHOSEN : Look.PLAIN, true, () -> {
                listing = list;
                listRow = 0;
            }));
        }
        boolean untouched = table.isClear(), ready = table.isWorkedOn() && table.firstOpen() < 0;
        Button back = ready ? new Button(layout.button(0, 1), text("proceed"), Look.MAIN, true, () -> send(new TableAction(Kind.PROCEED)))
            : table.step() == 0 ? new Button(layout.button(0, 1), text("other_engine"), Look.PLAIN, untouched, () -> send(new TableAction(Kind.DISMANTLE)))
            : new Button(layout.button(0, 1), text("reopen"), Look.PLAIN, untouched, () -> send(new TableAction(Kind.REOPEN)));
        if (table.isFinished()) {
            // what is too heavy for hands goes onto the hook of a crane, if there is one beside the table
            boolean heavy = Lifting.isTooHeavyFor(menu.player(), table.product()), can = !heavy || EngineCrane.freeNear(menu.player().level(), table.getBlockPos()) != null;
            all.add(new Button(layout.button(0, -1), text(heavy ? "take_crane" : "take"), Look.MAIN, can, () -> send(new TableAction(Kind.TAKE))));
        } else {
            all.add(new Button(layout.button(0, -1), text("show"), Look.PLAIN, table.assembly() != null, hands::show));
        }
        all.add(back);
        return all;
    }

    /** What is left of the card between its tabs and its buttons. */
    private Box inside() {
        Box card = layout.card();
        float y = card.y() + 25;
        return new Box(card.x() + 6, y, card.w() - 12, layout.button(0, 0).y() - 4 - y);
    }

    private void card(GuiCanvas c, AssemblyTableBlockEntity table) {
        Paint.panel(c, layout.card());
        EngineAssembly assembly = table.assembly();
        if (table.engine() == null) {
            if (chosen != null) {
                chosen(c, chosen.value());
            }
        } else if (assembly == null) {
            Paint.text(c, text("unknown", table.engine().toString()).getString(), inside().x(), inside().y(), inside().w(), inside().bottom(), Board.BODY, false, Paint.TEXT);
        } else if (listing) {
            wanted(c, assembly, table, inside());
        } else if (table.isFinished() && table.partAt(hands.shown).isEmpty()) {
            finished(c, table);
        } else {
            work(c, table, assembly);
        }
        for (Button b : buttons) {
            Board.button(c, b.box, b.text.getString(), b.look, b.active, b.active && b.box.has(hands.x, hands.y) && !hands.isBusy());
        }
    }

    /** What has to be done at the place that the hand is at, or at the next one. */
    private void work(GuiCanvas c, AssemblyTableBlockEntity table, EngineAssembly assembly) {
        EngineAssembly.Step now = table.current();
        Need need = table.need(hands.shown);
        List<Row> rows = new ArrayList<>();
        int done = table.done(hands.shown);
        for (int i = 0; i < now.before().size(); i++) {
            ItemStack what = EngineAssembly.Step.example(now.before().get(i));
            rows.add(row(what, what.getHoverName(), "", i < done, need == Need.BEFORE && i == done));
        }
        if (now.oil()) {
            rows.add(row(ModRegistry.TOOLS.get(Tool.OIL_CAN).toStack(), text("oil"), "", done > now.before().size(), need == Need.OIL));
        }
        ItemStack part = table.partAt(hands.shown);
        ItemStack example = part.isEmpty() ? now.example() : part;
        rows.add(row(example, example.getHoverName(), now.each() > 1 ? part.getCount() + "/" + now.each() : "", table.isPartIn(hands.shown), need == Need.PART));
        if (now.fastener() != Fastener.NONE) {
            int in = 0, tight = 0;
            for (int i = 0; i < now.fasteners(); i++) {
                float t = hands.torque(hands.shown, i);
                in += t >= Fastener.HAND - 1e-3f ? 1 : 0;
                tight += t >= now.fastener().low ? 1 : 0;
            }
            ItemStack screw = now.fastener().item() == null ? now.example() : new ItemStack(now.fastener().item());
            rows.add(row(screw, now.fastener().item() == null ? text("by_hand") : screw.getHoverName(), in + "/" + now.fasteners(), in == now.fasteners(), need == Need.FASTENER || need == Need.SPIN));
            ItemStack tool = held().getItem() instanceof ToolItem && now.fastener().isTurnedBy(held()) ? held() : ModRegistry.TOOLS.get(now.fastener().tools.getFirst()).toStack();
            rows.add(row(tool, tool.getHoverName(), tight + "/" + now.fasteners(), tight == now.fasteners(), need == Need.TIGHTEN));
        }
        String step = text("step_of", Math.min(table.step() + 1, assembly.steps().size()), assembly.steps().size()).getString();
        String where = now.places() > 1 ? step + " · " + text("place_of", hands.shown + 1, now.places()).getString() : step;
        Board.work(c, inside(), now.name().getString(), table.isFinished() ? "" : where, table.stepProgress(), rows, time());
    }

    private static Row row(ItemStack icon, Component name, String count, boolean done, boolean now) {
        return new Row(icon, name.getString(), count, done ? State.DONE : now ? State.NOW : State.LATER);
    }

    private static boolean isGearbox(AssemblyTableBlockEntity table) {
        return table.product().getItem() instanceof GearboxItem;
    }

    private void finished(GuiCanvas c, AssemblyTableBlockEntity table) {
        Box in = inside();
        boolean gearbox = isGearbox(table);
        float y = Paint.text(c, text(gearbox ? "ready_gearbox" : "ready").getString(), in.x(), in.y(), in.w(), in.bottom(), Board.TITLE, true, Paint.GOOD) + 2;
        EngineBuild build = table.product().get(ModRegistry.BUILD.get());
        EngineSpec spec = table.spec();
        if (build != null && (spec != null || gearbox)) {
            List<Component> lines = new ArrayList<>();
            PartItem.effects(lines, gearbox ? GearboxBlock.tuning(build) : build.tuning(spec));
            for (Component line : lines) {
                boolean good = line.getStyle().getColor() != null && line.getStyle().getColor().getValue() == ChatFormatting.GREEN.getColor();
                y = Paint.text(c, line.getString().strip(), in.x(), y, in.w(), in.bottom(), Board.SMALL, false, good ? Paint.GOOD : Paint.BAD);
            }
        }
        Paint.text(c, text(gearbox ? "gearbox_ready" : "upgrades").getString(), in.x(), y + 3, in.w(), in.bottom(), Board.SMALL, false, Paint.SOFT);
    }

    // ------------------------------------------------------------------ how to move the hand

    private static Hint hint(Gesture gesture, String key, Object... with) {
        return new Hint(gesture, text("do_" + key), text("how_" + key, with), false);
    }

    private Hint hint(AssemblyTableBlockEntity table) {
        if (warning != null && Util.getMillis() < warnUntil) {
            return new Hint(Gesture.LOOK, text("wait"), warning, true);
        }
        EngineAssembly.Step now = table.current();
        if (now == null) {
            return hint(Gesture.CARRY, "choose");
        }
        ItemStack held = held();
        Need need = table.need(hands.shown);
        Tool tool = held.getItem() instanceof ToolItem item ? item.tool : null;
        switch (hands.act) {
            case PUSH -> {
                return push(held, now);
            }
            case ALIGN -> {
                return hint(Gesture.ALIGN, "align");
            }
            case PULL -> {
                return hint(Gesture.PULL, "pull");
            }
            default -> {
            }
        }
        if (hands.laid >= 0) {
            return hint(Gesture.ALIGN, "align");
        }
        if (table.isFinished() && (hands.shown < 0 || table.partAt(hands.shown).isEmpty()) && !table.wants(held)) {
            if (isGearbox(table)) {
                return hint(Gesture.LOOK, "finished_gearbox");
            }
            return hint(Gesture.CARRY, Lifting.isTooHeavyFor(menu.player(), table.product()) ? "finished_heavy" : "finished");
        }
        if (need == Need.NOTHING) {
            return undoing(now, tool);
        }
        if (!bench.isInSight(hands.shown, bench.nextHole(hands.shown, hands::torque)) && !hands.isBusy()) {
            return hint(Gesture.LOOK, "look");
        }
        boolean right = table.wants(hands.shown, held);
        return switch (need) {
            case BEFORE, PART -> right ? push(held, now) : carry(table);
            case OIL -> right ? hint(Gesture.RUB, "oil") : carry(table);
            case FASTENER -> right ? hint(Gesture.SPIN, "screw") : carry(table);
            case SPIN -> tool != null ? hint(Gesture.SPIN, "put_away") : hint(Gesture.SPIN, "spin");
            case TIGHTEN -> !right ? carry(table) : tool == Tool.IMPACT_DRIVER ? hint(Gesture.HOLD, "impact") : hint(Gesture.TIGHTEN, tool == Tool.TORQUE_WRENCH ? "wrench" : "tighten");
            case NOTHING -> hint(Gesture.LOOK, "look");
        };
    }

    private Hint push(ItemStack held, EngineAssembly.Step now) {
        return held.is(ModRegistry.PISTON_RING.get()) ? hint(Gesture.PUSH, "rings") : hint(Gesture.PUSH, "push", held.getHoverName());
    }

    private Hint carry(AssemblyTableBlockEntity table) {
        if (!held().isEmpty()) {
            return hint(Gesture.CARRY, "put_down", held().getHoverName());
        }
        ItemStack what = table.example(hands.shown);
        boolean isThere = menu.slots.stream().anyMatch(s -> table.wants(hands.shown, s.getItem()));
        if (!isThere) {
            return new Hint(Gesture.CARRY, text("do_missing"), text("how_missing", what.getHoverName()), true);
        }
        return hint(Gesture.CARRY, what.getItem() instanceof ToolItem ? "carry_tool" : "carry", what.getHoverName());
    }

    /** All is done at this place: what is left is to take it apart again. */
    private Hint undoing(EngineAssembly.Step now, @Nullable Tool tool) {
        float most = -1;
        for (int i = 0; i < now.fasteners(); i++) {
            most = Math.max(most, hands.torque(hands.shown, i));
        }
        if (most > Fastener.HAND + 1e-3f) {
            return tool != null ? hint(Gesture.LOOSEN, "loosen") : hint(Gesture.LOOSEN, "loosen_tool", ModRegistry.TOOLS.get(now.fastener().tools.getFirst()).toStack().getHoverName());
        }
        return most >= 0 ? hint(Gesture.LOOSEN, "unscrew") : hint(Gesture.PULL, "pull");
    }

    // ------------------------------------------------------------------ choosing an engine, and the list of parts

    /** Which of the engines to choose from the mouse is on; negative if none. */
    private int engineAt(float x, float y) {
        int shownNow = layout.columns() * layout.rows();
        for (int i = 0; i < shownNow; i++) {
            if (layout.cell(i).has(x, y)) {
                int at = i + engineRow * layout.columns();
                return at < choice().size() ? at : -1;
            }
        }
        return -1;
    }

    private void engines(GuiCanvas c) {
        List<RecipeHolder<EngineAssembly>> all = choice();
        int columns = layout.columns(), rows = layout.rows(), lines = Mth.positiveCeilDiv(all.size(), columns);
        engineRow = Mth.clamp(engineRow, 0, Math.max(0, lines - rows));
        int over = engineAt(hands.x, hands.y);
        for (int i = 0; i < columns * rows && i + engineRow * columns < all.size(); i++) {
            int at = i + engineRow * columns;
            EngineAssembly engine = all.get(at).value();
            Board.engine(c, layout.cell(i), picture(engine), shortName(engine), all.get(at) == chosen, at == over);
        }
        if (lines > rows) {
            Box grid = layout.grid();
            float size = grid.h() * rows / lines;
            Paint.rect(c, grid.right() + 1, grid.y() + (grid.h() - size) * engineRow / (lines - rows), 1.5f, size, Paint.FAINT);
        }
    }

    private static Object picture(EngineAssembly assembly) {
        Object made = made(assembly);
        return made == null ? assembly.result() : made instanceof GearboxSpec box ? AeroEngines.id("textures/item/icon/" + box.id + ".png") : made;
    }

    /** All of them are engines or gearboxes, so that need not be said on each. */
    private static String shortName(EngineAssembly engine) {
        Object made = made(engine);
        return (made == null ? engine.result().getHoverName() : text("short_" + id(made))).getString();
    }

    private void chosen(GuiCanvas c, EngineAssembly assembly) {
        Box card = layout.card();
        float size = Mth.clamp((card.h() - 100) * 0.6f, 36, 84), x = card.x() + 6, w = card.w() - 12, to = layout.button(0, 0).y() - 4;
        c.icon(picture(assembly), card.midX() - size / 2, card.y() + 4, size);
        float y = Paint.text(c, assembly.result().getHoverName().getString(), x, card.y() + 6 + size, w, to, Board.TITLE, true, Paint.TEXT) + 1;
        String model = model(made(assembly));
        if (!model.isEmpty()) {
            y = Paint.text(c, Paint.cut(c, model, Board.SMALL, false, w), x, y, w, to, Board.SMALL, false, Paint.SOFT);
        }
        y = Paint.text(c, text("size", assembly.steps().size(), assembly.fasteners()).getString(), x, y, w, to, Board.SMALL, false, Paint.SOFT) + 3;
        wanted(c, assembly, null, new Box(x, y, w, to - y));
    }

    private static final float CELL = 19;

    /** Everything that is wanted and where it is drawn, from the row that has been scrolled to. */
    private Map<Wanted, Box> cells(EngineAssembly assembly, @Nullable AssemblyTableBlockEntity table, Box in) {
        List<Wanted> all = wanted(assembly, table);
        int columns = Math.max(1, (int) ((in.w() + 1) / CELL)), rows = Math.max(1, (int) ((in.h() + 1) / CELL)), lines = Mth.positiveCeilDiv(all.size(), columns);
        listRow = Mth.clamp(listRow, 0, Math.max(0, lines - rows));
        Map<Wanted, Box> cells = new LinkedHashMap<>();
        for (int i = listRow * columns; i < Math.min(all.size(), (listRow + rows) * columns); i++) {
            cells.put(all.get(i), new Box(in.x() + i % columns * CELL, in.y() + (i / columns - listRow) * CELL, CELL - 1, CELL - 1));
        }
        return cells;
    }

    @Nullable
    private Wanted wantedUnder;

    private void wanted(GuiCanvas c, EngineAssembly assembly, @Nullable AssemblyTableBlockEntity table, Box in) {
        wantedUnder = null;
        for (var cell : cells(assembly, table, in).entrySet()) {
            Wanted one = cell.getKey();
            boolean over = cell.getValue().has(hands.x, hands.y);
            if (over) {
                wantedUnder = one;
            }
            Board.needed(c, cell.getValue(), EngineAssembly.Step.example(one.ingredient), one.count, have(one.ingredient) >= one.count || minecraft.player.hasInfiniteMaterials(), over);
        }
    }

    /** Everything for a new engine, or what is still missing from the one on the table. */
    private static List<Wanted> wanted(EngineAssembly assembly, @Nullable AssemblyTableBlockEntity table) {
        Map<Item, Wanted> all = new LinkedHashMap<>();
        for (int i = table == null ? 0 : table.step(); i < assembly.steps().size(); i++) {
            EngineAssembly.Step step = assembly.steps().get(i);
            boolean now = table != null && i == table.step();
            for (int place = 0; place < step.places(); place++) {
                for (int k = now ? table.done(place) : 0; k < step.before().size(); k++) {
                    want(all, step.before().get(k), 1);
                }
                want(all, step.ingredient(), step.each() - (now ? table.partAt(place).getCount() : 0));
                if (step.fastener().item() != null) {
                    int there = 0;
                    for (int k = 0; now && k < step.fasteners(); k++) {
                        there += table.torque(place, k) >= 0 ? 1 : 0;
                    }
                    want(all, Ingredient.of(step.fastener().item()), step.fasteners() - there);
                }
            }
            if (step.oil()) {
                all.putIfAbsent(ModRegistry.TOOLS.get(Tool.OIL_CAN).get(), new Wanted(Ingredient.of(ModRegistry.TOOLS.get(Tool.OIL_CAN)), 1));
            }
            if (step.fastener() != Fastener.NONE) {
                Item tool = ModRegistry.TOOLS.get(step.fastener().tools.getFirst()).get();
                all.putIfAbsent(tool, new Wanted(Ingredient.of(tool), 1));
            }
        }
        return new ArrayList<>(all.values());
    }

    private static void want(Map<Item, Wanted> all, Ingredient ingredient, int count) {
        if (count > 0) {
            all.merge(EngineAssembly.Step.example(ingredient).getItem(), new Wanted(ingredient, count), (a, b) -> new Wanted(a.ingredient, a.count + b.count));
        }
    }

    private int have(Ingredient ingredient) {
        int have = ingredient.test(held()) ? held().getCount() : 0;
        for (Slot slot : menu.slots) {
            have += ingredient.test(slot.getItem()) ? slot.getItem().getCount() : 0;
        }
        return have;
    }

    @Nullable
    private List<Component> tooltip(AssemblyTableBlockEntity table) {
        boolean list = table.engine() == null || listing && table.assembly() != null;
        if (list && wantedUnder != null && layout.card().has(hands.x, hands.y)) {
            int have = have(wantedUnder.ingredient);
            List<Component> lines = new ArrayList<>(getTooltipFromItem(minecraft, EngineAssembly.Step.example(wantedUnder.ingredient)));
            lines.add(text("have", have, wantedUnder.count).copy().withStyle(have >= wantedUnder.count ? ChatFormatting.GREEN : ChatFormatting.RED));
            return lines;
        }
        if (table.engine() == null) {
            int at = engineAt(hands.x, hands.y);
            return at < 0 || layout.cell(0).h() >= 48 ? null : List.of(choice().get(at).value().result().getHoverName());
        }
        Box top = layout.top();
        if (table.quality() >= 0 && top.has(hands.x, hands.y) && hands.x > top.right() - 90) {
            return List.of(text("quality"), text("quality_why").copy().withStyle(ChatFormatting.GRAY));
        }
        return null;
    }

    // ------------------------------------------------------------------ for the showcase

    /** Whether something else than the player's own mouse works here, and whether it is doing so right now. */
    boolean robot;
    private boolean scripted;

    void scripted(Runnable what) {
        scripted = true;
        what.run();
        scripted = false;
    }

    Bench bench() {
        return bench;
    }

    Hands hands() {
        return hands;
    }

    Layout layout() {
        return layout;
    }

    /** Pixels of this screen to one of the game's, as the mouse is given in the latter. */
    float scaleOfMouse() {
        return per;
    }
}
