package cooking.engine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** Draws a 32-texel Japanese ramen bowl into a CurryModel from a live snapshot. */
public final class Ramen54 {
    private Ramen54() {}

    private static final Set<String> TOPPINGS = Set.of(
        "pork","chicken","beef","egg","jp06227","jp09004","jp06214","jp06023","jp06143",
        "carrot","potato","pea","pickle","onion","tomato");

    private static final int[][] SCATTER = {
        {0,0},{-2,-2},{2,1},{-1,2},{3,-2},{-3,1},{1,-3},{-2,3},{3,3},{-4,0}
    };

    public static boolean noodle(CookingEngine.Part p) {
        if (p == null) return false;
        if ("noodle".equals(p.product())) return true;
        for (String in : p.inputs()) if (CookingEngine.hasRole(in,"noodle")) return true;
        return false;
    }

    public static void draw(CurryModel m, CookingEngine.Snapshot frame) {
        m.blocks.clear();
        m.token = null;
        bowl(m);
        if (frame == null) return;

        double liquid = 0;
        String liquidToken = null;
        List<CookingEngine.Part> noodleParts = new ArrayList<>();
        List<CookingEngine.Part> solids = new ArrayList<>();
        for (CookingEngine.Part p : frame.parts()) {
            if (p.massMg() <= 0) continue;
            if (p.main()) {
                liquid += p.massMg() / 1000.0;
                if (liquidToken == null) liquidToken = p.token();
            } else if (noodle(p)) {
                noodleParts.add(p);
            } else {
                solids.add(p);
            }
        }

        int liquidTop = 0, half = 0;
        if (liquid > 0) {
            liquidTop = 2 + clamp((int) Math.round(12.0 * liquid / 300.0), 1, 12);
            half = innerHalf(liquidTop - 1);
            m.token = liquidToken != null ? liquidToken : "main";
            ring(m,liquidTop-1,liquidTop,half,0,21);
        }

        int ch = liquid > 0 ? half - 2 : 6;
        int rx = 16 - ch, rz = 16 - ch, size = 2 * ch;
        int[][] top = new int[32][32];
        int baseY = liquid > 0 ? liquidTop : 2;
        for(int x=rx;x<rx+size;x++)java.util.Arrays.fill(top[x],rz,rz+size,baseY);
        if(!noodleParts.isEmpty()){
            var grid=new ServingGrid(new CurryModel(),CurryModel.Kind.RAMEN);
            for(var p:noodleParts)Noodles529.nest(grid.food,p,16,16,baseY,Math.min(ch,8),4,0,1,null,Ware526.PLATE);
            for(var b:grid.model().blocks){
                m.blocks.add(b);
                for(int x=b.x();x<b.x()+b.w();x++)for(int z=b.z();z<b.z()+b.d();z++)
                    top[x][z]=Math.max(top[x][z],b.y()+b.h());
            }
        }

        solids.sort(Comparator.comparingInt(Ramen54::priority)
            .thenComparing(Comparator.comparingLong(CookingEngine.Part::massMg).reversed()));
        for (CookingEngine.Part p : solids) {
            m.token = p.token();
            topping(m, p, top, rx, rz, size);
        }
        m.token = null;
    }

    private static void bowl(CurryModel m) {
        m.token = null;
        m.oval("foot", 1, 8, 0, 8, 16, 2, 16, 2);
        ring(m, 2, 5, 11, 8, 1);
        ring(m, 5, 8, 13, 10, 0);
        ring(m, 8, 11, 14, 11, 1);
        ring(m, 11, 14, 15, 12, 0);
        ring(m, 14, 16, 15, 12, 1);
    }

    private static int span(int radius,int row,int bevel){
        return row>=radius?0:Math.min(radius,2*radius-row-1-bevel);
    }

    private static void ring(CurryModel m, int y0, int y1, int outer, int inner, int tile) {
        int bevel=inner==0?4:6;
        for(int z=16-outer;z<16+outer;){
            int row=Math.max(z-16,15-z);
            int a=span(outer,row,bevel),b=span(inner,row,4);
            int end=z+1;
            while(end<16+outer){
                int next=Math.max(end-16,15-end);
                if(span(outer,next,bevel)!=a||span(inner,next,4)!=b)break;
                end++;
            }
            if(b==0)m.box(inner==0?"broth":"porcelain",tile,16-a,y0,z,2*a,y1-y0,end-z);
            else{
                m.box("porcelain",tile,16-a,y0,z,a-b,y1-y0,end-z);
                m.box("porcelain",tile,16+b,y0,z,a-b,y1-y0,end-z);
            }
            z=end;
        }
    }

    private static int innerHalf(int y) {
        if (y < 5) return 8;
        if (5 <= y && y < 8) return 10;
        if (8 <= y && y < 11) return 11;
        return 12;
    }

    private static String key(CookingEngine.Part p) {
        for (String in : p.inputs()) if (TOPPINGS.contains(in)) return in;
        return p.inputs().isEmpty() ? p.product() : p.inputs().getFirst();
    }

    private static int priority(CookingEngine.Part p) {
        String k = key(p);
        if (k.equals("pork") || k.equals("chicken") || k.equals("beef")) return 0;
        if (k.equals("egg")) return 1;
        if (k.equals("jp09004")) return 2;
        if (k.equals("jp06227")) return 4;
        return 3;
    }

    private static int meatTile(CookingEngine.Part p, int base) {
        if (p.brown() >= 65) return 6;
        if (p.brown() >= 7) return 5;
        return base;
    }

    private static void topping(CurryModel m, CookingEngine.Part p, int[][] top,
                                int rx, int rz, int size) {
        String k = key(p);
        double g = p.massMg() / 1000.0;
        int ch = size / 2;
        String tok = p.token();
        switch (k) {
            case "pork", "chicken", "beef" -> {
                int base = k.equals("pork") ? 27 : k.equals("chicken") ? 12 : 4;
                int tile = meatTile(p, base);
                int w = k.equals("pork") ? 5 : 4, d = 4;
                int n = clamp((int) Math.round(g / 20.0), 1, 3);
                for (int i = 0; i < n; i++) {
                    double tx = switch (i) {
                        case 0 -> 16 - ch + 1;
                        case 1 -> 16 + ch - w - 1;
                        default -> 16 - 2;
                    };
                    double tz = switch (i) {
                        case 0 -> 16 - 3;
                        case 1 -> 16 - 1;
                        default -> 16 + ch - d - 1;
                    };
                    ovalAt(m, top, rx, rz, size, k + "_" + tok + "_" + i, tile, w, d, 1, tx, tz);
                }
            }
            case "egg" -> {
                int n = g >= 15 ? 2 : 1;
                for (int i = 0; i < n; i++) {
                    int w = 5, d = 4;
                    double tx = i == 0 ? 16 - ch + 1 : 16 + ch - w - 1;
                    double tz = i == 0 ? 16 + ch - d - 1 : 16 - ch + 1;
                    int[] pos = place(top, rx, rz, size, w, d, tx, tz);
                    if (pos == null) continue;
                    int x = pos[0], y = pos[1], z = pos[2];
                    m.oval("egg_white_" + tok + "_" + i, 23, x, y, z, w, 1, d, 1);
                    occupy(top, x, z, w, d, y + 1);
                    if (y + 2 <= 32) {
                        int yx = x + (w - 2) / 2, yz = z + (d - 2) / 2;
                        m.box("yolk_" + tok + "_" + i, 24, yx, y + 1, yz, 2, 1, 2);
                        occupy(top, yx, yz, 2, 2, y + 2);
                    }
                }
            }
            case "jp09004" -> {
                int n = g >= 1.5 ? 2 : 1;
                for (int i = 0; i < n; i++) {
                    double tx = i == 0 ? 16 + ch - 6 : 16 - ch + 1;
                    double tz = 16 - ch + 1;
                    boxAt(m, top, rx, rz, size, "nori_" + tok + "_" + i, 25, 5, 1, 4, tx, tz);
                }
            }
            case "jp06227" -> {
                int n = clamp((int) Math.round(g * 2), 1, SCATTER.length);
                for (int i = 0; i < n; i++) {
                    int[] o = SCATTER[i];
                    double tx = 16 + o[0] * ch / 10.0;
                    double tz = 16 + o[1] * ch / 10.0;
                    boxAt(m, top, rx, rz, size, "scallion_" + tok + "_" + i, 26, 1, 1, 1, tx, tz);
                }
            }
            case "jp06214", "carrot" -> bits(m, top, rx, rz, size, "carrot_" + tok, 7, g, 2, 1, 1, 8, 4, ch);
            case "jp06023", "pea" -> bits(m, top, rx, rz, size, "pea_" + tok, 9, g, 1, 1, 1, 2, 8, ch);
            case "jp06143", "pickle" -> bits(m, top, rx, rz, size, "pickle_" + tok, 10, g, 1, 1, 2, 3, 5, ch);
            case "onion" -> bits(m, top, rx, rz, size, "onion_" + tok, 11, g, 2, 1, 1, 8, 4, ch);
            case "tomato" -> bits(m, top, rx, rz, size, "tomato_" + tok, 14, g, 2, 1, 2, 10, 4, ch);
            case "potato" -> bits(m, top, rx, rz, size, "potato_" + tok, 8, g, 2, 1, 2, 15, 3, ch);
            default -> bits(m, top, rx, rz, size, "topping_" + tok, 26, g, 1, 1, 1, 4, 6, ch);
        }
    }

    private static void bits(CurryModel m, int[][] top, int rx, int rz, int size, String name,
                             int tile, double grams, int w, int h, int d, double per, int max, int ch) {
        int n = clamp((int) Math.round(grams / per), 1, max);
        for (int i = 0; i < n; i++) {
            int[] o = SCATTER[i % SCATTER.length];
            double tx = 16 + o[0] * ch / 10.0;
            double tz = 16 + o[1] * ch / 10.0;
            if (w == 1 && d == 1) boxAt(m, top, rx, rz, size, name + "_" + i, tile, w, h, d, tx, tz);
            else ovalAt(m, top, rx, rz, size, name + "_" + i, tile, w, d, 0, tx, tz);
        }
    }

    private static void boxAt(CurryModel m, int[][] top, int rx, int rz, int size, String name,
                              int tile, int w, int h, int d, double tx, double tz) {
        int[] pos = place(top, rx, rz, size, w, d, tx, tz);
        if (pos == null || pos[1] + h > 32) return;
        m.box(name, tile, pos[0], pos[1], pos[2], w, h, d);
        occupy(top, pos[0], pos[2], w, d, pos[1] + h);
    }

    private static void ovalAt(CurryModel m, int[][] top, int rx, int rz, int size, String name,
                               int tile, int w, int d, int corner, double tx, double tz) {
        int[] pos = place(top, rx, rz, size, w, d, tx, tz);
        if (pos == null || pos[1] + 1 > 32) return;
        if (corner > 0 && w > 2 && d > 2)
            m.oval(name, tile, pos[0], pos[1], pos[2], w, 1, d, corner);
        else m.box(name, tile, pos[0], pos[1], pos[2], w, 1, d);
        occupy(top, pos[0], pos[2], w, d, pos[1] + 1);
    }

    /** Lowest free support nearest the target inside the soup/floor square. */
    private static int[] place(int[][] top, int rx, int rz, int size, int w, int d,
                               double tx, double tz) {
        if (w > size || d > size) return null;
        int bx = rx, bz = rz, by = 0;
        double best = Double.POSITIVE_INFINITY;
        int maxX = rx + size - w, maxZ = rz + size - d;
        for (int x = rx; x <= maxX; x++) {
            for (int z = rz; z <= maxZ; z++) {
                int y = 0;
                for (int i = x; i < x + w; i++)
                    for (int j = z; j < z + d; j++) y = Math.max(y, top[i][j]);
                double cost = y * 1000.0 + (x - tx) * (x - tx) + (z - tz) * (z - tz);
                if (cost < best) {
                    best = cost;
                    bx = x;
                    by = y;
                    bz = z;
                }
            }
        }
        return new int[]{bx, by, bz};
    }

    private static void occupy(int[][] top, int x, int z, int w, int d, int value) {
        for (int i = x; i < x + w; i++)
            for (int j = z; j < z + d; j++) top[i][j] = Math.max(top[i][j], value);
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
