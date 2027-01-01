package cooking.engine;

import static java.lang.Math.*;
import java.util.*;
import cooking.engine.CookingEngine.Part;

/** Measured mechanical response of a food part. */
public record Body525(double hardness,double elasticity,double adhesion,double brittleness,double stretch) {
    public Body525 {
        hardness=clamp(hardness,0,1); elasticity=clamp(elasticity,0,1); adhesion=clamp(adhesion,0,1);
        brittleness=clamp(brittleness,0,1); stretch=clamp(stretch,0,1);
    }

    static double meltFraction(Part p) {
        return clamp((p.tempC()-40)/30.,0,1);
    }

    public static Body525 of(Part p) {
        double wet=Material58.moisture(p), set=clamp(p.coreSet(),0,1), damage=clamp(p.breakdown(),0,1);
        boolean dough=Material58.role(p,"dough")||Material58.role(p,"wrapper"), cheese=Material58.role(p,"cheese");
        double softened=min(.35,p.brothMg()/max(1.,p.massMg())*4);
        double melt=cheese?meltFraction(p):0;
        double hard=clamp(.12+.48*set+.32*(1-wet)+.18*damage-.28*melt-softened,0,1);
        double elastic=clamp((dough?.48:cheese?.24:.10)+wet*.42+.32*melt-damage*.55-set*.3,0,1);
        double adhesion=Material58.adhesion(p);
        double brittle=clamp(.08+hard*.55+set*.25+damage*.45-wet*.4-.22*melt,0,1);
        double stretch=clamp(elastic*(dough?1:cheese?melt:.35)*(1-brittle),0,1);
        return Matter554.body(p,hard,elastic,adhesion,brittle,stretch);
    }

    static void apply(Craft59 g) {
        String token=g.ids.getFirst();
        switch(g.op) {
            case "pull" -> pull(g,token);
            case "load" -> load(g,token);
            case "relax" -> relax(g,token);
            case "compress" -> compress(g,token,false,0);
            case "flex" -> flex(g,token);
            case "tear" -> tear(g,token);
            default -> throw new IllegalArgumentException(g.op);
        }
    }

    private static void pull(Craft59 g,String token) {
        g.syntax(1,1,1,1); int length=g.number(0,2,28);
        var s=g.shape(token);var part=g.part(token);var body=of(part);
        boolean cheese=Material58.role(part,"cheese");
        Craft59.check(body.stretch()>=.08&&!(cheese&&part.tempC()<=48),"この食材は伸びません");
        double strain=length/(double)s.d();
        if(strain>1+body.stretch()*(cheese?6:3)){
            g.divide(2,cheese?"z":"x","tear");
            g.effect="伸び切れて裂けた";
            Curd5227.bridge(g);
            return;
        }
        if(Matter554.mochi(part)){
            int first=s.cz()-length/2;
            g.clear(token);
            for(int j=0;j<length;j++){
                double t=abs(2.*j/(length-1)-1);
                int width=max(2,(int)round(s.w()*(.33+.67*t*t)));
                int height=max(1,(int)round(s.h()*(.35+.65*t*t)));
                for(int x=s.cx()-width/2;x<s.cx()-width/2+width;x++)
                    for(int y=0;y<height;y++)g.put(x,s.y()+y,first+j,s.material());
            }
            g.effect="両端を引いて中央を薄く伸ばした";return;
        }
        int strands=clamp(s.w()/3,2,4);
        int first=s.cz()-(length-1)/2;
        int end=first+length-1;
        int top=max(4,s.y()+s.h()-1);
        int sag=min(3,top-3);
        g.clear(token);
        // Thick anchors feed thinner, sagging strings; sparse side branches make the pull irregular.
        int firstX=s.cx()-(strands-1);
        for(int x=firstX;x<=firstX+2*(strands-1);x++)for(int z:new int[]{first,end})
            for(int y=top-1;y<=top;y++)putIfEmpty(g,x,y,z,s.material());
        for(int strand=0;strand<strands;strand++) {
            int anchorX=firstX+strand*2;
            int direction=strand%2==0?1:-1;
            int startY=top-strand%2,endY=top-(strand+1)%2;
            int branchAt=2+strand%max(1,length-4);
            int previous=startY;
            for(int z=first;z<=end;z++) {
                double t=(z-first)/(double)max(1,length-1);
                int y=max(3,(int)round(startY+(endY-startY)*t-4*sag*t*(1-t)));
                int x=anchorX;
                for(int h=min(previous,y);h<=max(previous,y);h++)putIfEmpty(g,x,h,z,s.material());
                previous=y;
                if(z==first||z==end)putIfEmpty(g,x,y-1,z,s.material());
                if(length>5&&abs(z-(first+branchAt))<=1)
                    putIfEmpty(g,x+(z<first+branchAt?direction:-direction),y,z,s.material());
            }
        }
        g.effect=cheese?"弾力のあるチーズ糸を引いた · "+length:"糸状に伸ばした · "+length;
    }

    private static void putIfEmpty(Craft59 g,int x,int y,int z,CurryModel.Block material) {
        if(g.ware.contains(x,z)&&y>=3&&y<32&&g.cells[Craft59.at(x,y,z)]==null)
            g.put(x,y,z,material);
    }

    private static void compress(Craft59 g,String token,boolean loaded,double pressure) {
        if(!loaded) g.syntax(1,1,1,1);
        var s=g.shape(token);var p=g.part(token);var body=of(p);
        double capacity=2+Matter554.of(p).compression()*18+body.elasticity()*5;
        boolean collapse=loaded&&pressure>capacity*(s.h()+1)*(1+body.adhesion());
        int force=loaded?(int)min(100,round(pressure/capacity*18)):g.number(0,1,100);
        int height=collapse?1:max(1,s.h()-max(1,(int)round(force/100.0*(1-body.hardness())*s.h())));
        // Keep holes and local materials: pressure cannot create a bounding box of new food.
        for(int x=s.x();x<s.x()+s.w();x++)for(int z=s.z();z<s.z()+s.d();z++){
            int first=-1;
            for(int y=s.y();y<s.y()+s.h();y++){
                int i=Craft59.at(x,y,z);if(!g.is(i,token))continue;
                if(first<0)first=y;
                int target=Craft59.at(x,first+(y-first)*height/s.h(),z);
                if(target!=i){
                    Craft59.check(g.cells[target]==null||g.is(target,token),"Compressed ingredient would overlap");
                    g.cells[target]=g.cells[i];g.cells[i]=null;
                }
            }
        }
        int compressed=g.shape(token).h();
        if(compressed<s.h()&&!collapse){
            double kept=body.elasticity()*(1-Matter554.of(p).plasticity());
            g.spring=new Spring(compressed,compressed+(s.h()-compressed)*kept,0);
        }
        g.effect=loaded?"荷重で圧縮":"材料の圧縮 · "+force;
    }

    private static void tear(Craft59 g,String token) {
        g.syntax(1,1,1,1);int pieces=g.number(0,2,8);
        var s=g.shape(token);var part=g.part(token);var body=of(part);
        boolean cheese=Material58.role(part,"cheese");
        Craft59.check(body.brittleness()+body.stretch()*.35>=.10||cheese&&meltFraction(part)>=.12,"この食材は裂けません");
        Craft59.check(s.w()>=pieces,"Ingredient is too narrow to tear into separated sections");
        g.divide(pieces,"x","tear");
        // Pull successive pieces apart with a small ragged seam instead of a knife-straight cut.
        int gap=1+(int)round(body.brittleness());
        int shift=(pieces-1)*gap/2;
        var sourceCells=new HashSet<Integer>();
        for(int i=3072;i<g.cells.length;i++)if(g.cells[i]!=null&&(g.is(i,token)||g.children.containsKey(g.cells[i].token())))sourceCells.add(i);
        var moved=new ArrayList<int[]>();
        boolean arranged=false;
        for(boolean ragged:new boolean[]{true,false}){
            moved.clear();var destinations=new HashSet<Integer>();boolean valid=true;
            for(int i:sourceCells){
                int x=Craft59.x(i),z=Craft59.z(i),piece=(x-s.x())*pieces/s.w();
                int nx=x+piece*gap-shift+(ragged?(int)round(.65*sin(z*1.3)):0);
                int dest=i+nx-x;
                if(!Plating.inner(nx,z)||!destinations.add(dest)||!sourceCells.contains(dest)&&g.cells[dest]!=null){valid=false;break;}
                moved.add(new int[]{i,dest});
            }
            if(valid){arranged=true;break;}
        }
        Craft59.check(arranged,"裂くための空間が足りません");
        var source=new ArrayList<CurryModel.Block>(moved.size());
        for(var pair:moved){source.add(g.cells[pair[0]]);g.cells[pair[0]]=null;}
        int k=0;
        for(var pair:moved)g.cells[pair[1]]=source.get(k++);
        g.effect="材料の裂けやすさに沿って裂いた · "+pieces;
        Curd5227.bridge(g);
    }

    private static void flex(Craft59 g,String token) {
        g.syntax(1,1,1,2);String axis=g.args[0];
        Craft59.check(axis.equals("x")||axis.equals("z"),"Expected flex TOKEN x|z [amount]");
        int amount=g.args.length==2?g.number(1,1,8):2;
        var s=g.shape(token);var body=of(g.part(token));
        Craft59.check(body.elasticity()>=.08,"この食材は曲がりません");
        boolean alongX=axis.equals("x");
        int span=alongX?s.d():s.w();
        double bend=min(span/2.,amount*(.4+body.elasticity()));
        for(int z=s.z();z<s.z()+s.d();z++)for(int x=s.x();x<s.x()+s.w();x++){
            double t=((alongX?z-s.z():x-s.x())+.5)*2/span-1;
            int offset=(int)round(t*t*bend);
            if(offset==0)continue;
            for(int y=s.y()+s.h()-1;y>=s.y();y--){
                int i=Craft59.at(x,y,z);if(!g.is(i,token))continue;
                g.put(x,y+offset,z,g.cells[i]);g.cells[i]=null;
            }
        }
        g.effect="弾性に沿って曲げた · "+axis;
    }

    // The command log replays this strain state; time is cumulative, not rounded per tick.
    record Spring(int pressed,double target,int elapsed){}
    private static void rebound(Craft59 g,String id,int seconds){
        var state=g.spring;
        int elapsed=state.elapsed+seconds;
        var m=Matter554.of(g.part(id));
        double response=-expm1(-elapsed*m.modulus()/(1+12*m.viscosity()));
        int target=(int)round(state.pressed+(state.target-state.pressed)*response);
        var s=g.shape(id);
        int rise=max(0,target-s.h());
        if(rise>0){
            for(int x=s.x();x<s.x()+s.w();x++)for(int z=s.z();z<s.z()+s.d();z++){
                int y=s.y()+s.h()-1;
                while(y>=s.y()&&!g.is(Craft59.at(x,y,z),id))y--;
                if(y<s.y())continue;
                var cell=g.cells[Craft59.at(x,y,z)];
                for(int j=1;j<=rise&&y+j<32&&g.cells[Craft59.at(x,y+j,z)]==null;j++)g.put(x,y+j,z,cell);
            }
        }
        g.spring=new Spring(state.pressed,state.target,elapsed);
        g.session.waitSeconds(seconds);
        g.effect="圧縮からの復元 · 高さ "+state.pressed+" → "+g.shape(id).h()+" / "+elapsed+"秒";
    }

    private static final int[] LATERAL={-1,1,-32,32};

    // A bending sheet: propagate support height across the footprint, losing height
    // with each unsupported span. Move entire columns so folds keep their cavities.
    private static void relax(Craft59 g,String token) {
        g.syntax(1,1,1,1);
        int seconds=g.number(0,1,600);
        if(Fracture554.bend(g,token,seconds))return;
        if(g.spring!=null){rebound(g,token,seconds);return;}
        var s=g.shape(token);var part=g.part(token);var body=of(part);
        var material=Matter554.of(part);
        double grams=part.massMg()/(1000.*s.volume());
        int[] base=new int[1024],ceiling=new int[1024];
        double[] height=new double[1024],slope=new double[1024];
        var weights=new HashMap<String,Double>();
        for(int z=s.z();z<s.z()+s.d();z++)for(int x=s.x();x<s.x()+s.w();x++){
            int c=z*32+x,down=32,up=32,thickness=0,top=0;
            for(int y=s.y();y<s.y()+s.h();y++){
                int i=c+1024*y;
                if(!g.is(i,token))continue;
                if(thickness++==0)base[c]=y;
                top=y;
                if(!g.is(i-1024,token)){
                    int j=y;
                    while(j>3&&g.cells[c+1024*(j-1)]==null)j--;
                    down=min(down,y-j);
                }
                if(!g.is(i+1024,token)){
                    int j=y;
                    while(j<31&&g.cells[c+1024*(j+1)]==null)j++;
                    up=min(up,j-y);
                }
            }
            if(thickness==0)continue;
            height[c]=base[c]-down;
            ceiling[c]=base[c]+up;
            double pressure=grams*thickness;
            for(int y=top+1;y<32;y++){
                var b=g.cells[c+1024*y];
                if(b==null)break;
                pressure+=weights.computeIfAbsent(b.token(),id->g.part(id).massMg()/(1000.*g.cellsFor(id)));
            }
            double stiffness=(.08+body.hardness()+.35*body.elasticity())*thickness*thickness;
            slope[c]=.04+.93*pressure/(pressure+stiffness);
        }
        // The plate rim is outside the edible footprint. Empty columns transmit no support.
        boolean changed;
        do{
            changed=false;
            for(int c=32*s.z();c<32*(s.z()+s.d());c++)if(base[c]!=0){
                double target=height[c];
                for(int d:LATERAL)target=max(target,height[c+d]-slope[c]);
                target=min(target,ceiling[c]);
                if(target>height[c]){height[c]=target;changed=true;}
            }
        }while(changed);

        double settle=-expm1(-seconds/(3+12*material.viscosity()));
        double rebound=-expm1(-seconds*body.elasticity()*(1-material.plasticity())/6);
        int sag=0,rise=0;
        for(int c=32*s.z();c<32*(s.z()+s.d());c++)if(base[c]!=0){
            double delta=height[c]-base[c];
            int shift=(int)round(delta*(delta>0?rebound:settle));
            if(shift==0)continue;
            sag=max(sag,-shift);rise=max(rise,shift);
            int step=shift>0?-1:1;
            for(int y=shift>0?s.y()+s.h()-1:base[c];y>=base[c]&&y<s.y()+s.h();y+=step){
                int i=c+1024*y;
                if(!g.is(i,token))continue;
                g.cells[i+1024*shift]=g.cells[i];g.cells[i]=null;
            }
        }
        g.session.waitSeconds(seconds);
        g.effect="自重と荷重によるたわみ "+sag+" / 弾性による戻り "+rise+" セル · "+seconds+"秒";
    }

    private static void load(Craft59 g,String token) {
        g.syntax(1,1,0,0);var s=g.shape(token);var p=g.part(token);var body=of(p);
        Set<String> above=new HashSet<>();
        for(int x=s.x();x<s.x()+s.w();x++)for(int z=s.z();z<s.z()+s.d();z++)
            for(int y=s.y()+s.h();y<32;y++){
                var b=g.cells[Craft59.at(x,y,z)];if(b!=null&&!b.token().equals(token))above.add(b.token());
            }
        double mass=p.massMg();
        for(String key:above)mass+=g.part(key).massMg();
        double pressure=mass/1000.0/max(1,s.w()*s.d());
        double capacity=2+Matter554.of(p).compression()*18+body.elasticity()*5;
        if(pressure<capacity){g.effect="荷重を支えた · "+round(pressure)+" g/セル";return;}
        boolean collapse=pressure>capacity*(s.h()+1)*(1+body.adhesion());
        compress(g,token,true,pressure);
        if(collapse) g.effect="弱い土台が荷重で崩れた";
    }
}
