/** Irreversible loss of water-holding capacity. Each band represents an
 * effective pool, not a measurement of an individual protein. */
class Tissue413 {
    final String profile;
    final double[][] pools;
    final double[] weights;
    final double tau;
    static final double[] breast={0,.18279152805,.16541008420,0};
    static final double[] loin={.20625889047,.10241820768,.27623376562,0};
    static final double[] brisket={0,.40109140644,.09345156849,.09345156849};
    static Tissue413 make(String key,int n){
        return switch(key){
            case "beef" -> new Tissue413("brisket",n,brisket,900);
            case "chicken" -> new Tissue413("breast",n,breast,2400);
            case "jp11127","pork" -> new Tissue413("loin",n,loin,900);
            case "onion" -> new Tissue413("onion",n,new double[]{0,0,.12,0},90);
            default -> null;
        };
    }
    Tissue413(String profile,int n,double[] w,double tau){
        this.profile=profile;weights=w;this.tau=tau;pools=new double[n][4];
    }
    double step(int i,double t,double dt){
        double[] q=pools[i];
        double f=Forge24.rate(dt/tau);
        double a=Forge24.clamp01((t-45)/5);
        double b=Forge24.clamp01((t-50)/10);
        double c=Forge24.clamp01((t-60)/10);
        double d=Forge24.clamp01((t-70)/10);
        q[0]+=Math.max(0,a-q[0])*f;
        q[1]+=Math.max(0,b-q[1])*f;
        q[2]+=Math.max(0,c-q[2])*f;
        q[3]+=Math.max(0,d-q[3])*f;
        return loss(i);
    }
    double loss(int i){
        double v=0;
        for(int j=0;j<4;j++)v+=weights[j]*pools[i][j];
        return Forge24.clamp01(v);
    }
    double permeability(int i){
        // Onion membrane integrity: onset near 60 C. Magnitude and time provisional.
        return profile.equals("onion")?.25+.75*pools[i][2]:1;
    }
    void output(double[] water,long initial){
        double[] basis=new double[4];
        double mg=0;
        for(int i=0;i<pools.length;i++){
            mg+=water[i]*loss(i);
            for(int j=0;j<4;j++)basis[j]+=water[i]*pools[i][j];
        }
        StringBuilder s=new StringBuilder("#tissue413,"+profile+","+mg+","+initial);
        for(double v:basis)s.append(",").append(v);
        System.out.println(s);
    }
}
