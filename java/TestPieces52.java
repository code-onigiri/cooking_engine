package cooking.engine;

import java.util.*;

/** Engine-level checks for Pieces52: default preservation, conserving splits,
 * spatial heating, contact conduction and active-to-parked portioning. */
public final class TestPieces52 {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static double craftTotal(Craft43 c,Forge24.Body b){
        Craft43.State s=c.states.get(b);
        if(s==null)return 0;
        long n=0;for(long x:s.coatQ)n+=x;return n+s.shedMg+s.oilMg+s.exudedMg+s.saltRubMg;
    }
    static double notes411(Forge24.Body b){
        if(b.notes411==null)return 0;
        double n=0;for(int i=3;i<7;i++)n+=b.notes411.total(7+i);return n;
    }
    static void origins(Forge24.Body b){
        for(Forge24.Cell c:new Forge24.Cell[]{b.shell,b.core}){
            if(c.origin==null)continue;
            for(int k=0;k<7;k++)
                check(Math.abs(c.origin.total(k)-c.q[k])<1e-6,"origin component "+k);
            for(int j=0;j<3;j++)
                check(Math.abs(c.origin.total(7+j)-c.taste[j])<1e-6,"origin taste "+j);
        }
    }
    static double heat(Forge24.Body b){
        return b.shell.cap()*b.shell.t+b.core.cap()*b.core.t;
    }
    static Forge24.Engine engine(String... ops){
        Forge24.Engine e=new Forge24.Engine();
        for(String op:ops)e.command(op,0.05);
        return e;
    }

    public static void main(String[] args)throws Exception{
        Forge24.initialize();

        // Untouched bodies keep the exact old environment and exchange behaviour.
        Forge24.Engine plain=engine("use435 a pan","add p0 chicken 100 10 20 meat chicken");
        Pieces52 pp=plain.pieces;
        Forge24.Body untouched=plain.body("p0");
        check(pp.info(untouched).cut().equals("none")&&pp.info(untouched).x()==0
            &&pp.info(untouched).y()==0&&pp.info(untouched).contactJ()==0,"default info");
        check(pp.environment(untouched,180.0,.2)==180.0,"default environment exact");
        double before=untouched.shell.t;
        pp.exchange(List.of(untouched),1.0);
        check(untouched.shell.t==before,"default exchange untouched");

        // True split conserves components, heat, taste, craft, structure, transport,
        // extract state, origin stock and spice stock.
        Forge24.Engine e=new Forge24.Engine();
        e.command("use435 a pan",0.05);
        e.tracker=new Matter411();
        e.command("add p0 chicken 120 12 20 meat chicken",0.05);
        e.addPart("p0","jp17063",1,12,20,0,1);
        e.command("coat43 p0 flour 12 flour",0.05);
        e.command("fiber43 p0 across",0.05);
        e.command("assemble50 patty 0.8",0.05);
        Pieces52 p=e.pieces;
        Forge24.Body src=e.body("p0");
        long[] q0=new long[7];for(int k=0;k<7;k++)q0[k]=src.q(k);
        long mass0=src.mass();
        double heat0=heat(src),cap0=src.shell.cap()+src.core.cap();
        double craft0=craftTotal(e.craft,src);
        Structure50.Part sp=e.structure.parts.get(src);
        double flavor0=sp.flavorMg,broth0=sp.brothMg;
        Transport436.Track tr=e.transport.tracks.get(src);
        double added0=tr.otherAddedMg;
        Extract43.State ex=e.extract.states.get(src);
        double umami0=ex.extractedUmami;
        double notes0=0;for(double x:src.notes)notes0+=x;
        double stock0=notes411(src);
        check(stock0>0,"spice stock seeded");
        List<String> nt=List.of("p1","p2","p3");
        p.slice("p0","slice",4,4.0,nt);
        check(nt.size()==3&&e.all.get("p0")==src,"first keeps token");
        List<Forge24.Body> pieces=new ArrayList<>();pieces.add(src);
        for(String t:nt){check(e.all.get(t)!=null,"new piece registered");pieces.add(e.body(t));}
        for(int k=0;k<7;k++){
            long sum=0;for(Forge24.Body c:pieces)sum+=c.q(k);
            check(sum==q0[k],"component "+k+" conserved");
        }
        long mass=0;double h=0,cap=0,craft=0,flavor=0,broth=0,added=0,umami=0,notes=0,stock=0;
        Set<Double> xs=new HashSet<>(),envs=new HashSet<>();
        for(Forge24.Body b:pieces){
            mass+=b.mass();h+=heat(b);cap+=b.shell.cap()+b.core.cap();
            craft+=craftTotal(e.craft,b);
            flavor+=e.structure.parts.get(b).flavorMg;broth+=e.structure.parts.get(b).brothMg;
            added+=e.transport.tracks.get(b).otherAddedMg;
            umami+=e.extract.states.get(b).extractedUmami;
            double n=0;for(double x:b.notes)n+=x;notes+=n;
            stock+=notes411(b);
            check(b.mm==4.0,"slice thickness");
            check(p.info(b).cut().equals("slice"),"slice cut");
            xs.add(p.info(b).x());envs.add(p.environment(b,180,0));
            origins(b);
        }
        check(mass==mass0,"mass conserved");
        check(Math.abs(h/cap-heat0/cap0)<1e-9,"mean temperature conserved");
        check(Math.abs(craft-craft0)<1e-9,"craft conserved");
        check(Math.abs(flavor-flavor0)<1e-9&&Math.abs(broth-broth0)<1e-9,"structure conserved");
        check(Math.abs(added-added0)<1e-9,"transport conserved");
        check(Math.abs(umami-umami0)<1e-9,"extract conserved");
        check(Math.abs(notes-notes0)<1e-9&&Math.abs(stock-stock0)<1e-9,"seasoning stock conserved");
        check(xs.size()==4,"distinct coordinates");
        check(envs.size()==4,"distinct spatial heating");
        check(e.structure.assemblies.size()==1&&e.structure.assemblies.get(0).members.size()==4,
            "sliced pieces stay in assembly");
        e.audit();
        check(p.environment(src,180,1)==180,"fully stirred piece is uniform");
        e.command("cook435 sear 5 180 .2",0.05);
        for(Forge24.Body b:pieces)
            check(Double.isFinite(b.shell.t+b.core.t+p.info(b).contactJ()),"cooked pieces finite");

        // Pair contact conduction conserves energy and records contact work.
        double totalHeat=0;for(Forge24.Body b:pieces)totalHeat+=heat(b);
        pieces.get(0).shell.t=80;pieces.get(1).shell.t=20;
        totalHeat=0;for(Forge24.Body b:pieces)totalHeat+=heat(b);
        double cj0=p.info(pieces.get(0)).contactJ(),cj1=p.info(pieces.get(1)).contactJ();
        double t0=pieces.get(0).shell.t,t1=pieces.get(1).shell.t;
        p.exchange(pieces,1.0);
        double afterHeat=0;for(Forge24.Body b:pieces)afterHeat+=heat(b);
        check(Math.abs(afterHeat-totalHeat)<1e-6,"contact conserves heat");
        check(pieces.get(0).shell.t<t0&&pieces.get(1).shell.t>t1,"contact flows hot to cold");
        check(p.info(pieces.get(0)).contactJ()>cj0&&p.info(pieces.get(1)).contactJ()>cj1,
            "contact work recorded");

        // Explicit placement controls the local environment.
        p.place("p0",.8,-.6);
        check(p.info(src).x()==.8&&p.info(src).y()==-.6,"place updates info");
        check(p.environment(src,180,0)!=p.environment(pieces.get(1),180,0),"place affects environment");
        for(Runnable bad:List.<Runnable>of(
            ()->p.place("p0",1.1,0),
            ()->p.slice("p0","slice",1,4.0,new ArrayList<>()),
            ()->p.slice("p0","slice",65,4.0,new ArrayList<>()),
            ()->p.slice("p0","slice",2,0.0,new ArrayList<>()))){
            try{bad.run();throw new AssertionError("invalid operation accepted");}
            catch(IllegalArgumentException expected){}
        }

        // Portioning: active -> existing parked vessel; partial solid is fresh,
        // full solid moves identity/ownership, main merges into main.
        Forge24.Engine e2=engine("use435 a pan","use435 c pot","use435 b pot","use435 a",
            "add p0 chicken 100 10 20 meat chicken","coat43 p0 flour 10 flour",
            "fiber43 p0 across","assemble50 patty 0.7","add main water 200 0 20 - -");
        Pieces52 p2=e2.pieces;
        Map<String,Forge24.Body> parkedB=e2.station.parked.get("b");
        Forge24.Body s2=e2.body("p0");
        long m0=s2.mass();double c0=craftTotal(e2.craft,s2);
        double fl0=e2.structure.parts.get(s2).flavorMg;
        p2.place("p0",.2,.3);
        p2.portion("p0","b",.25,"p9");
        Forge24.Body part=parkedB.get("p9");
        check(part!=null&&part!=s2&&part.mm==s2.mm,"partial solid new body");
        check(e2.all.get("p0")==s2,"partial keeps source active");
        check(part.mass()+s2.mass()==m0,"partial mass conserved");
        check(Math.abs(craftTotal(e2.craft,s2)+craftTotal(e2.craft,part)-c0)<1e-9,"partial craft conserved");
        check(Math.abs(e2.structure.parts.get(s2).flavorMg+e2.structure.parts.get(part).flavorMg-fl0)<1e-9,
            "partial structure conserved");
        check(p2.info(part).x()==.2&&p2.info(part).y()==.3&&p2.info(part).cut().equals("none"),
            "partial piece info copied");

        Craft43.State state=e2.craft.states.get(s2);
        p2.portion("p0","b",1.0,"p0");
        check(e2.all.get("p0")==null&&parkedB.get("p0")==s2,"full solid identity move");
        check(e2.craft.states.get(s2)==state,"ownership follows full move");

        Forge24.Body main=e2.body("main");
        long w0=main.mass();
        double fm=e2.extract.states.get(main).flavorMg;
        p2.portion("main","b",.5,"main");
        Forge24.Body bmain=parkedB.get("main");
        check(bmain!=null&&bmain!=main&&main.mass()+bmain.mass()==w0,"partial main conserved");
        check(Math.abs(e2.extract.states.get(main).flavorMg+e2.extract.states.get(bmain).flavorMg-fm)<1e-9,
            "partial main extract conserved");
        p2.portion("main","b",1.0,"main");
        check(e2.body("main").mass()==0&&parkedB.get("main").mass()==w0,"full main merged");
        check(Math.abs(e2.extract.states.get(parkedB.get("main")).flavorMg-fm)<1e-9,"merged main extract");

        e2.add("main","water",50,0,20);
        Forge24.Body oldMain=e2.body("main");
        p2.portion("main","c",1.0,"main");
        check(e2.station.parked.get("c").get("main")==oldMain&&e2.body("main").mass()==0,
            "full main swaps identity into empty destination");
        e2.audit();

        System.out.println("TestPieces52 OK");
    }
}
