/** Device boundary conditions, restartable integration and spatial serving. */
class Vessel416 {
    final String kind;
    boolean continuation;
    final boolean open,fat;
    final double h;
    Vessel416(String kind,boolean open){
        this.kind=kind;this.open=open;fat=kind.equals("fryer");
        h=switch(kind){
            case "oven" -> 38;
            case "pan" -> 110;
            case "pot" -> 340;
            case "steam" -> 520;
            case "fryer" -> 280;
            default -> throw new IllegalArgumentException(kind);
        };
    }
    void top(Fry415 f,double dt,boolean hot){
        if(!open||f.inside==null)return;
        var c=f.inside.c;
        boolean air=!hot||kind.equals("pan");
        double target=air?22:f.temp;
        c.heat((target-c.t)*c.cap()*Forge24.rate(dt*(air?12:h)*f.area*.65/c.cap()));
    }
    static byte[] save(Fry415 f,int tick,double dt)throws IOException{
        var bytes=new ByteArrayOutputStream();
        var w=new DataOutputStream(bytes);
        boolean extended=f.phase instanceof Cluster422||f.nodes.values().stream().anyMatch(n->n.c.ice>0);
        w.writeInt(extended?422:f.phase instanceof Phase420 q?(q.coupling==null?420:421):417);w.writeInt(tick);w.writeDouble(dt);
        w.writeUTF(f.mode.kind);w.writeBoolean(f.mode.open);w.writeBoolean(f.mode.continuation);
        w.writeInt(f.seconds);w.writeInt(f.rest);
        for(double v:new double[]{f.temp,f.area,f.cut,f.carry,f.stick})w.writeDouble(v);
        w.writeUTF(f.surface.id);w.writeUTF(f.inside==null?"":f.inside.id);
        var all=new ArrayList<>(f.nodes.values());
        Collections.addAll(all,f.oil,f.steam,f.leak);
        if(extended){
            if(f.phase instanceof Cluster422 z){
                w.writeInt(z.sites.size());
                z.save(w);
                for(var s:z.sites){
                    w.writeUTF(s.id);w.writeDouble(s.limit);w.writeBoolean(s.opened);w.writeLong(s.vented);
                    s.save(w);s.coupling.save(w);all.add(s.gas);
                }
            }else w.writeInt(0);
        }else if(f.phase instanceof Phase420 a){a.save(w);if(a.coupling!=null)a.coupling.save(w);all.add(a.gas);}
        w.writeInt(all.size());
        for(var n:all){
            var c=n.c;
            w.writeUTF(n.id);
            if(extended){w.writeDouble(c.ice);w.writeDouble(c.peakIce);w.writeDouble(c.diam);}
            for(double v:new double[]{n.mm,n.enzyme,n.hydro,n.binding,n.malt,n.reactedMalt,n.wetOil,
                    c.t,c.den,c.gel,c.brown,c.soft,c.burn})w.writeDouble(v);
            for(long v:new long[]{n.used,n.waterUsed,n.bound,n.condensed})w.writeLong(v);
            var rx=c.rx;for(double v:new double[]{rx.age,rx.fast,rx.slow,rx.enzyme,rx.hydro,rx.bound})w.writeDouble(v);
            for(long v:c.q)w.writeLong(v);
            w.writeInt(c.origin.rows.size());
            for(var entry:c.origin.rows.entrySet()){
                w.writeUTF(entry.getKey());
                for(double v:entry.getValue())w.writeDouble(v);
            }
        }
        w.writeInt(f.edges.size());
        for(var e:f.edges){
            w.writeUTF(e.x.id);w.writeUTF(e.y.id);
            w.writeDouble(e.conductance);w.writeDouble(e.water);w.writeDouble(e.sugar);
        }
        return bytes.toByteArray();
    }
    record State(Fry415 f,int tick,double dt){}
    static State load(byte[] bytes)throws IOException{
        var r=new DataInputStream(new ByteArrayInputStream(bytes));
        int version=r.readInt();Forge24.require(version==416||version==417||version==420||version==421||version==422);
        int tick=r.readInt();double dt=r.readDouble();
        var f=new Fry415();
        f.mode=new Vessel416(r.readUTF(),r.readBoolean());f.mode.continuation=version>=417&&r.readBoolean();
        f.seconds=r.readInt();f.rest=r.readInt();
        f.temp=r.readDouble();f.area=r.readDouble();f.cut=r.readDouble();
        f.carry=r.readDouble();f.stick=r.readDouble();
        String face=r.readUTF(),core=r.readUTF();
        if(version==422){
            int size=r.readInt();Forge24.require(size>=0&&size<=32);
            if(size>0){
                var z=new Cluster422();
                r.readDouble();r.readDouble();r.readDouble();
                Phase420.readInto(r,z);
                for(int i=0;i<size;i++){
                    String id=r.readUTF();double limit=r.readDouble();boolean opened=r.readBoolean();long vented=r.readLong();
                    var site=new Cluster422.Site(id,r.readDouble(),r.readDouble(),limit);
                    site.opened=opened;site.vented=vented;
                    site.breakAt=r.readDouble();Phase420.readInto(r,site);
                    site.coupling=Coupling421.read(r);
                    z.sites.add(site);
                }
                f.phase=z;
            }
        }else if(version>=420)f.phase=Phase420.read(r);
        if(version==421)((Phase420)f.phase).coupling=Coupling421.read(r);
        int count=r.readInt();
        Forge24.require(count>=4&&count<=4096);
        for(int i=0;i<count;i++){
            var n=new Fry415.Node(r.readUTF());var c=n.c;
            if(version==422){c.ice=r.readDouble();c.peakIce=r.readDouble();c.diam=r.readDouble();}
            n.mm=r.readDouble();n.enzyme=r.readDouble();n.hydro=r.readDouble();
            n.binding=r.readDouble();n.malt=r.readDouble();n.reactedMalt=r.readDouble();n.wetOil=r.readDouble();
            c.t=r.readDouble();c.den=r.readDouble();c.gel=r.readDouble();
            c.brown=r.readDouble();c.soft=r.readDouble();c.burn=r.readDouble();
            n.used=r.readLong();n.waterUsed=r.readLong();n.bound=r.readLong();n.condensed=r.readLong();
            var rx=c.rx;rx.age=r.readDouble();rx.fast=r.readDouble();rx.slow=r.readDouble();rx.enzyme=r.readDouble();rx.hydro=r.readDouble();rx.bound=r.readDouble();
            for(int j=0;j<c.q.length;j++)c.q[j]=r.readLong();
            int rows=r.readInt();Forge24.require(rows>=0&&rows<=4096);
            for(int j=0;j<rows;j++){
                double[] row=c.origin.row(r.readUTF());
                for(int k=0;k<row.length;k++)row[k]=r.readDouble();
            }
            f.nodes.put(n.id,n);
        }
        if(f.phase instanceof Cluster422 z){
            for(var site:z.sites)site.gas.c=f.nodes.remove(site.gas.id).c;
        }else if(version==420||version==421)f.phase.gas.c=f.nodes.remove("headspace").c;
        f.oil=f.nodes.remove("oil");f.steam=f.nodes.remove("vapor");f.leak=f.nodes.remove("leak");
        f.surface=f.nodes.get(face);f.inside=f.nodes.get(core);
        int edges=r.readInt();Forge24.require(edges>=0&&edges<=65536);
        for(int i=0;i<edges;i++){
            var e=new Fry415.Edge(f.nodes.get(r.readUTF()),f.nodes.get(r.readUTF()),r.readDouble());
            e.water=r.readDouble();e.sugar=r.readDouble();f.edges.add(e);
        }
        Forge24.require(r.available()==0&&dt>=.05&&dt<=1&&tick>=0&&f.seconds>=0&&f.seconds<=1800&&f.rest>=0&&f.rest<=3600);
        return new State(f,tick,dt);
    }
    static void normalize(Fry415 f){
        if(!f.nodes.containsKey("w0_0/0")||!f.nodes.containsKey("skin/0"))return;
        int strips=0;
        for(var e:f.edges)if(e.y==f.surface)strips++;
        for(var e:f.edges){
            if(e.x==f.inside)e.nx=strips;
            if(e.y==f.surface)e.ny=strips;
        }
    }
    static Fry415 advance(Fry415 f,String[] a)throws IOException{
        double dt=Double.parseDouble(a[3]);int j=0;
        int stop=Integer.parseInt(a[4]);
        if(a.length==6){
            State s=load(Base64.getDecoder().decode(a[5]));
            Forge24.require(s.dt==dt);
            f=s.f;j=s.tick;
        }
        normalize(f);
        long end=round((f.seconds+f.rest+(f.pores==null?0:f.pores.gap))/dt);
        double diff=(2.62+.8*Forge24.clamp01((f.temp-155)/30))*1e-8;
        for(;j<end;j++){
            if(j==stop)System.out.println("snapshot "+Base64.getEncoder().encodeToString(save(f,j,dt)));
            f.step(dt,j,diff,f.surface.c);
        }
        return f;
    }
    // Each role uses a histogram of occupied voxels along the cutting axis.
    static void slice()throws IOException{
        var in=new BufferedReader(new InputStreamReader(System.in));
        for(String line;(line=in.readLine())!=null;){
            String[] a=line.split(" ");
            long mass=Long.parseLong(a[0]);int n=Integer.parseInt(a[1]);
            Forge24.require(mass>0&&mass<=Integer.MAX_VALUE&&n>0&&n<=100);
            long[] out=new long[n],rem=new long[n];
            int sum=0;
            for(int i=0;i<n;i++)sum=Math.addExact(sum,Integer.parseInt(a[i+2]));
            long left=mass;
            for(int i=0;i<n;i++){
                long v=mass*Integer.parseInt(a[i+2]);
                Forge24.require(v>=0&&sum>0);
                out[i]=v/sum;rem[i]=v%sum;left-=out[i];
            }
            while(left-->0){
                int best=0;
                for(int i=1;i<n;i++)if(rem[i]>rem[best])best=i;
                out[best]++;rem[best]=-1;
            }
            System.out.println(Arrays.toString(out));
        }
    }
}
