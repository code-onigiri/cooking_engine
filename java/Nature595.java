package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Block;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Shape the existing portion, keeping its token, plate anchor and edible mass. */
final class Nature595 {
    static void apply(Craft59 g){
        g.syntax(1,1,0,1);
        String id=g.ids.getFirst();
        var p=g.part(id);
        var done=new HashSet<>(g.preparations.getOrDefault(id,Set.of()));
        check(!p.main()&&p.inputs().size()==1&&p.cut().equals("none")&&Set.of("wash").containsAll(done),"下処理前の食材を選んでください");
        String key=p.inputs().getFirst(),family=CookingEngine.family(key);
        String type=switch(family){
            case "fish" -> "fish";
            case "meat" -> CookingEngine.hasRole(key,"beef")||CookingEngine.hasRole(key,"pork")?"steak":
                !CookingEngine.hasRole(key,"chicken")?"":switch(key){
                case "jp11212","jp11218","jp11285","jp11286" -> "wing";
                case "thigh","thighRoast","thighBoil","jp11215","jp11216","jp11221","jp11222","jp11223","jp11224","jp11225","jp11226","jp11289","jp11290" -> "thigh";
                case "chicken","breastSkin","jp11213","jp11214","jp11219","jp11220","jp11287","jp11288" -> "breast";
                default -> "";
            };
            case "fruit" -> "fruit";
            case "vegetable" -> CookingEngine.hasRole(key,"carrot")?"root":!Anatomy589.seedOp(key).isEmpty()?"fruit":Plating.layerTile(p)==20||Set.of("jp06267","jp06355","jp06356","jp06361","jp06313","jp06314","jp06315","jp06362","jp06316").contains(key)?"leaf":"";
            default -> "";
        };
        String form=g.args.length==0||g.args[0].equals("auto")?type:g.args[0];
        check(!type.isEmpty()&&(form.equals(type)||key.equals("chicken")&&Set.of("breast","thigh","wing").contains(form)),"食材と形が合いません");
        var s=g.shape(id);
        g.clear(id);
        double scale=cbrt(p.massMg()/100000.);
        int r=(int)clamp(round(scale*5),3,11);
        // One smooth contour per specimen; never jitter individual tissue voxels.
        double phase=new SplittableRandom(g.session.variation()^((long)key.hashCode()<<32)^id.hashCode()).nextDouble(2*PI);
        String label=switch(form){
            case "fish" -> {fish(g,s,id,(int)clamp(round(scale*9),7,12),phase);yield "尾びれ・背びれ・中骨";}
            case "leaf" -> {leaf(g,s,id,(int)clamp(round(scale*10),5,12),phase);yield "葉脈・葉身";}
            case "fruit" -> {fruit(g,s,id,r,key,phase);yield "果肉・芯";}
            case "root" -> {root(g,s,id,r,phase);yield "根・芯";}
            case "steak" -> {steak(g,s,id,min(11,r+2),key,phase);yield "赤身・脂身";}
            default -> {
                chicken(g,s,id,min(11,r+2),form,key,phase);
                yield form.equals("wing")?"手羽・関節":form.equals("thigh")?"もも・骨":"むね・繊維";
            }
        };
        done.add("anatomy");
        g.preparations.put(id,Set.copyOf(done));
        g.effect=label+" · "+p.massMg()/1000.+" g";
    }

    private static Block tissue(String id,String name,int tile){return new Block(name,tile,0,0,0,1,1,1,id);}

    private static void root(Craft59 g,Shape s,String id,int r,double phase){
        int length=min(12,r+3),radius=max(2,r*2/3);
        var pulp=tissue(id,"pulp",7);var core=tissue(id,"core",24);
        for(int x=-length;x<=length;x++){
            double u=(x+length)/(2.*length);
            double w=radius*sqrt(max(0,1-pow((u-.2)/(u<.2?.21:.8),2)))*(1-max(0,u-.2)*.52);
            // Keep the one-cell tip aligned with the last broad cross section.
            int bend=(int)round(1.3*sin(phase+PI*min(u,.8)));
            double outer=(w+.25)*(w+.25);
            for(int z=-radius;z<=radius;z++)for(int y=-radius;y<=radius;y++){
                int d=z*z+y*y;
                if(d<=outer)g.put(s.cx()+x,s.y()+radius+y,s.cz()+bend+z,d<=w*w*.17?core:pulp);
            }
        }
    }

    private static void fish(Craft59 g,Shape s,String id,int r,double phase){
        var head=tissue(id,"head",40);var eye=tissue(id,"eye",25);
        var fin=tissue(id,"fin",40);var tail=tissue(id,"tail",40);
        var skin=tissue(id,"skin",40);var belly=tissue(id,"skin",56);
        var bone=tissue(id,"bone",23);var fiber=tissue(id,"fiber",s.material().tile());
        int width=round(r*.36f),cy=s.y()+width-1;
        int fork=r/3+1,neck=r-fork;
        for(int x=-r;x<=neck;x++){
            double u=(x+r)/(double)(neck+r);
            int axis=s.cz()+(int)round(1.15*sin(phase+PI*u)*sin(PI*u));
            double profile=sqrt(max(0,1-pow((u-.35)/(u<.35?.35:.65),2)));
            int w=1+(int)round((width-1)*profile*(1-.22*u*u));
            for(int z=-w;z<=w;z++){
                int a=abs(z);
                int h=(int)round((w-1)*sqrt(1.-z*z/(double)(w*w)));
                for(int y=-h;y<=h;y++){
                    Block b=y==h&&x==-r+r/3&&a==1?eye:
                        y==h&&z==w-1&&u>.27&&u<.48?fin:
                        y==0&&z==0&&h>0?bone:u<.26?head:
                        h>0&&abs(y)==h?(z>w/2?belly:skin):fiber;
                    g.put(s.cx()+x,cy+y,axis+z,b);
                }
            }
            // A fish lying on its side exposes one pectoral fin and the dorsal ridge.
            if(u>.35&&u<.63){
                int reach=1+(int)round(width*(.63-u));
                for(int i=1;i<=reach;i++)g.put(s.cx()+x,cy,axis-w-i,fin);
            }
            if(u>.27&&u<.48){
                int z=w-1;
                int h=(int)round((w-1)*sqrt(1.-z*z/(double)(w*w)));
                g.put(s.cx()+x,cy+h+1,axis+z,fin);
            }
        }
        for(int i=1;i<=fork;i++){
            int spread=1+i*width/fork;
            for(int z=-spread;z<=spread;z++)if(abs(z)>=max(0,i-fork/2))
                g.put(s.cx()+neck+i,cy,s.cz()+z,tail);
        }
    }

    private static void steak(Craft59 g,Shape s,String id,int r,String key,double phase){
        var flesh=tissue(id,"fiber",s.material().tile());var fat=tissue(id,"fat",41);
        var bone=tissue(id,"bone",23);
        double lipid=Matter554.fat(key);
        boolean pork=CookingEngine.hasRole(key,"pork");
        for(int x=-r;x<=r;x++){
            double u=x/(r+.25),curve=sqrt(1-u*u);
            double shoulder=pork?.7-.08*u:.59-.19*u;
            int w=max(1,(int)round(curve*(r*shoulder+.7*sin(phase+4*u))));
            int axis=(int)round(r*.18*u*u+curve*sin(phase+2*u)),cap=max(1,(int)round(w*lipid));
            for(int z=-w;z<=w;z++){
                int h=1+(int)round(.4*r*curve*sqrt(1-z*z/pow(w+.5,2)));
                for(int y=0;y<h;y++){
                    Block b=key.equals("ribs")&&z==w-1&&y==0?bone:
                        z<cap-w||abs(z+.32*x+sin(x*.6+y*.4))<lipid*w*.45?fat:flesh;
                    g.put(s.cx()+x,s.y()+y,s.cz()+axis+z,b);
                }
            }
        }
    }

    private static void chicken(Craft59 g,Shape s,String id,int r,String form,String key,double phase){
        boolean wing=form.equals("wing"),breast=form.equals("breast");
        boolean peeled=breast&&key.equals("chicken")||Set.of("jp11214","jp11216","jp11220","jp11224","jp11225","jp11226","jp11288","jp11290").contains(key);
        var flesh=tissue(id,"fiber",12);var fat=tissue(id,"fat",41);
        var skin=tissue(id,"skin",56);var bone=tissue(id,"bone",23);
        double lipid=Matter554.fat(key);
        for(int x=-r;x<=r;x++){
            double u=(x+r)/(2.*r);
            double bend=sin(PI*u)*sin(phase+PI*u);
            int axis=(int)round((wing?abs(x)-r*.5:r*.19*sin(PI*u))+bend);
            double bulge=sqrt(max(0,1-pow((u-.32)/(u<.32?.33:.42),2)));
            int w=wing?max(1,(int)round(r*(.11+.24*bulge+.12*cos(3*PI*u)))):
                breast?max(1,(int)round((r*.72+bend)*sqrt(4*u*(1-u))*(1.25-u))):
                1+(int)round(r*.53*bulge);
            for(int z=-w;z<=w;z++){
                int h=1+(int)round(w*(wing?.85:1.1)*sqrt(1-z*z/(double)(w*w)));
                boolean joint=!breast&&(x>=r-1||wing&&abs(x)<=1);
                if(joint&&abs(z)<=1)h=max(h,3);
                for(int y=0;y<h;y++){
                    Block b=!breast&&(z==0&&y==1||joint&&abs(z)<=1&&y==h-1)?bone:
                        !peeled&&h>1&&y==h-1?skin:
                        abs(z+.28*x+sin(.7*x+y))<lipid*w||z==-w&&lipid>.1?fat:flesh;
                    g.put(s.cx()+x,s.y()+y,s.cz()+axis+z,b);
                }
            }
        }
    }

    private static void leaf(Craft59 g,Shape s,String id,int r,double phase){
        var blade=tissue(id,"leaf",20);var vein=tissue(id,"vein",11);
        for(int x=-r;x<=r;x++){
            double u=(x+r)/(2.*r);
            double t=max(0,(u-.17)/.83);
            double curve=sqrt(4*t*(1-t)),width=.67*r*curve*(1.24-.48*t);
            double lobe=curve*1.25*sin(phase+3*PI*t);
            int left=(int)round(width-lobe),right=(int)round(width+lobe);
            for(int z=-left;z<=right;z++){
                int a=abs(z),w=z<0?left:right;
                int lift=a>=3&&a>=w-1?1:0;
                Block b=a==0||a<w&&floorMod(x+r-(a+1)/2,4)==0?vein:blade;
                g.put(s.cx()+x,s.y()+lift,s.cz()+z,b);
                if(lift==1&&a==max(3,w-1))g.put(s.cx()+x,s.y(),s.cz()+z,blade);
            }
        }
    }

    private static void fruit(Craft59 g,Shape s,String id,int r,String key,double phase){
        String op=Anatomy589.seedOp(key);
        boolean pit=op.equals("depit"),tomato=CookingEngine.hasRole(key,"tomato");
        var seed=tissue(id,"seed",40);var core=tissue(id,"core",41);
        var peel=tissue(id,"skin",tomato||key.equals("jp07176")?14:20);
        var pulp=tissue(id,"pulp",tomato?43:key.equals("jp07006")?57:38);
        int height=tomato?(int)round(.75*r):r;
        double vertical=pow(r/(double)height,2),skew=.16*sin(phase);
        double left=pow(.93-skew,-2),right=pow(.93+skew,-2);
        for(int x=-r;x<=r;x++)for(int z=-r-1;z<=r+1;z++)for(int y=-height;y<=height;y++){
            double side=z<0?left:right;
            int radial=x*x+z*z;
            double d=x*x+side*z*z+(abs(y)==height?r*r:vertical*y*y);
            if(d>r*r)continue;
            double outer=d+max(vertical*(2*abs(y)+1),max(2*abs(x)+1,side*(2*abs(z)+1)));
            Block b=outer>r*r&&!key.equals("jp07148")?peel:
                !op.isEmpty()&&(pit?d<=r*r*.23:abs(y)<=r/3&&radial>=1&&radial<=max(1,r*r*.10))?seed:
                radial<=max(1,r*r*.08)?core:pulp;
            g.put(s.cx()+x,s.y()+height+y,s.cz()+z,b);
        }
    }
}
