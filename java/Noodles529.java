package cooking.engine;

import java.util.*;
import cooking.engine.CookingEngine.Part;
import cooking.engine.CurryModel.Block;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** One grid for the visible strands, food selection, bites and block export. */
final class Noodles529 {
    private Noodles529(){}
    record Profile(String type,double thickness,double curl,double firmness,double swell,double relax){}
    record Grip(String id,String tool,int height,int turns,int x,int z,long initialMg){}
    static boolean noodle(Part p){
        return Ramen54.noodle(p)||Material58.role(p,"pasta")||"dough".equals(p.product())&&"julienne".equals(p.cut());
    }
    static boolean handCut(Part p){
        return "dough".equals(p.product())&&"julienne".equals(p.cut())&&p.craft()!=null&&p.craft().blend()!=null;
    }
    static Profile profile(Part p){
        String name=p.inputs().stream().filter(k->CookingEngine.hasRole(k,"noodle")||CookingEngine.hasRole(k,"pasta"))
                .findFirst().map(Menu53::nameOf).orElse("");
        name=name.substring(name.lastIndexOf('］')+1);
        boolean pasta=Material58.role(p,"pasta"),fine=name.contains("そうめん")||name.contains("ひやむぎ");
        String type=pasta?"パスタ":fine?"そうめん":name.contains("うどん")?"うどん":name.contains("中華")?"中華麺":name.contains("そば")?"そば":"手打ち麺";
        double width=switch(type){case "うどん"->2;case "そうめん"->.65;case "パスタ"->1.1;case "中華麺"->1.25;default->1;};
        var blend=p.craft()==null?null:p.craft().blend();
        if("julienne".equals(p.cut())){
            width=clamp(p.mm(),.3,12.);
            if(blend!=null)type=blend.noodle(width);
        }
        double curl=switch(type){case "中華麺"->.94;case "そうめん"->.15;case "パスタ"->.23;default->.4;};
        double hydration=Material58.moisture(p);
        double cooked=max(name.contains("ゆで")?.54:0,clamp(p.coreSet(),0,1));
        // Swelling is tracked against the raw dough or package moisture. The cut width
        // itself stays nominal; only the rendered strand thickness grows.
        double raw=blend!=null?blend.hydration()/(1+blend.hydration()):
            name.contains("ゆで")?.66:name.contains("乾")||name.contains("干し")?.11:
            name.contains("生")?.32:pasta?.16:.42;
        double equilibrium=pasta?.73:.70;
        double swell=clamp((hydration-raw)/max(.08,equilibrium-raw),0,1);
        double relax=clamp(swell*(handCut(p)?.9:.68)+cooked*.22,0,1);
        double firmness=clamp(1.18-.52*hydration-.34*cooked-.20*swell-.48*p.breakdown()
                -.12*min(1,p.brothMg()/p.massMg()*5)+.045*min(width,3),.06,1);
        if(blend!=null)firmness=clamp(firmness*(.45+.65*blend.strength()),.06,1);
        return new Profile(type,width,curl,firmness,swell,relax);
    }
    static boolean tool(Block b){return b.name().equals("fork")||b.name().equals("chopsticks");}
    /** Surface water and absorbed broth make the strand slippery and visibly wet. */
    static double wetness(Part p){
        return clamp(p.brothMg()*3/max(1.,p.massMg())+max(0,Material58.moisture(p)-.52)*1.4,0,1);
    }
    static Block strand(String id){return new Block("noodle",22,0,0,0,1,1,1,id);}
    static Block strand(Part p){return new Block("noodle",wetness(p)>=.25?59:22,0,0,0,1,1,1,p.token());}
    static void clear(Block[] cells,String id){for(int i=0;i<cells.length;i++)if(cells[i]!=null&&id.equals(cells[i].token()))cells[i]=null;}
    private static int count(Block[] cells,String id){int n=0;for(var b:cells)if(b!=null&&id.equals(b.token()))n++;return n;}
    /** Displaced broth may rise above its resting level while strands are held in the bowl. */
    private static void refillLifted(Block[] cells,Ware526 ware,Block broth,int volume){
        try{Bath576.fill(cells,ware,broth,volume);return;}catch(IllegalArgumentException full){}
        int remaining=volume-count(cells,broth.token());
        int[] sites=ware.basin().stream().map(c->{
            int dx=x(c)-16,dz=z(c)-16;return ((dx*dx+dz*dz)<<10)|c;
        }).sorted().toArray();
        for(int y=3+ware.depth;y<32&&remaining>0;y++)for(int site:sites){
            int i=y*1024+(site&1023);
            if(cells[i]!=null)continue;
            cells[i]=broth;
            if(--remaining==0)return;
        }
        throw new IllegalArgumentException("器に汁が収まりません");
    }

    /** Walk overlapping loose ellipses, joining successive samples by face, not corner. */
    static void nest(Block[] cells,Part part,int cx,int cz,int floor,int radius,int twists,long seed,double share,Block liquid,Ware526 ware){
        nest(cells,part,cx,cz,floor,radius,twists,seed,share,liquid,ware,false);
    }
    static void nest(Block[] cells,Part part,int cx,int cz,int floor,int radius,int twists,long seed,double share,Block liquid,Ware526 ware,boolean legacy){
        Profile p=profile(part);var material=legacy?strand(part.token()):strand(part);
        if(!legacy&&liquid!=null&&material.tile()!=59)material=Contact511.surface(material,59);
        var rng=new SplittableRandom(seed^part.token().hashCode()^p.type.hashCode());
        double grams=part.massMg()*.001*share;
        double thickness=p.thickness*(1+.22*p.swell);
        double loosen=p.relax*(handCut(part)?.62:.42);
        double wet=legacy?0:wetness(part),cling=legacy?0:clamp(Material58.adhesion(part)*.55+wet*.45,0,1);
        double tighten=legacy?0:(twists-1)/7.*(.35+.65*cling);
        int count=clamp((int)ceil(grams/(9*thickness)),1,19);
        for(int n=0;n<count;n++){
            double length=min(1,grams/14)*rng.nextDouble(.66,1.32);
            double curl=p.curl*(1-.30*loosen)*rng.nextDouble(.75,1.24)*(legacy?1:.55+.10*twists);
            double phase=rng.nextDouble(2*PI),bearing=2.4*n+phase*.32,dx=cos(bearing),dz=sin(bearing);
            double r=radius*rng.nextDouble(.49,.83)*(1-.48*tighten),bias=rng.nextDouble(-.38,.38)*radius*(1-.65*tighten);
            double twist=twists*(1-.55*loosen)/8.,drift=length*(.14+.25*twist);
            double spring=clamp(p.firmness+rng.nextDouble(-.09,.09),0,1);
            int width=rng.nextDouble()<thickness-1?2:1;
            int steps=max(3,(int)round(r*length*7)),x=cx,z=cz,y=floor;
            for(int j=0;j<=steps;j++){
                double t=phase+j*length*2*PI/steps;
                // Offset the returning strand so it crosses the first pass instead of retracing it.
                double loop=r*(1+drift*(2.*j/steps-1));
                double wave=(legacy?1:1.45)*curl;
                double u=loop*cos(t)+wave*sin((twists+2)*t+n),v=bias+loop*(.44+.32*spring)*sin(t)+wave*cos(t*twists+phase);
                int tx=cx+clamp((int)round(dx*u-dz*v),-radius,radius-1),tz=cz+clamp((int)round(dz*u+dx*v),-radius,radius-1);
                int ty=floor+(int)round((.5+.5*cos(2*t+n+twist*sin(3*t)))*(1+2*(1-spring))*(1-.38*wet)*(1+.28*tighten));
                if(j==0){x=tx;z=tz;y=ty;}
                while(true){
                    for(int k=0;k<width;k++)if(x+k<cx+radius&&ware.contains(x+k,z)&&y<32){
                        int i=at(x+k,y,z);
                        if(cells[i]==null||liquid!=null&&liquid.token().equals(cells[i].token()))cells[i]=material;
                    }
                    if(x!=tx)x+=Integer.signum(tx-x);else if(z!=tz)z+=Integer.signum(tz-z);else if(y!=ty)y+=Integer.signum(ty-y);else break;
                }
            }
        }
    }
    static void tangle(Craft59 g,int twists){
        String id=g.ids.getFirst();var s=g.shape(id);var p=g.part(id);
        g.clear(id);nest(g.cells,p,s.cx(),s.cz(),s.y(),radius(p),twists,g.session.variation(),1,null,g.ware,g.legacy);
        g.effect="麺を絡めた · "+profile(p).type+(!g.legacy&&twists>=5?" · 緊結":"");
    }
    private static int radius(Part p){return clamp((int)round(cbrt(p.massMg()/1000.)*1.75),3,11);}
    static boolean broth(Part p){
        return Liquids511.liquid(p)&&!p.inputs().isEmpty()&&switch(CookingEngine.role(p.inputs().getFirst())){
            case "water","stock409","broth","soup" -> true;
            default -> false;
        };
    }
    static void bath(Block[] cells,Part soup,int cx,int cz,Ware526 ware){
        clear(cells,soup.token());
        int depth;
        var area=ware.basin();
        if(ware.deep()){
            int columns=area.cardinality();
            double volume=columns*ware.depth*(soup.massMg()/(1000.*ware.capacityMl));
            // A sub-layer pour wets only part of the floor. Larger pours share a level across the vessel.
            if(volume<columns){
                int wanted=max(1,(int)round(volume)),limit=wanted;
                int[] nearby=area.stream().map(i->(((x(i)-cx)*(x(i)-cx)+(z(i)-cz)*(z(i)-cz))<<10)|i).sorted().toArray();
                var drop=new Block("broth",Material58.role(soup,"stock409")?21:45,0,0,0,1,1,1,soup.token());
                for(int y=3;y<3+ware.depth;y++)for(int site:nearby){
                    int i=1024*y+(site&1023);
                    if(cells[i]!=null)continue;
                    cells[i]=drop;
                    if(--limit==0)return;
                }
                if(limit==wanted)shareSurface(cells,drop,ware,area,cx,cz);
                return;
            }else{
                int free=0;
                for(depth=1;depth<=ware.depth;depth++){
                    int layer=0;
                    for(int i=area.nextSetBit(0);i>=0;i=area.nextSetBit(i+1))
                        if(cells[i+1024*(depth+2)]==null)layer++;
                    if(free+layer>=volume){
                        if(depth>1&&volume-free<layer*.5)depth--;
                        break;
                    }
                    free+=layer;
                }
                depth=min(depth,ware.depth);
            }
        }else{
            int radius=clamp((int)round(cbrt(soup.massMg()/1000.)*1.75),2,12);
            depth=clamp((int)round(soup.massMg()/(1000.*radius*radius)*2.1),1,6);
            for(int z=cz-radius;z<=cz+radius;z++)for(int x=cx-radius;x<=cx+radius;x++)
                if(Plating.inner(x,z)&&(x-cx)*(x-cx)+(z-cz)*(z-cz)<=radius*radius)area.set(x+32*z);
        }
        var liquid=new Block("broth",Material58.role(soup,"stock409")?21:45,0,0,0,1,1,1,soup.token());
        boolean any=false;
        for(int column=area.nextSetBit(0);column>=0;column=area.nextSetBit(column+1)){
            int x=x(column),z=z(column);
            // Buoyant loops rest just below or above the meniscus. Ignore columns covered by toppings.
            int low=32,high=2;
            for(int y=3;y<32;y++){
                var cell=cells[at(x,y,z)];if(cell==null)continue;
                if(cell.tile()!=22){low=32;break;}
                low=min(low,y);high=y;
            }
            if(low<32){
                // Align the crest, not the bottom: crossings stay submerged under the loop.
                int crest=3+depth-(sin(x*1.65+sin(z*.75)*2+z*.6)>.28?0:1);
                int shift=max(3-low,crest-high);
                if(shift!=0){
                    int step=shift>0?-1:1;
                    for(int y=shift>0?high:low;y>=low&&y<=high;y+=step){
                        cells[at(x,y+shift,z)]=cells[at(x,y,z)];cells[at(x,y,z)]=null;
                    }
                }
            }
            int level=3+depth;
            for(int y=3;y<min(32,level);y++){
                int i=at(x,y,z);
                if(cells[i]==null){cells[i]=liquid;any=true;}
            }
        }
        // A second ladle can arrive over a pool that already fills the requested depth.
        if(!any)for(int y=3+depth;y<3+(ware.deep()?ware.depth:6);y++){
            for(int c=area.nextSetBit(0);c>=0;c=area.nextSetBit(c+1)){
                int i=c+y*1024;
                if(cells[i]==null&&cells[i-1024]!=null&&cells[i-1024].name().equals("broth")){
                    cells[i]=liquid;any=true;
                }
            }
            if(any)break;
        }
        if(!any)shareSurface(cells,liquid,ware,area,cx,cz);
    }
    // Rounded layers may fill the grid before the measured volume fills the vessel.
    // Share the surface, never replacing a solid or another liquid's last visible cell.
    private static void shareSurface(Block[] cells,Block drop,Ware526 ware,BitSet area,int cx,int cz){
        int best=-1,distance=Integer.MAX_VALUE;
        var counts=new HashMap<String,Integer>();
        for(int y=ware.depth+2;y>=3&&best<0;y--){
            for(int c=area.nextSetBit(0);c>=0;c=area.nextSetBit(c+1)){
                int i=c+y*1024;
                var b=cells[i];
                if(b==null||!b.name().equals("broth"))continue;
                int dx=x(c)-cx,dz=z(c)-cz,d=dx*dx+dz*dz;
                if(d<distance&&counts.computeIfAbsent(b.token(),t->count(cells,t))>1){best=i;distance=d;}
            }
        }
        check(best>=0,"汁を注ぐ空きがありません");
        cells[best]=drop;
    }
    static CurryModel submerge(CurryModel m,Part noodles,Part soup,int x,int z,Ware526 ware,long seed,boolean legacy){
        check(ware.contains(x,z),"麺を入れる位置を器の内側にしてください");
        var grid=new ServingGrid(m,CurryModel.Kind.PLATE);
        if(legacy){
            nest(grid.food,noodles,x,z,3,radius(noodles),3,seed,1,strand(soup.token()),ware,true);
            check(count(grid.food,noodles.token())>0,"麺を入れる空きがありません");
        }else{
            var base=grid.food.clone();
            Block[] best=null;
            int bestCount=0,r=radius(noodles);
            int needed=clamp((int)round(noodles.massMg()/1200.),3,24);
            for(int ring=0;ring<=3;ring++)for(int a=0;a<(ring==0?1:8);a++){
                double angle=2*PI*a/8+ring*.37;
                int nx=x+(int)round(cos(angle)*ring*max(2,r*.65));
                int nz=z+(int)round(sin(angle)*ring*max(2,r*.65));
                if(!ware.contains(nx,nz))continue;
                var trial=base.clone();
                nest(trial,noodles,nx,nz,3,r,3,seed+ring*97+a,1,strand(soup.token()),ware);
                int placed=count(trial,noodles.token());
                if(placed>bestCount){best=trial;bestCount=placed;}
                if(placed>=needed){ring=4;break;}
            }
            check(best!=null,"麺を入れる空きがありません");
            System.arraycopy(best,0,grid.food,0,best.length);
        }
        bath(grid.food,soup,16,16,ware);
        return grid.model();
    }
    static CurryModel immerse(CurryModel m,Part soup,int cx,int cz,Ware526 ware){
        var grid=new ServingGrid(m,CurryModel.Kind.PLATE);bath(grid.food,soup,cx,cz,ware);return grid.model();
    }
    static Grip grip(CurryModel model,Part p,String[] words){
        boolean roll=words[0].equals("twirl");
        check(words.length==3||words.length==4,"lift TOKEN HEIGHT [chopsticks|fork] / twirl TOKEN TURNS [HEIGHT]");
        int turns=roll?Integer.parseInt(words[2]):0;
        String tool=roll?"fork":words.length==4?words[3]:"chopsticks";
        int h=roll?(words.length==4?Integer.parseInt(words[3]):14):Integer.parseInt(words[2]);
        check(!roll||turns>=1&&turns<=5,"巻き数は1〜5回です");
        check(h>=2&&h<=24&&Set.of("fork","chopsticks").contains(tool),"高さは2〜24。箸かフォークを選んでください");
        if(model.grip!=null&&model.grip.id.equals(p.token()))return new Grip(p.token(),tool,h,turns,model.grip.x,model.grip.z,p.massMg());
        int left=32,right=0,front=32,back=0;
        for(var b:model.blocks)if(p.token().equals(b.token())){left=min(left,b.x());right=max(right,b.x()+b.w());front=min(front,b.z());back=max(back,b.z()+b.d());}
        check(left<right,"麺が見つかりません");
        return new Grip(p.token(),tool,h,turns,(left+right)/2,(front+back)/2,p.massMg());
    }
    static CurryModel hold(CurryModel m,CurryModel.Kind kind,Part p,Grip grip,long seed,Ware526 ware,boolean legacy){
        var grid=new ServingGrid(m,kind);Block[] cells=grid.food;clear(cells,p.token());
        int cx=grip.x,cz=grip.z,base=kind==CurryModel.Kind.RAMEN?2:3;
        Block broth=null;
        for(var b:m.blocks)if(b.name().equals("broth")&&cx+3>=b.x()&&cx-3<b.x()+b.w()&&cz+3>=b.z()&&cz-3<b.z()+b.d()){
            if(b.y()+b.h()>=base){base=b.y()+b.h();broth=b;}
        }
        int volume=0;
        if(broth!=null)for(int i=0;i<cells.length;i++){
            var b=cells[i];
            if(b!=null&&broth.token().equals(b.token())){
                volume++;
                cells[i]=null;
            }
        }
        int rim=0;
        for(var b:m.blocks)if(b.token()==null&&!tool(b))rim=max(rim,b.y()+b.h());
        int peak=max(rim,min(29,base+grip.height));
        // The grip stays put as the liquid falls and the free end rises.
        if(m.grip==grip)for(var b:m.blocks)if(tool(b)){peak=b.y();break;}
        check(peak<=29&&cx>=6&&cx<=23&&cz>=6&&cz<=24,"器の中央に寄せるか、高さを下げてください");
        double left=clamp((double)p.massMg()/grip.initialMg,0,1);
        var profile=profile(p);var noodle=legacy?strand(p.token()):strand(p);boolean fork=grip.tool.equals("fork");
        int count=clamp((int)ceil(min(p.massMg()/16000.,4)*(legacy?sqrt(left):1)/sqrt(profile.thickness)),1,grip.turns>0?2:4);
        int floor=broth!=null&&kind==CurryModel.Kind.PLATE?max(4,base-2):base;
        if(p.massMg()>6000)nest(cells,p,cx,cz,floor,min(radius(p),kind==CurryModel.Kind.RAMEN?6:10),4,seed,(.37+.20*profile.firmness)*sqrt(left),broth,ware,legacy);
        var tools=new ArrayList<Block>();
        if(fork){
            for(int d=-2;d<=2;d+=2)tools.add(new Block("fork",1,cx-5,peak,cz+d,9,1,1,null));
            tools.add(new Block("fork",1,cx+4,peak,cz-2,2,1,5,null));
            tools.add(new Block("fork",1,cx+6,peak,cz-1,26-cx,1,3,null));
        }else for(int d:new int[]{-1,1}){
            tools.add(new Block("chopsticks",33,cx-5,peak,cz+d,11,1,1,null));
            tools.add(new Block("chopsticks",33,cx+6,peak,cz+2*d,26-cx,1,1,null));
            tools.add(new Block("chopsticks",33,cx+6,peak,cz+d,1,1,1,null));
        }
        for(var b:tools)for(int x=b.x();x<b.x()+b.w();x++)for(int z=b.z();z<b.z()+b.d();z++){
            int i=at(x,peak,z);check(cells[i]==null||p.token().equals(cells[i].token()),"道具が具に当たっています。高く持ち上げてください");cells[i]=b;
        }
        double wet=legacy?0:wetness(p);
        for(int n=0;n<count;n++){
            if(legacy){
                // Pinch adjacent strands in the jaw; only the free lengths fan out.
                int x=grip.turns>0?cx-4+n:fork?cx+(int)round((n-(count-1)*.5)*2.65):cx+n-count/2;
                int start=max(base,peak-(int)ceil(min(grip.height*left,p.massMg()/1100.)));
                var path=new Path(cells,noodle,x,start,cz);
                double stiff=profile.firmness;
                // Suspension straightens soft swollen strands; a firm short lift keeps more of its curl.
                double tension=clamp(left*grip.height/14.,0,1);
                double curl=profile.curl*(.78+.14*n)*(1-.46*tension*(.30+.70*(1-stiff)));
                for(int y=start;y<=peak+1;y++){
                    double f=(double)(peak+1-y)/(peak+2-start);
                    int sweep=(int)round(f*((n%2==0?-1:1)*(1+stiff)+curl*1.6*sin(y*.92+n)+2*(1-left)));
                    double wave=(1-stiff)*sin(f*PI)*(n%2==0?1:-1);
                    if(!fork&&y>=peak-1)path.to(x,y,cz);
                    else path.to(x+sweep+(int)round(wave),y,cz-(int)round(f*(2.4+sin(.6*y+n))+wave));
                    if(profile.thickness>=1.8&&y<peak-1)path.mark(path.x+1,y,path.z);
                }
                int turns=grip.turns;
                if(turns>0){
                    int steps=max(4,(int)ceil(24*turns*left));
                    for(int j=0;j<=steps;j++){
                        double angle=2*PI*j/24.;
                        int advance=(int)round(j*7./(24*turns));
                        path.to(x+advance,peak+(int)round((1.4+.45*sin(angle*2+n))*cos(angle)),cz+(int)round(3*sin(angle)));
                    }
                }else{
                    int reach=fork?3:2;
                    path.to(x,peak+1,cz+reach);
                    int hang=(int)round((.42+.12*(n%4))*(1-.34*stiff)*(1+.28*(1-stiff)*tension)*grip.height*left);
                    for(int k=0;k<=hang;k++)path.to(x+(int)round(curl*sin(k*.73+n)),peak-k,cz+reach+(int)round(stiff*k*.18));
                }
                continue;
            }
            // Pinch adjacent strands in the jaw; the free end hangs downward from them.
            int x=grip.turns>0?cx-3+n*2:cx+(int)round((n-(count-1)*.5)*(fork?2.2:1.35));
            var path=new Path(cells,noodle,x,peak,cz);
            path.mark(x,peak,cz);
            path.to(x,peak+1,cz);
            path.mark(x,peak+1,cz-1);
            path.mark(x,peak+1,cz+1);
            double stiff=profile.firmness;
            double slack=clamp((1-stiff)*.58+wet*.34,0,1);
            double curl=profile.curl*(.72+.16*n)*(1-.62*slack);
            int drop=max(2,peak-base+1);
            int reach=max(1,(int)ceil(drop*left*(.78+.22*slack)));
            int turns=grip.turns;
            if(turns>0){
                int steps=max(6,(int)ceil(10*turns*sqrt(left)));
                for(int j=0;j<=steps;j++){
                    double angle=2*PI*j/10.;
                    int advance=(int)round(j*6./steps)-3;
                    path.to(x+advance,peak+(int)round(1.25*cos(angle)),cz+(int)round(2.4*sin(angle)));
                }
                reach=max(1,reach/3);
            }
            for(int k=1;k<=reach&&peak-k>=3;k++){
                // Wet swollen strands clump into a narrow plumb line; firm strands keep a wider curl.
                double spread=(n-(count-1)*.5)*(fork?1.7:1.1)*(1-slack)*k/max(4.,drop);
                int xx=x+(int)round(spread+curl*1.8*sin(k*.67+n*1.9));
                int zz=cz+(int)round(curl*1.5*cos(k*.53+n)+stiff*(1-slack)*k*.10);
                path.to(clamp(xx,cx-5,cx+5),peak-k,clamp(zz,cz-5,cz+5));
                if(profile.thickness>=1.8&&k<reach*.72)path.mark(path.x+1,path.y,path.z);
                if(slack>.55&&k<reach*.8)path.mark(path.x,path.y,path.z+1);
            }
        }
        for(var b:tools)for(int x=b.x();x<b.x()+b.w();x++)for(int z=b.z();z<b.z()+b.d();z++)cells[at(x,peak,z)]=null;
        if(broth!=null){
            // Refill bottom-up. Lifting strands creates room below the old waterline.
            if(volume>0&&kind==CurryModel.Kind.PLATE&&ware.deep()){
                if(legacy)Bath576.fill(cells,ware,broth,volume);
                else refillLifted(cells,ware,broth,volume);
            }else if(volume>0){
                var pool=new BitSet(1024);
                for(var b:m.blocks)if((p.token().equals(b.token())||broth.token().equals(b.token()))&&b.y()<base)
                    for(int z=b.z();z<b.z()+b.d();z++)pool.set(z*32+b.x(),z*32+b.x()+b.w());
                for(int y=kind==CurryModel.Kind.RAMEN?base-1:3;y<peak&&volume>0;y++)
                    for(int c=pool.nextSetBit(0);c>=0&&volume>0;c=pool.nextSetBit(c+1)){
                        int i=c+y*1024;
                        if(cells[i]==null){cells[i]=broth;volume--;}
                    }
                check(volume==0,"汁を戻せる空間がありません");
            }
        }
        grid.supported=p.token();grid.gripHeight=peak;
        var result=grid.model();result.blocks.addAll(tools);result.grip=grip;
        if(broth!=null)Utensil533.drip(result,p.token(),broth.token(),base+1);
        return result;
    }
    private static final class Path {
        final Block[] cells;final Block material;int x,y,z;
        Path(Block[] cells,Block b,int x,int y,int z){this.cells=cells;material=b;this.x=x;this.y=y;this.z=z;}
        void mark(int x,int y,int z){
            check(Plating.inner(x,z)&&y>=2&&y<32,"麺が器の外に出ます");
            int i=at(x,y,z);if(cells[i]==null)cells[i]=material;
        }
        void to(int a,int b,int c){
            while(x!=a){x+=Integer.signum(a-x);mark(x,y,z);}
            while(z!=c){z+=Integer.signum(c-z);mark(x,y,z);}
            while(y!=b){y+=Integer.signum(b-y);mark(x,y,z);}
            mark(x,y,z);
        }
    }
}
