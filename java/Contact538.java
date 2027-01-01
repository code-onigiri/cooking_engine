package cooking.engine;

import java.util.*;
import static java.lang.Math.*;
import static cooking.engine.Craft59.*;
import cooking.engine.CookingEngine.Part;

/** A shared face counts once. Edges and corners alone cannot conduct. */
final class Contact538 {
    private Contact538(){}
    private record Pair(String a,String b){}

    static void rest(Craft59 g){
        g.syntax(2,32,1,1);int seconds=g.number(0,1,1800);
        var selected=new LinkedHashMap<String,Part>();
        for(var p:g.session.snapshot().parts())if(g.ids.contains(p.token()))selected.put(p.token(),p);
        var areas=new LinkedHashMap<Pair,Integer>();
        var interfaces=new BitSet();
        for(int i=3072;i<g.cells.length;i++){
            var a=g.cells[i];if(a==null||!selected.containsKey(a.token()))continue;
            if(x(i)<31)join(g,i,i+1,selected,areas,interfaces);
            if(z(i)<31)join(g,i,i+32,selected,areas,interfaces);
            if(y(i)<31)join(g,i,i+1024,selected,areas,interfaces);
        }
        check(!areas.isEmpty(),"食材が接していません。重ねるか隣り合わせてください");
        // Strang-like half passes limit the effect of which side of the stack was visited first.
        var pairs=new ArrayList<>(areas.keySet());
        var crusts=new HashSet<String>();
        for(var p:selected.values())if(Moisture5132.fried(g,p))crusts.add(p.token());
        var donors=new HashMap<String,Set<String>>();
        for(int pass=0;pass<2;pass++){
            for(var pair:pairs){
                var a=selected.get(pair.a);var b=selected.get(pair.b);
                if(crusts.contains(a.token())&&Liquids511.liquid(b)||absorbent(a)&&!absorbent(b)){
                    var swap=a;a=b;b=swap;
                }
                boolean wick=a.waterMg()>0&&(crusts.contains(b.token())?Liquids511.liquid(a):absorbent(b)&&!absorbent(a));
                long before=wick?g.part(b.token()).waterMg():0;
                g.session.execute("touch "+a.token()+" "+b.token()+" "+areas.get(pair)+" "+seconds+" "+(wick?1:0));
                if(wick&&g.part(b.token()).waterMg()>before)
                    donors.computeIfAbsent(b.token(),k->new HashSet<>()).add(a.token());
            }
            Collections.reverse(pairs);
        }
        g.session.execute("store room "+seconds);
        long uptake=0;var changes=new LinkedHashSet<String>();
        var touched=new HashSet<String>();
        var films=new HashSet<String>();
        for(var pair:pairs){touched.add(pair.a);touched.add(pair.b);}
        for(var p:g.session.snapshot().parts()){
            String id=p.token();if(!touched.contains(id))continue;
            var old=selected.get(id);
            if(p.waterMg()>old.waterMg()){
                uptake+=p.waterMg()-old.waterMg();
                var wet=new BitSet();
                var sources=donors.getOrDefault(id,Set.of());
                for(int i=interfaces.nextSetBit(0);i>=0;i=interfaces.nextSetBit(i+1))if(g.is(i,id))
                    for(int step:Coat549.FACES){
                        int j=i+step;
                        if(!Coat549.edge(i,step)&&interfaces.get(j)&&g.cells[j]!=null&&sources.contains(g.cells[j].token())){
                            wet.set(i);break;
                        }
                    }
                if(crusts.contains(id))Moisture5132.dip(g,p,wet);
                else for(int i=wet.nextSetBit(0);i>=0;i=wet.nextSetBit(i+1))
                    g.cells[i]=Contact511.surface(g.cells[i],59);
            }
            if(Bond556.tack(p)>0)films.add(id);
            if(p.tempC()>=43&&Bond556.primary(p).equals("cheese")){
                var s=g.shape(id);Contact511.melt(g,id,s);changes.add("チーズが溶けた");
            }else if(p.tempC()>=36&&p.inputs().stream().anyMatch(k->CookingEngine.family(k).equals("vegetable"))){
                Contact511.set(g,id,57,true);changes.add("野菜がしんなりした");
            }
        }
        // Use the original interface, not patches that just changed hands or newly formed drips.
        long stuck=0;
        var patches=new LinkedHashMap<Pair,BitSet>();
        if(!films.isEmpty())for(int i=interfaces.nextSetBit(3072);i>=0;i=interfaces.nextSetBit(i+1)){
            if(g.cells[i]==null||!films.contains(g.cells[i].token()))continue;
            String id=g.cells[i].token();
            // A corner pixel can attach only once. Prefer support underneath to lateral contact.
            for(int step:Coat549.FACES){
                int j=i+step;
                if(Coat549.edge(i,step)||!interfaces.get(j)||g.cells[j]==null)continue;
                String base=g.cells[j].token();
                if(!touched.contains(base)||id.equals(base)||films.contains(base)&&step!=-1024)continue;
                patches.computeIfAbsent(new Pair(id,base),k->new BitSet()).set(i);
                break;
            }
        }
        for(var e:patches.entrySet())stuck+=Coat549.fuse(g,e.getKey().a,e.getKey().b,e.getValue(),seconds);
        if(stuck>0)changes.add("付着 "+stuck+" mg");
        g.effect="接触 "+areas.size()+"組 · "+seconds+"秒 · 移動した水分 "+uptake+" mg"+(changes.isEmpty()?"":" · "+String.join("・",changes));
    }
    private static boolean absorbent(Part p){
        return Material58.role(p,"loaf")||Material58.role(p,"bun")||Material58.role(p,"crumb")||Material58.role(p,"rice")||Material58.role(p,"tofu");
    }
    private static void join(Craft59 g,int i,int j,Map<String,Part> selected,Map<Pair,Integer> areas,BitSet faces){
        if(g.cells[j]==null)return;
        String a=g.cells[i].token(),b=g.cells[j].token();if(a.equals(b)||!selected.containsKey(b))return;
        areas.merge(a.compareTo(b)<0?new Pair(a,b):new Pair(b,a),1,Integer::sum);
        faces.set(i);faces.set(j);
    }
}
