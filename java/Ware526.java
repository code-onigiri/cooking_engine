package cooking.engine;

/** The working surface stays at y=3 so knives, contacts and gravity use the same coordinates. */
public enum Ware526 {
    PLATE(2,4000), BOWL(7,950), TRAY(1,450), POT(10,1800),
    SAUCER(3,180,8), SMALL(5,480,11), ROUND(7,900,13), LARGE(9,1600,15),
    JAPANESE(3,500,14), RICEBOWL(6,360,10), DONBURI(9,1100,14), WESTERN(3,650,16),
    SOUP(5,600,15), GLASS(13,320,8), JUBAKO(6,1250,14), PAN(4,800,11), STOCKPOT(12,2200,13),
    SMALL_PAN(3,380,9), LARGE_PAN(6,1400,14), SMALL_POT(8,900,10), LARGE_POT(16,3200,14),
    TEACUP(9,240,8), HIGHBALL(17,440,8), NOODLE_BOWL(11,1450,15), PLATTER(3,1050,16);
    boolean pan(){return this==PAN||this==SMALL_PAN||this==LARGE_PAN;}
    boolean metalPot(){return this==STOCKPOT||this==SMALL_POT||this==LARGE_POT;}
    public final int depth,capacityMl;
    final int radius;
    Ware526(int depth,int capacityMl){this(depth,capacityMl,0);}
    Ware526(int depth,int capacityMl,int radius){this.depth=depth;this.capacityMl=capacityMl;this.radius=radius;}
    private static final Ware526[] SIZES={SAUCER,SMALL,ROUND,LARGE};
    Ware526 fit(long massMg,int x,int z){
        for(var size:SIZES)if(size.radius>=radius&&massMg<=size.capacityMl*1000L&&size.contains(x,z))return size;
        throw new IllegalArgumentException("自動選択できる器に収まりません。量を減らすか中央に寄せてください");
    }
    private boolean fits(CurryModel m){
        for(var b:m.blocks)if(b.token()!=null||b.name().equals("skewer")){
            if(b.y()<3||b.h()<=0||b.h()>32-b.y()||b.d()<=0||b.w()<=0||b.z()<0||b.d()>32-b.z())return false;
            for(int z=b.z();z<b.z()+b.d();z++)
                if(!contains(b.x(),z)||!contains(b.x()+b.w()-1,z))return false;
        }
        return true;
    }
    static Ware526 choose(CurryModel m,CookingEngine.Snapshot frame){
        long mg=frame.activeMg();
        long liquid=0;
        for(var p:frame.parts())if(Liquids511.liquid(p)&&p.coreSet()<.65)liquid+=p.massMg();
        boolean wet=liquid*4>=mg;
        for(var size:SIZES){
            if(!wet&&size.depth>=7)break;
            if(mg<=size.capacityMl*1000L&&size.fits(m))return size;
        }
        var fallback=wet?POT:PLATE;
        Craft59.check(mg<=fallback.capacityMl*1000L&&fallback.fits(m),"器に収まりません。中央に寄せるか量を減らしてください");
        return fallback;
    }
    CurryModel empty(){
        var m=new CurryModel();
        if(this==PLATE){m.porcelain();return m;}
        if(radius>0){
            int clay=switch(this){
                case PAN,SMALL_PAN,LARGE_PAN -> Tools539.DARK;
                case STOCKPOT,SMALL_POT,LARGE_POT -> Tools539.STEEL;
                case JUBAKO -> Tools539.LACQUER;
                case GLASS,HIGHBALL -> Tools539.GLASS;
                case TEACUP -> Tools539.LACQUER;
                default -> 0;
            };
            int band=switch(this){
                case WESTERN,STOCKPOT,SMALL_POT,LARGE_POT -> 0;
                case GLASS,HIGHBALL -> Tools539.GLASS;
                case TEACUP -> Tools539.COPPER;
                case NOODLE_BOWL,JUBAKO -> Tools539.DARK;
                case PLATTER -> Tools539.LACQUER;
                case PAN,SMALL_PAN,LARGE_PAN -> Tools539.STEEL;
                default -> 1;
            };
            int foot=(radius+1)/2;
            if(this==JUBAKO){
                for(int x:new int[]{3,25})for(int z:new int[]{3,25})m.box("foot",band,x,0,z,4,1,4);
            }else if(this==GLASS||this==HIGHBALL)m.oval("foot",clay,9,0,9,14,1,14,4);
            else if(this==RICEBOWL||this==SAUCER||this==DONBURI||this==TEACUP||this==NOODLE_BOWL){
                for(int i=-foot;i<foot;i++){
                    int r=(int)Math.round(Math.sqrt(foot*foot-(i+.5)*(i+.5)));
                    int wall=Math.abs(i+.5)>=foot-1?r:1;
                    for(int x:new int[]{16-r,16+r-wall})m.box("foot",band,x,0,16+i,wall,1,1);
                }
            }else m.oval("foot",band,16-foot,0,16-foot,foot*2,1,foot*2,Math.min(3,foot-1));
            int length=this==JAPANESE?10:this==PLATTER?11:radius;
            for(int z=16-length;z<16+length;z++){
                int edge=lip(z);
                m.box("base",clay,edge,1,z,32-2*edge,2,1);
                int inner=z==16-length||z==15+length?16:inside(z);
                for(int x:new int[]{edge,32-inner}){
                    if(this==JUBAKO){
                        m.box("wall",clay,x,3,z,inner-edge,depth-2,1);
                        m.box("wall",Tools539.COPPER,x,depth+1,z,inner-edge,1,1);
                    }else m.box("wall",clay,x,3,z,inner-edge,depth-1,1);
                    m.box("rim",band,x,2+depth,z,inner-edge,1,1);
                }
            }
            if(pan())m.box("handle",Tools539.WOOD,16+radius,depth+1,14,16-radius,2,4);
            if(metalPot())for(int x:new int[]{0,16+radius})m.box("handle",Tools539.WOOD,x,depth-1,13,16-radius,2,6);
            return m;
        }
        boolean oval=this==BOWL;
        int clay=this==TRAY?Tools539.WOOD:this==POT?Tools539.STEEL:0,band=this==POT?Tools539.DARK:1;
        if(this==TRAY){
            for(int x:new int[]{5,24})m.box("foot",clay,x,0,5,3,1,22);
        }else if(oval)m.oval("foot",band,6,0,8,20,1,16,3);
        else m.box("foot",clay,2,0,3,28,1,26);
        for(int z=1;z<31;){
            int inset=inset(z),end=z+1;
            while(z>1&&end<30&&inset(end)==inset)end++;
            m.box("base",clay,inset,1,z,32-inset*2,2,end-z);
            int width=z==1||z==30?16-inset:Math.max(1,Math.max(inset(z-1),inset(z+1))-inset+1);
            for(int x:new int[]{inset,32-inset-width}){
                if(this==POT){
                    m.box("wall",clay,x,3,z,width,depth-2,end-z);
                    m.box("wall",Tools539.COPPER,x,depth+1,z,width,1,end-z);
                }else if(depth>1)m.box("wall",clay,x,3,z,width,depth-1,end-z);
                m.box("rim",this==TRAY?clay:band,x,2+depth,z,width,1,end-z);
            }
            z=end;
        }
        return m;
    }
    private int lip(int z){
        if(this==JUBAKO)return 2;
        if(this==PLATTER)return 16-(int)Math.round(16*Math.sqrt(1-Math.pow((z-15.5)/11,2)));
        if(this==JAPANESE)return 2+Math.max(0,9-Math.min(z,31-z));
        return 16-(int)Math.round(Math.sqrt(radius*radius-(z-15.5)*(z-15.5)));
    }
    private int inside(int z){
        int width=switch(this){case WESTERN -> 3;case SOUP,JUBAKO -> 2;default -> 1;};
        return Math.min(16,Math.max(lip(z)+width,Math.max(lip(z-1),lip(z+1))));
    }
    boolean deep(){return this==BOWL||radius>0||this==POT;}
    private final java.util.BitSet basin=new java.util.BitSet(1024);
    static {
        // Derive the cavity once from the actual ceramic runs, including stepped corners.
        for(var ware:values())for(var b:ware.empty().blocks){
            if(b.y()!=1&&b.y()!=3)continue;
            for(int z=b.z();z<b.z()+b.d();z++)
                ware.basin.set(32*z+b.x(),32*z+b.x()+b.w(),b.y()==1);
        }
    }
    // Shallow pours build a local puddle rather than filling the whole work surface.
    java.util.BitSet basin(){return deep()?(java.util.BitSet)basin.clone():new java.util.BitSet();}
    boolean contains(int x,int z){
        return x>=0&&x<32&&z>=0&&z<32&&basin.get(32*z+x);
    }
    void checkFit(CurryModel m){
        Craft59.check(fits(m),"器に収まりません。位置や量を変えるか大きい器を使ってください");
    }
    private int inset(int z){
        int edge=Math.min(z,31-z);
        return switch(this){
            case BOWL -> switch(edge){case 1->8;case 2->6;case 3->4;case 4->3;case 5,6->2;case 7,8->1;default->0;};
            case POT -> Math.max(0,4-edge);
            default -> 0;
        };
    }
}
