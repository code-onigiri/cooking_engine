/** Conservative shell/branch solver. Cells are the same Forge24 inventories
 * as the pan. Inputs are snapshots, not recipe IDs. */
class Fry415 {
    static final int W=0,F=1,P=2,S=3,U=4,R=6;
    static class Node {
        String id;
        Forge24.Cell c=new Forge24.Cell();
        double mm,enzyme,hydro,binding,malt,reactedMalt,wetOil;
        long used,waterUsed,bound,condensed;
        Node(String name){id=name;c.origin=new Matter411.Stock();}
        void read(String[] a){
            mm=Double.parseDouble(a[2]);c.t=Double.parseDouble(a[3]);
            c.den=Double.parseDouble(a[4]);c.gel=Double.parseDouble(a[5]);
            c.brown=Double.parseDouble(a[6]);enzyme=Double.parseDouble(a[7]);
            c.soft=Double.parseDouble(a[8]);c.burn=Double.parseDouble(a[9]);malt=Double.parseDouble(a[10]);
            if(a.length>11)c.ice=Double.parseDouble(a[11]);
            Forge24.require(mm>0&&enzyme>=0&&enzyme<=1);
        }
        void add(String[] a){
            for(int j=0;j<14;j++){
                double x=Double.parseDouble(a[j+2]);
                Forge24.require(x>=0&&Double.isFinite(x));
                if(j<7){Forge24.require(x==(long)x);c.q[j]+=(long)x;}
                c.origin.add(a[1],j,x);
            }
        }
        void convert(int from,int to,long n){
            if(n==0)return;
            Matter411.Stock taken=new Matter411.Stock();
            c.origin.move(taken,from,n,c.q[from]);
            for(var r:taken.rows.entrySet())c.origin.add(r.getKey(),to,r.getValue()[from]);
            c.q[from]-=n;c.q[to]+=n;
        }
        void react(double dt){
            c.react(dt);
            double t=c.t,wet=Forge24.clamp01(c.q[W]/(.55*c.mass()+1));
            enzyme*=exp(-dt*.003*max(0,t-70));
            hydro+=dt*.001*enzyme*c.q[S]*c.gel*wet*Forge24.clamp01((t-40)/20);
            long n=min((long)hydro,min(c.q[S],18*c.q[W]));
            if(n>0){
                long m=min(c.q[W],round((used+n)/18.)-waterUsed);
                convert(S,U,n);convert(W,U,m);hydro-=n;used+=n;waterUsed+=m;malt+=n+m;
            }
            // Newly formed sugars immediately join the common pool.
            binding+=dt*.0008*(1-wet)*Forge24.clamp01((t-108)/55)*min(.2*c.q[U],.1*c.q[P]);
            n=min(c.q[U],(long)binding);
            if(n>0){
                long m=round((bound+n)*.1)-condensed;
                double fromMalt=n*malt/c.q[U];
                reactedMalt+=fromMalt;malt-=fromMalt;
                convert(U,W,m);convert(U,R,n-m);binding-=n;bound+=n;condensed+=m;
            }
        }
    }
    static class Edge {
        Node x,y; double conductance,water,sugar; int nx=1,ny=1;
        Edge(Node a,Node b,double h){x=a;y=b;conductance=h;}
        void step(double dt,double diff){
            Forge24.Cell a=x.c,b=y.c;
            Forge24.exchange(a,b,conductance,dt);
            if(a.ice>0||b.ice>0)return;
            double u=a.mass(),v=b.mass();
            if(min(u,v)<=1)return;
            double rate=Forge24.rate(dt*2*diff/pow(.0005*(x.mm+y.mm),2));
            water+=rate*(a.q[0]*v-b.q[0]*u)/(u*ny+v*nx);
            Forge24.Cell donor=water>0?a:b;
            long n=min((long)abs(water),max(0,(long)(donor.q[0]-donor.bound())));
            if(n>0){
                sugar+=n*donor.q[U]/(double)max(1,donor.q[W])*(water>0?1:-1);
                Forge24.move(donor,donor==a?b:a,0,n);
                water-=copySign(n,water);
            }
            double wa=a.q[W],wb=b.q[W];
            sugar+=.08*rate*(a.q[U]*wb-b.q[U]*wa)/(wa*ny+wb*nx+1);
            donor=sugar>0?a:b;
            Node src=donor==a?x:y,dst=donor==a?y:x;
            double frac=src.malt/max(1,donor.q[U]);
            n=Forge24.move(donor,donor==a?b:a,U,min((long)abs(sugar),max(0,donor.mass()-1)));
            src.malt-=n*frac;dst.malt+=n*frac;
            sugar-=copySign(n,sugar);
        }
    }
    Map<String,Node> nodes=new LinkedHashMap<>();
    List<Edge> edges=new ArrayList<>();
    Node oil=new Node("oil"),steam=new Node("vapor"),leak=new Node("leak");
    double area,temp,cut,carry,stick;int seconds,rest;
    Node surface,inside;
    Vessel416 mode;
    Phase419 phase;
    Pores425 pores;
    void fry(double dt){
        double diff=(2.62+.8*Forge24.clamp01((temp-155)/30))*1e-8;
        Forge24.Cell skin=surface.c;
        for(int j=0;j<round((seconds+rest)/dt);j++)step(dt,j,diff,skin);
    }
    void step(double dt,int j,double diff,Forge24.Cell skin){
            Phase420 ledger=phase instanceof Phase420 a?a:null;
            if(ledger!=null)ledger.start(this);
            boolean hot=pores==null?j*dt<seconds:pores.hot(this,j*dt);
            for(Edge e:edges){e.step(dt,diff);if(pores!=null)pores.transport(e,dt);}
            double h=hot?(mode==null?280:mode.h):12;
            if(mode!=null)mode.top(this,dt,hot);
            double flux=(hot?temp-skin.t:22-skin.t)*skin.cap()*Forge24.rate(dt*h*area/skin.cap());skin.heat(flux);
            if(ledger!=null){if(hot)ledger.input+=flux;else ledger.cooling+=flux;}
            if(inside!=null&&cut>0){
                Forge24.Cell soup=inside.c;
                double exposed=cut*area*.2;
                soup.heat((hot?temp-soup.t:22-soup.t)*soup.cap()*Forge24.rate(dt*h*exposed/soup.cap()));
                carry+=dt*cut*.009*max(0,soup.mass()-1)*Forge24.clamp01((soup.t-30)/50)/(1+12*soup.gel*soup.q[S]/soup.mass());
                if(carry>=1&&soup.mass()>20){
                    long old=soup.q[U];
                    Forge24.portion(soup,leak.c,min(floor(carry)/soup.mass(),.25));
                    if(old>0)inside.malt*=soup.q[U]/(double)old;
                    carry-=floor(carry);
                }
            }
            if(phase!=null)phase.step(this,dt);
            for(Node n:nodes.values()){
                Forge24.Cell c=n.c;
                double before=ledger==null?0:c.cap()*c.t;
                if(c.ice>0)c.freeze(0,dt);
                n.react(dt);
                if(ledger!=null)ledger.reaction+=c.cap()*c.t-before;
                if(phase!=null&&c.t>99&&c.q[W]>0){
                    double bp=Phase419.boiling(c.awAt(c.q[W]));
                    long qty=min((long)(max(0,c.t-bp)*c.cap()/Phase419.latent(c.t)),min(c.q[W],c.mass()-1));
                    phase.transfer(c,steam.c,qty);
                    if(hot&&mode.fat)surface.wetOil+=qty*.15768347563;
                    continue;
                }
                if(c.t>100&&c.q[W]>0){
                    boolean sorb=pores!=null && pores.sorption;
                    double latent=sorb?2.25630:2.26;
                    long mobile=sorb?max(0,(long)(c.q[W]-pores.retention(c))):c.q[W];
                    long m=min((long)((c.t-100)*c.cap()/latent),min(mobile,c.mass()-1));
                    if(m>0){
                        c.heat(-latent*m);
                        if(pores!=null){pores.dried+=m;if(n==surface)pores.evaporated+=m;}
                        c.origin.move(steam.c.origin,W,m,c.q[W]);
                        steam.c.add(W,m,c.t);c.q[W]-=m;
                        if(hot&&(mode==null||mode.fat))surface.wetOil+=m*.15768347563;
                    }
                }
            }
            if(pores!=null){pores.update(this,dt,j*dt,hot);return;}
            if(mode!=null&&!mode.fat){if(ledger!=null)ledger.check(this);return;}
            if(hot&&(mode==null||!mode.continuation))stick+=area/.014*2324.2478*exp(-j*dt/7.)*Forge24.rate(dt/7.);
            long n=(long)(stick+surface.wetOil*(hot?.25:1));
            if(n>0){
                long m=Forge24.move(oil.c,skin,F,n);
                double film=min(m,stick);stick-=film;
                surface.wetOil-=m-film;
            }
            if(ledger!=null)ledger.check(this);
    }
    void emit(Node n){
        var c=n.c;
        System.out.println("cell "+n.id+" "+c.t+" "+c.den+" "+c.gel+" "+c.brown+" "+c.soft+" "+c.burn+" "+n.used+" "+n.waterUsed+" "+n.bound+" "+n.condensed+" "+n.enzyme+" "+n.reactedMalt+" "+n.malt+" "+c.ice);
        n.c.origin.write(n.id);
    }
    static void bench(List<Fry415> group,int stride){
        long[] times=new long[500];
        double check=0;
        for(int j=0;j<1000;j++){
            long start=System.nanoTime();
            for(int i=j%stride;i<group.size();i+=stride){
                Fry415 f=group.get(i);
                double diff=(2.62+.8*Forge24.clamp01((f.temp-155)/30))*1e-8;
                f.step(.05*stride,j/stride,diff,f.surface.c);
                check+=f.surface.c.t;
            }
            if(j>=500)times[j-500]=System.nanoTime()-start;
        }
        Arrays.sort(times);
        System.out.println("bench "+group.size()+" "+times[250]+" "+times[475]+" "+check);
    }
    static void run() throws IOException {
        List<Fry415> group=new ArrayList<>();
        BufferedReader in=new BufferedReader(new InputStreamReader(System.in));
        Fry415 f=null;Node current=null;
        for(String line;(line=in.readLine())!=null;){
            String[] a=line.split(" ");
            switch(a[0]){
            case "batch" -> {
                f=new Fry415();f.temp=Double.parseDouble(a[1]);f.seconds=Integer.parseInt(a[2]);
                f.rest=Integer.parseInt(a[3]);f.area=Double.parseDouble(a[4]);f.cut=Double.parseDouble(a[5]);
                if(a.length>7)f.mode=new Vessel416(a[7],Boolean.parseBoolean(a[8]));
                if(a.length>9)f.mode.continuation=Boolean.parseBoolean(a[9]);
                if(f.mode==null||f.mode.fat){
                f.oil.c.t=f.temp;f.oil.c.add(F,500000,f.temp);f.oil.c.origin.add(a[6],F,500000);}
            }
            case "pores" -> f.pores=new Pores425(a);
            case "void" -> {
                if(f.phase==null)f.phase=new Cluster422();
                ((Cluster422)f.phase).sites.add(new Cluster422.Site(a[1],Double.parseDouble(a[2]),Double.parseDouble(a[3]),Double.parseDouble(a[4])));
            }
            case "precise" -> f.phase=new Phase420(Double.parseDouble(a[1]),Double.parseDouble(a[2]),Double.parseDouble(a[3]));
            case "couple" -> ((Phase420)f.phase).coupling=new Coupling421(Double.parseDouble(a[1]));
            case "phase" -> f.phase=new Phase419(Double.parseDouble(a[1]),Double.parseDouble(a[2]));
            case "cell" -> {current=new Node(a[1]);current.read(a);f.nodes.put(current.id,current);}
            case "source" -> current.add(a);
            case "edge" -> f.edges.add(new Edge(f.nodes.get(a[1]),f.nodes.get(a[2]),Double.parseDouble(a[3])));
            case "bench" -> {bench(group,Integer.parseInt(a[1]));group.clear();}
            case "queue" -> {f.surface=f.nodes.get(a[1]);f.inside=f.nodes.get(a[2]);if(f.phase instanceof Phase420)Vessel416.normalize(f);group.add(f);}
            case "solve" -> {
                f.surface=f.nodes.get(a[1]);f.inside=f.nodes.get(a[2]);
                long start=System.nanoTime();
                if(a.length>4)f=Vessel416.advance(f,a);else f.fry(Double.parseDouble(a[3]));
                System.out.println("elapsed "+(System.nanoTime()-start));
                if(f.pores!=null)f.pores.finish(f);
                for(Node n:f.nodes.values())f.emit(n);
                if(f.phase!=null){f.phase.report();if(f.phase instanceof Cluster422 z){for(var site:z.sites)f.emit(site.gas);}else f.emit(f.phase.gas);}
                f.emit(f.oil);f.emit(f.steam);f.emit(f.leak);
            }
            default -> throw new IllegalArgumentException(line);
            }
        }
    }
}
