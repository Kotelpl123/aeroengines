import com.aeroengines.client.ui.*;
import com.aeroengines.client.ui.Board.*;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import java.util.*;
import java.util.List;

/**
 * Draws the assembly table's screen without the game, with the same code that draws it there, to see what it looks like in
 * windows of different sizes: java -cp build/tools ScreenPreview <resources> <folder for the pictures>
 */
public class ScreenPreview {
    /** A picture as a canvas. */
    static final class Picture implements Canvas {
        final BufferedImage image;
        final int k;
        private final Path textures;
        private final Font regular, bold;
        private final Graphics2D g;

        Picture(int width, int height, int k, Path assets) throws Exception {
            this.k = k;
            image = new BufferedImage(width * k, height * k, BufferedImage.TYPE_INT_RGB);
            textures = assets.resolve("textures/item");
            regular = Font.createFont(Font.TRUETYPE_FONT, assets.resolve("font/jetbrains_mono.ttf").toFile());
            bold = Font.createFont(Font.TRUETYPE_FONT, assets.resolve("font/jetbrains_mono_bold.ttf").toFile());
            g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        }

        @Override
        public float pixel() {
            return 1f / k;
        }

        private void put(int x, int y, float a, float r, float gr, float b) {
            int old = image.getRGB(x, y);
            a /= 255;
            image.setRGB(x, y, (int) (r * a + (old >> 16 & 255) * (1 - a)) << 16 | (int) (gr * a + (old >> 8 & 255) * (1 - a)) << 8 | (int) (b * a + (old & 255) * (1 - a)));
        }

        @Override
        public void quad(float ax, float ay, int a, float bx, float by, int b, float cx, float cy, int c, float dx, float dy, int d) {
            triangle(ax * k, ay * k, a, bx * k, by * k, b, cx * k, cy * k, c);
            triangle(ax * k, ay * k, a, cx * k, cy * k, c, dx * k, dy * k, d);
        }

        private void triangle(float ax, float ay, int a, float bx, float by, int b, float cx, float cy, int c) {
            float area = (bx - ax) * (cy - ay) - (cx - ax) * (by - ay);
            if (area == 0) {
                return;
            }
            if (area < 0) {
                float t = bx; bx = cx; cx = t;
                t = by; by = cy; cy = t;
                int s = b; b = c; c = s;
                area = -area;
            }
            int x0 = (int) Math.max(0, Math.floor(Math.min(ax, Math.min(bx, cx)))), x1 = (int) Math.min(image.getWidth() - 1, Math.max(ax, Math.max(bx, cx)));
            int y0 = (int) Math.max(0, Math.floor(Math.min(ay, Math.min(by, cy)))), y1 = (int) Math.min(image.getHeight() - 1, Math.max(ay, Math.max(by, cy)));
            for (int y = y0; y <= y1; y++) {
                for (int x = x0; x <= x1; x++) {
                    float px = x + 0.5f, py = y + 0.5f;
                    float u = (bx - px) * (cy - py) - (cx - px) * (by - py), v = (cx - px) * (ay - py) - (ax - px) * (cy - py), w = (ax - px) * (by - py) - (bx - px) * (ay - py);
                    // each edge belongs to one of the two triangles at it, as on a graphics card
                    if (u < 0 || v < 0 || w < 0 || u == 0 && !first(bx, by, cx, cy) || v == 0 && !first(cx, cy, ax, ay) || w == 0 && !first(ax, ay, bx, by)) {
                        continue;
                    }
                    u /= area;
                    v /= area;
                    w /= area;
                    put(x, y, u * (a >>> 24) + v * (b >>> 24) + w * (c >>> 24), u * (a >> 16 & 255) + v * (b >> 16 & 255) + w * (c >> 16 & 255),
                        u * (a >> 8 & 255) + v * (b >> 8 & 255) + w * (c >> 8 & 255), u * (a & 255) + v * (b & 255) + w * (c & 255));
                }
            }
        }

        private static boolean first(float ax, float ay, float bx, float by) {
            return by < ay || by == ay && bx > ax;
        }

        private Font font(float size, boolean heavy) {
            return (heavy ? bold : regular).deriveFont((float) Canvas.height(size * k));
        }

        @Override
        public void text(String text, float x, float y, float size, boolean heavy, int colour) {
            g.setFont(font(size, heavy));
            g.setColor(new Color(colour, true));
            int each = advance(size);
            for (int i = 0; i < text.length(); i++) {
                g.drawString(text.substring(i, i + 1), Math.round(x * k) + i * each, Math.round(y * k));
            }
        }

        @Override
        public float width(String text, float size, boolean heavy) {
            return (float) text.length() * advance(size) / k;
        }

        /** All letters are equally wide, and in the game a whole number of pixels. */
        private int advance(float size) {
            return Math.round(Canvas.height(size * k) * 0.6f);
        }

        private final Map<String, BufferedImage> icons = new HashMap<>();

        @Override
        public void icon(Object what, float x, float y, float size) {
            BufferedImage from = icons.computeIfAbsent(what.toString(), name -> {
                try {
                    return ImageIO.read(textures.resolve(name + ".png").toFile());
                } catch (Exception e) {
                    throw new IllegalStateException(name, e);
                }
            });
            g.drawImage(from, Math.round(x * k), Math.round(y * k), Math.round(size * k), Math.round(size * k), null);
        }
    }

    private static Path assets, out;
    private static final float TIME = 1.63f;

    public static void main(String[] args) throws Exception {
        assets = Path.of(args[0]).resolve("assets/aeroengines");
        out = Path.of(args[1]);
        BufferedImage engine = args.length > 2 ? ImageIO.read(new File(args[2])) : null;
        int[][] windows = {{640, 360, 3}, {427, 240, 2}, {320, 240, 2}, {960, 505, 2}};
        for (int[] w : windows) {
            work(w[0], w[1], w[2], engine);
            choose(w[0], w[1], w[2]);
        }
        gestures();
    }

    private static final String[] STEPS = {"Wał korbowy", "Panewki i korbowody", "Skrzynia korbowa", "Tłoki", "Cylindry", "Głowice", "Wałek rozrządu", "Popychacze", "Pokrywy zaworów",
        "Miska olejowa", "Pompa oleju", "Iskrowniki", "Świece zapłonowe", "Kolektor dolotowy", "Gaźnik", "Rury wydechowe"};
    private static final String[] THINGS = {"screwdriver", "engine_spanner", "torque_wrench", "oil_can", "impact_driver"};
    private static final String[] DRAWERS = {"engine_piston", "piston_ring", "gasket", "engine_bolt", "engine_stud", "engine_screw", "cylinder", "crankshaft"};

    private static void dock(Picture c, Layout l) {
        Paint.panel(c, l.own());
        Paint.panel(c, l.store());
        for (int i = 0; i < Layout.HOOKS + Layout.DRAWERS + Layout.OWN; i++) {
            Box s = l.slot(i);
            Board.slot(c, s, i == Layout.HOOKS, i == 40);
            if (i < THINGS.length) {
                c.icon(THINGS[i], s.x() + 1, s.y() + 1, 16);
            } else if (i - 5 < DRAWERS.length) {
                c.icon(DRAWERS[i - 5], s.x() + 1, s.y() + 1, 16);
                Paint.toRight(c, String.valueOf(4 * (i - 4)), s.right() - 1.5f, s.bottom() - 2.5f, 7, true, 0xFFFFFFFF);
            }
        }
    }

    private static void work(int w, int h, int k, BufferedImage engine) throws Exception {
        Picture c = new Picture(w, h, k, assets);
        Layout l = new Layout(w, h);
        Board.backdrop(c, l);
        Box v = l.view();
        if (engine != null) {
            float size = Math.min(v.w() / engine.getWidth(), v.h() / engine.getHeight());
            int iw = (int) (engine.getWidth() * size * k), ih = (int) (engine.getHeight() * size * k);
            c.image.createGraphics().drawImage(engine, (int) (v.midX() * k - iw / 2f), (int) (v.midY() * k - ih / 2f), iw, ih, null);
        }
        Board.guide(c, v.midX() - 40, v.midY() - 60, v.midX() - 40, v.midY() + 6, 0.45f, false, TIME);
        Board.gauge(c, v.midX() + 40, v.midY(), 22, 0.85f, 1.2f, 1.45f, 0.93f, "23 z 25 Nm");
        Board.hole(c, v.midX() + 85, v.midY() - 30, 5, true, true, false, TIME);
        Board.hole(c, v.midX() + 85, v.midY() + 10, 5, true, false, false, TIME);
        Board.hole(c, v.midX() + 85, v.midY() + 40, 5, false, false, false, TIME);
        Board.place(c, v.midX() - 80, v.midY() - 20, "engine_piston", true, false, TIME);
        Board.place(c, v.midX() - 80, v.midY() + 20, "gasket", false, false, TIME);
        Board.top(c, l, "Silnik bokser", "Lycoming O-320", 3.4f, STEPS.length, 0.87f, "Jakość montażu");
        dock(c, l);
        Box card = l.card(), in = card.in(6);
        Paint.panel(c, card);
        Box a = new Box(in.x(), in.y(), (in.w() - 3) / 2, 14), b = new Box(a.right() + 3, in.y(), a.w(), 14);
        Board.button(c, a, "Praca", Look.CHOSEN, true, false);
        Board.button(c, b, "Części", Look.PLAIN, true, false);
        List<Row> rows = List.of(new Row("piston_ring", "Pierścienie tłokowe", "", State.DONE), new Row("oil_can", "Olej", "", State.DONE),
            new Row("engine_piston", "Tłok", "", State.NOW), new Row("engine_stud", "Szpilki z nakrętkami", "0/2", State.LATER),
            new Row("engine_stud", "Wkręcone palcami", "0/2", State.LATER), new Row("torque_wrench", "Klucz dynamometryczny", "0/2", State.LATER));
        Board.work(c, new Box(in.x(), in.y() + 19, in.w(), l.button(l.isLow() ? 0 : 1, 0).y() - 3 - in.y() - 19), "Tłoki", "Etap 4 z 16 · miejsce 2 z 4", 0.4f, rows, TIME);
        if (l.isLow()) {
            Board.button(c, l.button(0, -1), "Pokaż (F)", Look.PLAIN, true, false);
            Board.button(c, l.button(0, 1), "Cofnij etap", Look.PLAIN, false, false);
        } else {
            Board.button(c, l.button(1, 0), "Pokaż miejsce (F)", Look.PLAIN, true, false);
            Board.button(c, l.button(0, -1), "Cofnij etap", Look.PLAIN, false, false);
            Board.button(c, l.button(0, 1), "Inny silnik", Look.PLAIN, true, false);
        }
        if (l.steps() != null) {
            Board.steps(c, l.steps(), "Etapy", List.of(STEPS), 3, TIME);
        }
        Board.hint(c, l.hint(), Gesture.PUSH, "Wciśnij tłok", "Trzymaj lewy przycisk i przesuń mysz wzdłuż strzałki, aż część wskoczy na miejsce.", false, TIME);
        ImageIO.write(c.image, "png", out.resolve("work_" + w + "x" + h + ".png").toFile());
    }

    private static void choose(int w, int h, int k) throws Exception {
        Picture c = new Picture(w, h, k, assets);
        Layout l = new Layout(w, h);
        Board.backdrop(c, l);
        Board.top(c, l, "Stół montażowy", "", 0, 0, -1, "");
        dock(c, l);
        String[] tabs = {"Wszystkie", "Tłokowe", "Odrzutowe", "Wałowe", "Rakietowe"};
        for (int i = 0; i < tabs.length; i++) {
            Board.button(c, l.tab(i, tabs.length), tabs[i], i == 0 ? Look.CHOSEN : Look.PLAIN, true, i == 2);
        }
        String[] all = new File(assets.toFile(), "textures/item/icon").list((d, n) -> n.endsWith("_engine.png"));
        for (int i = 0; i < Math.min(all.length, l.rows() * l.columns()); i++) {
            String id = all[i].replace(".png", "");
            Board.engine(c, l.cell(i), "icon/" + id, id.replace("_", " "), i == 1, i == 4);
        }
        Box card = l.card(), in = card.in(6);
        Paint.panel(c, card);
        float size = Math.min(64, in.h() / 3);
        c.icon("icon/boxer_engine", in.midX() - size / 2, in.y(), size);
        float y = Paint.text(c, "Silnik bokser", in.x(), in.y() + size + 3, in.w(), in.bottom(), Board.TITLE, true, Paint.TEXT);
        y = Paint.text(c, "Lycoming O-320", in.x(), y, in.w(), in.bottom(), Board.SMALL, false, Paint.SOFT);
        y = Paint.text(c, "Etapy: 16, śruby: 75", in.x(), y, in.w(), in.bottom(), Board.SMALL, false, Paint.SOFT) + 4;
        int columns = (int) ((in.w() + 1) / 19);
        for (int i = 0; i < 24; i++) {
            Box b = new Box(in.x() + i % columns * 19, y + i / columns * 19, 18, 18);
            if (b.bottom() < l.button(0, 0).y() - 2) {
                Board.needed(c, b, DRAWERS[i % DRAWERS.length], 4 + i, i % 3 != 0, i == 2);
            }
        }
        Board.button(c, l.button(0, 0), "Zacznij montaż", Look.MAIN, true, false);
        if (l.hasHintBelow()) Board.hint(c, l.hint(), Gesture.CARRY, "Wybierz silnik", "Kliknij silnik i zacznij montaż albo przeciągnij tu gotowy silnik, żeby go rozebrać.", false, TIME);
        ImageIO.write(c.image, "png", out.resolve("choose_" + w + "x" + h + ".png").toFile());
    }

    private static void gestures() throws Exception {
        int n = Gesture.values().length;
        Picture c = new Picture(4 * 190, n * 92, 2, assets);
        Paint.rect(c, 0, 0, 760, n * 92, 0xFF22262B);
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < 4; j++) {
                Board.hint(c, new Box(j * 190 + 3, i * 92 + 3, 184, 86), Gesture.values()[i], Gesture.values()[i].name(), "Zdanie o tym, co ma zrobić ręka, na dwie albo trzy linie.", j == 3, 0.2f + j * 0.45f);
            }
        }
        ImageIO.write(c.image, "png", out.resolve("gestures.png").toFile());
    }
}
