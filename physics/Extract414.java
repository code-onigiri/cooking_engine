/** One well-stirred bath. Each row represents a tissue with its own
 * connective protein, muscle, lipid and wall pools (mg wet basis). */
class Extract414 {
    static void run() throws IOException {
        BufferedReader input=new BufferedReader(new InputStreamReader(System.in));
        for(String line;(line=input.readLine())!=null;){
            String[] a=line.split(" ");
            double bath=Double.parseDouble(a[1]),seconds=Double.parseDouble(a[2]);
            double dt=Double.parseDouble(a[3]),mm=Double.parseDouble(a[4]);
            Forge24.require(bath>=0&&bath<=100&&seconds>0&&seconds<=172800&&dt>0&&mm>0);
            long[] q=new long[6];
            for(int i=0;i<6;i++){
                q[i]=Long.parseLong(a[5+i]);
                Forge24.require(q[i]>=0);
            }
            // q = water, triglyceride, muscle protein, collagen, wall, other
            Reaction412 rx=new Reaction412();
            Tissue413 muscle=Tissue413.make("beef",1),plant=Tissue413.make("onion",1);
            double temp=8,render=0,wall=0,gel=0,oil=0,water=0,pectin=0;
            double k=100/(mm*mm);
            for(double t=0;t<seconds;){
                double h=min(dt,seconds-t);
                temp+=(bath-temp)*Forge24.rate(h*k/90);
                rx.step(temp,h,0,1,true,false,false);
                double shrink=muscle.step(0,temp,h);
                double damage=plant.step(0,temp,h)/.12;
                wall+=(1-wall)*Forge24.rate(h*.00025*damage*Forge24.clamp01((temp-65)/25));
                render+=max(0,Forge24.clamp01((temp-25)/25)-render)*Forge24.rate(h/120);
                // Newly mobile material can leave during this very step.
                gel+=(q[3]*rx.soluble()-gel)*Forge24.rate(h*k/600);
                oil+=(q[1]*render*.8-oil)*Forge24.rate(h*k/750);
                double fib=q[2]/max(1.,q[2]+q[3]+q[4]);
                double release=fib*shrink+(1-fib)*(.12*damage+.15*wall);
                water+=(q[0]*release-water)*Forge24.rate(h*k/900);
                pectin+=(q[4]*wall-pectin)*Forge24.rate(h*k/600);
                t+=h;
            }
            System.out.println(a[0]+" "+round(water)+" "+round(oil)+" "+round(gel)+" "+round(pectin)
                +" "+round(q[3]*rx.soluble())+" "+round(q[1]*render)+" "+round(q[4]*wall)+" "+temp);
        }
    }
}
