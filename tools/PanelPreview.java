import com.aeroengines.sim.*;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

/** A picture of the instrument panels of some engines while they run, as PanelFace draws them. PanelPreview language.json out.png engine[:trouble]... */
class PanelPreview {
    static final int SIZE = 560;

    public static void main(String[] args) throws Exception {
        String lang = Files.readString(Path.of(args[0]));
        int n = args.length - 2, across = Math.min(3, n);
        BufferedImage all = new BufferedImage(SIZE * across, SIZE * ((n + across - 1) / across), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = all.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        for (int k = 0; k < n; k++) {
            String[] what = args[k + 2].split(":");
            EngineSpec spec = EngineSpec.ALL.stream().filter(e -> e.id.equals(what[0] + "_engine")).findFirst().orElseThrow();
            Graphics2D p = (Graphics2D) g.create(k % across * SIZE, k / across * SIZE, SIZE, SIZE);
            one(p, spec, what.length > 1, lang);
        }
        ImageIO.write(all, "png", Path.of(args[1]).toFile());
    }

    private static void one(Graphics2D g, EngineSpec spec, boolean trouble, String lang) {
        EngineSim sim = new EngineSim(spec);
        sim.charge = 1;
        sim.seconds = 1234.6 * 3600;
        Conditions c = new Conditions();
        c.freeStarter = true;
        c.airspeed = Math.max(spec.minSpeed * 1.2, spec.designSpeed);
        c.load = 0.7;
        for (double t = 0; t < (spec.family == EngineSpec.Family.SOLID ? 1 : 300); t += 0.05) {
            c.throttle = t < 80 && spec.family != EngineSpec.Family.SOLID ? 3 : 13;
            sim.tick(0.05, c);
        }
        if (trouble) {
            sim.fire = 0.3;
            sim.oil.level = 0.1;
            sim.oil.pressure *= 0.2;
        }
        List<Gauge> gauges = Gauge.of(sim.spec);
        float[] needles = new float[6];
        Gauge.Source source = new Gauge.Source(sim, c, 0.64, 0.7, 0.8);
        for (int i = 0; i < gauges.size(); i++) {
            needles[i] = (float) gauges.get(i).angle(gauges.get(i).value().applyAsDouble(source));
        }
        g.setColor(new Color(0x6A6F73));
        g.fillRect(4, 4, SIZE - 8, SIZE - 8);
        g.setColor(new Color(0x161617));
        for (double x : new double[]{-0.315, 0, 0.315}) {
            for (double y : new double[]{0.265, -0.065}) {
                double r = 0.14 * SIZE;
                g.fill(new java.awt.geom.Ellipse2D.Double((x + 0.5) * SIZE - r, (0.5 - y) * SIZE - r, 2 * r, 2 * r));
            }
        }
        new PanelFace(new PanelFace.Pen() {
            @Override
            public void quad(float z, int argb, PanelFace.Glow glow, float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3) {
                float turn = (x1 - x0) * (y2 - y0) - (y1 - y0) * (x2 - x0) + (x2 - x0) * (y3 - y0) - (y2 - y0) * (x3 - x0);
                if (turn < 0) {
                    throw new IllegalStateException("a face looks away");
                }
                Path2D path = new Path2D.Double();
                path.moveTo((x0 + 0.5) * SIZE, (0.5 - y0) * SIZE);
                path.lineTo((x1 + 0.5) * SIZE, (0.5 - y1) * SIZE);
                path.lineTo((x2 + 0.5) * SIZE, (0.5 - y2) * SIZE);
                path.lineTo((x3 + 0.5) * SIZE, (0.5 - y3) * SIZE);
                path.closePath();
                g.setColor(new Color(argb, true));
                g.fill(path);
            }

            @Override
            public void line(float z, int argb, PanelFace.Glow glow, float x0, float y0, float x1, float y1, float w0, float w1) {
                float length = (float) Math.hypot(x1 - x0, y1 - y0), nx = (y1 - y0) / length / 2, ny = -(x1 - x0) / length / 2;
                quad(z, argb, glow, x0 + nx * w0, y0 + ny * w0, x1 + nx * w1, y1 + ny * w1, x1 - nx * w1, y1 - ny * w1, x0 - nx * w0, y0 - ny * w0);
            }

            @Override
            public void text(String text, float x, float y, float unit, int argb, PanelFace.Glow glow) {
                if (!Lettering.knows(text)) {
                    throw new IllegalStateException("no letters for " + text);
                }
                g.setColor(new Color(argb, true));
                g.setStroke(new BasicStroke(Lettering.STROKE * unit * SIZE, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                float left = x - Lettering.width(text) / 2 * unit, foot = y - 3.5f * unit;
                for (Lettering.Placed letter : Lettering.lay(text)) {
                    for (float[] line : letter.glyph().lines()) {
                        Path2D path = new Path2D.Double();
                        for (int i = 0; i < line.length; i += 2) {
                            double px = (left + (letter.x() + line[i]) * unit + 0.5) * SIZE, py = (0.5 - foot - (letter.y() + line[i + 1]) * unit) * SIZE;
                            if (i == 0) {
                                path.moveTo(px, py);
                            } else {
                                path.lineTo(px, py);
                            }
                        }
                        g.draw(path);
                    }
                }
            }

            @Override
            public float width(String text) {
                return Lettering.width(text);
            }

            @Override
            public String say(String key) {
                var m = Pattern.compile("\"gauge\\.aeroengines\\." + Pattern.quote(key) + "\": \"([^\"]*)\"").matcher(lang);
                return m.find() ? m.group(1) : "?" + key;
            }
        }).draw(sim, gauges, needles, true, true);
    }
}
