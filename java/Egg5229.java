package cooking.engine;

import java.util.*;
import cooking.engine.CookingEngine.Part;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Egg-specific structure and setting rules shared by plating, preparation and heat. */
final class Egg5229 {
    private static final double WHITE_SET=.32,YOLK_SET=.72,YOLK_SHARE=.34;
    private static final int[] NEIGHBORS={1024,-1024,1,-1,32,-32};
    private Egg5229(){}

    private static String key(Part p){return p.inputs().isEmpty()?"":p.inputs().getFirst();}
    static boolean eggPortion(Part p){
        return !p.product().equals("shell")&&CookingEngine.family(key(p)).equals("egg");
    }
    static boolean raw(Part p){return eggPortion(p)&&p.coreSet()<WHITE_SET;}
    static boolean whole(Part p){return eggPortion(p)&&p.product().isEmpty()&&CookingEngine.hasRole(key(p),"egg");}
    static boolean whiteSet(Part p){
        return eggPortion(p)&&!CookingEngine.hasRole(key(p),"yolk")&&p.coreSet()>=WHITE_SET;
    }
    static boolean yolkSet(Part p){
        return eggPortion(p)&&!CookingEngine.hasRole(key(p),"white")&&p.coreSet()>=YOLK_SET;
    }
    static boolean intactYolk(Craft59 g,String id){
        int yolk=0,white=0;
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)){
            if(g.cells[i].tile()==24||g.cells[i].tile()==41&&g.cells[i].name().equals("yolk"))yolk++;
            else if(!g.cells[i].name().equals("shell")&&(g.cells[i].tile()==23||g.cells[i].tile()==56))white++;
        }
        return yolk>0&&white>0;
    }

    /** White sets before yolk; both advance from the heated/contact side instead of flipping at once. */
    static void setCooked(Craft59 g,String id){
        var p=g.part(id);
        if(!eggPortion(p))return;
        boolean pan=g.op.equals("pan");
        var s=g.shape(id);
        setType(g,id,s,23,56,"white",progress(p,false),pan);
        setType(g,id,s,24,41,"yolk",progress(p,true),pan);
    }
    private static double progress(Part p,boolean yolk){
        if(yolk?CookingEngine.hasRole(key(p),"white"):CookingEngine.hasRole(key(p),"yolk"))return 0;
        double degree=Math.clamp(p.coreSet()/(yolk?YOLK_SET:WHITE_SET),0.,1.);
        return degree*degree;
    }
    private static void setType(Craft59 g,String id,Craft59.Shape s,int raw,int cooked,String name,double progress,boolean pan){
        int total=0,done=0;
        var cells=new ArrayList<Integer>();
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)&&!g.cells[i].name().equals("shell")){
            int tile=g.cells[i].tile();
            if(tile==raw){total++;cells.add(i);}
            else if(tile==cooked){total++;done++;}
        }
        int need=min(total,(int)round(total*progress))-done;
        if(need<=0)return;
        cells.sort(Comparator.comparingDouble((Integer i)->heatOrder(g,id,s,i,pan)).thenComparingInt(i->i));
        for(int n=0;n<need;n++){
            int i=cells.get(n);var b=g.cells[i];
            g.cells[i]=new CurryModel.Block(name,cooked,0,0,0,1,1,1,b.token(),b.loose());
        }
    }
    private static double heatOrder(Craft59 g,String id,Craft59.Shape s,int i,boolean pan){
        int exposed=0;
        for(int d:NEIGHBORS)if(!g.is(i+d,id))exposed++;
        double radius=sqrt((x(i)-s.cx())*(x(i)-s.cx())+(z(i)-s.cz())*(z(i)-s.cz()));
        return pan?y(i)*10-.35*radius-.15*exposed:-exposed*10+.4*y(i)+.05*radius;
    }

    /** Label the existing raw-egg voxels. Shell is a thin outer game abstraction, not added mass. */
    static String anatomy(Craft59 g,String id,Craft59.Shape s){
        int wanted=max(1,(int)round(s.volume()*.10));
        var shell=new HashSet<>(shellCells(g,id,s,wanted));
        int shells=0,white=0,yolk=0;
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)){
            var b=g.cells[i];
            boolean yolkCell=b.tile()==24,shellCell=!yolkCell&&shell.contains(i);
            String name=shellCell?"shell":yolkCell?"yolk":"white";
            if(shellCell)shells++;else if(yolkCell)yolk++;else white++;
            g.cells[i]=new CurryModel.Block(name,shellCell?56:b.tile(),0,0,0,1,1,1,b.token(),b.loose());
        }
        check(shells>0&&white>0&&yolk>0,"卵白・卵黄・殻を分けられる大きさが必要です");
        return String.format(Locale.ROOT,"卵白 %d · 卵黄 %d · 殻 %d",white,yolk,shells);
    }

    /** Crack the shell away as a removable byproduct while leaving the yolk membrane closed. */
    static void crack(Craft59 g,String id,Craft59.Shape s){
        int wanted=max(1,(int)round(s.volume()*.10));
        var chosen=new LinkedHashSet<Integer>();
        var labelled=new ArrayList<Integer>();
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)&&g.cells[i].name().equals("shell"))labelled.add(i);
        for(int i:labelled)if(chosen.size()<wanted)chosen.add(i);
        if(chosen.size()<wanted)for(int i:shellCells(g,id,s,wanted)){
            if(chosen.size()>=wanted)break;
            chosen.add(i);
        }
        int n=chosen.size();
        check(n>0&&n<s.volume(),"殻を割れる大きさが必要です");
        String plate=g.session.snapshot().station().name(),tray=g.temp("core");
        g.session.use(plate);
        g.session.execute("weigh "+id+" "+tray+" 0.1");
        for(int i:chosen)g.cells[i]=null;
        labelContents(g,id);
        String child=Prep583.bringBack(g,plate,tray,id);
        g.session.execute("byproduct "+child+" shell");
        g.preparations.put(child,Set.of("shell"));
        int w=min(n,6),d=min(4,(n+w-1)/w);
        int[] site=g.space(w,d);
        var scrap=new CurryModel.Block("shell",56,0,0,0,1,1,1,child);
        for(int i=0;i<n;i++)g.put(site[0]+i%w,3+i/(w*d),site[1]+i/w%d,scrap);
        g.effect="殻を割った · 殻 "+child+" · 黄身は膜の中";
    }

    /** Separate a raw cracked egg into true white and yolk portions without losing mass. */
    static void separate(Craft59 g,String id,Craft59.Shape s){
        int yolk=0,white=0;
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)){
            if(g.cells[i].tile()==24||g.cells[i].tile()==41&&g.cells[i].name().equals("yolk"))yolk++;
            else if(!g.cells[i].name().equals("shell")&&(g.cells[i].tile()==23||g.cells[i].tile()==56))white++;
        }
        check(yolk>0&&white>0,"黄身と白身の両方がある卵を選んでください");
        double fraction=YOLK_SHARE;
        String plate=g.session.snapshot().station().name(),tray=g.temp("core");
        g.session.use(plate);
        g.session.execute("weigh "+id+" "+tray+" "+fraction);
        String child=Prep583.bringBack(g,plate,tray,id);
        var moving=new ArrayList<Integer>();
        int left=32,right=0,base=32,front=32,back=0;
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)&&(g.cells[i].tile()==24||g.cells[i].tile()==41&&g.cells[i].name().equals("yolk"))){
            moving.add(i);
            left=min(left,x(i));right=max(right,x(i));base=min(base,y(i));front=min(front,z(i));back=max(back,z(i));
        }
        int[] site=g.space(right-left+1,back-front+1);
        for(int i:moving){
            var yolkCell=pixel(g.cells[i],child);
            g.cells[i]=null;
            g.put(site[0]+x(i)-left,3+y(i)-base,site[1]+z(i)-front,yolkCell);
        }
        labelContents(g,id);labelContents(g,child);
        g.session.execute("convert "+id+" white");
        g.session.execute("convert "+child+" yolk");
        // Fat moves into the yolk, exchanged for water; a smaller protein transfer completes
        // the measured white/yolk compositions while total mass and nutrients remain conserved.
        g.session.execute("enrich "+child+" "+id+" fat");
        g.session.execute("enrich "+child+" "+id+" protein .172");
        g.preparations.put(child,Set.of("yolk"));
        g.effect="卵黄と卵白を分けた · 黄身 "+child+" / 卵白 "+id;
    }
    private static void labelContents(Craft59 g,String id){
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)){
            var b=g.cells[i];
            if(b.name().equals("shell"))continue;
            String name=b.tile()==24||b.tile()==41?"yolk":b.tile()==23||b.tile()==56?"white":b.name();
            g.cells[i]=new CurryModel.Block(name,b.tile(),0,0,0,1,1,1,b.token(),b.loose());
        }
    }

    /** Farthest exposed non-yolk cells stand in for the thin shell in the serving-grid resolution. */
    private static List<Integer> shellCells(Craft59 g,String id,Craft59.Shape s,int count){
        var rim=new ArrayList<Integer>();
        var rest=new ArrayList<Integer>();
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)&&g.cells[i].tile()!=24&&!g.cells[i].name().equals("yolk")){
            boolean exposed=!g.is(i-1,id)||!g.is(i+1,id)||!g.is(i-32,id)||!g.is(i+32,id)||!g.is(i-1024,id)||!g.is(i+1024,id);
            (exposed?rim:rest).add(i);
        }
        Comparator<Integer> outside=Comparator.<Integer>comparingInt(i->distance(g,s,i)).reversed().thenComparingInt(i->i);
        rim.sort(outside);rest.sort(outside);
        var out=new ArrayList<Integer>(min(count,rim.size()+rest.size()));
        for(var source:List.of(rim,rest))for(int i:source){
            if(out.size()>=count)break;
            out.add(i);
        }
        return out;
    }
    private static int distance(Craft59 g,Craft59.Shape s,int i){
        int dx=x(i)-s.cx(),dz=z(i)-s.cz();
        return dx*dx+dz*dz;
    }
}
