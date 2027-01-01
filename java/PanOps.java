package cooking.engine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import static java.lang.Math.*;

/** Hand-held pan mechanics. Every mutation is replayed through existing meal commands,
 * so a packed pan restores byte-for-byte without a parallel state channel. */
final class PanOps {
    private PanOps(){}

    enum Gesture {
        SHAKE("揺する"),TILT("傾ける"),FLIP("裏返す"),FOLD("折る"),JUMP("跳ねさせる");
        final String label;
        Gesture(String label){this.label=label;}
        String label(){return label;}
    }

    record Result(String effect,long spilledMg,long residueMg,boolean flipped){}

    static CurryModel.Meal copy(CurryModel.Meal meal)throws Exception{
        return CurryModel.Meal.load(meal.save());
    }

    static Result apply(CurryModel.Meal meal,Gesture gesture,int dx,int dz,int intensity)throws Exception{
        Craft59.check(gesture!=null,"操作を選んでください");
        Craft59.check(meal.ware().pan(),"フライパンを選んでください");
        Craft59.check(intensity>=1&&intensity<=100,"動きの強さは1〜100です");
        Craft59.check(dx>=-8&&dx<=8&&dz>=-8&&dz<=8,"横方向の動きは -8〜8 です");
        Craft59.check(meal.snapshot().activeMg()>0,"フライパンは空です");
        Craft59.check(!meal.holding()&&meal.gripped()==null&&meal.lifted()==null,"先に道具や食材を離してください");
        return switch(gesture){
            case SHAKE -> shake(meal,dx,dz,intensity);
            case TILT -> tilt(meal,dx,dz,intensity);
            case FLIP -> toss(meal,dx,dz,intensity,false);
            case JUMP -> toss(meal,dx,dz,intensity,true);
            case FOLD -> fold(meal,intensity);
        };
    }

    private record Control(double massKg,double friction,double cohesion,double plasticity){
        double coupling(){return clamp(.72+.48*friction-.34*cohesion,.35,1.15);}
        double lightness(){return clamp(sqrt(.1/max(.018,massKg)),.62,1.55);}
        int strength(int intensity){
            return Math.clamp((int)round(intensity*coupling()*lightness()),1,100);
        }
    }

    private static Control control(CookingEngine.Part p){
        var matter=Matter554.of(p);
        var body=Body525.of(p);
        return new Control(p.massMg()/1_000_000.,matter.friction(),body.adhesion(),matter.plasticity());
    }

    private static List<CookingEngine.Part> solids(CurryModel.Meal meal){
        var blocks=meal.qualityBlocks();
        return meal.snapshot().parts().stream().filter(p->!Liquids511.needsSpoon(p,blocks)).toList();
    }

    private static CookingEngine.Part target(CurryModel.Meal meal){
        return solids(meal).stream().max(Comparator.comparingLong(CookingEngine.Part::massMg))
            .orElseThrow(()->new IllegalArgumentException("操作できる固形の食材がありません"));
    }

    private static double weightedControl(CurryModel.Meal meal){
        long total=0;double control=0;
        var blocks=meal.qualityBlocks();
        for(var p:meal.snapshot().parts()){
            var c=control(p);
            boolean liquid=Liquids511.needsSpoon(p,blocks);
            // Liquids are constrained by viscosity and cohesion; solids chiefly by friction.
            double response=liquid?clamp(1.15-Flow517.viscosity(p)-.28*c.cohesion(),.25,1.1)
                :clamp(1.12-.48*c.friction()-.24*c.cohesion(),.28,1.05);
            response*=c.lightness();
            control+=p.massMg()*response;total+=p.massMg();
        }
        return total==0?1:control/total;
    }

    private static int[] impulse(int dx,int dz,int intensity,double response,double scale){
        if(dx==0&&dz==0)dz=1;
        double length=max(1,hypot(dx,dz));
        int travel=Math.clamp((int)round(intensity*response*scale),1,8);
        return new int[]{(int)round(dx/length*travel),(int)round(dz/length*travel)};
    }

    private static Result shake(CurryModel.Meal meal,int dx,int dz,int intensity)throws Exception{
        long before=meal.snapshot().activeMg();
        int[] first=impulse(dx,dz,intensity,weightedControl(meal),.075);
        meal.apply("carrytilt "+first[0]+" "+first[1]);
        // The return stroke is weaker; asymmetric acceleration is what slides rice and pieces.
        int[] back={-first[0]*2/3,-first[1]*2/3};
        if(back[0]!=0||back[1]!=0)meal.apply("carrytilt "+back[0]+" "+back[1]);
        long spill=spillLiquids(meal,dx,dz,18+intensity/3,before);
        long after=meal.snapshot().activeMg();
        if(after+spill!=before)throw new IllegalStateException("フライパンの食材量が一致しません");
        return new Result((spill>0?"振りすぎてこぼれた":"振って混ぜた")+" · 強さ"+intensity,spill,residue(meal),false);
    }

    private static Result tilt(CurryModel.Meal meal,int dx,int dz,int intensity)throws Exception{
        long before=meal.snapshot().activeMg();
        int[] move=impulse(dx,dz,intensity,weightedControl(meal),.085);
        meal.apply("carrytilt "+move[0]+" "+move[1]);
        int degrees=Math.clamp(12+(int)round(intensity*.72),12,84);
        long spill=spillLiquids(meal,dx,dz,degrees,before);
        long after=meal.snapshot().activeMg();
        if(after+spill!=before)throw new IllegalStateException("フライパンの食材量が一致しません");
        return new Result((spill>0?"縁からこぼれた":"傾けて油を寄せた")+" · "+degrees+"°",spill,residue(meal),false);
    }

    private static Result toss(CurryModel.Meal meal,int dx,int dz,int intensity,boolean jump)throws Exception{
        long before=meal.snapshot().activeMg();
        var part=target(meal);
        var c=control(part);
        int strength=c.strength(intensity);
        if(jump)strength=Math.clamp(strength+8,1,100);
        String token=part.token();
        meal.apply("pan "+token+" toss "+strength);
        boolean flipped=meal.effect().contains("返した");
        if(jump&&(dx!=0||dz!=0)){
            double slide=clamp((strength-38)/14.,0,4)*(1-.35*c.friction());
            int[] move=impulse(dx,dz,(int)round(slide*25),1,.09);
            if(move[0]!=0||move[1]!=0)meal.apply("carrytilt "+move[0]+" "+move[1]);
        }
        int rim=rimDistance(meal,token,dx,dz,meal.ware());
        long spill=spillLiquids(meal,dx,dz,jump?25+intensity/2:15+intensity/3,before);
        // A very hard flick can carry a light, low-friction piece over the near rim.
        double escape=strength*(1-.42*c.friction())*(1-.38*c.cohesion())/clamp(sqrt(c.massKg()/.1),.72,1.7);
        if((dx!=0||dz!=0)&&escape>74&&rim<=max(1,(int)((escape-68)/9))){
            long mg=part.massMg();
            meal.apply("dispatch "+token+" "+mg);
            spill+=mg;
        }
        long after=meal.snapshot().activeMg();
        if(after+spill!=before)throw new IllegalStateException("フライパンの食材量が一致しません");
        String action=jump?"跳ねさせた":"振って返した";
        if(!flipped&&!jump)action="跳ねたが裏返らなかった";
        return new Result(action+" · 力"+strength+(rim<=2?" / 縁ぎわ":""),spill,residue(meal),flipped);
    }

    private static Result fold(CurryModel.Meal meal,int intensity)throws Exception{
        long before=meal.snapshot().activeMg();
        var candidates=new ArrayList<CookingEngine.Part>();
        for(var p:solids(meal)){
            var shape=footprint(meal,p.token());
            if(shape[0]>=4&&shape[1]>=4)candidates.add(p);
        }
        var part=candidates.stream().max(Comparator.comparingLong(CookingEngine.Part::massMg))
            .orElseThrow(()->new IllegalArgumentException("折れる大きさの薄い食材がありません"));
        var c=control(part);
        double cohesion=max(c.cohesion(),c.plasticity());
        int needed=(int)round(24+42*(1-cohesion)+18*(1-Matter554.of(part).tensile())+10*sqrt(c.massKg()/.1));
        Craft59.check(intensity>=needed,"折り返せません: 必要な力"+needed+" / 今"+intensity);
        meal.apply("foldover "+part.token());
        if(meal.snapshot().activeMg()!=before)throw new IllegalStateException("フライパンの食材量が一致しません");
        return new Result("二つ折りにした · 強さ"+intensity+" / 必要"+needed,0,residue(meal),false);
    }

    private static int[] footprint(CurryModel.Meal meal,String token){
        int left=32,right=-1,front=32,back=-1;
        for(var b:meal.qualityBlocks())if(token.equals(b.token())){
            left=min(left,b.x());right=max(right,b.x()+b.w());
            front=min(front,b.z());back=max(back,b.z()+b.d());
        }
        return right<0?new int[]{0,0}:new int[]{right-left,back-front};
    }

    private static long residue(CurryModel.Meal meal){
        long total=0;
        for(var p:meal.snapshot().parts())if(Liquids511.needsSpoon(p,meal.qualityBlocks()))total+=Flow517.residueMg(p);
        return total;
    }

    private static long spillLiquids(CurryModel.Meal meal,int dx,int dz,int degrees,long originalMass)throws Exception{
        if(dx==0&&dz==0)return 0;
        long spilled=0;
        var blocks=meal.qualityBlocks();
        var liquids=meal.snapshot().parts().stream().filter(p->Liquids511.needsSpoon(p,blocks)).toList();
        for(var liquid:liquids){
            // The lowest course of a sloped metal wall is already part of the pouring lip;
            // the angle check below decides whether the surface can actually cross it.
            if(rimDistance(meal,liquid.token(),dx,dz,meal.ware())>1)continue;
            long movable=Flow517.pourableMg(liquid);
            if(movable<10)continue;
            long mg;
            try{mg=min(movable,Flow517.tipped(liquid,degrees,meal.ware().capacityMl,originalMass));}
            catch(IllegalArgumentException e){continue;}
            if(mg<10)continue;
            meal.apply("dispatch "+liquid.token()+" "+mg);
            spilled+=mg;
        }
        return spilled;
    }

    /** Zero means part of the footprint is in the downwind wall; one means it touches it. */
    private static int rimDistance(CurryModel.Meal meal,String token,int dx,int dz,Ware526 ware){
        if(dx==0&&dz==0)return 32;
        int sx=Integer.signum(dx),sz=Integer.signum(dz);
        boolean alongX=abs(dx)>=abs(dz);
        if(alongX)sz=0;else sx=0;
        int best=32;
        boolean[][] footprint=new boolean[32][32];
        for(var b:meal.qualityBlocks())if(token.equals(b.token()))
            for(int x=b.x();x<b.x()+b.w();x++)for(int z=b.z();z<b.z()+b.d();z++)
                if(x>=0&&x<32&&z>=0&&z<32)footprint[x][z]=true;
        for(int x=0;x<32;x++)for(int z=0;z<32;z++)if(footprint[x][z]){
            int distance=0,cx=x,cz=z;
            while(distance<32&&ware.contains(cx+sx,cz+sz)){cx+=sx;cz+=sz;distance++;}
            best=min(best,distance);
        }
        return best;
    }
}
