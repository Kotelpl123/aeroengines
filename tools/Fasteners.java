import java.util.*;

/**
 * Finds where the screws and bolts of each part go: on its flat outside faces, close to where it touches what was put in
 * before, where a tool can reach them, and spread as evenly as they will go.
 */
class Fasteners extends Kit {
    /** @param size radius of the head; at: for each place, position and direction of each fastener */
    record Row(double size, List<List<double[][]>> at) {
    }

    private record Spot(double[] p, double[] n, double contact, boolean flat) {
    }

    /** Which place of the step this unit of a part belongs to: as many places as there are, the units shared out in order. */
    static int place(int unit, int units, int places) {
        return unit * places / units;
    }

    static Map<String, Row> find(List<Assembly.Step> steps, Mesh... models) {
        Mesh whole = Mesh.merge(Arrays.stream(models).filter(Objects::nonNull).toArray(Mesh[]::new));
        double[] b = whole.bounds();
        double length = Math.max(b[3] - b[0], Math.max(b[4] - b[1], b[5] - b[2]));
        double size = Math.max(0.008, Math.min(0.030, 0.009 + 0.0048 * (length - 0.8)));
        Map<String, TreeSet<Integer>> numbers = new HashMap<>();
        whole.parts().keySet().forEach(u -> numbers.computeIfAbsent(Assembly.name(u), k -> new TreeSet<>()).add(Assembly.number(u)));
        Map<String, Row> rows = new LinkedHashMap<>();
        Set<String> there = new HashSet<>();
        for (Assembly.Step step : steps) {
            if (step.fasteners() > 0) {
                Mesh before = Assembly.only(whole, there), now = Assembly.only(whole, new HashSet<>(step.parts()));
                AO scene = new AO(new Mesh[]{before, now}, null);
                List<double[]> touching = samples(before, 6000);
                List<List<double[][]>> places = new ArrayList<>();
                double least = 1e9;
                for (int i = 0; i < step.places(); i++) {
                    Set<String> units = new HashSet<>();
                    for (String part : step.parts()) {
                        TreeSet<Integer> all = numbers.get(part);
                        for (int n : all) {
                            if (place(all.headSet(n).size(), all.size(), step.places()) == i) {
                                units.add(part + "#" + n);
                                if (n == 0) {
                                    units.add(part);
                                }
                            }
                        }
                    }
                    Mesh part = exactly(now, units);
                    List<double[][]> found = step.kind().equals("thread") ? Collections.singletonList(thread(part, scene, touching, size)) : row(units.toString(), part, scene, touching, step.fasteners(), size);
                    places.add(found);
                    for (int j = 0; j < found.size(); j++) {
                        for (int k = 0; k < j; k++) {
                            least = Math.min(least, len(sub(found.get(j)[0], found.get(k)[0])));
                        }
                    }
                }
                rows.put(step.parts().getFirst(), new Row(Math.max(0.35 * size, Math.min(size, 0.42 * least)), places));
            }
            there.addAll(step.parts());
        }
        return rows;
    }

    private static Mesh exactly(Mesh mesh, Set<String> units) {
        Mesh out = new Mesh();
        for (var e : mesh.faces.entrySet()) {
            for (int[][] f : e.getValue()) {
                if (units.contains(mesh.partOf.get(f))) {
                    double[][] p = new double[f.length][], t = new double[f.length][], n = new double[f.length][];
                    for (int i = 0; i < f.length; i++) {
                        p[i] = mesh.pos.get(f[i][0] - 1);
                        t[i] = mesh.uv.get(f[i][1] - 1);
                        n[i] = mesh.nrm.get(f[i][2] - 1);
                    }
                    out.add(e.getKey(), p, t, n);
                }
            }
        }
        if (out.faceCount() == 0) {
            throw new IllegalStateException("nothing to fasten at " + units);
        }
        return out;
    }

    private static List<double[]> samples(Mesh mesh, int most) {
        List<double[]> all = new ArrayList<>(mesh.pos);
        Collections.shuffle(all, new Random(7));
        return all.size() > most ? all.subList(0, most) : all;
    }

    private static List<double[]> near(List<double[]> all, Mesh part, double margin) {
        double[] b = part.bounds();
        List<double[]> near = all.stream().filter(p -> p[0] > b[0] - margin && p[0] < b[3] + margin && p[1] > b[1] - margin && p[1] < b[4] + margin
            && p[2] > b[2] - margin && p[2] < b[5] + margin).toList();
        return near.size() > 700 ? near.subList(0, 700) : near;
    }

    private static double distance(double[] p, List<double[]> to) {
        double best = 1e9;
        for (double[] q : to) {
            double x = p[0] - q[0], y = p[1] - q[1], z = p[2] - q[2];
            best = Math.min(best, x * x + y * y + z * z);
        }
        return Math.sqrt(best);
    }

    /** Points on the outside of the part that a tool reaches. */
    private static List<Spot> spots(Mesh part, AO scene, List<double[]> touching, double size, boolean strict, boolean seen) {
        List<double[][]> faces = new ArrayList<>();
        List<double[]> normals = new ArrayList<>();
        for (var list : part.faces.values()) {
            for (int[][] f : list) {
                double[][] p = new double[f.length][];
                double[] n = new double[3];
                for (int i = 0; i < f.length; i++) {
                    p[i] = part.pos.get(f[i][0] - 1);
                    n = add(n, part.nrm.get(f[i][2] - 1));
                }
                faces.add(p);
                normals.add(norm(n));
            }
        }
        Random random = new Random(11);
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < faces.size(); i++) {
            double[][] p = faces.get(i);
            double area = len(cross(sub(p[1], p[0]), sub(p[p.length - 1], p[0])));
            int copies = (int) Math.max(1, Math.min(10, area / (9 * size * size)));
            for (int k = 0; k < copies; k++) {
                order.add(i);
            }
        }
        Collections.shuffle(order, random);
        List<Spot> out = new ArrayList<>();
        int tried = 0;
        double reach = 9 * size;
        for (int i : order) {
            if (++tried > 1600 || out.size() >= 420) {
                break;
            }
            double[][] p = faces.get(i);
            double[] n = normals.get(i), at = new double[3];
            double sum = 0;
            for (double[] q : p) {
                double w = 0.35 + random.nextDouble();
                at = add(at, scale(q, w));
                sum += w;
            }
            at = scale(at, 1 / sum);
            double[] ref = Math.abs(n[1]) < 0.9 ? new double[]{0, 1, 0} : new double[]{1, 0, 0};
            double[] u = norm(cross(ref, n)), v = cross(n, u);
            double[] o = add(at, scale(n, 0.0015));
            if (scene.trace(o, n, reach) >= 0) {
                continue;
            }
            boolean open = true;
            int flat = 0;
            for (int k = 0; k < 6; k++) {
                double a = Math.PI * k / 3;
                double[] side = add(scale(u, Math.cos(a)), scale(v, Math.sin(a)));
                double[] tilted = norm(add(n, scale(side, 0.25)));
                open &= scene.trace(add(at, add(scale(n, 0.4 * size), scale(side, size * 0.9))), n, reach) < 0 && scene.trace(o, tilted, reach) < 0;
                double down = scene.trace(add(at, add(scale(n, 0.5 * size), scale(side, size * 0.8))), scale(n, -1), 2 * size);
                flat += down > 0.25 * size && down < 0.75 * size ? 1 : 0;
            }
            if (strict && (!open || flat < 5) || seen && !isSeen(scene, add(at, scale(n, 1.5 * size)), n, u, v)) {
                continue;
            }
            out.add(new Spot(at, n, touching.isEmpty() ? 0 : distance(at, touching), flat >= 5));
        }
        return out;
    }

    /** Whether there is somewhere outside, not too far aslant, from where this can be seen. */
    private static boolean isSeen(AO scene, double[] p, double[] n, double[] u, double[] v) {
        for (double aside : new double[]{0, 0.35, 0.7, 1.05}) {
            for (int k = 0; k < (aside == 0 ? 1 : 12); k++) {
                double a = Math.PI * k / 6;
                double[] way = add(scale(n, Math.cos(aside)), scale(add(scale(u, Math.cos(a)), scale(v, Math.sin(a))), Math.sin(aside)));
                if (scene.trace(p, way, 100) < 0) {
                    return true;
                }
            }
        }
        return false;
    }

    private static double[][] thread(Mesh part, AO scene, List<double[]> touching, double size) {
        List<double[]> near = near(touching, part, 6 * size);
        Spot best = null;
        for (Spot s : spots(part, scene, near, size * 0.5, false, false)) {
            if (best == null || s.contact > best.contact) {
                best = s;
            }
        }
        double[] b = part.bounds(), c = {(b[0] + b[3]) / 2, (b[1] + b[4]) / 2, (b[2] + b[5]) / 2};
        return best == null ? new double[][]{c, {0, 1, 0}} : new double[][]{best.p, len(sub(best.p, c)) < 1e-4 ? best.n : norm(sub(best.p, c))};
    }

    private static List<double[][]> row(String what, Mesh part, AO scene, List<double[]> touching, int count, double size) {
        double[] b = part.bounds();
        double wide = Math.sqrt(Math.pow(b[3] - b[0], 2) + Math.pow(b[4] - b[1], 2) + Math.pow(b[5] - b[2], 2));
        List<double[]> near = near(touching, part, 0.1 * wide);
        List<Spot> best = null;
        double most = -1;
        for (int go = 0; go < 6 && best == null; go++) {
            double s = go == 0 ? size : go == 1 ? 0.7 * size : 0.45 * size;
            List<Spot> all = spots(part, scene, near, s, go < 3 || go == 4, go < 4);
            if (go == 4) {
                System.out.println("  cannot be seen from outside: " + what);
            }
            if (all.size() < count) {
                continue;
            }
            for (List<Spot> same : directions(all)) {
                if (same.size() < count) {
                    continue;
                }
                double[] at = same.stream().mapToDouble(Spot::contact).sorted().toArray();
                // a joint has its bolts where it touches; keep the nearer part of what looks this way
                double limit = Math.max(at[Math.min(at.length - 1, Math.max(count * 3, at.length / 3))], at[0] + 0.04 * wide);
                List<Spot> chosen = spread(same.stream().filter(x -> x.contact <= limit).toList(), count);
                double spacing = count == 1 ? 0.3 * wide : 1e9, contact = 0;
                for (int i = 0; i < chosen.size(); i++) {
                    contact += chosen.get(i).contact / chosen.size();
                    for (int j = 0; j < i; j++) {
                        spacing = Math.min(spacing, len(sub(chosen.get(i).p, chosen.get(j).p)));
                    }
                }
                boolean mixed = chosen.stream().anyMatch(x -> dot(x.n, chosen.getFirst().n) < 0.8);
                double worth = Math.min(spacing, 0.5 * wide) / (1 + 8 * contact / wide) * (mixed ? 0.72 : 1);
                if (worth > most) {
                    most = worth;
                    best = chosen;
                }
            }
        }
        if (best == null) {
            double[] c = {(b[0] + b[3]) / 2, (b[1] + b[4]) / 2, (b[2] + b[5]) / 2};
            List<double[][]> round = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                double a = 2 * Math.PI * i / count;
                double[] d = {Math.cos(a), Math.sin(a), 0};
                round.add(new double[][]{add(c, new double[]{d[0] * (b[3] - b[0]) / 2, d[1] * (b[4] - b[1]) / 2, 0}), d});
            }
            System.out.println("  no good places on " + what + ", spots: " + spots(part, scene, near, 0.45 * size, false, false).size() + " of " + part.faceCount());
            return round;
        }
        // in order round their middle
        double[] mean = new double[3], middle = new double[3];
        for (Spot s : best) {
            mean = add(mean, s.n);
            middle = add(middle, scale(s.p, 1.0 / best.size()));
        }
        double[] axis = len(mean) < 0.2 * best.size() ? new double[]{0, 0, 1} : norm(mean);
        double[] ref = Math.abs(axis[1]) < 0.9 ? new double[]{0, 1, 0} : new double[]{1, 0, 0};
        double[] u = norm(cross(ref, axis)), v = cross(axis, u), m = middle;
        return best.stream().sorted(Comparator.comparingDouble(s -> Math.atan2(dot(sub(s.p, m), v), dot(sub(s.p, m), u))))
            .map(s -> new double[][]{s.p, s.n}).toList();
    }

    /** Groups that look the same way; last, all of them together. */
    private static List<List<Spot>> directions(List<Spot> all) {
        List<List<Spot>> groups = new ArrayList<>();
        for (Spot s : all) {
            List<Spot> mine = null;
            for (List<Spot> g : groups) {
                if (dot(g.getFirst().n, s.n) > 0.97) {
                    mine = g;
                    break;
                }
            }
            if (mine == null) {
                groups.add(mine = new ArrayList<>());
            }
            mine.add(s);
        }
        groups.sort(Comparator.comparingInt((List<Spot> g) -> -g.size()));
        List<List<Spot>> out = new ArrayList<>(groups.subList(0, Math.min(16, groups.size())));
        out.add(all);
        return out;
    }

    /** As many of them as wanted, as far from each other as possible. */
    private static List<Spot> spread(List<Spot> from, int count) {
        int n = from.size();
        int[] chosen = new int[count];
        double[] gap = new double[n];
        Arrays.fill(gap, 1e9);
        double[] middle = new double[3];
        for (Spot s : from) {
            middle = add(middle, scale(s.p, 1.0 / n));
        }
        int first = 0;
        for (int i = 0; i < n; i++) {
            if (len(sub(from.get(i).p, middle)) > len(sub(from.get(first).p, middle)) + 1e-6) {
                first = i;
            }
        }
        chosen[0] = first;
        for (int k = 1; k < count; k++) {
            int far = 0;
            for (int i = 0; i < n; i++) {
                gap[i] = Math.min(gap[i], len(sub(from.get(i).p, from.get(chosen[k - 1]).p)));
                if (gap[i] > gap[far]) {
                    far = i;
                }
            }
            chosen[k] = far;
        }
        for (int round = 0; round < 12; round++) {
            boolean moved = false;
            for (int k = 0; k < count; k++) {
                int best = chosen[k];
                double most = gapOf(from, chosen, k, chosen[k]);
                for (int i = 0; i < n; i++) {
                    double g = gapOf(from, chosen, k, i);
                    if (g > most + 1e-6) {
                        most = g;
                        best = i;
                    }
                }
                moved |= best != chosen[k];
                chosen[k] = best;
            }
            if (!moved) {
                break;
            }
        }
        List<Spot> out = new ArrayList<>();
        for (int i : chosen) {
            out.add(from.get(i));
        }
        return out;
    }

    private static double gapOf(List<Spot> from, int[] chosen, int skip, int i) {
        double gap = 1e9;
        for (int k = 0; k < chosen.length; k++) {
            if (k != skip) {
                gap = Math.min(gap, len(sub(from.get(i).p, from.get(chosen[k]).p)));
            }
        }
        return gap;
    }

    // ------------------------------------------------------------------ models: z points out of the hole, the head has a radius of 1

    private static EngineBuilder builder(String mat) {
        EngineBuilder b = new EngineBuilder();
        b.mat(mat, 1);
        return b;
    }

    /** A cheese head with a slot. */
    static Mesh screw() {
        EngineBuilder b = builder("steel_light");
        b.lathe(new double[][]{{-3.2, 0.42}, {0, 0.42}}, 6, true, false, false, 0);
        b.lathe(new double[][]{{0, 1.0}, {0.55, 1.0}, {0.75, 0.75}}, 10, false, true, false, 0);
        b.mat("black", 1);
        b.box(-0.72, -0.13, 0.70, 0.72, 0.13, 0.77);
        return b.mesh;
    }

    /** A hexagon head on a washer. */
    static Mesh bolt() {
        EngineBuilder b = builder("steel_light");
        b.lathe(new double[][]{{-3.6, 0.48}, {0, 0.48}}, 6, true, false, false, 0);
        b.lathe(new double[][]{{0, 1.15}, {0.14, 1.15}}, 12, false, true, false, 0);
        b.mat("steel", 1);
        b.lathe(new double[][]{{0.14, 0.95}, {0.80, 0.95}, {0.90, 0.80}}, 6, false, true, false, 0);
        return b.mesh;
    }

    /** A nut on a threaded end. */
    static Mesh stud() {
        EngineBuilder b = builder("steel_light");
        b.lathe(new double[][]{{-3.6, 0.52}, {0, 0.52}}, 6, true, false, false, 0);
        b.lathe(new double[][]{{0, 1.2}, {0.14, 1.2}}, 12, false, true, false, 0);
        b.lathe(new double[][]{{0.9, 0.50}, {1.5, 0.50}, {1.6, 0.40}}, 8, false, true, false, 0);
        b.mat("brass", 1);
        b.lathe(new double[][]{{0.14, 1.0}, {0.95, 1.0}, {1.05, 0.85}}, 6, false, true, false, 0);
        return b.mesh;
    }

    /** All fasteners of these steps, to look at. */
    static void draw(EngineBuilder b, Map<String, Row> rows, String part, String mat) {
        Row row = rows.get(part);
        if (row == null) {
            return;
        }
        b.mat(mat, 1);
        for (List<double[][]> place : row.at) {
            for (double[][] f : place) {
                b.rod(f[0], add(f[0], scale(f[1], row.size * 1.1)), row.size, 6, true);
            }
        }
    }
}
