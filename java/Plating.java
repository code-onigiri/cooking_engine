package cooking.engine;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Free-form plating on the 32-texel serving grid. Blocks are appended to the shared model
 * with the added part's token; ceramics keep their null token. */
final class Plating {
    private Plating() {}

    private static final int N = 32, FLOOR = 3;
    private static final int[] INSET = {8, 6, 4, 3, 2, 2, 1, 1, 0, 0, 0, 0, 0, 0};
    private static final Set<String> GREENS = Set.of(
        "jp06312", "jp06061", "jp06062", "jp06080", "jp06333", "jp06403", "jp06404", "jp06064",
        "jp06283", "jp06284", "jp06072", "jp06077", "jp06095", "jp06159", "jp06239", "jp06276",
        "lettuce", "cabbage", "spinach", "basil");
    private static final Set<String> LIQUID_ROLES = Set.of(
        "water", "stock409", "ketchup", "mayonnaise", "soy", "miso", "vinegar", "curryRoux",
        "oil", "butter", "milk", "cream", "yogurt", "skim", "soyMilk", "jam", "honey", "syrup", "sugar");
    private static final Set<String> MEAT_ROLES = Set.of(
        "beef", "pork", "chicken", "mince", "ham", "bacon", "sausage");

    private enum Form { LOAF, BUN, CHEESE, LEAF, TOMATO, VEGETABLE, MEAT, FISH, EGG, SAUCE, OTHER }

    // Tongs translate an existing piece; generating a new ingredient would undo the knife cut.
    static void relocate(CurryModel dest,CurryModel donor,String source,String token,int x,int z,Ware526 ware){
        relocate(dest,donor,source,token,x,z,ware,0);
    }
    static void relocate(CurryModel dest,CurryModel donor,String source,String token,int x,int z,Ware526 ware,int quarterTurns){
        java.util.List<CurryModel.Block> selected=new java.util.ArrayList<>();
        for(var b:donor.blocks)if(source.equals(b.token()))selected.add(b);
        selected=PlateOps.turned(selected,quarterTurns);
        int left=N,right=0,front=N,back=0,base=N;
        for(var b:selected){
            left=Math.min(left,b.x());right=Math.max(right,b.x()+b.w());
            front=Math.min(front,b.z());back=Math.max(back,b.z()+b.d());
            base=Math.min(base,b.y());
        }
        Craft59.check(left<right,"取り分ける形がありません");
        int dx=x-(left+right)/2,dz=z-(front+back)/2;
        int[] tops=new int[N*N];
        for(var b:dest.blocks)if(b.token()!=null)
            for(int i=b.x();i<b.x()+b.w();i++)for(int j=b.z();j<b.z()+b.d();j++)
                tops[i+N*j]=Math.max(tops[i+N*j],b.y()+b.h());
        int dy=FLOOR-base;
        for(var b:selected)
            for(int i=b.x()+dx;i<b.x()+dx+b.w();i++)for(int j=b.z()+dz;j<b.z()+dz+b.d();j++){
                Craft59.check(ware.contains(i,j),"器の内側に収まる位置を選んでください");
                dy=Math.max(dy,tops[i+N*j]-b.y());
            }
        for(var b:selected){
            Craft59.check(b.y()+dy+b.h()<=N,"積み上げる高さが足りません");
            dest.blocks.add(new CurryModel.Block(b.name(),b.tile(),b.x()+dx,b.y()+dy,b.z()+dz,b.w(),b.h(),b.d(),token,b.loose()));
        }
    }

    static void put(CurryModel m, String action, CookingEngine.Part p, int x, int z,
                    Ware526 ware, java.util.List<CookingEngine.Part> beforeParts, long variation,boolean legacy) {
        if (m == null || p == null) throw new IllegalArgumentException("Missing plate or food");
        if (action == null) throw new IllegalArgumentException("Missing plate action");
        if (x < 0 || x > 31 || z < 0 || z > 31)
            throw new IllegalArgumentException("Plate position must be 0..31");
        if (!ware.contains(x, z)) throw new IllegalArgumentException("Center outside the usable plate");
        if (!action.equals("scoop") && !action.equals("pour") && !action.equals("layer"))
            throw new IllegalArgumentException("Unknown plate action: " + action);

        Info info = new Info(p);
        Canvas c = new Canvas(m,ware);
        String old = m.token;
        m.token = p.token();
        try {
            if((action.equals("scoop")||action.equals("pour"))&&Powder5214.powder(p)){
                Powder5214.place(m,action,p,x,z,ware,beforeParts,variation,tileFor(info,p,action));
                return;
            }
            if(action.equals("layer")&&!p.cut().equals("none")&&!p.inputs().isEmpty()){
                int tile=tileFor(info,p,action);
                var size=CurryModel.piece(p,tile);
                int left=x-size.w()/2,front=z-size.d()/2,y=FLOOR;
                for(int i=left;i<left+size.w();i++)for(int j=front;j<front+size.d();j++){
                    if(!ware.contains(i,j))throw new IllegalArgumentException("Cut piece extends beyond the plate");
                    y=Math.max(y,c.top[i][j]);
                }
                if(y+size.h()>N)throw new IllegalArgumentException("No room for cut piece");
                m.cutPiece(p,tile,left,y,front,size);
                return;
            }
            double grams = Math.max(1.0, p.massMg() / 1000.0);
            if (action.equals("scoop")) scoop(c, x, z, grams, info, p);
            else if (action.equals("pour")) {
                if(pour(c,x,z,grams,info,p,ware,m,beforeParts,legacy))action="film";
            }else layer(c, x, z, grams, info, p, variation);
            if (!c.any) throw new IllegalArgumentException("Plate full; no room for " + action);
            c.emit(m,action);
        } finally {
            m.token = old;
        }
    }

    /** Exact rim-free interior of the porcelain bowl at and above y=4. */
    static boolean inner(int x, int z) {
        int idx = z - 2;
        if (idx < 0 || idx >= 28) return false;
        int a = INSET[Math.min(idx, 27 - idx)];
        int start = idx;
        while (start > 0 && INSET[Math.min(start - 1, 27 - (start - 1))] == a) start--;
        int end = idx + 1;
        while (end < 28 && INSET[Math.min(end, 27 - end)] == a) end++;
        int edge = (start == 0 || end == 28) ? 16 - a : (start < 2 || end > 26) ? 5 : 2;
        int lo = a + edge, hi = 32 - a - edge;
        return x >= lo && x < hi;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static int mix(long seed, int a, int b) {
        long h = seed * 0x9e3779b97f4a7c15L + a * 0x9e3779b9L + b * 0x85ebca6bL;
        h ^= h >>> 33;
        h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33;
        return (int) h;
    }

    private static boolean orangeFish(String k) {
        if (k == null) return false;
        String l = k.toLowerCase(Locale.ROOT);
        if (l.contains("salmon") || l.contains("trout") || l.contains("roe")
            || l.contains("ikura") || l.contains("sake")) return true;
        try {
            if (k.startsWith("jp10")) {
                int n = Integer.parseInt(k.substring(2));
                return (n >= 10126 && n <= 10146) || (n >= 10433 && n <= 10444);
            }
        } catch (NumberFormatException ignored) {}
        return false;
    }

    private static boolean eggplant(String k) {
        if (k == null) return false;
        String l = k.toLowerCase(Locale.ROOT);
        if (l.contains("eggplant") || l.contains("aubergine") || l.contains("nasu")) return true;
        if (k.startsWith("jp0619")&&!k.equals("jp06190")) return true;
        return k.equals("jp06342") || k.equals("jp06343");
    }

    private static final class Info {
        final Set<String> keys = new HashSet<>();
        final Set<String> roles = new HashSet<>(), fams = new HashSet<>();
        final boolean bun, loaf, cheese, tomato, leaf, meat, egg, liquid, fish, mushroom,
            fruit, ham, tofu, purple, orangeFish, rice, crumb;

        private Info(CookingEngine.Part p) {
            this(p.inputs(),p.product(),p.main());
        }
        private Info(List<String> inputs,String product,boolean main) {
            keys.addAll(inputs);
            if(!product.isBlank())keys.add(product);
            for(String k:keys){
                roles.add(CookingEngine.role(k));
                fams.add(CookingEngine.family(k));
            }
            bun = keys.contains("jp01213");
            loaf = roles.contains("loaf");
            cheese = roles.contains("cheese");
            tomato = roles.contains("tomato");
            leaf = roles.contains("cabbage") || roles.contains("basil") || roles.contains("leek")
                || roles.contains("chive") || keys.stream().anyMatch(GREENS::contains);
            meat = fams.contains("meat") || roles.stream().anyMatch(MEAT_ROLES::contains);
            egg = roles.contains("egg") || roles.contains("white") || roles.contains("yolk")
                || fams.contains("egg");
            liquid = main || fams.contains("water") || roles.stream().anyMatch(LIQUID_ROLES::contains);
            fish = fams.contains("fish") || roles.contains("fish");
            mushroom = fams.contains("mushroom") || roles.contains("shiitake") || roles.contains("mushroom");
            fruit = fams.contains("fruit") || roles.contains("jam") || roles.contains("papaya");
            ham = roles.contains("ham") || roles.contains("bacon");
            tofu = roles.contains("tofu") || fams.contains("legume");
            purple = keys.stream().anyMatch(Plating::eggplant);
            orangeFish = keys.stream().anyMatch(Plating::orangeFish);
            rice = roles.contains("rice") || roles.contains("grain");
            crumb = roles.contains("crumb");
        }

    }

    static int layerTile(CookingEngine.Part p){return tileFor(new Info(p),p,"layer");}
    static int fleshTile(CookingEngine.Part p){
        return tileFor(new Info(List.of(p.inputs().getFirst()),"",false),p,"layer");
    }
    private static int tileFor(Info info, CookingEngine.Part p, String action) {
        boolean pour = action.equals("pour");
        if (info.fams.contains("seaweed")) return 25;
        if (info.bun) return 16;
        if (info.purple) return 36;
        if (info.loaf) return 32;
        if (info.crumb) return 32;
        if (info.ham) return 34;
        if (info.tofu) return 35;
        if (info.mushroom) return 37;
        if (info.fruit) return 38;
        if (info.fish) return info.orangeFish ? 46 : 39;
        if (info.egg) return 23;
        if (info.cheese) return 19;
        if (info.tomato) return pour ? 43 : 14;
        if (info.roles.contains("ketchup")) return 43;
        if (info.roles.contains("mayonnaise") || info.roles.contains("mustard")) return 41;
        if (info.roles.contains("soy") || info.roles.contains("miso") || info.roles.contains("vinegar")
            || info.roles.contains("curryRoux")) return 40;
        if (info.roles.contains("basil")) return pour ? 44 : 20;
        if (pour && (info.roles.contains("chive") || info.roles.contains("leek")
            || info.roles.contains("cabbage"))) return 44;
        if (info.roles.contains("water") || info.roles.contains("stock409")
            || info.fams.contains("water")) return 45;
        if (info.roles.contains("milk") || info.roles.contains("cream")
            || info.roles.contains("yogurt") || info.roles.contains("skim")
            || info.roles.contains("soyMilk")) return 42;
        if (info.roles.contains("syrup")) return 40;
        if (info.roles.contains("oil") || info.roles.contains("butter")) return 29;
        if (info.rice) return 2;
        if (info.roles.contains("noodle") || info.roles.contains("pasta")) return 22;
        if (info.roles.contains("carrot")) return 7;
        if (info.roles.contains("potato") || info.roles.contains("sweetPotato")
            || info.roles.contains("starch")) return 8;
        if (info.roles.contains("onion") || info.roles.contains("garlic")
            || info.roles.contains("ginger")) return 11;
        if (info.roles.contains("leek") || info.roles.contains("chive")
            || info.roles.contains("cabbage") || info.roles.contains("basil")) return 20;
        if (info.roles.contains("beef")) return brown(p, 4);
        if (info.roles.contains("chicken")) return brown(p, 12);
        if (info.roles.contains("pork")) return brown(p, 13);
        if (info.roles.contains("mince")) return brown(p, 18);
        if (info.roles.contains("sausage")) return brown(p, 13);
        if (info.roles.contains("flour") || info.roles.contains("wheat")
            || info.roles.contains("riceFlour") || info.roles.contains("sugar")
            || info.roles.contains("honey") || info.roles.contains("sponge")) return 47;
        if (info.roles.contains("kelp")) return 20;
        if (info.fams.contains("meat")) return brown(p, 18);
        if (info.fams.contains("tuber")) return 8;
        if (info.fams.contains("dairy")) return 42;
        if (info.fams.contains("egg")) return 23;
        if (info.fams.contains("legume")) return 35;
        if (info.fams.contains("beverage") || info.fams.contains("seasoning")) return 40;
        if (info.fams.contains("cereal")) return 47;
        if (info.fams.contains("vegetable") && info.leaf) return 20;
        return 47;
    }

    private static int brown(CookingEngine.Part p, int base) {
        if (p.brown() >= 65) return 6;
        if (p.brown() >= 7) return 5;
        return base;
    }

    private static final class Canvas {
        final byte[] vox = new byte[N*N*N];
        final int[][] top = new int[N][N];
        boolean any;

        final Ware526 ware;
        Canvas(CurryModel m,Ware526 ware) {
            this.ware=ware;
            java.util.Arrays.fill(vox,(byte)-1);
            for (int x = 0; x < N; x++)
                for (int z = 0; z < N; z++) top[x][z] = ware.contains(x, z) ? FLOOR : 0;
            for (CurryModel.Block b : m.blocks) {
                if(b.token()==null)continue;
                for(int x=b.x();x<b.x()+b.w();x++)for(int z=b.z();z<b.z()+b.d();z++)
                    top[x][z]=Math.max(top[x][z],b.y()+b.h());
            }
        }

        boolean put(int x, int y, int z, int tile) {
            if (!ware.contains(x,z)||y<top[x][z]||y>=N)return false;
            vox[x+N*(z+N*y)] = (byte)tile;
            if (y + 1 > top[x][z]) top[x][z] = y + 1;
            any = true;
            return true;
        }

        /** Greedy cuboids merge equal-tile cells without changing the voxel shape. */
        void emit(CurryModel m, String action) {
            String name = action + "_layer";
            for (int y = 0; y < N; y++)
                for (int z = 0; z < N; z++)
                    for (int x = 0; x < N; x++) {
                        int base=x+N*(z+N*y);
                        int tile = vox[base];
                        if (tile < 0) continue;
                        int w = 1;
                        while (x + w < N && vox[base+w] == tile) w++;
                        int d = 1;
                        depth:
                        while (z + d < N) {
                            for (int a = 0; a < w; a++)
                                if (vox[base+a+N*d] != tile) break depth;
                            d++;
                        }
                        int h = 1;
                        height:
                        while (y + h < N) {
                            for (int j = 0; j < d; j++)
                                for (int a = 0; a < w; a++)
                                    if (vox[base+a+N*(j+N*h)] != tile) break height;
                            h++;
                        }
                        for (int k = 0; k < h; k++)
                            for (int j = 0; j < d; j++)
                                for (int a = 0; a < w; a++) vox[base+a+N*(j+N*k)] = -1;
                        m.box(name, tile, x, y, z, w, h, d);
                    }
        }
    }

    // ---- scoop: a domed mound whose footprint and height follow the amount -----------------

    private static void scoop(Canvas c, int cx, int cz, double grams, Info info, CookingEngine.Part p) {
        int tile = tileFor(info, p, "scoop");
        int r = clamp((int) Math.round(1.5 + 3.0 * Math.cbrt(grams / 35.0)), 1, 12);
        int hMax = clamp((int) Math.round(1.0 + grams / 35.0), 1, 8);
        int r2 = r * r;
        for (int dz = -r; dz <= r; dz++)
            for (int dx = -r; dx <= r; dx++) {
                int d2 = dx * dx + dz * dz;
                if (d2 > r2) continue;
                int x = cx + dx, z = cz + dz;
                if (!c.ware.contains(x, z)) continue;
                double e = d2 / (double) r2;
                int h = Math.max(1, (int) Math.round(hMax * Math.sqrt(Math.max(0.0, 1.0 - e))));
                if(info.rice&&h>1&&Math.floorMod(x*17+z*31,7)==0)h--;
                int y0 = c.top[x][z];
                if (y0 >= N) continue;
                int hh = Math.min(h, N - y0);
                for (int i = 0; i < hh; i++)
                    if (!c.put(x, y0 + i, z, tile)) break;
            }
    }

    // ---- pour: drapes the terrain and runs over exposed edges ----------------------------

    private static boolean pour(Canvas c,int cx,int cz,double grams,Info info,CookingEngine.Part p,
                             Ware526 ware,CurryModel m,java.util.List<CookingEngine.Part> parts,boolean legacy) {
        int tile=tileFor(info,p,"pour");
        boolean oil=info.roles.contains("oil")||info.roles.contains("butter");
        double viscosity=Phase586.baseViscosity(p,legacy);
        // The frontier can only advance from a wetted cell. Low, nearby columns fill first.
        record Site(int x,int z,double head){}
        var front=new java.util.PriorityQueue<Site>(java.util.Comparator.comparingDouble(Site::head)
            .thenComparingInt(Site::z).thenComparingInt(Site::x));
        boolean[][] visited=new boolean[N][N];
        int[][] surface=new int[N][N];
        for(var part:parts){
            var material=new Info(part);
            int kind=material.loaf||material.bun||material.crumb?1:material.rice?2:material.meat?3:Liquids511.liquid(part)?4:0;
            if(kind==0)continue;
            for(var b:m.blocks)if(part.token().equals(b.token()))for(int a=b.x();a<b.x()+b.w();a++)for(int d=b.z();d<b.z()+b.d();d++)
                if(c.top[a][d]==b.y()+b.h())surface[a][d]=kind;
        }
        boolean film=oil&&surface[cx][cz]==4;
        // A watery broth levels out before it piles up under the pour point.
        double slope=ware.deep()&&Noodles529.broth(p)&&viscosity<.35?.0015:
            (.003+.024*Phase586.tension(p)+.044*viscosity*viscosity)*(1+.16*(ware.depth-2));
        int budget=clamp((int)Math.round(grams*(oil?4:2.8)),4,4096);
        class Frontier {
            void offer(int x,int z,boolean fresh){
                if(!ware.contains(x,z)||fresh&&visited[x][z]||c.top[x][z]>=N)return;
                visited[x][z]=true;
                int distance=(x-cx)*(x-cx)+(z-cz)*(z-cz);
                int kind=surface[x][z];
                double contact=film&&kind!=4?12:kind==1?-1.2:kind==2?-.7:kind==3?.35:0;
                double height=c.top[x][z]-FLOOR;
                double head=height*(1-.64*viscosity)+distance*slope+contact;
                front.add(new Site(x,z,head));
            }
        }
        var fill=new Frontier();fill.offer(cx,cz,true);
        while(!front.isEmpty()&&budget-->0){
            Site s=front.remove();int x=s.x,z=s.z;
            c.put(x,c.top[x][z],z,tile);
            if(surface[x][z]==3&&budget>0){
                // Leave a trail down the exposed side instead of jumping directly to the plate.
                for(int step:new int[]{-1,1,-32,32}){
                    int a=x+step%32,b=z+step/32;
                    if(!ware.contains(a,b)||c.top[a][b]>=c.top[x][z]-2)continue;
                    while(c.top[a][b]<c.top[x][z]-1&&budget>0){c.put(a,c.top[a][b],b,tile);budget--;}
                    break;
                }
            }
            fill.offer(x-1,z,true);fill.offer(x+1,z,true);fill.offer(x,z-1,true);fill.offer(x,z+1,true);
            if(!film)fill.offer(x,z,false);
        }
        return film;
    }

    // ---- layer: profiled solids sharing a level contact plane ----------------------------

    private static void layer(Canvas c, int cx, int cz, double grams, Info info, CookingEngine.Part p, long variation) {
        Form form = formOf(info);
        boolean[][] cand = new boolean[N][N];
        int radius = 0;
        long seed = variation ^ p.token().hashCode();
        boolean whiteOnly=info.roles.contains("white"),yolkOnly=info.roles.contains("yolk");
        boolean steak = form == Form.MEAT && !info.ham && !info.roles.contains("mince")
            && !info.roles.contains("sausage") && (info.roles.contains("beef") || info.roles.contains("pork"));
        double dome = 0;
        switch (form) {
            case LOAF -> {
                int w = clamp((int) Math.round(7 + 9 * Math.cbrt(grams / 45.0)), 5, 22);
                int d = clamp((int) Math.round(w * .88), 4, 20);
                rect(cand, c.ware, cx, cz, w, d, w / 7);
            }
            case BUN -> {
                radius = clamp((int) Math.round(3.5 + 3.0 * Math.cbrt(grams / 50.0)), 3, 11);
                disc(cand, c.ware, cx, cz, radius, false, seed);
            }
            case CHEESE -> {
                int s = clamp((int) Math.round(4 + 3.0 * Math.cbrt(grams / 20.0)), 4, 14);
                rect(cand, c.ware, cx, cz, s, s, 0);
            }
            case LEAF -> {
                radius = clamp((int) Math.round(4 + 3.2 * Math.cbrt(grams / 15.0)), 4, 13);
                disc(cand, c.ware, cx, cz, radius, true, seed);
            }
            case TOMATO -> {
                radius = clamp((int) Math.round(3 + 2.5 * Math.cbrt(grams / 25.0)), 3, 10);
                disc(cand, c.ware, cx, cz, radius, false, seed);
            }
            case VEGETABLE, FISH -> {
                radius = clamp((int)Math.round(3 + 3 * Math.cbrt(grams / 40)), 3, 11);
                if (form == Form.FISH || info.roles.contains("carrot") || info.purple) {
                    // Longitudinal taper; retain the centre line through both ends.
                    int length = radius + 2;
                    double depth = radius * (form == Form.FISH ? .68 : info.purple ? .57 : .42);
                    for (int dx = -length; dx <= length; dx++) {
                        double u = dx / (length + .5);
                        int r = (int)Math.round(depth * (1 - .45*u) * Math.sqrt(1 - u*u));
                        for (int dz = -r; dz <= r; dz++)
                            if (c.ware.contains(cx+dx, cz+dz)) cand[cx+dx][cz+dz] = true;
                    }
                } else disc(cand, c.ware, cx, cz, radius, false, seed);
            }
            case MEAT -> {
                radius = clamp((int) Math.round(4 + 3.3 * Math.cbrt(grams / 60.0)), 4, 12);
                if (steak) organic(cand, c.ware, cx, cz, radius, seed, true);
                else disc(cand, c.ware, cx, cz, radius, false, seed);
            }
            case EGG -> {
                radius = clamp((int) Math.round(4 + 2.5 * Math.cbrt(grams / 30.0)), 4, 10);
                int core = clamp((int)Math.round(radius*.46), 2, 5);
                dome = core*core + .5*core;
                if (yolkOnly) {
                    for (int dx=-core; dx<=core; dx++) for (int dz=-core; dz<=core; dz++)
                        if (dx*dx+dz*dz < dome && c.ware.contains(cx+dx,cz+dz))
                            cand[cx+dx][cz+dz] = true;
                } else organic(cand, c.ware, cx, cz, radius, seed, false);
            }
            case SAUCE -> {
                radius = clamp((int) Math.round(2 + 3.0 * Math.cbrt(grams / 25.0)), 2, 12);
                disc(cand, c.ware, cx, cz, radius, false, seed);
            }
            default -> {
                radius = clamp((int) Math.round(3 + 3.0 * Math.cbrt(grams / 40.0)), 3, 11);
                disc(cand, c.ware, cx, cz, radius, false, seed);
            }
        }

        int y = -1;
        for (int x = 0; x < N; x++)
            for (int z = 0; z < N; z++)
                if (cand[x][z]) y = Math.max(y, c.top[x][z]);
        if (y < FLOOR || y >= N) throw new IllegalArgumentException("Plate full; no room for layer");
        // A slice bridges smaller fillings. Its footprint is not the intersection of every layer.

        int h = Math.min(layerHeight(form, grams, p), N - y);
        if (h < 1) throw new IllegalArgumentException("Plate full; no room for layer");
        boolean[][] border = form == Form.LOAF || steak || form == Form.FISH || form == Form.VEGETABLE
            ? boundary(cand) : null;
        int baseTile = tileFor(info, p, "layer");
        for (int x = 0; x < N; x++)
            for (int z = 0; z < N; z++) {
                if (!cand[x][z]) continue;
                int height=steak && h>2 && border[x][z] && Math.abs(x-cx)+Math.abs(z-cz)>radius+2 ? h-1 : h;
                if(form==Form.EGG&&!whiteOnly){
                    int dx=x-cx,dz=z-cz;
                    // Sample the dome at voxel centres so each successive ring recedes.
                    double rise = dome - dx*dx - dz*dz;
                    if(rise>0)height=Math.min(N-y,h+(int)Math.round(Math.sqrt(rise)));
                }
                if (form == Form.BUN || form == Form.TOMATO) {
                    int dx=x-cx,dz=z-cz;
                    double rise = Math.sqrt(1 - (dx*dx + dz*dz) / (double)(radius*radius));
                    height = 1 + (int)Math.round((h-1)*rise);
                }
                if ((form == Form.LOAF && h>2 || form == Form.VEGETABLE && h>1) && border[x][z])
                    height--;
                for (int i = 0; i < height; i++) {
                    int yy = y + i;
                    int t = switch (form) {
                        case LOAF -> border[x][z] ? 33 : 32;
                        case BUN -> i==height-1 ? 16 : 17;
                        case CHEESE -> 19;
                        case LEAF -> 20;
                        case TOMATO -> 14;
                        case MEAT -> steak && border[x][z] && z>cz ? 41 : baseTile;
                        // Keep flesh through the midplane when flattened to one voxel.
                        case FISH -> (h>2 && i==0 || border[x][z] && z>cz) ? 40 : baseTile;
                        case EGG -> yolkOnly||i>=h?24:23;
                        default -> baseTile;
                    };
                    if (!c.put(x, yy, z, t)) break;
                }
            }
    }

    private static Form formOf(Info info) {
        if (info.bun) return Form.BUN;
        if (info.loaf) return Form.LOAF;
        if (info.cheese) return Form.CHEESE;
        if (info.egg) return Form.EGG;
        if (info.tomato) return Form.TOMATO;
        if (info.leaf) return Form.LEAF;
        if (info.meat) return Form.MEAT;
        if (info.liquid) return Form.SAUCE;
        if (info.fish) return Form.FISH;
        if (info.fams.contains("vegetable") || info.fams.contains("tuber") || info.purple
            || info.roles.contains("carrot") || info.roles.contains("potato") || info.roles.contains("onion"))
            return Form.VEGETABLE;
        return Form.OTHER;
    }

    private static int layerHeight(Form form, double grams, CookingEngine.Part p) {
        int mm = Math.max(0, (int) Math.round(p.mm()));
        return switch (form) {
            case LOAF -> clamp((int) Math.round(1 + grams / 70.0), 1, 4);
            case BUN -> clamp((int)Math.round(1 + 3 * Math.cbrt(grams / 55)), 2, 6);
            case VEGETABLE -> clamp((int)Math.round(1 + 2 * Math.cbrt(grams / 55)), 2, 5);
            case CHEESE -> (grams >= 30 || mm >= 14) ? 2 : 1;
            case LEAF -> (grams >= 80 || mm >= 6) ? 2 : 1;
            case TOMATO -> (grams >= 35 || mm >= 8) ? 2 : 1;
            case MEAT -> clamp((int) Math.round(1 + grams / 70.0 + mm / 35.0), 1, 5);
            case EGG -> grams<95?1:2;
            case SAUCE -> clamp((int) Math.round(1 + grams / 100.0), 1, 3);
            default -> clamp((int) Math.round(1 + grams / 90.0 + mm / 30.0), 1, 4);
        };
    }

    private static void rect(boolean[][] cand, Ware526 ware, int cx, int cz, int w, int d, int corner) {
        int x0 = cx - w / 2, z0 = cz - d / 2;
        for (int i = 0; i < w; i++)
            for (int j = 0; j < d; j++) {
                if (Math.min(i,w-1-i) + Math.min(j,d-1-j) < corner) continue;
                int x = x0 + i, z = z0 + j;
                if (ware.contains(x, z)) cand[x][z] = true;
            }
    }

    private static void disc(boolean[][] cand, Ware526 ware, int cx, int cz, int r, boolean wavy, long seed) {
        int r2 = r * r, outer = (r + 1) * (r + 1);
        for (int dz = -r - 1; dz <= r + 1; dz++)
            for (int dx = -r - 1; dx <= r + 1; dx++) {
                int d2 = dx * dx + dz * dz;
                boolean in = d2 <= r2;
                if (!in && wavy && d2 <= outer && (mix(seed, dx, dz) & 3) == 0) in = true;
                if (!in) continue;
                int x = cx + dx, z = cz + dz;
                if (ware.contains(x, z)) cand[x][z] = true;
            }
    }

    private static void organic(boolean[][] cand, Ware526 ware, int cx, int cz, int r, long seed, boolean steak) {
        int bits = mix(seed, cx, cz);
        double phase = (bits & 255) * (Math.PI / 128);
        double bend = (bits >>> 8 & 255) * (Math.PI / 128);
        int span = (int)Math.ceil(r * 1.26);
        int halfWidth=steak?r+1+(bits>>>16&1):span,halfDepth=steak?r-1:span;
        for (int dz=-span; dz<=span; dz++) for (int dx=-span; dx<=span; dx++) {
            int x=cx+dx, z=cz+dz;
            if (!ware.contains(x,z)) continue;
            if(steak){
                // Keep both axes through the portion centre even after scaling down.
                double u=dx/(halfWidth+.45),v=dz/(halfDepth+.45);
                double pinch=.32*u*v*Math.sin(phase+3*u)+.24*v*u*u*Math.cos(bend);
                cand[x][z]=Math.abs(dx)<=halfWidth&&Math.abs(dz)<=halfDepth&&
                        u*u*u*u+v*v*v*v+.32*u*u*v*v+pinch<=1;
            }else{
                double a = Math.atan2(dz,dx) - phase;
                double edge = 1 + .07*Math.cos(2*a) + .11*Math.sin(3*a+bend) + .08*Math.cos(5*a);
                cand[x][z] = dx*dx+dz*dz <= r*r*edge*edge;
            }
        }
    }

    private static boolean[][] boundary(boolean[][] m) {
        boolean[][] b = new boolean[N][N];
        for (int x = 0; x < N; x++)
            for (int z = 0; z < N; z++) {
                if (!m[x][z]) continue;
                if (x == 0 || x == N - 1 || z == 0 || z == N - 1
                    || !m[x - 1][z] || !m[x + 1][z] || !m[x][z - 1] || !m[x][z + 1])
                    b[x][z] = true;
            }
        return b;
    }
}
