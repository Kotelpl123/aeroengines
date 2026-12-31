import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

/** Small white clouds with soft edges, for smoke, steam, dust and ice of any colour. The game's own are brown and hard at the edges. */
class Puffs {
    private static final int SIZE = 32, KINDS = 8;

    static void all(Path dir) throws IOException {
        Files.createDirectories(dir);
        for (int i = 0; i < KINDS; i++) {
            ImageIO.write(puff(new Random(7919L * (i + 1))), "png", dir.resolve("puff_" + i + ".png").toFile());
        }
    }

    private static BufferedImage puff(Random random) {
        // one billow in the middle and smaller ones round it
        int n = 8 + random.nextInt(3);
        double[][] billows = new double[n][];
        billows[0] = new double[]{0, 0, 0.60};
        for (int i = 1; i < n; i++) {
            double a = 2 * Math.PI * (i + 0.6 * random.nextDouble()) / (n - 1), far = 0.42 + 0.18 * random.nextDouble();
            billows[i] = new double[]{Math.cos(a) * far, Math.sin(a) * far, 0.29 + 0.16 * random.nextDouble()};
        }
        double[][] coarse = noise(random, 5), fine = noise(random, 11);
        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int py = 0; py < SIZE; py++) {
            for (int px = 0; px < SIZE; px++) {
                double x = (px + 0.5) / SIZE * 2 - 1, y = (py + 0.5) / SIZE * 2 - 1, open = 1;
                for (double[] b : billows) {
                    double d = Math.hypot(x - b[0], y - b[1]) / b[2];
                    open *= 1 - 0.80 * Math.exp(-1.5 * d * d);
                }
                double grain = 0.6 * at(coarse, x, y) + 0.4 * at(fine, x, y);
                double thick = (1 - open) * (0.72 + 0.5 * grain) * smooth(1.0, 0.84, Math.hypot(x, y));
                int alpha = (int) Math.round(255 * smooth(0.16, 0.74, thick)), light = (int) Math.round(224 + 31 * smooth(0.25, 0.75, grain));
                image.setRGB(px, py, alpha << 24 | light << 16 | light << 8 | light);
            }
        }
        return image;
    }

    private static double smooth(double from, double to, double v) {
        double t = Math.max(0, Math.min(1, (v - from) / (to - from)));
        return t * t * (3 - 2 * t);
    }

    private static double[][] noise(Random random, int n) {
        double[][] grid = new double[n + 1][n + 1];
        for (double[] row : grid) {
            for (int i = 0; i <= n; i++) {
                row[i] = random.nextDouble();
            }
        }
        return grid;
    }

    private static double at(double[][] grid, double x, double y) {
        int n = grid.length - 1;
        double u = (x + 1) / 2 * n, v = (y + 1) / 2 * n;
        int i = (int) Math.min(n - 1, u), j = (int) Math.min(n - 1, v);
        double s = smooth(0, 1, u - i), t = smooth(0, 1, v - j);
        return (grid[j][i] * (1 - s) + grid[j][i + 1] * s) * (1 - t) + (grid[j + 1][i] * (1 - s) + grid[j + 1][i + 1] * s) * t;
    }
}
