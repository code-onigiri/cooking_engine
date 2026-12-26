/** Size-class view, in micrograms. The source inventory retains ownership. */
class Dispersion420 {
    long small,medium,large,separated;
    long total(){return small+medium+large+separated;}
    void evolve(double dt,double coalesce,double shear,double rupture){
        Forge24.require(dt>=0&&coalesce>=0&&shear>=0&&rupture>=0);
        long before=total();
        double move=-expm1(-dt*(coalesce+shear));
        double up=move*coalesce/max(1e-30,coalesce+shear);
        long sm=round(small*up),ml=round(medium*up);
        long ms=min(medium-ml,round(medium*(move-up))),lm=round(large*(move-up));
        small+=ms-sm;medium+=sm+lm-ms-ml;large+=ml-lm;
        long out=round(large*-expm1(-dt*rupture));
        large-=out;separated+=out;
        Forge24.require(total()==before&&min(small,min(medium,large))>=0);
    }
    static Dispersion420 bubbles(Bubble18 b){
        var d=new Dispersion420();
        d.small=round(b.small*1000);d.medium=round(b.medium*1000);d.large=round(b.large*1000);
        return d;
    }
    static Dispersion420 drops(Emulsion16 e){
        var d=new Dispersion420();
        long mass=round(e.drops*1000);
        if(e.d<10)d.small=mass;else if(e.d<50)d.medium=mass;else d.large=mass;
        return d;
    }
    static void run(long pocketUg){
        var foam=new Bubble18();foam.step(100,0,0,25,0,1,.2);
        var em=new Emulsion16(200,10);em.mix(10,100,80,1);
        System.out.println("source,process,input_ug,small_ug,medium_ug,large_ug,separated_ug");
        for(String source:new String[]{"foam","oil","pocket"}){
            for(String action:new String[]{"merge","split","break"}){
                var d=source.equals("foam")?bubbles(foam):source.equals("oil")?drops(em):new Dispersion420();
                if(source.equals("pocket"))d.large=pocketUg;
                long m=d.total();
                for(int j=0;j<20;j++)d.evolve(.1,action.equals("merge")?1:0,
                    action.equals("split")?1:0,action.equals("break")?1:0);
                System.out.println(source+","+action+","+m+","+d.small+","+d.medium+","+d.large+","+d.separated);
            }
        }
    }
}
