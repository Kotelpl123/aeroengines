import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Painted materials for the engines. Everything is drawn here from noise; nothing comes from a photo or another mod. */
class Textures extends Kit.Tex {
    private interface Pixel {
        /** x, y in texture pixels; u, v in 0..1. */
        int rgb(int x, int y, double u, double v);
    }

    private static Path dir;

    static void all(Path directory) throws IOException {
        dir = directory;
        Files.createDirectories(dir);
        plain("alu", 176, 179, 182, 15, 0.35);
        plain("alu_smooth", 202, 206, 209, 9, 0.2);
        plain("magnesium", 156, 162, 150, 11, 0.4);
        plain("steel", 119, 121, 125, 11, 0.35);
        plain("steel_light", 167, 169, 173, 10, 0.2);
        plain("cylinder", 90, 88, 88, 10, 0.45);
        plain("paint_grey", 130, 138, 144, 6, 0.45);
        plain("engine_black", 48, 50, 54, 5, 0.3);
        plain("black", 31, 31, 34, 5, 0.2);
        plain("white", 224, 225, 222, 4, 0.3);
        plain("rubber", 27, 27, 28, 5, 0.1);
        plain("brass", 196, 162, 92, 12, 0.3);
        plain("primer", 128, 146, 97, 7, 0.4);
        plain("electronics", 90, 98, 105, 6, 0.25);
        plain("motor_blue", 42, 74, 134, 8, 0.1);
        plain("motor_red", 146, 44, 38, 8, 0.1);
        plain("cable", 216, 113, 28, 7, 0.1);
        plain("lip", 200, 203, 207, 6, 0.1);
        plain("enamel_red", 118, 36, 32, 6, 0.25);
        plain("dark", 24, 24, 26, 4, 0);
        plain("bore", 11, 10, 10, 2, 0);
        plain("copper", 194, 117, 73, 13, 0.3);
        plain("ceramic", 206, 200, 186, 6, 0.15);
        plain("titanium", 141, 139, 136, 9, 0.3);
        plain("olive", 84, 86, 58, 6, 0.35);
        plain("yellow", 227, 180, 48, 7, 0.2);
        plain("anodized", 38, 70, 112, 6, 0.1);

        paint("bench", 128, 128, 0.35, (x, y, u, v) -> {
            // beech planks: long grain, a few darker streaks, oil stains
            double grain = fbm(x / 60.0, y / 3.2, 481) - 0.5, streak = fbm(x / 90.0, y / 9.0, 482);
            int c = rgb(164 + 34 * grain, 124 + 28 * grain, 80 + 22 * grain);
            c = mix(c, 112, 78, 46, 0.55 * Math.max(0, streak - 0.55) / 0.45);
            c = mix(c, 58, 46, 38, 0.60 * Math.max(0, fbm(x / 26.0, y / 26.0, 483) - 0.58) / 0.42);
            return shade(c, (hash(x, y, 484) - 0.5) * 8);
        });
        paint("exhaust", 128, 128, 0.25, (x, y, u, v) -> shade(heatTint(x, y, 0.72), 12));
        paint("nozzle_leaf", 128, 128, 0.3, (x, y, u, v) -> {
            int c = heatTint(x, y, 0.25);
            return mix(c, 74, 72, 76, 0.35);
        });
        paint("burnt", 128, 128, 0.5, (x, y, u, v) -> {
            int c = metal(x, y, 66, 57, 50, 14, 401);
            return mix(c, 24, 21, 20, 0.6 * fbm(x / 22.0, y / 40.0, 402));
        });
        paint("inconel", 128, 128, 0.3, (x, y, u, v) -> {
            int c = metal(x, y, 146, 139, 128, 12, 411);
            c = mix(c, 132, 108, 78, 0.45 * Math.max(0, fbm(x / 36.0, y / 36.0, 412) - 0.4));
            // a rolled weld with its heat mark, and a line of spot welds
            double weld = Math.abs(v - 0.30) * 128;
            if (weld < 7) {
                c = mix(c, 92, 84, 104, 0.35 * (1 - weld / 7));
            }
            if (weld < 1.6) {
                c = shade(c, 16 * Math.sin(x * 1.9) + 10);
            }
            double sx = (x % 11) - 5.5, sy = y - 0.78 * 128;
            double spot = Math.hypot(sx, sy);
            return spot < 2.4 ? shade(c, spot < 1.5 ? -20 : 12) : c;
        });
        paint("printed", 128, 128, 0.15, (x, y, u, v) -> {
            // laser-sintered metal: hundreds of thin layers and a matte grain
            int c = metal(x, y, 134, 124, 113, 8, 421);
            return shade(c, 7 * Math.sin(y * 2.1) + (hash(x, y, 422) - 0.5) * 14);
        });
        paint("harness", 64, 64, 0.2, (x, y, u, v) -> braid(x, y, 158, 134, 78));
        paint("hose", 64, 64, 0.2, (x, y, u, v) -> braid(x, y, 82, 86, 92));
        paint("heat_wrap", 128, 128, 0.35, (x, y, u, v) -> {
            // glass fibre tape wound round a pipe: the winding climbs one width in a turn, and its edge lies on the last one
            double at = v * 9 + u, in = at - Math.floor(at);
            boolean over = ((x / 2 + y / 2) & 1) == 0;
            int c = shade(metal(x, y, 118, 108, 92, 9, 561), (over ? 6 : -7) + (hash(x, y, 562) - 0.5) * 10);
            c = mix(c, 72, 60, 50, 0.45 * Math.max(0, fbm(x / 24.0, y / 24.0, 563) - 0.40));
            return shade(c, in < 0.10 ? -52 * (1 - in / 0.10) : in > 0.90 ? 16 : 0);
        });
        paint("screen", 64, 64, 0.1, (x, y, u, v) -> {
            int cx = x % 5, cy = y % 5;
            if (cx != 0 && cy != 0) {
                return rgb(20, 20, 22);
            }
            boolean over = ((x / 5 + y / 5) & 1) == 0 == (cx == 0);
            return shade(metal(x, y, 150, 152, 154, 10, 431), over ? 10 : -26);
        });
        paint("liner", 128, 128, 0.2, (x, y, u, v) -> {
            int c = metal(x, y, 134, 137, 142, 7, 441);
            int row = y / 4, ox = (x + (row & 1) * 2) % 4;
            return ox == 1 && y % 4 == 1 ? rgb(44, 45, 48) : c;
        });
        paint("blade", 64, 128, 0.1, (x, y, u, v) -> {
            int c = metal(x, y, 142, 146, 152, 8, 451);
            // worn, brighter leading edge; the root is darker
            c = shade(c, 34 * Math.exp(-u / 0.05) - 10 * u);
            return shade(c, -34 * Math.max(0, v - 0.8) / 0.2);
        });
        paint("spinner", 256, 128, 0.05, (x, y, u, v) -> {
            int c = metal(x, y, 62, 65, 70, 5, 461);
            // the white spiral that shows ground crew the fan is turning
            double at = (v * 1.15 + 0.10) % 1, d = Math.abs(u - at);
            d = Math.min(d, 1 - d) * Math.max(0.12, v);
            return v > 0.08 && v < 0.86 && d < 0.026 ? mix(c, 232, 232, 228, 0.95) : c;
        });
        paint("cowl", 512, 128, 0.22, (x, y, u, v) -> {
            int c = metal(x, y, 226, 228, 226, 3.5, 471);
            // panel joints, rivets, latches and the red "keep clear" line
            boolean joint = y == 38 || y == 39 && x % 3 != 0 || y == 104;
            boolean seam = x == 128 || x == 384 || x == 2 && y > 38 || x == 254 && y > 38;
            if (joint || seam) {
                return shade(c, -70);
            }
            if ((y == 35 || y == 42 || y == 101 || y == 107) && x % 6 == 0 || (Math.abs(x - 128) == 3 || Math.abs(x - 384) == 3) && y % 6 == 0) {
                return shade(c, -34);
            }
            if (y >= 46 && y <= 47) {
                return mix(c, 178, 32, 28, 0.9);
            }
            if (Math.abs(x - 128) <= 5 && y > 50 && y < 100 && y % 16 < 3) {
                return shade(c, -52);
            }
            return shade(c, (hash(x / 64, y / 40, 472) - 0.5) * 6);
        });
        paint("core_cowl", 128, 128, 0.3, (x, y, u, v) -> {
            int c = metal(x, y, 152, 149, 144, 9, 481);
            if (y == 40 || y == 88 || x == 30 || x == 96) {
                return shade(c, -48);
            }
            return (y == 37 || y == 43 || y == 85 || y == 91) && x % 6 == 0 ? shade(c, -26) : c;
        });
        paint("nozzle", 512, 256, 0.25, (x, y, u, v) -> {
            // brazed cooling channels run down the whole nozzle
            double channel = Math.sin(2 * Math.PI * u * 128);
            int c = metal(x, y, 116, 101, 90, 7, 491);
            c = mix(c, 88, 80, 92, 0.5 * Math.max(0, fbm(x / 60.0, y / 46.0, 492) - 0.35));
            c = mix(c, 74, 66, 60, 0.35 * v);
            return shade(c, 11 * channel);
        });
        paint("tubes", 512, 256, 0.2, (x, y, u, v) -> {
            // a nozzle made of a few hundred thin steel tubes laid side by side
            double tube = Math.sin(2 * Math.PI * u * 128);
            int c = metal(x, y, 142, 140, 138, 7, 531);
            c = mix(c, 104, 96, 104, 0.4 * Math.max(0, fbm(x / 70.0, y / 40.0, 532) - 0.4));
            c = mix(c, 96, 88, 80, 0.3 * v);
            return shade(c, 13 * tube);
        });
        paint("sheet", 128, 128, 0.45, (x, y, u, v) -> {
            // rolled sheet steel, painted once and never again, with its welds
            int c = metal(x, y, 104, 114, 112, 9, 541);
            c = mix(c, 122, 92, 66, 0.5 * Math.max(0, fbm(x / 20.0, y / 26.0, 542) - 0.5));
            double weld = Math.abs(v - 0.5) * 128;
            return weld < 1.8 ? shade(c, 14 * Math.sin(x * 2.0) - 8) : weld < 5 ? shade(c, -8) : c;
        });
        paint("composite", 64, 128, 0.05, (x, y, u, v) -> {
            // carbon fibre with a titanium edge at the front
            int c = shade(metal(x, y, 44, 46, 50, 4, 551), ((x / 2 + y / 2) & 1) == 0 ? 3 : -3);
            return u < 0.10 ? metal(x, y, 176, 178, 182, 6, 552) : shade(c, -10 * Math.max(0, v - 0.8) / 0.2);
        });
        paint("data_plate", 64, 32, 0, (x, y, u, v) -> {
            int c = metal(x, y, 186, 188, 190, 6, 501);
            if (x < 1 || y < 1 || x > 62 || y > 30) {
                return shade(c, -60);
            }
            if (y > 3 && y < 9 && x > 8 && x < 56) {
                return rgb(40, 42, 46);
            }
            boolean text = y > 11 && y < 29 && y % 4 != 0 && y % 4 != 3 && x > 6 && x < 58 && hash(x / 2, y / 4, 502) > 0.45;
            boolean hole = Math.hypot(x - 4, y - 5) < 1.6 || Math.hypot(x - 59, y - 5) < 1.6;
            return hole ? rgb(60, 60, 62) : text ? shade(c, -96) : c;
        });
    }

    private static void plain(String name, int r, int g, int b, double contrast, double grime) throws IOException {
        int seed = name.hashCode() & 0xFFFF;
        paint(name, 128, 128, grime, (x, y, u, v) -> shade(metal(x, y, r, g, b, contrast, seed), (hash(x, y, seed + 50) - 0.5) * contrast * 0.6));
    }

    private static int braid(int x, int y, double r, double g, double b) {
        double a = Math.sin((x + y) * Math.PI / 4), c = Math.sin((x - y) * Math.PI / 4);
        return shade(metal(x, y, r, g, b, 8, 511), 15 * Math.max(a, c) - 12);
    }

    /** Colours steel takes when it has been red hot: straw, brown, violet, blue, grey. */
    private static int heatTint(int x, int y, double strength) {
        double t = fbm(x / 46.0, y / 30.0, 521) * 1.35 + (vnoise(x / 9.0, y / 60.0, 522) - 0.5) * 0.18;
        double[][] ramp = {{150, 142, 130}, {158, 132, 92}, {122, 90, 66}, {98, 80, 96}, {86, 94, 116}, {112, 108, 104}};
        double at = Math.max(0, Math.min(0.999, (t - 0.25) / 0.85)) * (ramp.length - 1);
        int i = (int) at;
        double f = at - i;
        int base = metal(x, y, 122, 113, 104, 10, 523);
        return mix(base, ramp[i][0] * (1 - f) + ramp[i + 1][0] * f, ramp[i][1] * (1 - f) + ramp[i + 1][1] * f,
            ramp[i][2] * (1 - f) + ramp[i + 1][2] * f, strength);
    }

    private static void paint(String name, int w, int h, double grime, Pixel pixel) throws IOException {
        PX = Math.min(w, h) / 64.0;
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        int seed = name.hashCode() & 0xFFFFF;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int c = pixel.rgb(x, y, (x + 0.5) / w, (y + 0.5) / h);
                if (grime > 0) {
                    // oil and dust in patches, with a few pits
                    double patch = Math.max(0, fbm(x / (14 * PX), y / (14 * PX), seed) - 0.45);
                    c = mix(c, 48, 41, 31, Math.min(0.5, patch * 1.5 * grime));
                    if (hash(x, y, seed + 1) > 0.996) {
                        c = shade(c, -28 * grime);
                    }
                }
                image.setRGB(x, y, c);
            }
        }
        ImageIO.write(image, "png", dir.resolve(name + ".png").toFile());
        synchronized (Kit.TEXTURES) {
            Kit.TEXTURES.put(name, image);
        }
    }
}
