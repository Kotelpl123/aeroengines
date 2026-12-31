import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** The order in which engines are put together (assembly.txt), checked against the parts of the models, and pictures of it. */
class Assembly extends Kit {
    /**
     * @param places    where it goes in, and how many of the item each takes
     * @param kind      screw, bolt, stud or thread; empty when nothing holds it
     * @param fasteners how many hold each
     */
    record Step(List<String> parts, String item, int places, int each, String kind, int fasteners) {
    }

    private static final Map<String, List<Step>> ENGINES = new LinkedHashMap<>();

    static void load(Path file) throws IOException {
        List<Step> steps = null;
        for (String line : Files.readAllLines(file)) {
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            if (!line.startsWith(" ")) {
                ENGINES.put(line.trim(), steps = new ArrayList<>());
                continue;
            }
            String[] w = line.trim().split("\\s+");
            String[] count = w[2].split("x"), held = w[3].split("\\*");
            steps.add(new Step(List.of(w[0].split("\\+")), w[1], Integer.parseInt(count[0]), count.length > 1 ? Integer.parseInt(count[1]) : 1,
                held.length > 1 ? held[0] : "", held.length > 1 ? Integer.parseInt(held[1]) : 0));
        }
    }

    static String name(String unit) {
        return unit.contains("#") ? unit.substring(0, unit.indexOf('#')) : unit;
    }

    static int number(String unit) {
        return unit.contains("#") ? Integer.parseInt(unit.substring(unit.indexOf('#') + 1)) : 0;
    }

    static List<Step> steps(String id) {
        return ENGINES.get(id);
    }

    /** Every part must appear in one step, and every step must show something. */
    static void check(String id, Mesh... models) {
        Set<String> drawn = new TreeSet<>(), added = new TreeSet<>();
        for (Mesh m : models) {
            if (m != null) {
                m.parts().keySet().forEach(unit -> drawn.add(name(unit)));
            }
        }
        for (Step step : ENGINES.get(id)) {
            for (String part : step.parts) {
                if (!added.add(part)) {
                    throw new IllegalStateException(id + ": " + part + " is put in twice");
                }
            }
        }
        if (!drawn.equals(added)) {
            Set<String> a = new TreeSet<>(drawn), b = new TreeSet<>(added);
            a.removeAll(added);
            b.removeAll(drawn);
            throw new IllegalStateException(id + ": never put in: " + a + ", not in the model: " + b);
        }
    }

    /** A picture of the engine after each step. */
    static void picture(String id, Path to, Map<String, Fasteners.Row> rows, Mesh... models) throws IOException {
        List<Step> steps = ENGINES.get(id);
        Mesh whole = Mesh.merge(Arrays.stream(models).filter(Objects::nonNull).toArray(Mesh[]::new));
        double[] b = whole.bounds();
        double[] centre = {(b[0] + b[3]) / 2, (b[1] + b[4]) / 2, (b[2] + b[5]) / 2};
        double extent = 0.42 * Math.sqrt((b[3] - b[0]) * (b[3] - b[0]) + (b[4] - b[1]) * (b[4] - b[1]) + (b[5] - b[2]) * (b[5] - b[2]));
        int columns = 5, w = 330, h = 250, lines = (steps.size() + columns - 1) / columns;
        BufferedImage image = new BufferedImage(columns * w, lines * h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(96, 104, 114));
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        Set<String> shown = new HashSet<>();
        for (int i = 0; i < steps.size(); i++) {
            shown.addAll(steps.get(i).parts);
            EngineBuilder b2 = new EngineBuilder();
            for (int j = 0; j <= i; j++) {
                Fasteners.draw(b2, rows, steps.get(j).parts.getFirst(), j == i ? "yellow" : "steel_light");
            }
            Preview.renderView(Mesh.merge(only(whole, shown), b2.mesh), image, i % columns * w, i / columns * h, w, h, 125, 24, centre, extent);
            g.setColor(Color.WHITE);
            g.drawString((i + 1) + ". " + String.join("+", steps.get(i).parts) + "  " + steps.get(i).places + "x " + steps.get(i).item + " " + steps.get(i).fasteners + " " + steps.get(i).kind, i % columns * w + 6, i / columns * h + 14);
        }
        ImageIO.write(image, "png", to.toFile());
    }

    /** The faces of these parts. */
    static Mesh only(Mesh mesh, Set<String> parts) {
        Mesh out = new Mesh();
        for (var e : mesh.faces.entrySet()) {
            for (int[][] f : e.getValue()) {
                String unit = mesh.partOf.get(f);
                if (!parts.contains(name(unit)) && !parts.contains(unit)) {
                    continue;
                }
                out.part = unit;
                double[][] p = new double[f.length][], t = new double[f.length][], n = new double[f.length][];
                double[] c = new double[f.length];
                for (int i = 0; i < f.length; i++) {
                    p[i] = mesh.pos.get(f[i][0] - 1);
                    t[i] = mesh.uv.get(f[i][1] - 1);
                    n[i] = mesh.nrm.get(f[i][2] - 1);
                    c[i] = mesh.shadeOf(f[i]);
                }
                out.addColored(e.getKey(), p, t, n, c);
            }
        }
        return out;
    }
}
