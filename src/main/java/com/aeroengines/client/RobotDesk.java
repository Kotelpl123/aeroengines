package com.aeroengines.client;

import com.aeroengines.assembly.AssemblyMenu;
import com.aeroengines.assembly.AssemblyTableBlockEntity;
import com.aeroengines.assembly.TableAction;
import com.aeroengines.client.ui.Layout;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * DEV ONLY (left out of the jar): the table's screen without a screen, so that the game tests can put engines together
 * with a mouse on a server. It has the real slots, hands and camera, and the shapes of the engines straight from their
 * model files; only what is drawn is missing.
 */
public final class RobotDesk implements RobotHand.Desk, Hands.Screen {
    private final AssemblyMenu menu;
    private final Player player;
    private final Consumer<TableAction> sender;
    private final Layout layout;
    private final Bench bench = new Bench();
    private final Hands hands = new Hands(this, bench);
    private int source = -1;
    /** What has been sent and not come to the table yet, and after how many movements of the mouse it will. */
    private final Deque<TableAction> sent = new ArrayDeque<>();
    private int until, count;
    /** Whether the hand presses twice where once would do. */
    public boolean nervous;
    /** What the player has been told off for. */
    public final List<String> warnings = new ArrayList<>();
    public final RobotHand robot;

    public RobotDesk(AssemblyMenu menu, Player player, String engine, Layout layout, Consumer<TableAction> sender) {
        this.menu = menu;
        this.player = player;
        this.layout = layout;
        this.sender = sender;
        EngineParts.know(engine, parts(engine));
        bench.update(menu.table, layout);
        bench.whole(true);
        frame();
        robot = new RobotHand(this, false);
    }

    /** What the screen does before it draws a picture. */
    public void frame() {
        until -= 3;
        arrive(false);
        hands.follow(menu.table, layout);
        hands.tick(0.05f);
        bench.camera.glide(0.05f);
        for (int i = 0; i < 3; i++) {
            bench.lookBehind();
        }
        hands.attend();
    }

    public String trace() {
        return String.join("; ", robot.trace);
    }

    /** Works for as long as it can. Null if it has done everything, or else why not. */
    @Nullable
    public String work(boolean apart, int most) {
        for (int i = 0; i < most; i++) {
            if (!robot.work(8, apart)) {
                return robot.trouble;
            }
            frame();
        }
        return "too slow";
    }

    // ------------------------------------------------------------------ the models

    private static EngineParts parts(String id) {
        try {
            JsonObject lists = JsonParser.parseReader(open("engine_parts/" + id + ".json")).getAsJsonObject();
            Map<String, EngineMesh> meshes = new HashMap<>();
            for (String name : lists.keySet()) {
                if (!name.equals("fasteners")) {
                    meshes.put(name, mesh("models/obj/" + id + (name.equals("body") ? "" : "_" + name) + ".obj"));
                }
            }
            return EngineParts.load(id, lists, meshes::get);
        } catch (IOException e) {
            throw new IllegalStateException(id, e);
        }
    }

    private static BufferedReader open(String file) throws IOException {
        InputStream in = RobotDesk.class.getResourceAsStream("/assets/aeroengines/" + file);
        if (in == null) {
            throw new IOException("no " + file);
        }
        return new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
    }

    private static EngineMesh mesh(String file) throws IOException {
        List<float[]> points = new ArrayList<>(), faces = new ArrayList<>();
        try (BufferedReader reader = open(file)) {
            for (String line; (line = reader.readLine()) != null; ) {
                String[] words = line.split(" ");
                if (words[0].equals("v")) {
                    points.add(new float[]{Float.parseFloat(words[1]), Float.parseFloat(words[2]), Float.parseFloat(words[3])});
                } else if (words[0].equals("f")) {
                    float[] face = new float[4 * 8];
                    for (int i = 0; i < 4; i++) {
                        String corner = words[Math.min(i + 1, words.length - 1)];
                        System.arraycopy(points.get(Integer.parseInt(corner.split("/")[0]) - 1), 0, face, i * 8, 3);
                    }
                    faces.add(face);
                }
            }
        }
        float[] corners = new float[faces.size() * 32];
        for (int i = 0; i < faces.size(); i++) {
            System.arraycopy(faces.get(i), 0, corners, i * 32, 32);
        }
        return new EngineMesh(corners, new int[faces.size() * 4]);
    }

    // ------------------------------------------------------------------ the screen's side

    @Override
    public ItemStack held() {
        return menu.getCarried();
    }

    @Override
    public void send(TableAction action) {
        if (sent.isEmpty()) {
            until = 1 + count++ * 23 % 60;
        }
        sent.add(action);
    }

    /** It takes a while until the table hears of something, and it does so between any two movements. */
    private void arrive(boolean now) {
        if (now || --until <= 0) {
            while (!sent.isEmpty()) {
                sender.accept(sent.poll());
            }
        }
    }

    @Override
    public void play(SoundEvent sound, float pitch, float volume) {
    }

    @Override
    public void warn(String key, Object... with) {
        warnings.add(key);
    }

    @Override
    public AssemblyTableBlockEntity table() {
        return menu.table;
    }

    @Override
    public Bench bench() {
        return bench;
    }

    @Override
    public Hands hands() {
        return hands;
    }

    @Override
    public Layout layout() {
        return layout;
    }

    @Override
    public List<Slot> slots() {
        return menu.slots;
    }

    @Override
    public void move(float x, float y) {
        arrive(false);
        hands.move(x, y);
    }

    @Nullable
    private Slot slotAt(float x, float y) {
        return menu.slots.stream().filter(s -> layout.slot(s.index).has(x, y)).findFirst().orElse(null);
    }

    private void click(Slot slot) {
        arrive(true); // one after the other
        menu.clicked(slot.index, 0, ClickType.PICKUP, player);
    }

    /** The same as in {@link AssemblyScreen}, with only as much of the game's own slots as is needed. */
    @Override
    public void button(float x, float y, int button, boolean down) {
        arrive(false);
        hands.move(x, y);
        Slot slot = slotAt(x, y);
        if (down) {
            if (slot == null) {
                if (layout.view().has(x, y)) {
                    hands.press(button, false);
                }
                return;
            }
            boolean empty = held().isEmpty();
            click(slot);
            if (empty && !held().isEmpty()) {
                source = slot.index;
                hands.carry();
            }
            return;
        }
        boolean wasBusy = hands.isBusy();
        float[] bolt = nervous && button == 0 && hands.act == Hands.Act.TOOL ? bench.hole(hands.place, hands.hole) : null;
        hands.release(button);
        if (bolt != null) { // takes hold of the bolt once more, and hears only then that all is done here
            hands.move(bolt[0], bolt[1]);
            hands.press(button, false);
            arrive(true);
            hands.move(bolt[0] + 1, bolt[1]);
            hands.release(button);
        }
        if (button == 0 && source >= 0) {
            if (!held().isEmpty() && slot == null && !((hands.used || wasBusy) && hands.isUseful())) {
                click(menu.slots.get(source));
            }
            source = -1;
        }
        hands.used = false;
    }

    @Override
    public void show() {
        hands.show();
    }
}
