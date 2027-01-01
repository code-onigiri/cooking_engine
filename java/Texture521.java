package cooking.engine;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/** Ingredient- and process-driven per-face texture pages at the serving atlas's 32px/block density. */
public final class Texture521 {
    private static final int TILE=32, SIZE=256;
    private static final int EGG=1,ONION=2,TOMATO=4,ROOT=8;
    private static final int RICE=16,MINCE=32,SHRED=64;
    private static final int FISH=128,CAP=256,LOTUS=512,VEGETABLE=1024;
    private static final int SALMON=1<<11,TUNA=1<<12,MACKEREL=1<<13,CHICKEN=1<<14,PORK=1<<15;
    private static final int CARROT=1<<16,APPLE=1<<17,AVOCADO=1<<18;
    private static final int OILY=1<<19,FRUIT=1<<20;
    private static final int DRY_DOUGH=1<<21,WET_DOUGH=1<<22,GOLD_DOUGH=1<<23;
    private record Material(String token,int tile,String tissue){}
    private record Plane(double offset,Plate512.Face heat){}
    private record Shape(double cx,double cy,double cz,double rx,double ry,double rz){}
    private static final int CURD=21,MILK=22,STARCH_GEL=23;
    private record Finish(double moisture,double oil,double crisp,double melt,double solids,double gel,double emulsion,int puree){}
    private record Key(Surface512.Tile tile,int material,int treatment,int form,int face,int cooked,int section,
                       Shape shape,int proof,int kind,Plane plane,Finish finish,String tissue){}
    private static final class Box{
        int lx=32,ly=32,lz=32,hx=-1,hy=-1,hz=-1;
        void add(CurryModel.Block b){
            lx=min(lx,b.x());ly=min(ly,b.y());lz=min(lz,b.z());
            hx=max(hx,b.x()+b.w()-1);hy=max(hy,b.y()+b.h()-1);hz=max(hz,b.z()+b.d()-1);
        }
        void add(Box o){lx=min(lx,o.lx);ly=min(ly,o.ly);lz=min(lz,o.lz);hx=max(hx,o.hx);hy=max(hy,o.hy);hz=max(hz,o.hz);}
        boolean near(Box o){
            return lx<=o.hx+2&&o.lx<=hx+2&&lz<=o.hz+2&&o.lz<=hz+2&&ly<=o.hy+1&&o.ly<=hy+1;
        }
        Shape shape(){return new Shape((lx+hx+1)/2.,(ly+hy+1)/2.,(lz+hz+1)/2.,(hx-lx+1)/2.,(hy-ly+1)/2.,(hz-lz+1)/2.);}
    }
    private final Map<String,String> forms;
    private final Map<String,Set<String>> actions=new HashMap<>();
    private final long seed;
    private final Map<Key,Integer> indices=new LinkedHashMap<>();
    private final Map<CurryModel.Block,int[]> faces=new IdentityHashMap<>(),interiors=new IdentityHashMap<>();

    public Texture521(List<CurryModel.Block> blocks,Map<String,Plate512.Face> surfaces,
                      List<CookingEngine.Part> parts,Map<String,String> forms,List<String> actions,long seed){
        this(blocks,surfaces,parts,forms,actions,seed,Map.of(),new Phase586.State());
    }

    Texture521(List<CurryModel.Block> blocks,Map<String,Plate512.Face> surfaces,
               List<CookingEngine.Part> parts,Map<String,String> forms,List<String> actions,long seed,
               Map<String,Dough585.State> doughs,Phase586.State phase){
        var byToken=new HashMap<String,CookingEngine.Part>();
        for(var part:parts){
            byToken.put(part.token(),part);
            if(!part.inputs().isEmpty()&&CookingEngine.hasRole(part.inputs().getFirst(),"onion")){
                double light=.35*Matter554.cooked(part)*Material58.moisture(part);
                if(light>.01)transmission.put(part.token(),light);
            }
        }
        this.forms=forms;this.seed=seed;
        var purees=new HashMap<String,Integer>();
        for(String action:actions){
            var words=action.split(" ");
            if(words.length<2)continue;
            String[] ids=words[1].split(",");
            for(String id:ids)this.actions.computeIfAbsent(id,k->new HashSet<>()).add(words[0]);
            if(words[0].equals("blend")&&words.length==3){
                int color=puree(ids,byToken,Integer.parseInt(words[2]));
                for(String id:ids)purees.put(id,color);
            }
        }
        // Interior textures are sampled in plate-world coordinates. Group touching slices of
        // the same preparation so a cut egg, roast or onion keeps one center across child tokens.
        var boxes=new HashMap<String,Box>();
        for(var b:blocks)if(b.token()!=null)boxes.computeIfAbsent(b.token(),k->new Box()).add(b);
        var parent=new HashMap<String,String>();
        for(String token:boxes.keySet())parent.put(token,token);
        var tokens=new ArrayList<>(boxes.keySet());
        for(int i=0;i<tokens.size();i++)for(int j=i+1;j<tokens.size();j++){
            String a=tokens.get(i),b=tokens.get(j);
            var pa=byToken.get(a);var pb=byToken.get(b);
            if(pa==null||pb==null||pa.cut().equals("none")||!boxes.get(a).near(boxes.get(b))
                ||!pa.cut().equals(pb.cut())||!pa.product().equals(pb.product())||!pa.inputs().equals(pb.inputs()))continue;
            String ra=root(parent,a),rb=root(parent,b);
            if(!ra.equals(rb))parent.put(rb,ra);
        }
        var shapes=new HashMap<String,Shape>();var proofs=new HashMap<String,Integer>();
        var groupBox=new HashMap<String,Box>();var groupProof=new HashMap<String,Double>();
        for(String token:tokens){
            String r=root(parent,token);
            groupBox.computeIfAbsent(r,k->new Box()).add(boxes.get(token));
            var dough=doughs.get(token);
            if(dough!=null)groupProof.merge(r,dough.porosity(),Math::max);
        }
        for(String token:tokens){
            String r=root(parent,token);
            shapes.put(token,groupBox.get(r).shape());
            proofs.put(token,(int)round(100*groupProof.getOrDefault(r,0.)));
        }
        var raw=new Plate512.Face(0,0,false);
        var byMaterial=new HashMap<Material,CurryModel.Block>();
        for(var b:blocks){
            if(Tools539.material(b)){
                int[] toolFaces=new int[6];
                for(int side=0;side<6;side++){
                    var k=new Key(new Surface512.Tile(b.tile(),0,false),-b.tile(),0,0,side==0?0:1,0,0,null,0,0,null,null,"");
                    toolFaces[side]=indices.computeIfAbsent(k,x->64+indices.size());
                }
                faces.put(b,toolFaces);continue;
            }
            var part=b.token()==null?null:byToken.get(b.token());
            if(part==null)continue;
            String name=b.name();
            if(ServingGrid.biteMask(name)!=0)name=name.substring(name.indexOf('_',5)+1);
            String tissue=switch(name){
                case "skin","head","eye","fin","tail","bone","fiber","fat","core","seed","pulp","leaf","vein","shell" -> name;
                default -> "";
            };
            var key=new Material(b.token(),b.tile(),tissue);
            var existing=byMaterial.get(key);
            if(existing!=null){
                faces.put(b,faces.get(existing));
                if(interiors.containsKey(existing))interiors.put(b,interiors.get(existing));
                continue;
            }
            var state=surfaces.get(b.token());
            if(state==null){
                double heat=min(1,part.brown()/100.);
                state=heat==0?raw:new Plate512.Face(heat,heat,false);
            }
            int[] ids=new int[6];
            boolean gel=b.tile()==59&&phase.gel(b.token())>0;
            int mat=material(part,b.tile(),name,gel),t=treatment(part),form=form(b.token(),part),kind=kind(part);
            if(mat==12||mat==14||mat==20)liquids.put(ids,mat==20?3:2);
            Shape shape=shapes.get(b.token());int proof=proofs.getOrDefault(b.token(),0);
            int section=section(part,mat,kind);
            boolean vegetable=section==3||section>=6;
            if(vegetable)kind|=VEGETABLE;
            // 57/59 describe the process on the grid, not the flesh beneath it.
            int base=vegetable&&section!=10?vegetableTile(part,b.tile()):b.tile();
            int cooked=vegetable?(int)round(8*Matter554.cooked(part)):
                (mat==1||(kind&EGG)!=0)?(int)round(8*max(0,min(1,part.coreSet()))):0;
            boolean local=mat==1&&b.tile()>=48&&b.tile()<=55&&surfaces.containsKey(b.token());
            // The first two local heat steps are protein setting, not crust.
            if(local)cooked=min(8,(b.tile()-48)*3);
            double mass=max(1,part.massMg());
            double oil=part.craft()==null?0:min(1,part.craft().oilMg()*12/mass);
            double crisp=mat==5?max(part.crisp(),-.75*expm1(-part.frySeconds()/30.)):part.crisp();
            if(mat==5&&b.tile()==59)crisp*=.12;
            var finish=new Finish(min(1,(part.waterMg()+part.brothMg())/mass),oil,crisp,
                mat==3&&b.tile()==58?Body525.meltFraction(part):0,
                mat==12||mat==14?min(1,part.flavorMg()*8/mass):0,
                gel?phase.viscosity(part):0,b.tile()==61?phase.emulsion(b.token()):0,purees.getOrDefault(b.token(),0));
            if(mat==1&&part.inputs().stream().map(Menu53::nameOf).anyMatch(n->n.endsWith(" 焼き")||n.endsWith(" ゆで")||n.endsWith(" 蒸し")))cooked=8;
            for(int face=0;face<6;face++){
                double heat=local?max(0,b.tile()-50)/5.:(face==0?state.up():face==1?state.down():state.edge());
                if(local&&face<2&&shape.ry()==.5)heat=min(heat,face==0?state.up():state.down());
                boolean across=state.across() ^ (face==2||face==3);
                Key k=new Key(new Surface512.Tile(base,heat,across),mat,t,form,face,cooked,0,(kind&(EGG|AVOCADO))!=0?shape:null,0,kind,null,finish,tissue);
                ids[face]=indices.computeIfAbsent(k,x->64+indices.size());
            }
            faces.put(b,ids);
            if(section==5&&(name.equals("yolk")||tissue.equals("shell")||Material58.role(part,"white")||Material58.role(part,"yolk")))section=0;
            if(section!=0){
                int[] inside=new int[6];
                for(int face=0;face<6;face++){
                    var tile=new Surface512.Tile(section==5?23:base,0,false);
                    // Only exposed knife ends have a real plane. The section viewer also
                    // requests central slices of intact pieces, including the horizontal one.
                    var box=boxes.get(b.token());
                    double offset=switch(face){
                        case 2 -> (box.lz-shape.cz)/shape.rz;
                        case 3 -> (box.hz+1-shape.cz)/shape.rz;
                        case 4 -> (box.hx+1-shape.cx)/shape.rx;
                        case 5 -> (box.lx-shape.cx)/shape.rx;
                        default -> 0;
                    };
                    Plane plane=new Plane(abs(offset)<1?offset:0,state);
                    Key k=new Key(tile,mat,t,form,face,cooked,section,shape,proof,kind,plane,null,tissue);
                    inside[face]=indices.computeIfAbsent(k,x->64+indices.size());
                }
                interiors.put(b,inside);
            }
            byMaterial.put(key,b);
        }
        // Cached face arrays are shared by all pieces of a material. Only the
        // sides newly exposed to teeth lose their crust.
        for(var b:blocks){
            int mask=ServingGrid.biteMask(b.name());
            if(mask==0)continue;
            int[] inside=interiors.get(b);
            if(inside==null)continue;
            int[] ids=faces.get(b).clone();
            for(int side=0;side<6;side++)if((mask&(1<<side))!=0)ids[side]=inside[side];
            int layer=liquidLayer(b);
            if(layer!=0)liquids.put(ids,layer);
            faces.put(b,ids);
        }
    }

    final Map<String,Double> transmission=new HashMap<>();
    // Blocks of the same material share a face array, even on partially emulsified portions.
    private final Map<int[],Integer> liquids=new IdentityHashMap<>();
    int liquidLayer(CurryModel.Block b){return liquids.getOrDefault(faces.get(b),0);}
    /** Returns generated tile IDs in up/down/north/south/east/west order, or null for base UVs. */
    int[] indices(CurryModel.Block b){return faces.get(b);}
    /** Returns generated cut-face tile IDs in up/down/north/south/east/west order, or null when no interior is modeled. */
    public int[] interior(CurryModel.Block b){return interiors.get(b);}

    private void paint(BufferedImage image,BufferedImage source,int slot,Key key){
        var tile=key.tile();
        Surface512.paint(image,source,slot,tile.base(),tile.heat(),tile.across(),tile.base());
        detail(image,slot,key);
    }

    // Render only the UV samples visible from above. Use the export painter, not a second palette.
    void sampleTop(BufferedImage atlas,CurryModel.Block[] top,int[] pixels){
        var keys=new ArrayList<>(indices.keySet());
        var image=new BufferedImage(TILE,TILE,BufferedImage.TYPE_INT_ARGB);
        var columns=new HashMap<Integer,BitSet>();
        for(int i=0;i<top.length;i++)if(top[i]!=null){
            var ids=indices(top[i]);
            if(ids==null)throw new IllegalStateException("食材のテクスチャなし: "+top[i].token());
            columns.computeIfAbsent(ids[0],k->new BitSet()).set(i);
        }
        columns.forEach((id,sites)->{
            paint(image,atlas,0,keys.get(id-64));
            for(int i=sites.nextSetBit(0);i>=0;i=sites.nextSetBit(i+1))
                pixels[i]=image.getRGB(i%32,i/32);
        });
    }

    /** Generated pages only; page tile numbering follows IDs starting at 64. */
    public List<byte[]> pages(byte[] atlas)throws IOException{
        var result=new ArrayList<byte[]>();
        if(indices.isEmpty())return result;
        for(var image:images(ImageIO.read(new ByteArrayInputStream(atlas)))){
            var out=new ByteArrayOutputStream();ImageIO.write(image,"png",out);result.add(out.toByteArray());
        }
        return result;
    }

    List<BufferedImage> images(BufferedImage source){
        var keys=new ArrayList<>(indices.keySet());
        var result=new ArrayList<BufferedImage>();
        for(int start=0;start<keys.size();start+=64){
            int end=min(keys.size(),start+64);
            var image=new BufferedImage(SIZE,SIZE,BufferedImage.TYPE_INT_ARGB);
            for(int i=start;i<end;i++)paint(image,source,i-start,keys.get(i));
            result.add(image);
        }
        return result;
    }

    private static String root(Map<String,String> parent,String token){
        String r=token;
        while(!parent.get(r).equals(r))r=parent.get(r);
        return r;
    }
    private int kind(CookingEngine.Part p){
        if(p.craft()!=null&&p.craft().blend()!=null){
            var blend=p.craft().blend();
            int texture=blend.dry()?DRY_DOUGH:blend.sticky()?WET_DOUGH:0;
            return texture|(blend.durum()>.2||blend.egg()>.1||blend.alkali()>.002?GOLD_DOUGH:0);
        }
        int out=switch(Grain550.kind(p,acted(p,"loosen"))){
            case RICE->RICE;case MINCE->MINCE;case SHRED->SHRED;default->0;
        };
        var keys=new ArrayList<>(p.inputs());keys.add(p.product());
        for(String key:keys){
            String role=CookingEngine.role(key),family=CookingEngine.family(key);
            if(family.equals("egg")||Set.of("egg","white","yolk").contains(role))out|=EGG;
            if(family.equals("fish")){
                out|=FISH;
                if(Forge24.library.containsKey(key)&&Matter554.fat(key)>=.08)out|=OILY;
                String label=Menu53.nameOf(key);
                if(label.contains("（さけ・ます類）"))out|=SALMON;
                else if(label.contains("（まぐろ類）")||label.contains("（かつお類）"))out|=TUNA;
                else if(label.contains("（さば類）"))out|=MACKEREL;
            }
            if(role.equals("chicken"))out|=CHICKEN;
            if(role.equals("pork"))out|=PORK;
            if(role.equals("carrot"))out|=CARROT;
            if(family.equals("fruit"))out|=FRUIT;
            if(key.equals("jp07006"))out|=AVOCADO;
            if(key.equals("jp07176")||key.equals("jp07148")||key.equals("jp07180"))out|=APPLE;
            if((role.equals("beef")||role.equals("pork"))&&!key.equals("lean"))out|=CAP;
            if(key.equals("jp06317")||key.equals("jp06318")||key.equals("jp06371"))out|=LOTUS;
            if(role.equals("onion"))out|=ONION;
            if(role.equals("tomato"))out|=TOMATO;
            if(family.equals("tuber")||Set.of("carrot","potato","sweetPotato").contains(role))out|=ROOT;
        }
        return out;
    }
    // Pigments disperse in the liquid, but a dry mix still shows individual grains.
    private static int puree(String[] ids,Map<String,CookingEngine.Part> parts,int strength){
        if(strength<=75)return 0;
        boolean liquid=false;
        double total=0,r=0,g=0,b=0;
        for(String id:ids){
            var p=parts.get(id);
            if(p==null||p.inputs().isEmpty())continue;
            int tile=Plating.layerTile(p);
            int color=switch(tile){
                case 20 -> 0x458139;
                case 14,43 -> 0xd23524;
                case 7 -> 0xe87c25;
                case 42,11 -> 0xfff2d4;
                case 8 -> 0xdcb566;
                default -> 0;
            };
            if(tile==45||tile==42)liquid=true;
            if(color==0)continue;
            double mass=p.massMg()*(tile==20||tile==14?4.:1.);
            total+=mass;r+=mass*(color>>16);g+=mass*(color>>8&255);b+=mass*(color&255);
        }
        return liquid&&total>0?(strength-75)<<24|(int)(r/total)<<16|(int)(g/total)<<8|(int)(b/total):0;
    }

    static int vegetableTile(CookingEngine.Part p,int tile){
        if(tile==20&&!p.inputs().isEmpty()&&CookingEngine.hasRole(p.inputs().getFirst(),"tomato"))return 14;
        if(tile!=57&&tile!=59&&tile!=47)return tile;
        // Bell peppers share the generic vegetable tile but ripen to different colors.
        for(String key:p.inputs()){
            switch(key){
                case "jp06245","jp06246" -> {return 20;}
                case "jp06247","jp06248","jp06251" -> {return 14;}
                case "jp06249","jp06250" -> {return 41;}
                case "jp06393","jp06394" -> {return 7;}
            }
        }
        if(tile==47)return tile;
        return Plating.fleshTile(p);
    }
    private static int section(CookingEngine.Part p,int mat,int kind){
        if(p.craft()!=null&&p.craft().coatMg()>0||mat==5)return 4;
        if(mat==1)return 1;
        if(mat==6)return 2;
        if((kind&EGG)!=0)return 5;
        if((kind&ONION)!=0)return 6;
        if((kind&TOMATO)!=0)return 7;
        if((kind&LOTUS)!=0)return 9;
        if((kind&ROOT)!=0)return 8;
        if((kind&(APPLE|AVOCADO|FRUIT))!=0)return 10;
        return p.inputs().stream().anyMatch(k->CookingEngine.family(k).equals("vegetable"))?3:0;
    }
    private int form(String token,CookingEngine.Part p){
        String shape=forms.getOrDefault(token,"");
        return switch(shape){
            case "drape" -> 3;
            case "stir","blend","mould" -> 6;
            case "pleat" -> 8;
            case "crescent" -> 7;
            case "crimp" -> 4;
            case "pull" -> 5;
            case "noodle" -> 9;
            default -> !p.cut().equals("none")||acted(p,"knife","divide","peel")||shape.equals("knife")?1:
                p.inputs().stream().anyMatch(k->CookingEngine.family(k).equals("vegetable"))?2:0;
        };
    }
    private int treatment(CookingEngine.Part p){
        boolean charred=acted(p,"char","burn","焦げ");
        boolean fried=acted(p,"fry","fried","揚げ");
        boolean melted=acted(p,"melt","flow","溶け");
        if(charred||p.brown()>65)return 4;
        if(fried||(p!=null&&(p.frySeconds()>0||p.craft()!=null&&p.craft().oilMg()>0)))return 3;
        if(melted)return 2;
        if(acted(p,"drip","pour","drizzle"))return 6;
        if(acted(p,"soak","infuse"))return 5;
        if(p!=null&&(p.brothMg()>0||p.waterMg()>p.massMg()*.35))return 1;
        return 0;
    }
    private boolean acted(CookingEngine.Part p,String... words){
        var ops=actions.get(p.token());if(ops!=null)for(String word:words)if(ops.contains(word))return true;
        return false;
    }
    private static int material(CookingEngine.Part p,int tile,String name,boolean gel){
        if(tile==57||tile==59||tile==61||tile==62||tile==42||tile==35){
            String role=p.inputs().isEmpty()?p.product():CookingEngine.role(p.inputs().getFirst());
            if(gel&&(role.equals("water")||Phase586.powder(p)))return STARCH_GEL;
            if(tile==61&&Liquids511.oil(p))return 2;
            if(role.equals("tofu")||p.product().equals("tofu"))return CURD;
            if(tile==42||role.equals("milk")||role.equals("cream")||role.equals("skim")||role.equals("soyMilk"))return MILK;
            if(gel&&role.equals("stock409"))return 14;
        }
        if(tile==63||tile==59&&p.frySeconds()>0)return 5;
        if(name.equals("crack"))return 16;
        if(Matter554.cracker(p))return 17;
        if(Matter554.mochi(p))return 18;
        if(Material58.role(p,"cocoa"))return 19;
        if(p.tempC()>=0){
            if(tile==21&&name.equals("broth")||tile==45&&Material58.role(p,"stock409"))return 14;
            if(tile==29&&(name.equals("oil")||!p.inputs().isEmpty()&&CookingEngine.hasRole(p.inputs().getFirst(),"oil")))return 20;
            if(tile==45&&(name.equals("condensate")||Material58.role(p,"water")))return 12;
        }
        if(Material58.role(p,"sausage"))return 15;
        if(tile==29&&(name.equals("juices")||p.product().toLowerCase(Locale.ROOT).contains("juice")||p.brothMg()>0))return 13;
        if(p.frySeconds()>0&&Material58.role(p,"flour")&&(tile==32||tile==47))return 5;
        if(p.craft()!=null&&p.craft().blend()!=null&&!Noodles529.noodle(p))return 6;
        if(tile==22||Noodles529.noodle(p))return switch(Noodles529.profile(p).type()){
            case "中華麺"->8;case "そば"->9;case "そうめん"->10;case "パスタ"->11;default->7;
        };
        String s=(p.product()+" "+String.join(" ",p.inputs())).toLowerCase(Locale.ROOT);
        if(p.inputs().stream().anyMatch(k->CookingEngine.meat(k)||CookingEngine.family(k).equals("fish"))||s.contains("fish"))return 1;
        if(s.contains("bread")||s.contains("bun")||s.contains("flour")||s.contains("wheat")||Material58.role(p,"loaf"))return 6;
        if(p.inputs().stream().anyMatch(k->CookingEngine.hasRole(k,"flour")||CookingEngine.hasRole(k,"wheat"))&&tile==47)return 6;
        if(p.craft()!=null&&p.craft().coatMg()>p.craft().oilMg())return 5;
        if(p!=null&&p.craft()!=null&&p.craft().oilMg()>0)return 2;
        if(s.contains("oil")||s.contains("butter")||s.contains("fat"))return 2;
        if(s.contains("cheese")||s.contains("milk"))return 3;
        if(s.contains("sauce")||s.contains("ketchup")||s.contains("tomato")||s.contains("broth"))return 4;
        return 0;
    }
    private static double[] projection(Key key){
        Shape s=key.shape();
        if(s==null)return new double[]{15.5,15.5,16,16,0};
        return switch(key.face()){
            case 0,1 -> new double[]{s.cx(),s.cz(),max(.5,s.rx()),max(.5,s.rz()),max(s.rx(),s.rz())};
            case 2,3 -> new double[]{s.cx(),32-s.cy(),max(.5,s.rx()),max(.5,s.ry()),max(s.rx(),s.rz())};
            default -> new double[]{s.cz(),32-s.cy(),max(.5,s.rz()),max(.5,s.ry()),max(s.rx(),s.rz())};
        };
    }
    private static int blend(int a,int b,double f){return (int)round(a+(b-a)*max(0,min(1,f)));}
    private static double smooth(double x){x=max(0,min(1,x));return x*x*(3-2*x);}
    private static int tint(int a,int b,double f){
        return blend(a>>16,b>>16,f)<<16|blend(a>>8&255,b>>8&255,f)<<8|blend(a&255,b&255,f);
    }
    // Muscle blocks and knife faces share the same flake boundaries. Heat sets the
    // flesh first; browning and contact marks are applied independently afterwards.
    private static int flake(int kind,int x,int y){
        return floorMod(x+(int)round(abs(y-15.5)*.6+sin(y*.47)),(kind&TUNA)!=0?7:5);
    }
    private static int fishFlesh(int kind,int x,int y,double set,boolean cut){
        boolean salmon=(kind&SALMON)!=0,tuna=(kind&TUNA)!=0;
        int flesh=salmon?tint(0xef663c,0xf5b383,set):tuna?tint(0xa62639,0xb7816a,set):
            (kind&MACKEREL)!=0?tint(0xb97568,0xd5b695,set):tint(0xdbaea0,0xffefd3,set);
        int band=flake(kind,x,y);
        if(cut){
            boolean rich=(kind&OILY)!=0;
            if(band==0)return tint(flesh,0xfff4db,rich?.89:salmon?.78:.43);
            if(band==1)return tint(flesh,0x822c22,.18+.16*set);
            if(rich&&band==4&&sin(y*.65+x*.3)>.45)return tint(flesh,0xffe8bc,.55);
        }
        return band==0?tint(flesh,0xfff1d3,salmon?.78:tuna?.27:.45):flesh;
    }
    private static int fishSkin(int kind,String tissue,int tile,int x,int y,double set,double heat){
        boolean fin=tissue.equals("fin")||tissue.equals("tail");
        int scale=(kind&TUNA)!=0?0x293e55:(kind&SALMON)!=0?0x517883:0x426679;
        if(tile==56)scale=0xd6d4b9;
        else if(fin)scale=(x+y)%3==0?0x799398:0x273e50;
        else if(tissue.equals("head"))scale=0x374e5a;
        else if((kind&MACKEREL)!=0)scale=floorMod(x+(int)round(sin(y*.89)),4)<2?0x203748:0x578b91;
        else if((kind&SALMON)!=0&&(3*x+7*y)%13==0)scale=0x22303b;
        return tint(tint(scale,0xa89979,.4*set),0x905025,heat);
    }
    private void detail(BufferedImage image,int tile,Key key){
        int ox=(tile%8)*TILE,oy=(tile/8)*TILE;
        int[] pixels=((java.awt.image.DataBufferInt)image.getRaster().getDataBuffer()).getData();
        var brush=new Brush(key,seed);
        for(int y=0;y<TILE;y++)for(int x=0;x<TILE;x++){
            int index=(oy+y)*image.getWidth()+ox+x;
            pixels[index]=brush.shade(pixels[index],x,y);
        }
    }

    // One scratch object per tile, not per pixel. Keep the shading passes below
    // HotSpot's huge-method limit so the inner loop can actually be compiled.
    private static final class Brush {
        final Key key;
        final int mat,t,form,face,baseTile,kind;
        final long s,contactSeed;
        final double[] projection;
        final double offset,set,soft;
        final boolean fish,cap,chicken,pork,fat,scales,leaf,moltenCheese,onion,cut,grainZ,endGrain,wrinkle,muscle,plant;
        final Finish finish;
        final String tissue;
        int emulsion;
        double gloss,heat;
        int r,g,b;
        double v,dose;

        Brush(Key key,long seed){
            this.key=key;
            mat=key.material();t=key.treatment();form=key.form();face=key.face();
            int direction=key.section()!=0&&face>=2?face&~1:face;
            s=seed+key.tile().base()*131L+mat*977L+direction*41L;
            projection=projection(key);
            offset=key.plane()==null?0:key.plane().offset;
            fish=(key.kind()&FISH)!=0;cap=(key.kind()&(CAP|MINCE|FISH))==CAP;
            finish=key.finish();
            baseTile=key.tile().base();kind=key.kind();
            tissue=key.tissue();
            chicken=(kind&CHICKEN)!=0;pork=(kind&PORK)!=0;
            fat=mat==1&&(tissue.equals("fat")||cap&&baseTile==41);
            scales=mat==1&&fish&&(tissue.equals("skin")||tissue.equals("head")||tissue.equals("fin")||tissue.equals("tail")
                ||tissue.isEmpty()&&(baseTile==40||face==1&&key.section()==0));
            leaf=tissue.equals("leaf")||tissue.equals("vein");
            set=key.cooked()/8.;
            heat=key.tile().heat();
            moltenCheese=mat==3&&baseTile==58;
            if(moltenCheese)heat*=.55;
            soft=(key.kind()&VEGETABLE)==0?0:key.cooked()/8.*(1-heat);
            onion=(key.kind()&ONION)!=0;
            cut=key.section()!=0;
            grainZ=cut&&key.plane().heat.across();
            endGrain=face>=2&&(face<4)==grainZ;
            wrinkle=!cut&&(tissue.equals("skin")||scales&&tissue.isEmpty());
            contactSeed=seed+direction*41L;
            double rendered=fat?max(heat,key.cooked()/8.):0;
            gloss=finish==null?0:max(max(rendered,finish.oil),finish.moisture*(1-finish.crisp)*(1-heat));
            if(moltenCheese&&finish!=null)gloss=.08+.82*finish.melt;
            muscle=mat==1&&(key.section()==0||key.section()==1);
            plant=(kind&VEGETABLE)!=0&&mat!=5;
            emulsion=-1;
            if(mat>=0&&baseTile==61&&form!=8){
                int liquid=mat==2?0xf9b92b:mat==MILK?0xf9f5e4:0x9dccd2;
                emulsion=tint(liquid,0xf9ebbd,finish==null?0:sqrt(finish.emulsion));
            }
        }
        int shade(int argb,int x,int y){
            r=argb>>>16&255;g=argb>>>8&255;b=argb&255;
            double grain=noise(x,y,s);
            base(x,y,grain);
            interior(x,y,grain);
            return surface(argb,x,y,grain);
        }
        private void base(int x,int y,double grain){
            double u=x+.5,w=y+.5;
            double fibers=(mat==1||mat==2||mat==5)?sin((key.tile().across()?x:y)*.83+grain*2):0;
            double skin=(mat==1||mat==4)?sin(x*.38+sin(y*.29)*2):0;
            v=grain*10-5+fibers*7+skin*3;
            if(form==1&&face>=2&&((x+y+(int)(s&7))%9<2)){r=min(255,r+19);g=min(255,g+14);b=min(255,b+8);}
            if(mat==6){
                double raw=key.tile().base()==16||key.tile().base()==33?0:1-min(1,key.tile().heat()*2.5);
                int shade=(int)(grain*10)+((x+2*y)%11==0?8:0);
                r=(int)(r*(1-raw)+(235+shade)*raw);g=(int)(g*(1-raw)+(218+shade)*raw);b=(int)(b*(1-raw)+(181+shade)*raw);
            }
            if(mat<0){
                int rgb=switch(-mat){
                    case Tools539.STEEL->0x9eadb4; case Tools539.DARK->0x414953; case Tools539.WOOD->0xba7742;
                    case Tools539.GLASS->0xb0ddea; case Tools539.LACQUER->0x75261e; case Tools539.BAMBOO->0xf3d097;
                    case Tools539.COPPER->0xc67442; case Tools539.CLAY->0x81503a; default->0xe36327;
                };
                r=rgb>>16;g=rgb>>8&255;b=rgb&255;
                if(-mat==Tools539.WOOD){
                    int line=(int)round(y+sin(x*.25+y*.28));v+=line%6==0?-21:line%6==1?11:0;
                }else if(-mat==Tools539.STEEL||-mat==Tools539.COPPER){
                    int reflection=(x+y/3)%15;
                    v+=reflection<2?34:reflection<5?14:reflection>11?-18:-4;
                    v+=(y%4==0?3:-1);
                }else if(-mat==Tools539.GLASS){
                    v+=(x+y/4)%15<2?32:-4;
                }else if(-mat==Tools539.LACQUER){
                    v+=face==0?9:(x+y/5)%16<2?16:-9;
                }else if(-mat==Tools539.HOT){v+=sin(x*.8)*15;g+=(int)(grain*49);}
                else v+=((x+2*y)/4%6==0?7:0)+(face==0?12:-5);
            }
            if(mat==2){r=min(255,r+12);g=min(255,g+10);b=max(0,b-5);}
            if(mat==13){
                // Rendered meat juices are amber-brown, with separate bright fat glints.
                double body=noise(x/3,y/3,s+71),glint=noise(x,y,s+73);
                r=blend(r,112+(int)(54*body),.86);g=blend(g,54+(int)(31*body),.86);b=blend(b,18+(int)(15*body),.9);
                if(glint>.945||(sin(x*.47+y*.19+grain*3)>.96&&glint>.70)){r=blend(r,242,.75);g=blend(g,178,.7);b=blend(b,74,.6);}
                else if(glint<.055){r-=22;g-=12;b-=5;}
            }
            if(tissue.equals("shell")&&(key.kind()&EGG)!=0){
                r=223;g=181;b=137;v=grain>.88?-22:grain*12;
            }else if((key.kind()&EGG)!=0&&(baseTile==23||baseTile==24||baseTile==41||baseTile==56)){
                // Egg patterns live in plate coordinates: one shared center and a yolk whose
                // radius follows the actual portion, not the middle of the texture atlas tile.
                double white=baseTile==56||baseTile==41?1:key.cooked()/8.,horizontal=max(1,projection[4]);
                double yolkRadius=max(1,min(5,horizontal*.46));
                double yu=(u-projection[0])/yolkRadius,yv=(w-projection[1])/yolkRadius;
                boolean yolk=baseTile==24||baseTile==41||key.section()!=0&&yu*yu+yv*yv<1;
                if(yolk){
                    int yr=blend(255,245,white),yg=blend(142,182,white),yb=blend(8,38,white);
                    r=blend(r,yr,.92);g=blend(g,yg,.92);b=blend(b,yb,.94);
                    if(face==0&&baseTile!=41&&yu<0&&yv<0&&yu*yu+yv*yv<1.2){g+=38;b+=58;}
                    if(face>=2){g-=21;r-=9;}
                }else{
                    r=blend(211,252,white);g=blend(206,245,white);b=blend(166,224,white);
                    if(grain>.94&&white<.45){r=min(255,r+9);g=min(255,g+8);b=min(255,b+7);}
                }
            }
            if(form==8&&key.section()==0&&key.tile().base()==58&&(key.kind()&EGG)!=0){
                r=251;g=190;b=52;
                v+=noise(x/2,y/2,s+13)>.82?-13:3;
            }
            if(form==6&&key.section()==0){
                int base=key.tile().base();
                if((key.kind()&EGG)!=0){r=251;g=190;b=52;}
                else if(base==2){r=236;g=201;b=139;v+=grain*34-17;}
                else if(base==40){r=174;g=55;b=24;v+=grain*42-21;}
            }
            if(mat==5){
                double crumb=noise(x/2,y/2,s+3);v+=crumb>.68?18:-8;
                if(finish!=null){
                    double gold=max(heat,finish.crisp);
                    int crust=tint(0xf4e3bf,0xe89928,gold*(1.1+.45*crumb));
                    crust=tint(crust,0x994819,smooth((gold+.25*crumb-.78)/.46));
                    r=crust>>16;g=crust>>8&255;b=crust&255;
                    if(key.tile().base()==59){r=176;g=108;b=47;v*=.45;}
                }
            }
            if(mat==4){r=min(255,r+9);g=max(0,g-3);b=max(0,b-6);}
            if(form==2&&face>0){r=r*4/5;g=g*4/5;b=b*4/5;}
            if(!leaf&&(form==2||form==3&&mat==0)){
                if(abs(x-16)<=1||(y+abs(x-16))%7==0){r+=20;g+=22;b+=15;}
                else if(sin(x*.44+sin(y*.2))<-.7){r-=12;g-=10;b-=8;}
            }
            if(key.tile().base()==46&&key.cooked()<3){
                boolean seam=floorMod(x+(int)round(y*.55+sin(y*.45)),5)==0;
                r=seam?255:241;g=seam?198:112;b=seam?156:76;
            }
            if(mat==16){r=104;g=67;b=37;}
            if(mat==17){
                double spot=noise(x/2,y/2,s+4);
                r=203;g=137;b=68;v+=spot>.75?-32:spot<.2?22:0;
            }
            if(mat==18){r=250;g=243;b=221;v+=grain>.82?7:-3;}
            if(mat==19){r=100;g=53;b=34;}
            if(mat==14){
                r=161;g=73;b=25;
                v+=sin(x*.45+sin(y*.35)*2)*7+(grain>.93?39:0);
            }
            if(mat==15){
                r=178;g=75;b=44;
                v+=face==0?13:-6;
                if(sin(x*.7+y*.3)>.92)v+=15;
            }
            if(form==7&&key.section()==0&&mat==2){
                r=231;g=160;b=74;
            }
            if(form==7&&key.section()==0&&mat==6&&key.tile().heat()>0){
                r=blend(r,206,.65);g=blend(g,119,.65);b=blend(b,44,.65);
            }
            if(mat==12){r=118;g=190;b=217;v+=sin(x*.6+y*.4)*7;}
            else if(mat>=7&&mat<=11){
                int rgb=switch(mat){case 8->0xf5c85e;case 9->0xa18a6b;case 10->0xf4f4e8;case 11->0xeebd52;default->0xf6e8c6;};
                v+=(r+g+b-550)*.055+(face==0?5:-7);
                r=rgb>>16;g=rgb>>8&255;b=rgb&255;
            }
            if(form==4&&face>=2&&((x+y)%8<2||x%9<2)){r-=23;g-=21;b-=18;}
            if(form==3&&face>=2&&x%7<2){r+=13;g+=9;b+=5;}
            if(form==5&&mat==3){r=min(255,r+15);g=min(255,g+12);b=min(255,b+7);if((x+y*2)%13<2){r+=12;g+=9;b+=4;}}
            if((form==9||mat>=7&&mat<=11)&&face>=2&&(x+y)%10<3){r+=12;g+=10;b+=7;}
            // Moist heat sets meat proteins without necessarily browning the outside.
            if(mat==1&&key.cooked()>0){
                double cooked=set*max(0,1-2*heat);
                r+=(int)((175-r)*cooked);g+=(int)((131-g)*cooked);b+=(int)((104-b)*cooked);
                if(grain>.8)v+=12;
            }
            if(mat==2&&form==1&&face>=2&&sin(x*.32+sin(y*.21)*2)>.82){
                r=(r+239)/2;g=(g+218)/2;b=(b+197)/2;
            }
            if((key.kind()&RICE)!=0){
                int tip=(x+(int)(noise(y/2,0,s)*3))%3;
                v+=tip==2?-25:y%2==0?12:-4;
            }else if((key.kind()&SHRED)!=0){
                int strip=floorMod(y+(int)round(sin(x*.36+y*.09)*1.5),4);
                v+=strip==0?-26:strip==1?20:0;
            }else if(mat==1&&(key.kind()&MINCE)!=0){
                double fleck=noise((x+y/2)/2,y/2,s+11);
                v+=fleck<.28?-32:fleck>.83?29:0;
                if(fleck>.9){r=blend(r,237,.55);g=blend(g,207,.55);b=blend(b,174,.55);}
            }else if(mat==1&&!fish&&!chicken&&!pork){
                // Fat marbling follows a few broad branching fibers, not pixel noise.
                double vein=sin((key.tile().across()?x:y)*.22+sin((key.tile().across()?y:x)*.17)*2);
                if(vein>.91&&grain>.18){r=(r+238)/2;g=(g+218)/2;b=(b+190)/2;}
            }
        }
        private void interior(int x,int y,double grain){
            double local=set;
            dose=heat;
            double u=x+.5,w=y+.5,du=(u-projection[0])/projection[2],dv=(w-projection[1])/projection[3];
            double rr=du*du+dv*dv+(key.section()==5?0:offset*offset);
            double angle=key.section()==7||key.section()==8?atan2(dv,du):0;
            if(key.section()!=0){
                var planeHeat=key.plane().heat;
                double vertical=face<2?0:max(-1,min(1,-dv));
                double rim=max(0,1-sqrt(rr));
                dose=max(planeHeat.edge()*exp(-4*rim),max(planeHeat.up()*exp(-3*(1-vertical)),planeHeat.down()*exp(-3*(1+vertical))));
                // Only the exposed perimeter of cooked vegetables carries the sear into a slice.
                if(key.section()>2)dose=plant?dose*smooth(1-rim*5):0;
                if(key.section()==1){
                    // Doneness is radial in the original piece: the rim sets first even when
                    // the center is rare, then the whole section converges to a brown grey.
                    double doneness=key.cooked()/8.,depth=sqrt(min(rr,1.44));
                    local=min(1,doneness+(1-doneness)*smooth((depth-.35)/.6)*min(1,doneness+2*dose)+dose*.55);
                    if(!fish&&!chicken&&!pork){
                        int muscleColor=local<.5?tint(0x7a262f,0xcb695e,local*2):tint(0xcb695e,0xa37c61,local*2-1);
                        double crust=.7*smooth((depth-.58)/.35)*min(1,dose+doneness);
                        r=blend(blend(r,muscleColor>>16,.82),91,crust);
                        g=blend(blend(g,muscleColor>>8&255,.82),48,crust);
                        b=blend(blend(b,muscleColor&255,.82),29,crust);
                        if(doneness<.45&&rr<.22&&grain>.78){r=min(255,r+24);g=min(255,g+5);}
                    }
                }else if(key.section()==2){
                    // Proofing expands the same gas-cell field: more rise means larger,
                    // darker cavities rather than a fixed bread-noise pattern.
                    double proof=key.proof()/100.;
                    r=blend(r,226,.54);g=blend(g,191,.54);b=blend(b,137,.56);
                    int scale=max(2,(int)round(2.2+2.4*proof));
                    long slice=s+round(offset*(face>=4?key.shape().rx:key.shape().rz))*137;
                    double cell=noise(x/scale,y/scale,slice+19),fine=noise(x/2,y/2,slice+29);
                    double poreScore=cell*.68+fine*.32,threshold=.93-.24*proof;
                    if(rr<.92&&poreScore>threshold){
                        double deep=min(1,(poreScore-threshold)/max(.04,1-threshold));
                        r=blend(r,91,.56+.24*deep);g=blend(g,58,.56+.24*deep);b=blend(b,32,.56+.24*deep);v-=10+8*deep;
                    }else if(rr<.92&&poreScore>threshold-.055){r=blend(r,244,.28);g=blend(g,213,.28);b=blend(b,157,.28);}
                    double crust=smooth((sqrt(rr)-.72)/.22)*min(1,dose*2+(key.tile().base()==5?.75:.15));
                    r=blend(r,145,crust);g=blend(g,82,crust);b=blend(b,38,crust);
                    if(baseTile==59){
                        // Wet crumb is darker, including when exposed by a later bite or knife.
                        r=blend(r,143,.55);g=blend(g,84,.55);b=blend(b,43,.55);
                    }
                }else if(key.section()==3&&leaf){
                    // Stacked leaves bend around the head, with pale ribs between folds.
                    double fold=sin(16*(dv-.38*du*du)+sin(du*6+offset));
                    v+=fold>.55?32:fold<-.55?-29:0;
                }else if(key.section()==3){
                    double core=exp(-rr*2.8);
                    r+=(int)(core*(249-r));g+=(int)(core*(204-g));b+=(int)(core*(116-b));
                    if(grain>.83&&core<.45){r+=47;g+=54;b+=28;}
                    if(rr>.86){r-=16;g-=11;b-=7;}
                }else if(key.section()==5){
                    double yolkEdge=exp(-pow((sqrt(rr)-.30)/.08,2));
                    if(yolkEdge>.35){r=blend(r,238,.28*yolkEdge);g=blend(g,151,.25*yolkEdge);b=blend(b,35,.2*yolkEdge);}
                    if(grain>.87){r+=5;g+=4;b+=3;}
                }else if(key.section()==6){
                    // Onion layers are concentric around the bulb center in every cut plane.
                    r=blend(r,229,.58);g=blend(g,221,.58);b=blend(b,178,.6);
                    double ring=sin(sqrt(rr)*(7.5*PI)+sin(du*5+dv*3)*.55);
                    if(ring>.42){r-=44;g-=36;b-=26;}
                    else if(ring<-.6){r+=23;g+=22;b+=18;}
                    if(rr<.09){r=blend(r,246,.55);g=blend(g,229,.55);b=blend(b,139,.55);}
                    if(rr>.88){r=blend(r,174,.32);g=blend(g,126,.32);b=blend(b,70,.32);}
                }else if(key.section()==7){
                    // Tomato flesh, radial septa, gel cavities and a ring of pale seeds.
                    r=blend(r,211,.64);g=blend(g,68,.64);b=blend(b,42,.66);
                    int lobes=3+(int)(s&1);
                    double septum=abs(sin(angle*lobes)),radial=sqrt(rr);
                    if(rr<.1){r=blend(r,238,.52);g=blend(g,121,.52);b=blend(b,74,.52);}
                    if(radial>.16&&radial<.9&&septum<.38){r=blend(r,239,.46);g=blend(g,119,.46);b=blend(b,70,.46);}
                    double seedBand=exp(-pow((radial-.53)/.13,2));
                    if(seedBand>.42&&septum>.61&&grain>.27){r=blend(r,238,.78);g=blend(g,194,.78);b=blend(b,105,.78);}
                    if(septum<.12&&radial>.2){r-=20;g-=10;b-=5;}
                    if(radial>.9){r=blend(r,178,.3);g=blend(g,38,.3);b=blend(b,28,.3);}
                }else if(key.section()==8&&((kind&CARROT)==0||tissue.isEmpty())){
                    // Roots get a vascular ring, a contrasting core and radial fibers; potato
                    // stays pale and granular while carrot keeps its orange xylem/phloem contrast.
                    boolean carrot=(kind&CARROT)!=0;
                    r=blend(r,carrot?220:226,.55);g=blend(g,carrot?113:204,.55);b=blend(b,carrot?36:151,.57);
                    double radial=sqrt(rr);
                    if(rr<.16){r=blend(r,carrot?239:240,.42);g=blend(g,carrot?151:222,.42);b=blend(b,carrot?55:174,.42);}
                    if(abs(radial-.56)<.035){r+=carrot?18:-13;g+=carrot?8:-10;b+=carrot?2:-7;}
                    if(abs(sin(angle*9+radial*4))>.88){r-=carrot?18:9;g-=carrot?8:8;b-=carrot?3:6;}
                    if(!carrot&&grain>.84){r+=12;g+=10;b+=6;}
                }else if(key.section()==9){
                    // Lotus-root air channels run vertically through the rhizome.
                    double dx=face>=4?offset:du,dz=face<2?dv:face>=4?du:offset;
                    double radius=hypot(dx,dz),theta=atan2(dz,dx);
                    double hole=min(radius,hypot(radius-.59,.59*IEEEremainder(theta,PI/4)));
                    if(hole<.17){r=77;g=52;b=34;}
                    else if(hole<.24){r=202;g=168;b=107;}
                    else if(radius>.9){r=169;g=122;b=72;}
                    else{r=243;g=225;b=181;}
                }else if(key.section()==4){
                    double coat=noise(x/2,y/2,s+61);
                    if(rim<.14+coat*.1||mat==5){r=190+(int)(52*coat);g=111+(int)(55*coat);b=39+(int)(28*coat);}
                    else {r=(r+232)/2;g=(g+197)/2;b=(b+153)/2;}
                }
            }
            if(mat==1&&!fish&&!chicken&&!pork&&key.section()==0&&key.cooked()<5&&key.tile().heat()<.55&&sin((key.tile().across()?x:y)*.8+sin((x+y)*.4))>.91&&grain>.24){
                r=(r+248)/2;g=(g+210)/2;b=(b+178)/2;
            }
            int pigment=-1;
            if(muscle){
                // Infer a cap only for plain cuts. Explicit anatomy must never grow
                // a second skin or fat layer on every exposed piece of muscle.
                boolean plainSide=tissue.isEmpty()&&key.section()==1&&face>=2&&abs(dv)<=1&&projection[3]>=1;
                double layer=max(.75,projection[3]*.34);
                boolean lipidLayer=fat||plainSide&&cap&&(1+dv)*projection[3]<layer;
                if(tissue.equals("bone"))pigment=tint(0xffebc6,0xc9965c,dose);
                else if(lipidLayer){
                    int lipid=fish?tint(0xfff2dc,0xf8e0ae,local):pork?tint(0xffe9e1,0xffdfb1,local):tint(0xf8dfb9,0xf8ca82,local);
                    pigment=tint(lipid,pork?0xe49c57:0xb96c28,dose);
                    v+=noise(x/2,y/2,s+79)>.68?-9-23*local:5;
                    if(fish&&cut&&flake(kind,x,y)==1)
                        pigment=tint(lipid,fishFlesh(kind,x,y,local,true),.54);
                }else if(fish){
                    if(tissue.equals("eye")||baseTile==25){pigment=0x0e1723;v=0;}
                    else if(scales||plainSide&&(1-dv)*projection[3]<layer){
                        pigment=fishSkin(kind,tissue,baseTile,x,y,local,dose);
                        int arc=(x+(y/2%2)*2)%4;
                        v+=y%2==0?(arc==0?-21:15):arc==2?26:-6;
                    }else pigment=tint(fishFlesh(kind,x,y,local,cut),0x91502e,dose);
                }else if(chicken&&tissue.equals("skin")){
                    double blister=noise(x/2,y/2,s+97);
                    pigment=tint(tint(0xffddad,0xf2ce8b,local),0xaa5217,dose);
                    v+=blister>.73?13:blister<.25?-12:0;
                    if((x+y/3)%3==0&&y%2==0)v-=27+20*dose;
                }else if(chicken||pork){
                    pigment=tint(pork?tint(0xe68583,0xdba989,local):tint(0xf2afa0,0xf4dab5,local),0x924627,dose);
                    if(!cut&&(kind&MINCE)==0&&floorMod(y+(int)round(sin(x*.45)*1.4),pork?6:4)==0)
                        pigment=tint(pigment,0xfff3d2,pork?.47:.24);
                }
                if(cut&&!fish&&!lipidLayer&&(kind&MINCE)==0&&(tissue.equals("fiber")||tissue.isEmpty())){
                    if(endGrain){
                        // A transverse knife plane exposes staggered bundles and their sheaths.
                        int row=y/3,col=(x+row*2)/4;
                        int tip=(x+row*2)%4;
                        v+=tip==0||y%3==0&&tip!=2?19:noise(col,row,s+71)*34-36;
                    }else{
                        int along=face<2&&grainZ?y:x,cross=face<2&&grainZ?x:y;
                        int strand=cross+(int)round(sin(along*.28+cross*.08));
                        v+=floorMod(strand,4)==0?24:noise(along/7,strand,s+71)*28-22;
                    }
                }
            }else if(plant&&leaf){
                boolean rib=tissue.equals("vein");
                pigment=rib?tint(0xcadd80,0x929a42,set):tint(0x599337,0x405424,set);
                v+=rib?(x%3==0?12:-5):noise(x/2,y/2,s+11)>.48?16:-12;
            }else if(plant&&(kind&CARROT)!=0&&(key.section()==0||!tissue.isEmpty())){
                boolean core=tissue.equals("core");
                pigment=core?tint(0xffb837,0xe78919,set):tint(0xf46d13,0xd9490a,set);
                if(!core&&key.section()==0&&x%4==0&&noise(x,y/3,s+37)>.45)v-=26;
                else if(y%3==0)v+=11;
            }else if(plant&&tissue.equals("seed")){
                if(baseTile==40&&(kind&APPLE)==0){
                    double pit=sqrt(rr)+.04*sin(du*18+dv*7);
                    pigment=pit<.38?0xc77d3e:0x894520;
                    v+=abs(pit-.38)<.07?25:-6;
                }else{
                    // Pointed seeds sit in pockets of lighter pith, not a solid brown core.
                    int row=y/4,dx=(x+row*2)%4,dy=y%4;
                    boolean pip=dy<3&&(dx==1||dx==2&&dy>0);
                    pigment=(kind&APPLE)!=0?(pip?0x522616:0xa96c3b):(pip?0xffdfa1:0xb66b32);
                    if(pip&&dy==1&&dx==1)v+=37;
                }
            }else if(plant&&(kind&(APPLE|AVOCADO))!=0){
                boolean avo=(kind&AVOCADO)!=0;
                if(tissue.equals("skin")){
                    pigment=avo?0x344821:0xb41f20;
                    v+=avo?(noise(x/2,y/2,s+7)>.56?17:-11):grain>.93?50:x%4==0?12:-4;
                }else if(tissue.equals("core"))pigment=avo?0xecd66d:0xdfb873;
                else pigment=avo?tint(0xf5e787,0x83b547,smooth(rr)):0xffedc1;
                pigment=tint(pigment,avo?0x897337:0xcc813b,.45*set);
            }
            if(pigment>=0){
                if(plant&&heat>0)pigment=tint(pigment,0x87471d,heat);
                r=pigment>>16;g=pigment>>8&255;b=pigment&255;
            }
        }
        private int surface(int argb,int x,int y,double grain){
            if(mat==6&&key.section()==0){
                // Oven color is mottled rather than one flat dye: broad hot spots, small
                // blisters and darker split crusts all share the same continuous bake dose.
                double bake=min(1,key.tile().heat()),mottle=noise(x/4,y/4,s+37),blister=noise(x/2,y/2,s+41);
                dose=max(bake,key.tile().base()==5?.55:key.tile().base()==59?.35:0);
                double toast=min(1,dose*1.15+max(0,mottle-.48)*.45+(key.tile().base()==5?.18:0));
                double amount=.16+.66*dose;
                int lightR=key.tile().base()==59?190:218,lightG=key.tile().base()==59?122:154,lightB=key.tile().base()==59?68:82;
                r=blend(r,blend(lightR,105,toast),amount);
                g=blend(g,blend(lightG,52,toast),amount);
                b=blend(b,blend(lightB,24,toast),amount);
                if(blister>.90){r=blend(r,238,.28);g=blend(g,184,.28);b=blend(b,98,.28);}
                else if(blister<.07){r-=24;g-=14;b-=7;}
                if(key.tile().base()==60&&grain>.81)v-=20+16*bake;
            }
            if((kind&GOLD_DOUGH)!=0){r=blend(r,246,.38);g=blend(g,193,.38);b=blend(b,83,.38);}
            if((kind&DRY_DOUGH)!=0){
                int crack=Math.floorMod(x+y/2+(int)(noise(x/3,y/3,s)*4),11);
                v+=crack==0?-43:crack==1?12:0;
            }
            if((kind&WET_DOUGH)!=0&&noise(x/4,y/2,s+5)>.72){r=blend(r,255,.6);g=blend(g,250,.6);b=blend(b,220,.6);}
            if(moltenCheese){
                double blister=noise(x/2,y/2,s+83);
                double melt=finish==null?0:finish.melt;
                r=251;g=236-(int)(10*melt);b=189-(int)(31*melt);
                if(blister>.82){g-=35;b-=60;}
            }
            if(mat==CURD){
                r=246;g=239;b=211;
                v+=grain<.07?-22:noise(x/3,y/3,s+11)>.6?5:-4;
            }
            if(mat==MILK){r=249;g=245;b=228;}
            if(mat>=0&&baseTile==62){
                r=249;g=247;b=235;
                // Staggered air pockets with a bright rim and shaded lower wall.
                int dx=(x+y/4*2)%4-1,dy=y%4-1;
                if(noise((x+y/4*2)/4,y/4,s+43)>.22)
                    v+=dx*dx+dy*dy<=1?(dy<0?16:dy==0?-32:-13):4;
            }
            if(emulsion>=0){
                r=emulsion>>16;g=emulsion>>8&255;b=emulsion&255;
                v+=noise(x/3,y/3,s+17)>.76?-13:4;
            }
            if(t==1||t==5){v+=sin((x+y)*.21)*5;}
            if(t==2){v+=sin(x*.29+y*.17)*7;}
            if(t==3){
                double fleck=noise(x/3,y/3,s+5);v+=fleck>.78?-24:4;
                // Fried coating gets a raised, broken edge rather than a uniform dark rim.
                if(face>=2){
                    int edge=min(min(x,y),min(TILE-1-x,TILE-1-y));
                    double relief=noise(x/2,y/2,s+23);
                    if(edge<2+(int)(relief*2)){r+=relief>0.55?25:-7;g+=relief>0.55?18:-6;b+=relief>0.55?8:-4;}
                }
            }
            // Scatter light through softened flesh without changing the atlas coverage mask.
            if(soft>0){
                double scatter=soft*(onion?.62:baseTile==36?.08:.22);
                r=blend(r,235,scatter);g=blend(g,206,scatter);b=blend(b,139,scatter);
                v*=1-.68*soft;
                if(sin(x*.79+y*.32+grain*.6)>.88)v+=soft*(onion?24:13);
            }
            if(cut&&plant&&dose>0){
                double sear=dose*(.48+.22*grain);
                r=blend(r,128,sear);g=blend(g,63,sear);b=blend(b,22,sear);
            }
            if(finish!=null&&mat!=13){
                if(mat==5){
                    double flake=noise((x+y/2)/2,y/2,s+53);
                    v+=finish.crisp*(flake>.68?37:flake<.31?-41:3);
                }
                if(wrinkle&&heat>0){
                    double crease=sin(x*1.47+sin(y*.42+x*.25)*1.8+sin(y*.76)*.6);
                    v+=smooth(heat*2)*(crease>.55?29:crease<-.52?-47:0);
                }
                if(mat==5&&finish.crisp>0){
                    // Steam opens staggered blisters; the upper rim catches light.
                    int row=y/5,col=(x+row*3)/5;
                    double dx=(x+row*3)%5-2,dy=y%5-2;
                    double size=noise(col,row,s+89);
                    double radius=dx*dx+dy*dy;
                    if(size>.22&&radius<=2+4*size)
                        v+=finish.crisp*(radius<1+size?-82:dy<0||dy==0&&dx<0?69:-31);
                }
                // Fixed contact patches grow darker in place as this face cooks.
                if(heat>0){
                    int along=key.tile().across()?y:x,cross=key.tile().across()?x:y;
                    double patch=noise(along/4,cross/2,contactSeed+47);
                    // Interrupted contact streaks follow the grain, not a repeating grill stencil.
                    double ridge=noise(along/2,cross/7,contactSeed+89)>.72?.21:0;
                    double field=.62*patch+.38*noise((along+2)/7,(cross+1)/5,contactSeed+73);
                    double toast=smooth((heat*(.55+field)+ridge*heat-.14)/.63);
                    r=blend(r,151,.38*toast);g=blend(g,69,.38*toast);b=blend(b,20,.38*toast);
                    double scorch=smooth((heat+.52*field+ridge-.73)/.55);
                    r=blend(r,44,scorch);g=blend(g,25,scorch);b=blend(b,18,scorch);
                    v*=1-.65*scorch;
                }
                if(gloss>0){
                    double bead=noise(x/2,y,s+59);
                    v+=gloss*(bead>.92?48:bead<.16?-12:0);
                    if(finish.oil>0&&bead>.48){
                        double shine=finish.oil*smooth((sin(x*.51+y*.85+bead)-.72)/.28);
                        r=blend(r,255,shine);g=blend(g,244,shine);b=blend(b,198,shine);
                    }
                }
            }
            if(t==6&&face>=2&&x%11<(1+(int)(grain*2))){r=max(0,r-16);g=max(0,g-12);b=max(0,b-9);}
            int alpha=mat==-Tools539.GLASS?(face==0?166:(x+y/4)%15<2?156:84):mat<0?255:argb>>>24;
            if(mat==12||mat==14||mat==20){
                boolean oil=mat==20;
                if(oil){r=249;g=185;b=43;v=grain*10-5;}
                double pool=noise(x/3,y/2,s+61)-.5;
                alpha=(oil?121:mat==12?83:154)+(face==0?0:25)+(int)(pool*(oil?48:18));
                if(finish!=null)alpha+=(int)(finish.solids*55);
                // Sparse broken highlights distinguish a thin film from tinted glass.
                if(face==0&&sin(.57*x+.87*y+sin(y*.48))>.9&&noise(x/4,y/2,s+7)>.63){
                    r=255;g=251;b=oil?193:230;v=0;alpha=211;
                }
            }
            if(cut||mat==MILK||mat>=0&&baseTile==62)alpha=255;
            if(finish!=null&&finish.gel>0){
                // As starch cools and thickens, suspended grains scatter more light.
                double body=finish.gel;
                int color=mat==STARCH_GEL?tint(0xc2b58e,0xfffbe9,body):
                    tint(clamp(r)<<16|clamp(g)<<8|clamp(b),0xfffbe9,.36*body);
                r=color>>16;g=color>>8&255;b=color&255;
                alpha=blend(mat==STARCH_GEL?128:alpha,255,body);
                v*=.55;
                if(face==0&&sin(x*.53+y*.87+grain)>.85)v+=34*(1-body);
            }
            if(finish!=null&&finish.puree!=0){
                double amount=(finish.puree>>>24)*.038;
                int color=tint(clamp(r)<<16|clamp(g)<<8|clamp(b),finish.puree&0xffffff,amount);
                r=color>>16;g=color>>8&255;b=color&255;
                alpha=blend(alpha,249,amount);
                v=v*(1-.7*amount)+(grain-.5)*14*amount;
            }
            return alpha<<24|clamp((int)(r+v))<<16|clamp((int)(g+v))<<8|clamp((int)(b+v));
        }
    }
    private static double noise(int x,int y,long seed){long n=x*0x1f1f1f1fL^y*0x45d9f3bL^seed*0x119de1f3L;n^=n>>>16;n*=0x7feb352dL;n^=n>>>15;return (n&0x7fffffff)/(double)Integer.MAX_VALUE;}
    private static int clamp(int n){return max(0,min(255,n));}
}
