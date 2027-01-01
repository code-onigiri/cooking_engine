package cooking.engine;

import cooking.engine.CurryModel.Block;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Strength and retained gas travel with the portion, not the plate. */
final class Dough585 {
    private Dough585() {}
    // Gas is extra volume relative to the unproofed solid, not added mass.
    record State(double strength,double gas,int layers) {
        double porosity(){return gas/(.35+gas);}
        State proof(double fermented,double hydration){
            double extensibility=clamp(1-abs(hydration-.52)*2,.4,1);
            double capacity=(.45+1.35*strength)*extensibility;
            double retained=max(0,capacity-gas)*-expm1(-2*fermented);
            return new State(strength,gas+retained,layers);
        }
    }

    static void apply(Craft59 g){
        int argc=g.args.length==0?2:switch(g.args[0]){
            case "rest","press","pull","foldedge" -> 3;
            default -> 2;
        };
        g.syntax(1,1,argc,argc);
        String id=g.ids.getFirst();var p=g.part(id);
        boolean dough=Material58.role(p,"dough"),loaf=Material58.role(p,"loaf");
        check(dough||loaf||Noodles529.noodle(p),"Select kneaded dough, bread or noodles");
        double hydration=dough?g.session.hydration(id):Material58.moisture(p);
        double capacity=clamp(1-abs(hydration-.5)*1.6,.2,1)*(1-p.breakdown());
        var blend=p.craft().blend();
        if(blend!=null)capacity*=blend.strength();
        State state=g.dough;
        if(state==null)state=new State(dough?g.session.elasticity(id):capacity*(loaf?.24:.44),0,1);
        double strength=min(capacity,state.strength());
        switch(g.args[0]){
            case "work" -> {
                int work=g.number(1,1,100);
                double developed=-expm1(-work/48.);
                strength+=(capacity-strength)*developed;
                g.dough=new State(strength,state.gas()*(1-developed),1);
                if(dough||loaf){
                    var s=g.shape(id);
                    int h=max(1,(int)round(s.h()*(1-.35*developed)/(1+state.gas()*developed)));
                    sheet(g,id,s,s.w(),s.d(),h,1);
                }
                g.effect="捏ねた";
            }
            case "rest" -> {
                check(dough,"生地を選んでください");
                int seconds=g.number(1,1,7200),c=g.number(2,0,45);
                g.session.execute("doughrest "+id+" "+seconds+" "+c);
                double relaxed=-expm1(-seconds*pow(2,(c-20)/10.)/1200.);
                g.dough=new State(strength+(capacity-strength)*relaxed*.65,state.gas(),state.layers());
                g.effect=c+"℃で"+seconds+"秒休ませた";
            }
            case "rise" -> {
                g.dough=new State(strength,state.gas(),state.layers());
                Strands511.proof(g,id,g.number(1,1,3600),30);
            }
            case "fold" -> {
                check(dough||loaf,"Fold a dough sheet or bread");
                int turns=g.number(1,1,4);
                var s=g.shape(id);int w=s.w(),d=s.d(),h=s.h(),layers=min(h,state.layers());
                for(int i=0;i<turns;i++){
                    check(max(w,d)>=4&&h*2+s.y()<=32,"Roll out a wider, thinner sheet before folding");
                    if(w>=d)w=(w+1)/2;else d=(d+1)/2;
                    h*=2;layers*=2;
                    strength+=(capacity-strength)*.12;
                }
                sheet(g,id,s,w,d,h,layers);
                g.dough=new State(strength,state.gas()*pow(.7,turns),layers);
                g.effect="折り込み · "+layers+"層";
            }
            case "stretch" -> stretch(g,id,state,strength,g.number(1,1,100)/100.);
            case "press","pull","foldedge" -> {
                check(dough&&!Noodles529.noodle(p),"切る前の生地を選んでください");
                hand(g,id,state,strength,capacity,g.number(1,0,31),g.number(2,0,31));
            }
            default -> throw new IllegalArgumentException("dough TOKEN work|rise|fold|stretch AMOUNT | press|pull|foldedge X Z | rest SECONDS CELSIUS");
        }
        g.effect+=" · 弾力"+round(g.dough.strength()*100)+"%";
        if(!g.args[0].equals("rise"))g.effect+=" / 気泡"+round(g.dough.porosity()*100)+"%";
    }

    private static void hand(Craft59 g,String id,State state,double strength,double capacity,int x,int z){
        var s=g.shape(id);
        boolean hit=false;
        for(int y=s.y();y<s.y()+s.h();y++)if(g.is(at(x,y,z),id)){hit=true;break;}
        check(hit,"生地の上を狙ってください");
        if(g.args[0].equals("press")){
            // Push the top of the dough into the closest lower columns. Keep every voxel.
            int radius=clamp(min(s.w(),s.d())/3,1,4),moved=0;
            int depth=max(1,(int)round(s.h()*(.48-.24*strength)));
            for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
                if(dx*dx+dz*dz>radius*radius||!g.ware.contains(x+dx,z+dz))continue;
                int top=g.top(x+dx,z+dz)-1;
                for(int y=top;y>max(s.y(),top-depth)&&g.is(at(x+dx,y,z+dz),id);y--){
                    // Push outward, never back into the palm's contact patch.
                    int ax=dx==0&&dz==0?1:dx,az=dz;
                    int span=max(abs(ax),abs(az));
                    for(int r=radius+1;r<=32;r++){
                        int tx=x+round((float)ax*r/span),tz=z+round((float)az*r/span);
                        if(!g.ware.contains(tx,tz))break;
                        int level=g.top(tx,tz);
                        if(level>=y)continue;
                        if(level>3&&!g.is(at(tx,level-1,tz),id))break;
                        int from=at(x+dx,y,z+dz);
                        g.put(tx,level,tz,g.cells[from]);g.cells[from]=null;moved++;
                        break;
                    }
                }
            }
            check(moved>0,"これ以上押せません。厚いところを狙ってください");
            double compression=moved/(double)s.volume();
            g.session.execute("thin "+id+" "+(1-compression)+" 0");
            g.dough=new State(strength+(capacity-strength)*compression,state.gas()*(1-compression),state.layers());
            g.effect="手のひらで押し広げた";
            return;
        }
        double dx=(2.*(x-s.x())+1-s.w())/s.w(),dz=(2.*(z-s.z())+1-s.d())/s.d();
        boolean across=abs(dx)>=abs(dz),positive=(across?dx:dz)>=0;
        int length=across?s.w():s.d(),span=across?s.d():s.w();
        check(length>=3,"生地をもう少し広げてください");
        boolean fold=g.args[0].equals("foldedge");
        // The opposite edge stays on the board. A longer lever pulls harder.
        double strain=.12+.74*max(abs(dx),abs(dz));
        boolean torn=!fold&&strain>.28+strength-.1*min(1,state.gas());
        int extent=fold?length:length+max(1,(int)round(length*strain*(1-.55*strength)));
        int h=fold?s.h():max(1,(int)round(s.h()*length/(double)extent));
        int dir=positive?1:-1,step=across?1:32;
        int start=(across?s.x():s.z())+(positive?0:length-1);
        int end=start+dir*(extent-1);
        check(end>=0&&end<32,"引く側に空きを作ってください");
        for(int v=0;v<span;v++){
            int bx=across?start:s.x()+v,bz=across?s.z()+v:start;
            int base=at(bx,s.y(),bz);
            if(fold){
                for(int u=(length+1)/2;u<length;u++)for(int y=0;y<h;y++){
                    int from=base+u*dir*step+1024*y;
                    if(!g.is(from,id))continue;
                    int shift=(length-1-u)*dir;
                    g.put(bx+(across?shift:0),s.y()+2*h-1-y,bz+(across?0:shift),g.cells[from]);
                    g.cells[from]=null;
                }
            }else{
                // Read low rows first and move outward so no source is overwritten before it is sampled.
                for(int y=0;y<s.h();y++){
                    int sy=min(s.h()-1,y*s.h()/h);
                    for(int u=extent-1;u>=0;u--){
                        int to=base+u*dir*step+1024*y,from=base+(u*length/extent)*dir*step+1024*sy;
                        var b=g.cells[from];
                        if(g.is(to,id))g.cells[to]=null;
                        if(y<h&&b!=null&&id.equals(b.token())&&(!torn||u!=extent/2))
                            g.put(bx+(across?u*dir:0),s.y()+y,bz+(across?0:u*dir),b);
                    }
                }
            }
        }
        if(fold){
            g.dough=new State(strength+(capacity-strength)*.12,state.gas()*.7,state.layers()*2);
            g.effect="端から折り込んだ · "+g.dough.layers()+"層";
        }else{
            g.session.execute("thin "+id+" "+length/(double)extent+(torn?" 0.4":" 0"));
            g.dough=new State(torn?strength*.6:strength,state.gas()*(1-strain*.5),state.layers());
            if(torn)g.divide(2,across?"x":"z","slice");
            g.effect=torn?"引いた端がちぎれた":"端を引き伸ばした";
        }
    }

    // The lip of each folded sheet stops one cell short of the folded edge.
    private static void sheet(Craft59 g,String id,Shape s,int w,int d,int h,int layers){
        g.clear(id);
        for(int y=0;y<h;y++){
            int inset=layers>1&&w>2?(y*layers/h)%2:0;
            for(int x=inset;x<w;x++)for(int z=0;z<d;z++)
                g.put(s.cx()-w/2+x,s.y()+y,s.cz()-d/2+z,s.material());
        }
    }

    private static void stretch(Craft59 g,String id,State state,double strength,double strain){
        var s=g.shape(id);
        boolean broken=strain>.28+strength-.1*min(1,state.gas());
        int width=s.w()+max(1,(int)round(s.w()*strain*(1-.55*strength)));
        check(width<=32&&(!broken||width>=3),"Resize before stretching");
        // Resample a row at a time to keep strand gaps, pores and folded edges.
        Block[] row=new Block[s.w()];
        for(int y=s.y();y<s.y()+s.h();y++)for(int z=s.z();z<s.z()+s.d();z++){
            for(int x=0;x<s.w();x++){
                int i=at(s.x()+x,y,z);
                row[x]=g.is(i,id)?g.cells[i]:null;
                if(row[x]!=null)g.cells[i]=null;
            }
            for(int x=0;x<width;x++){
                var b=row[x*s.w()/width];
                if(b!=null&&(!broken||x!=width/2))g.put(s.x()-(width-s.w()+1)/2+x,y,z,b);
            }
        }
        g.session.execute("thin "+id+" "+(s.w()/(double)width)+(broken?" 0.4":" 0"));
        g.dough=new State(broken?strength*.6:strength,state.gas()*(1-strain*.5),state.layers());
        if(broken)g.divide(2,"x","slice");
        g.effect=broken?"伸びの限界を超えて切れた":"伸ばして弾力で戻った";
    }
}
