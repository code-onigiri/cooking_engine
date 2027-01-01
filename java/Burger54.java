package cooking.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Sesame cheeseburger drawn on the 32-texel serving grid; +Z is south, the ground is y=0.
 * Every part of the snapshot becomes one or more blocks carrying that part's token, so the
 * meal's bite clipping and mass accounting keep working. Layers follow the session order. */
public final class Burger54 {
    private static final int N = 32;
    private static final int CX = 16, CZ = 16;
    private static final Set<String> GREENS = Set.of(
        "jp06312", "jp06061", "jp06062", "jp06080", "jp06333", "jp06403", "jp06404", "jp06064",
        "jp06283", "jp06284", "lettuce", "cabbage");
    private static final Set<String> TOMATOES = Set.of(
        "tomato", "jp06182", "jp06183", "jp06391", "jp06370");
    private static final Set<String> CHEESES = Set.of(
        "cheese", "jp13031", "jp13032", "jp13033", "jp13034", "jp13035", "jp13036", "jp13037",
        "jp13038", "jp13039", "jp13040", "jp13041", "jp13055", "jp13056", "jp13057", "jp13058");
    private static final Set<String> PICKLES = Set.of("pickle", "jp06070", "jp06143");
    private static final Set<String> ONIONS = Set.of("onion", "leek", "chive");
    private static final Set<String> PEAS = Set.of("pea", "peas", "jp06023");
    private static final Set<String> CARROTS = Set.of("carrot", "jp06214");
    private static final Set<String> PORK = Set.of("pork", "ham", "bacon", "sausage", "jp11183", "jp11186");

    private enum Kind { BUN, LETTUCE, TOMATO, CHEESE, PICKLE, ONION, PEA, CARROT, POTATO, EGG, BEEF, CHICKEN, PORK, MINCE, SAUCE, EXTRA }

    private static final class Layer {
        final CookingEngine.Part part;
        final Kind kind;
        final int role; // 0 bottom bun, 1 filling, 2 middle bread, 3 crown
        int h;
        final int minH;
        Layer(CookingEngine.Part part, Kind kind, int role, int h, int minH) {
            this.part = part; this.kind = kind; this.role = role; this.h = h; this.minH = minH;
        }
    }

    private Burger54() {}

    public static void draw(CurryModel m, CookingEngine.Snapshot frame) {
        if (m == null || frame == null) return;
        List<CookingEngine.Part> parts = frame.parts();
        if (parts == null || parts.isEmpty()) return;

        List<CookingEngine.Part> buns = new ArrayList<>();
        double bunMass = 0;
        for (CookingEngine.Part p : parts) {
            if (kind(p) == Kind.BUN) { buns.add(p); bunMass += p.massMg() / 1000.0; }
        }
        int bunCount = buns.size();
        double avgBun = bunCount == 0 ? 40.0 : bunMass / bunCount;
        int bunR = clamp((int) Math.round(7 + 5 * Math.cbrt(avgBun / 40.0)), 8, 14);

        CookingEngine.Part bottom = null, top = null;
        double bottomG = 0, topG = 0;
        if (bunCount == 1) {
            bottom = top = buns.get(0);
            bottomG = bottom.massMg() / 1000.0 * 0.45;
            topG = top.massMg() / 1000.0 * 0.55;
        } else if (bunCount >= 2) {
            bottom = buns.get(0);
            top = buns.get(bunCount - 1);
            bottomG = bottom.massMg() / 1000.0;
            topG = top.massMg() / 1000.0;
        }

        List<Layer> layers = new ArrayList<>();
        if (bottom != null)
            layers.add(new Layer(bottom, Kind.BUN, 0, clamp((int) Math.round(1 + bottomG / 14.0), 2, 6), 2));
        for (CookingEngine.Part p : parts) {
            if (p == bottom || p == top) continue;
            Kind k = kind(p);
            if (k == Kind.BUN)
                layers.add(new Layer(p, k, 2, clamp((int) Math.round(1 + p.massMg() / 16000.0), 1, 4), 1));
            else
                layers.add(new Layer(p, k, 1, fillH(p, k), 1));
        }
        if (top != null)
            layers.add(new Layer(top, Kind.BUN, 3, clamp((int) Math.round(2 + topG / 14.0), 3, 7), 2));

        int total = 0;
        for (Layer l : layers) total += l.h;
        while (total > N) {
            Layer tall = null;
            for (Layer l : layers) if (l.h > l.minH && (tall == null || l.h > tall.h)) tall = l;
            if (tall == null) break;
            tall.h--; total--;
        }
        while (total > N) {
            Layer tall = null;
            for (Layer l : layers) if (l.h > 1 && (tall == null || l.h > tall.h)) tall = l;
            if (tall == null) break;
            tall.h--; total--;
        }

        Painter g = new Painter(m);
        int cursor = 0;
        int prevR = bunR;
        for (Layer l : layers) {
            if (cursor >= N) break;
            m.token = l.part.token();
            int y = cursor;
            if (l.role == 0) {
                disc(g, "bun", 17, y, CX, CZ, bunR, bunR, l.h);
                prevR = bunR;
            } else if (l.role == 3) {
                crown(g, y, bunR, l.h);
            } else if (l.role == 2) {
                int r = Math.max(3, Math.min(bunR - 1, prevR));
                disc(g, "bread", 17, y, CX, CZ, r, r, l.h);
                prevR = r;
            } else {
                prevR = filling(g, l, y, bunR, prevR);
            }
            cursor = y + l.h;
        }
    }

    // ---- ingredient classification ------------------------------------------------------

    static boolean bun(CookingEngine.Part p) { return kind(p)==Kind.BUN; }
    private static Kind kind(CookingEngine.Part p) {
        if (p.main()) return Kind.SAUCE;
        Kind k = byKey(p.product());
        if (k != null) return k;
        for (String in : p.inputs()) {
            k = byKey(in);
            if (k != null) return k;
        }
        return Kind.EXTRA;
    }

    private static Kind byKey(String k) {
        if (k == null) return null;
        if (CookingEngine.hasRole(k,"loaf")) return Kind.BUN;
        if (GREENS.contains(k)) return Kind.LETTUCE;
        if (TOMATOES.contains(k)) return Kind.TOMATO;
        if (CHEESES.contains(k)) return Kind.CHEESE;
        if (PICKLES.contains(k)) return Kind.PICKLE;
        if (ONIONS.contains(k)) return Kind.ONION;
        if (PEAS.contains(k)) return Kind.PEA;
        if (CARROTS.contains(k)) return Kind.CARROT;
        if (PORK.contains(k)) return Kind.PORK;
        return switch (k) {
            case "potato" -> Kind.POTATO;
            case "egg" -> Kind.EGG;
            case "beef" -> Kind.BEEF;
            case "chicken" -> Kind.CHICKEN;
            case "mince" -> Kind.MINCE;
            default -> null;
        };
    }

    private static int fillH(CookingEngine.Part p, Kind k) {
        double mm = p.mm(), mass = p.massMg() / 1000.0;
        return switch (k) {
            case LETTUCE -> clamp((int) Math.round(mm / 4.0), 1, 2);
            case TOMATO -> Math.max(clamp((int) Math.round(mm / 7.0), 1, 2), mass >= 15 ? 2 : 1);
            case CHEESE -> (mm >= 14 && mass >= 40) ? 2 : 1;
            case PICKLE, ONION, PEA, SAUCE -> 1;
            case CARROT, POTATO, EXTRA -> clamp((int) Math.round(mm / 5.0), 1, 2);
            case EGG -> 2;
            case BEEF, CHICKEN, PORK, MINCE -> {
                int h = clamp((int) Math.round(mm / 4.0), 2, 6);
                if (mass >= 180) h++;
                if (mass < 35) h--;
                if (p.cut().equals("slice") || p.cut().equals("julienne")) h = Math.min(h, 2);
                yield clamp(h, 1, 6);
            }
            default -> 1;
        };
    }

    // ---- layer drawing ------------------------------------------------------------------

    /** Draws one filling layer at y and returns the radius its top surface offers the next layer. */
    private static int filling(Painter g, Layer l, int y, int bunR, int prevR) {
        CookingEngine.Part p = l.part;
        double mass = p.massMg() / 1000.0;
        switch (l.kind) {
            case LETTUCE -> {
                int r = Math.max(4, Math.min(bunR, prevR));
                disc(g, "lettuce", 20, y, CX, CZ, r, r, l.h);
                int count = clamp((int) Math.round(mass / 2.0), 3, 8);
                fringe(g, y, l.h, r, count, p.token().hashCode());
                return r;
            }
            case TOMATO -> {
                int want = clamp((int) Math.round(bunR * (0.7 + 0.3 * Math.cbrt(mass / 25.0))), 5, bunR);
                int r = Math.min(want, prevR);
                if (l.h >= 2) {
                    disc(g, "tomato", 14, y, CX, CZ, r, r, 1);
                    disc(g, "tomato", 14, y + 1, CX, CZ, r, r, 1);
                    return r;
                }
                disc(g, "tomato", 14, y, CX, CZ, r, r, 1);
                return r;
            }
            case CHEESE -> {
                int r = Math.max(3, prevR);
                disc(g, "cheese", 19, y, CX, CZ, r, r, l.h);
                boolean warm = p.tempC() >= 45;
                int count = clamp((int) Math.round(mass / 8.0) + (warm ? 1 : 0), 2, 8);
                int len = clamp(3 + (mass >= 40 ? 1 : 0) + (warm ? 1 : 0), 3, 5);
                drips(g, y + l.h - 1, r, count, len);
                return r;
            }
            case BEEF, CHICKEN, PORK, MINCE -> {
                int want = clamp((int) Math.round(bunR * (0.65 + 0.35 * Math.cbrt(mass / 110.0))), 5, bunR);
                int r = Math.min(want, prevR);
                int tile = pattyTile(p, l.kind);
                if (l.h >= 2) {
                    disc(g, "patty", tile, y, CX, CZ, r, r, l.h - 1);
                    int r2 = Math.max(3, r - 1);
                    disc(g, "patty", tile, y + l.h - 1, CX, CZ, r2, r2, 1);
                    return r2;
                }
                disc(g, "patty", tile, y, CX, CZ, r, r, 1);
                return r;
            }
            case PICKLE -> {
                boolean[][] below = g.top(y - 1), base = footprint(CX, CZ, prevR);
                int sr = clamp((int) Math.round(prevR * 0.32), 2, 4);
                int off = Math.max(sr, prevR - sr - 1);
                boolean any = false;
                if (prevR >= sr * 2 + 2) {
                    any |= smallDisc(g, "pickle", 10, y, CX - off, CZ + 1, sr, below, base);
                    any |= smallDisc(g, "pickle", 10, y, CX + off, CZ - 1, sr, below, base);
                }
                if (!any) any = smallDisc(g, "pickle", 10, y, CX, CZ, sr, below, base);
                if (!any) disc(g, "pickle", 10, y, CX, CZ, prevR, prevR, 1);
                return prevR;
            }
            case ONION -> {
                boolean[][] below = g.top(y - 1), base = footprint(CX, CZ, prevR);
                int sr = clamp((int) Math.round(prevR * 0.28), 2, 3);
                int off = Math.max(sr * 2, prevR - sr - 1);
                boolean any = false;
                any |= smallDisc(g, "onion", 11, y, CX - off, CZ + 1, sr, below, base);
                any |= smallDisc(g, "onion", 11, y, CX + off, CZ - 1, sr, below, base);
                any |= smallDisc(g, "onion", 11, y, CX, CZ + off, sr, below, base);
                if (!any) disc(g, "onion", 11, y, CX, CZ, prevR, prevR, 1);
                return prevR;
            }
            case PEA -> {
                boolean[][] below = g.top(y - 1), base = footprint(CX, CZ, prevR);
                int count = clamp((int) Math.round(mass / 3.0), 2, 6);
                int k = Math.max(2, prevR - 3);
                int[][] spots = {{k, 2}, {-k, 3}, {k - 2, -k + 1}, {-k + 2, -k + 2}, {1, k}, {-2, -k}};
                int placed = 0;
                for (int i = 0; i < spots.length && placed < count; i++) {
                    int x = CX + spots[i][0], z = CZ + spots[i][1];
                    if (peaBox(g, x, y, z, below, base)) placed++;
                }
                if (placed == 0 && !peaBox(g, CX - 1, y, CZ - 1, below, base))
                    disc(g, "pea", 9, y, CX, CZ, prevR, prevR, 1);
                return prevR;
            }
            case EGG -> {
                int r = Math.max(3, prevR);
                for (int i = 0; i < l.h; i++) {
                    if (i == l.h - 1) discHole(g, "egg", 23, 24, y + i, CX, CZ, r, r >= 4 ? 2 : 1);
                    else disc(g, "egg", 23, y + i, CX, CZ, r, r, 1);
                }
                return r;
            }
            case SAUCE -> {
                int r = Math.max(3, prevR - 1);
                disc(g, "sauce", sauceTile(p), y, CX, CZ, r, r, l.h);
                return r;
            }
            default -> {
                int r = clamp((int) Math.round(prevR * (0.55 + 0.45 * Math.cbrt(mass / 25.0))), 3, prevR);
                disc(g, "topping", fillingTile(l.kind, p), y, CX, CZ, r, r, l.h);
                return r;
            }
        }
    }

    private static int pattyTile(CookingEngine.Part p, Kind k) {
        if (p.brown() >= 65) return 6;
        if (p.brown() >= 7) return 5;
        return switch (k) {
            case CHICKEN -> 12;
            case PORK -> 13;
            case BEEF -> (p.cut().equals("slice") || p.cut().equals("julienne")) ? 4 : 18;
            default -> 18;
        };
    }

    private static int fillingTile(Kind k, CookingEngine.Part p) {
        return switch (k) {
            case CARROT -> 7;
            case POTATO -> 8;
            default -> {
                for (String in : p.inputs()) {
                    switch (in) {
                        case "rice", "grain": yield 2;
                        case "noodle", "pasta": yield 22;
                        case "fish", "tofu", "cream", "jp17042": yield 31;
                        case "butter", "oil": yield 29;
                        default: break;
                    }
                }
                yield 31;
            }
        };
    }

    private static int sauceTile(CookingEngine.Part p) {
        int tile = 31;
        for (String in : p.inputs()) {
            switch (in) {
                case "oil", "butter": return 29;
                case "soy", "miso": return 21;
                case "tomato": tile = 14; break;
                case "jp17042", "cream", "milk", "yogurt": return 31;
                default: break;
            }
        }
        return tile;
    }

    /** Stepped dome: consecutive equal radii share one box height. Tile 16 carries the sesame. */
    private static void crown(Painter g, int y, int R, int h) {
        int depth = clamp(R - 6, 2, 6);
        int[] rad = new int[h];
        for (int i = 0; i < h; i++) {
            double t = h == 1 ? 0 : i / (double) (h - 1);
            rad[i] = Math.max(4, R - (int) Math.round(depth * Math.pow(t, 1.6)));
        }
        int i = 0;
        while (i < h) {
            int j = i;
            while (j + 1 < h && rad[j + 1] == rad[i]) j++;
            int rr = Math.min(rad[i], R);
            disc(g, "bun", 16, y + i, CX, CZ, rr, rr, j - i + 1);
            i = j + 1;
        }
    }

    // ---- stepped discs, frills and drips ------------------------------------------------

    private static final class Painter {
        final CurryModel m;
        final boolean[][][] used = new boolean[N][N][N];
        Painter(CurryModel m) { this.m = m; }

        boolean free(int x, int y, int z, int w, int h, int d) {
            if (x < 0 || y < 0 || z < 0 || w <= 0 || h <= 0 || d <= 0
                || x + w > N || y + h > N || z + d > N) return false;
            for (int i = x; i < x + w; i++)
                for (int j = y; j < y + h; j++)
                    for (int k = z; k < z + d; k++)
                        if (used[i][j][k]) return false;
            return true;
        }

        boolean put(String name, int tile, int x, int y, int z, int w, int h, int d) {
            if (!free(x, y, z, w, h, d)) return false;
            m.box(name, tile, x, y, z, w, h, d);
            for (int i = x; i < x + w; i++)
                for (int j = y; j < y + h; j++)
                    for (int k = z; k < z + d; k++)
                        used[i][j][k] = true;
            return true;
        }

        /** Occupied cells of one y level. */
        boolean[][] top(int y) {
            boolean[][] fp = new boolean[N][N];
            if (y < 0 || y >= N) return fp;
            for (int x = 0; x < N; x++)
                for (int z = 0; z < N; z++)
                    fp[x][z] = used[x][y][z];
            return fp;
        }
    }

    /** Merged row spans {x,w,z,d} of a stepped ellipse centered between (cx,cz). */
    private static List<int[]> rows(int cx, int cz, int rx, int rz) {
        List<int[]> out = new ArrayList<>();
        if (rx <= 0 || rz <= 0) return out;
        int runHw = -1, runZ = 0, runLen = 0;
        for (int z = cz - rz; z < cz + rz; z++) {
            double dz = z + 0.5 - cz;
            double t = 1.0 - (dz * dz) / ((double) rz * rz);
            // Snap half-widths to even texels so a 24-wide disc needs 9 spans, not 15.
            int hw = t <= 0 ? 0 : Math.min(rx, ((int) Math.round(Math.sqrt(t) * rx) + 1) & ~1);
            if (hw <= 0) {
                if (runLen > 0) { out.add(new int[]{cx - runHw, 2 * runHw, runZ, runLen}); runLen = 0; }
            } else if (hw == runHw && z == runZ + runLen) {
                runLen++;
            } else {
                if (runLen > 0) out.add(new int[]{cx - runHw, 2 * runHw, runZ, runLen});
                runHw = hw; runZ = z; runLen = 1;
            }
        }
        if (runLen > 0) out.add(new int[]{cx - runHw, 2 * runHw, runZ, runLen});
        return out;
    }

    private static boolean disc(Painter g, String name, int tile, int y, int cx, int cz, int rx, int rz, int h) {
        List<int[]> rs = rows(cx, cz, rx, rz);
        for (int[] r : rs) if (!g.free(r[0], y, r[2], r[1], h, r[3])) return false;
        for (int[] r : rs) g.put(name, tile, r[0], y, r[2], r[1], h, r[3]);
        return true;
    }

    /** A small slice inside the structural footprint that touches the layer below in at least one cell. */
    private static boolean smallDisc(Painter g, String name, int tile, int y, int cx, int cz, int r,
                                     boolean[][] below, boolean[][] base) {
        List<int[]> rs = rows(cx, cz, r, r);
        boolean touch = false;
        for (int[] row : rs)
            for (int x = row[0]; x < row[0] + row[1]; x++)
                for (int z = row[2]; z < row[2] + row[3]; z++) {
                    if (x < 0 || x >= N || z < 0 || z >= N || !base[x][z]) return false;
                    if (below[x][z]) touch = true;
                }
        if (!touch) return false;
        for (int[] row : rs) if (!g.free(row[0], y, row[2], row[1], 1, row[3])) return false;
        for (int[] row : rs) g.put(name, tile, row[0], y, row[2], row[1], 1, row[3]);
        return true;
    }

    private static boolean peaBox(Painter g, int x, int y, int z, boolean[][] below, boolean[][] base) {
        boolean touch = false;
        for (int i = x; i < x + 2; i++)
            for (int k = z; k < z + 2; k++) {
                if (i < 0 || i >= N || k < 0 || k >= N || !base[i][k]) return false;
                if (below[i][k]) touch = true;
            }
        return touch && g.put("pea", 9, x, y, z, 2, 1, 2);
    }

    /** A disc whose central square is replaced by a second tile (fried egg yolk). */
    private static boolean discHole(Painter g, String name, int tile, int core, int y, int cx, int cz, int r, int half) {
        List<int[]> rs = rows(cx, cz, r, r);
        int hx0 = cx - half, hx1 = cx + half, hz0 = cz - half, hz1 = cz + half;
        int[] hw = new int[2 * r];
        for (int[] row : rs)
            for (int z = row[2]; z < row[2] + row[3]; z++) hw[z - (cz - r)] = row[1] / 2;
        List<int[]> rects = new ArrayList<>();
        for (int z = cz - r; z < cz + r; z++) {
            int h = hw[z - (cz - r)];
            if (h <= 0) continue;
            int x0 = cx - h, x1 = cx + h;
            if (z >= hz0 && z < hz1) {
                addRect(rects, x0, Math.min(hx0, x1), z);
                addRect(rects, Math.max(hx1, x0), x1, z);
            } else addRect(rects, x0, x1, z);
        }
        for (int[] rc : rects) if (!g.free(rc[0], y, rc[2], rc[1] - rc[0], 1, rc[3])) return false;
        if (!g.free(hx0, y, hz0, 2 * half, 1, 2 * half)) return false;
        for (int[] rc : rects) g.put(name, tile, rc[0], y, rc[2], rc[1] - rc[0], 1, rc[3]);
        g.put(name, core, hx0, y, hz0, 2 * half, 1, 2 * half);
        return true;
    }

    private static void addRect(List<int[]> rects, int x0, int x1, int z) {
        if (x1 <= x0) return;
        if (!rects.isEmpty()) {
            int[] last = rects.get(rects.size() - 1);
            if (last[0] == x0 && last[1] == x1 && last[2] + last[3] == z) { last[3]++; return; }
        }
        rects.add(new int[]{x0, x1, z, 1});
    }

    private static boolean[][] footprint(int cx, int cz, int r) {
        boolean[][] fp = new boolean[N][N];
        for (int[] row : rows(cx, cz, r, r))
            for (int x = row[0]; x < row[0] + row[1]; x++)
                for (int z = row[2]; z < row[2] + row[3]; z++) fp[x][z] = true;
        return fp;
    }

    private static boolean inside(boolean[][] fp, int x, int z, int w, int d) {
        if (x < 0 || z < 0 || x + w > N || z + d > N) return false;
        for (int i = x; i < x + w; i++)
            for (int k = z; k < z + d; k++)
                if (!fp[i][k]) return false;
        return true;
    }

    private static boolean outside(boolean[][] fp, int x, int z) {
        return x >= 0 && x < N && z >= 0 && z < N && !fp[x][z];
    }

    /** Outermost footprint cell with an empty face-neighbour toward (dx,dz), returned as that neighbour.
     * Diagonal directions step along x so the result always shares a face with the footprint. */
    private static int[] edge(boolean[][] fp, List<int[]> rs, int cx, int cz, int dx, int dz) {
        int bx = -1, bz = -1, best = Integer.MIN_VALUE;
        for (int[] row : rs) {
            for (int x = row[0]; x < row[0] + row[1]; x++) {
                for (int z = row[2]; z < row[2] + row[3]; z++) {
                    int nx = x + dx, nz = (dx != 0 && dz != 0) ? z : z + dz;
                    if (!outside(fp, nx, nz)) continue;
                    int score = (x - cx) * dx + (z - cz) * dz;
                    if (score > best) { best = score; bx = nx; bz = nz; }
                }
            }
        }
        return bx < 0 ? null : new int[]{bx, bz};
    }

    /** Wavy lettuce tabs around the rim: some droop one unit over the bun, widths vary. */
    private static int fringe(Painter g, int y, int h, int r, int count, int seed) {
        List<int[]> rs = rows(CX, CZ, r, r);
        boolean[][] fp = footprint(CX, CZ, r);
        int[][] dirs = {{-1, 1}, {1, 1}, {1, 0}, {0, 1}, {-1, 0}, {1, -1}, {-1, -1}, {0, -1}};
        int placed = 0;
        for (int i = 0; i < dirs.length && placed < count; i++) {
            int dx = dirs[i][0], dz = dirs[i][1];
            int[] e = edge(fp, rs, CX, CZ, dx, dz);
            if (e == null) continue;
            int bx = e[0], bz = e[1];
            boolean droop = ((seed >> (i & 15)) & 1) == 0;
            int y0 = droop ? Math.max(0, y - 1) : y;
            int hh = droop ? h + 1 - (y - y0) : h;
            int tx, tz;
            if (dx != 0 && dz != 0) { tx = dx; tz = 0; }
            else if (dx != 0) { tx = 0; tz = 1; }
            else { tx = 1; tz = 0; }
            boolean wide = ((seed >> ((i + 4) & 15)) & 1) == 0;
            boolean ok = false;
            if (wide) {
                if (tx != 0) {
                    int ox = Math.min(bx, bx + tx);
                    if (outside(fp, bx + tx, bz)) ok = g.put("lettuce", 20, ox, y0, bz, 2, hh, 1);
                } else {
                    int oz = Math.min(bz, bz + tz);
                    if (outside(fp, bx, bz + tz)) ok = g.put("lettuce", 20, bx, y0, oz, 1, hh, 2);
                }
            }
            if (!ok) ok = g.put("lettuce", 20, bx, y0, bz, 1, hh, 1);
            if (ok) placed++;
        }
        return placed;
    }

    /** Cheese tongues spilling over the rim and down the layer below, clipped by occupancy. */
    private static int drips(Painter g, int topY, int r, int count, int len) {
        List<int[]> rs = rows(CX, CZ, r, r);
        boolean[][] fp = footprint(CX, CZ, r);
        int[][] dirs = {{1, 1}, {0, 1}, {1, 0}, {-1, 1}, {-1, 0}, {1, -1}, {0, -1}, {-1, -1}};
        int placed = 0;
        for (int i = 0; i < dirs.length && placed < count; i++) {
            int dx = dirs[i][0], dz = dirs[i][1];
            int[] e = edge(fp, rs, CX, CZ, dx, dz);
            if (e == null) continue;
            int bx = e[0], bz = e[1];
            int tx, tz;
            if (dx != 0 && dz != 0) { tx = dx; tz = 0; }
            else if (dx != 0) { tx = 0; tz = 1; }
            else { tx = 1; tz = 0; }
            boolean done = false;
            for (int L = len; L >= 1 && !done; L--) {
                int y0 = topY - L + 1;
                if (y0 < 0) continue;
                if (tx != 0) {
                    int ox = Math.min(bx, bx + tx);
                    if (outside(fp, bx + tx, bz)) done = g.put("cheese", 19, ox, y0, bz, 2, L, 1);
                } else {
                    int oz = Math.min(bz, bz + tz);
                    if (outside(fp, bx, bz + tz)) done = g.put("cheese", 19, bx, y0, oz, 1, L, 2);
                }
                if (!done) done = g.put("cheese", 19, bx, y0, bz, 1, L, 1);
            }
            if (done) placed++;
        }
        return placed;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
