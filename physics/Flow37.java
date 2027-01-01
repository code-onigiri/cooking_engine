/** Optional transport law. Salt, sugar and protein use the existing mg
 * ledger. Taste markers remain subsets, never extra ingredients. */
class Flow37 {
    final Water36 water;
    final double[][] remainder;
    final long[] salt=new long[2], sugar=new long[2];
    final double[] glu=new double[2];
    final double[] collagen;
    double gelCarry;
    long gelatin;
    final double A,E;
    static double rootD(double a,double e,double t){
        return a*1e-4*exp(-e/(8.314462618*(273.15+min(99.5,max(20,t)))));
    }
    Flow37(Water36 w,String food){
        // Table 1, NDL 10816151. Apply to salt only, in SI units.
        switch(food){
            case "jp06132","jp06134"->{A=.0196;E=18706;}
            case "potato","jp02017","jp02063"->{A=.0147;E=20224;}
            case "jp06212","jp06214"->{A=.0151;E=19003;}
            default->{A=0;E=0;}
        }
        water=w;
        Material32 m=w.grid;
        remainder=new double[m.n+1][4]; // 0 and n exterior, 1..n-1 interior
        collagen=new double[m.n];
        if(w.meat)for(int i=0;i<m.n;i++)collagen[i]=.04*m.cells[i].q[2];
    }
    static long dissolved(Forge24.Cell a,Forge24.Cell b,long request){
        // Moving dissolved solids must leave all existing crystals in place.
        double x=a.crystal,y=b.crystal;
        long sent=Forge24.move(a,b,4,min(request,(long)a.dissolved()));
        a.crystal=x;b.crystal=y;
        return sent;
    }
    long transport(Forge24.Cell a,Forge24.Cell b,long request,int edge,int dir){
        long mg=min(request,a.q[0]);
        if(mg<=0)return 0;
        double fraction=mg/(double)a.q[0];
        boolean exterior=edge==0||edge==water.grid.n;
        if(exterior)glu[dir]+=a.taste[0]*fraction;
        double[] carry=remainder[edge];
        for(int j=0;j<2;j++){
            int k=dir*2+j;
            double wanted=carry[k]+fraction*(j==0?a.q[5]:a.dissolved());
            long whole=(long)wanted;
            carry[k]=wanted-whole;
            long available=max(0,a.mass()-mg-(exterior&&dir==0?0:1));
            long sent=j==0?Forge24.move(a,b,5,min(whole,available))
                          :dissolved(a,b,min(whole,available));
            if(exterior)(j==0?salt:sugar)[dir]+=sent;
        }
        // Cell.subset already transports soluble markers in proportion to W.
        return Forge24.move(a,b,0,mg);
    }
    void extract(int i,Forge24.Cell bath,double dt){
        if(!water.meat||bath.q[0]==0)return;
        Forge24.Cell c=water.grid.cells[i];
        // Surface-only proxy. Activated group is not itself gelatin.
        double hot=Forge24.clamp01((c.t-55)/30);
        double loss=min(collagen[i],c.q[2])*Forge24.rate(dt*hot*water.transitions[i][1]/1800*(1+2*Forge24.clamp01(water.body.prepDamage)));
        collagen[i]-=loss;
        gelCarry+=loss;
        long qty=min((long)gelCarry,max(0,c.mass()-1));
        long moved=Forge24.move(c,bath,2,qty);
        gelCarry-=floor(gelCarry);
        gelatin+=moved;
    }
    static double capacity(Forge24.Body b,int j){
        // Relative sensitivity assumptions for the marker set, not log P.
        double K=j==3||j==5?10:1;
        return b.q(0)+K*b.q(1);
    }
    static double exchange(Forge24.Body a,Forge24.Body b,int j,double flow){
        double x=capacity(a,j),y=capacity(b,j);
        return x+y==0?0:(a.notes[j]*y-b.notes[j]*x)/(x+y)*flow;
    }
    void output(){
        System.out.println("#flow37,"+salt[0]+","+salt[1]+","+sugar[0]+","+sugar[1]
            +","+glu[0]+","+glu[1]+","+gelatin);
    }
}
