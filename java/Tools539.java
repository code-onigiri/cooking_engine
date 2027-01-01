package cooking.engine;

import static java.lang.Math.*;

/** Display-only accessories. The food remains in plate coordinates, including hit testing. */
final class Tools539 {
    private Tools539(){}
    static final int STEEL=16,DARK=17,WOOD=18,HOT=19,COPPER=20,CLAY=21,GLASS=22,LACQUER=23,BAMBOO=24;
    static boolean material(CurryModel.Block b){
        return b.token()==null&&(b.name().startsWith("tool_")||b.tile()>=STEEL&&b.tile()<=BAMBOO&&switch(b.name()){
            case "foot","base","wall","rim","handle" -> true;
            default -> false;
        });
    }
    // The hand and raised portion are a preview; release uses the actual landing coordinates.
    static CurryModel lift(CurryModel source,String token,boolean spatula){
        return layout(source,token,spatula?"spatula":"tongs",true);
    }
    static CurryModel handle(CurryModel source,String token,String tool){
        var view=new CurryModel();
        view.blocks.addAll(source.blocks);
        view.blocks.addAll(layout(source,token,tool,false).blocks);
        return view;
    }
    static CurryModel layout(CurryModel source,String token,String tool,boolean preview){
        boolean spatula=tool.equals("spatula"),sticks=tool.equals("sticks");
        int l=32,r=0,f=32,k=0,bottom=32,top=0,clear=3;
        for(var b:source.blocks){
            if(token.equals(b.token())){
                l=min(l,b.x());r=max(r,b.x()+b.w());f=min(f,b.z());k=max(k,b.z()+b.d());
                bottom=min(bottom,b.y());top=max(top,b.y()+b.h());
            }else clear=max(clear,b.y()+b.h());
        }
        if(l>=r)return preview?source:new CurryModel();
        int rise=preview?max(3,clear-bottom+1):0,y=bottom+rise,peak=top+rise;
        if(preview&&(peak+(spatula?0:8)>32||!spatula&&(l==0||r==32)))return source;
        int x=(l+r)/2,z=(f+k)/2;
        var view=new CurryModel();
        if(preview)for(var b:source.blocks)view.blocks.add(token.equals(b.token())?
            new CurryModel.Block(b.name(),b.tile(),b.x(),b.y()+rise,b.z(),b.w(),b.h(),b.d(),token):b);
        if(spatula){
            // Curled pieces can stand on their edges. Extend the blade to a real contact.
            int nearX=x,nearZ=z,nearest=Integer.MAX_VALUE;
            for(var b:source.blocks)if(token.equals(b.token())&&b.y()==bottom){
                int a=clamp(x,b.x(),b.x()+b.w()-1),c=clamp(z,b.z(),b.z()+b.d()-1);
                int distance=abs(a-x)+abs(c-z);
                if(distance<nearest){nearest=distance;nearX=a;nearZ=c;}
            }
            z=clamp(z,3,29);
            int start=max(0,min(x-4,nearX)),end=min(32,max(x+4,nearX+1));
            int front=min(z-3,nearZ),back=max(z+3,nearZ+1);
            spatula(view,start,end,y-1,front,back,nearZ);
            boolean right=32-end>=start;
            int grip=min(8,(right?32-end:start)-2);
            if(grip>0){
                view.box("tool_shank",DARK,right?end:start-2,y-1,z-1,2,1,2);
                view.box("tool_grip",WOOD,right?end+2:start-2-grip,y-1,z-1,grip,1,2);
            }
        }else{
            int hinge=(l+r)/2;
            for(int side=0;side<2;side++){
                int jaw=side==0?l-1:r;
                int contact=z;
                for(var b:source.blocks)if(token.equals(b.token())&&(side==0?b.x()==l:b.x()+b.w()==r)){
                    contact=b.z()+b.d()/2;break;
                }
                if(sticks){
                    view.box("tool_stick",BAMBOO,jaw,y,contact,1,peak-y+1,1);
                    view.box("tool_binding",DARK,jaw,peak+1,contact,1,1,1);
                    view.box("tool_grip",WOOD,jaw,peak+2,contact,1,4,1);
                    continue;
                }
                int start=min(z,contact),length=abs(z-contact)+1;
                view.box("tool_jaw",DARK,jaw,y,start,1,1,length);
                if(peak-y>1)view.box("tool_jaw",STEEL,jaw,y+1,start,1,peak-y-1,length);
                for(int j=0;j<4;j++){
                    int a=jaw+(hinge-jaw)*j/4,b=jaw+(hinge-jaw)*(j+1)/4;
                    int left=side==0?a:max(b,hinge+1),right=side==0?b:a;
                    if(left<=right)view.box("tool_arm",j<2?STEEL:DARK,left,peak+j,z,1+right-left,1,1);
                }
            }
            if(sticks)return view;
            view.box("tool_hinge",STEEL,hinge,peak+4,z,2,1,1);
            view.box("tool_handle",WOOD,hinge,peak+5,z,2,2,1);
            view.box("tool_lock",DARK,hinge,peak+7,z,2,1,1);
        }
        return view;
    }
    // Slotted turner: keep a continuous rib under the actual contact point.
    private static void spatula(CurryModel m,int x,int end,int y,int front,int back,int contact){
        int width=end-x;
        m.box("tool_spatula",STEEL,x,y,contact,width,1,1);
        for(int z=front;z<back;z++){
            if(z==contact)continue;
            if(width>=5&&z>front&&z<back-1&&abs(z-contact)%2==1){
                m.box("tool_spatula",STEEL,x,y,z,1,1,1);
                m.box("tool_spatula",STEEL,end-1,y,z,1,1,1);
            }else m.box("tool_spatula",STEEL,x,y,z,width,1,1);
        }
    }

    private static int surface(CurryModel m,int line,int radius,boolean alongZ){
        int level=3;
        for(var b:m.blocks){
            int start=alongZ?b.x():b.z(),length=alongZ?b.w():b.d();
            if(start<=line+radius&&start+length>line-radius)level=max(level,b.y()+b.h());
        }
        return level;
    }

    private static void idle(CurryModel m,String tool,int y,int z){
        switch(tool){
            case "sticks" -> {
                for(int side:new int[]{-1,1}){
                    m.box("tool_stick",BAMBOO,4,y,z+side,9,1,1);
                    m.box("tool_stick",BAMBOO,13,y,z+min(side,side*2),2,1,2);
                    m.box("tool_stick",BAMBOO,15,y,z+side*2,9,1,1);
                    m.box("tool_binding",DARK,24,y,z+side*2,1,1,1);
                    m.box("tool_grip",LACQUER,25,y,z+side*2,3,1,1);
                }
                return;
            }
            case "tongs" -> {
                for(int side:new int[]{-1,1}){
                    m.box("tool_jaw",STEEL,4,y,z+min(3*side,4*side),5,2,2);
                    for(int j=0;j<3;j++)m.box("tool_tooth",DARK,4+j*2,y,z+side*2,1,2,1);
                    m.box("tool_arm",STEEL,9,y,z+side*3,5,2,1);
                    m.box("tool_arm",STEEL,14,y,z+min(2*side,3*side),2,2,2);
                    m.box("tool_grip",WOOD,16,y,z+side*2,7,2,1);
                    m.box("tool_arm",STEEL,23,y,z+min(side,2*side),2,2,2);
                }
                m.box("tool_hinge",DARK,25,y,z-1,3,2,3);
                m.box("tool_pin",STEEL,26,y+2,z,1,1,1);
                return;
            }
            case "spatula" -> spatula(m,4,14,y,z-3,z+4,z);
            case "ladle" -> {
                m.box("tool_bowl",STEEL,6,y,z-2,5,1,5);
                for(int i=0;i<2;i++){
                    m.box("tool_bowl",STEEL,6,y,z-3+6*i,5,2,1);
                    m.box("tool_bowl",STEEL,5+i*6,y,z-2,1,2,5);
                    m.box("tool_rim",STEEL,6,y+2,z-4+7*i,5,1,2);
                    m.box("tool_rim",STEEL,4+i*7,y+2,z-2,2,1,5);
                }
                m.box("tool_neck",STEEL,13,y+2,z,1,1,1);
                y+=2;
            }
            case "whisk" -> {
                // Two crossing wire loops, with open space through both axes.
                m.box("tool_tip",STEEL,4,y+2,z,1,1,1);
                for(int side:new int[]{-1,1}){
                    int offset=min(side,side*2);
                    for(int x:new int[]{4,13}){
                        m.box("tool_wire",STEEL,x,y+2,z+offset,1,1,2);
                        m.box("tool_wire",STEEL,x,y+2+offset,z,1,2,1);
                    }
                    m.box("tool_wire",STEEL,5,y+2,z+side*2,8,1,1);
                    m.box("tool_wire",STEEL,5,y+2+side*2,z,8,1,1);
                }
                m.box("tool_socket",DARK,13,y+2,z,1,1,1);
                y+=2;
            }
        }
        m.box("tool_shank",STEEL,14,y,z,5,1,1);
        m.box("tool_ferrule",DARK,19,y,z-1,1,2,3);
        m.box("tool_grip",WOOD,20,y,z-1,8,2,3);
        m.box("tool_cap",DARK,28,y,z-1,1,2,3);
    }

    static CurryModel show(CurryModel source,String tool){
        return show(source,tool,false);
    }
    static CurryModel show(CurryModel source,String tool,boolean alongZ){
        return show(source,tool,alongZ,null);
    }
    static CurryModel show(CurryModel source,String tool,boolean alongZ,Vessel584.State vessel){
        var m=new CurryModel();
        int left=9,right=23,front=10,back=22,top=3;
        for(var b:source.blocks){
            if(b.token()==null&&!Noodles529.tool(b)&&!b.name().equals("spoon")&&!b.name().equals("skewer"))continue;
            m.blocks.add(b);
            left=min(left,b.x());right=max(right,b.x()+b.w());front=min(front,b.z());back=max(back,b.z()+b.d());
            top=max(top,b.y()+b.h());
        }
        int x=max(0,left-3),z=max(0,front-3),end=min(32,right+3),rear=min(32,back+3);
        Ware526 cookware=switch(tool){
            case "pan" -> Ware526.PAN;
            case "pot" -> Ware526.STOCKPOT;
            default -> null;
        };
        if(cookware!=null){
            x=min(x,16-cookware.radius);end=max(end,16+cookware.radius);
            z=min(z,16-cookware.radius);rear=max(rear,16+cookware.radius);
        }
        int w=end-x,d=rear-z,mid=(rear+z)/2;
        switch(tool){
            case "board","knife","ladle","whisk","sticks","spatula","tongs" -> {
                boolean idle=!tool.equals("board")&&!tool.equals("knife");
                if(idle){
                    x=min(x,3);end=max(end,29);z=0;rear=32;
                    w=end-x;d=32;
                }
                m.box("tool_board",WOOD,x,1,z,w,2,d);
                for(int i=0;i<2;i++)m.box("tool_board_foot",DARK,x+2+i*(w-6),0,z+1,2,1,d-2);
                if(end<=27){
                    m.box("tool_grip",WOOD,end,1,mid-2,4,2,4);
                    m.box("tool_rivet",STEEL,end+4,1,mid-1,1,2,2);
                }
                if(tool.equals("knife")){
                    int blade=top,cx=alongZ?mid:(left+right)/2;
                    int line=alongZ?(left+right)/2:mid;
                    if(blade>27){
                        for(int candidate=1;candidate<=30;candidate++){
                            int level=surface(m,candidate,1,alongZ);
                            if(level<blade){line=candidate;blade=level;}
                            if(blade<=27)break;
                        }
                        if(blade>27)return m;
                    }
                    int start=max(0,cx-11),heel=min(cx+4,22);
                    int first=m.blocks.size();
                    m.box("tool_tip",STEEL,start,blade+2,line,2,1,1);
                    m.box("tool_bevel",STEEL,start+2,blade+1,line,2,2,1);
                    m.box("tool_edge",STEEL,start+4,blade,line,heel-start-4,1,1);
                    m.box("tool_blade",STEEL,start+4,blade+1,line,heel-start-4,3,1);
                    m.box("tool_spine",DARK,start+2,blade+3,line,2,1,1);
                    m.box("tool_spine",DARK,start+5,blade+4,line,heel-start-5,1,1);
                    m.box("tool_bolster",STEEL,heel,blade+1,line-1,1,4,3);
                    m.box("tool_handle",WOOD,heel+1,blade+2,line-1,8,2,3);
                    for(int i=0;i<2;i++)m.box("tool_pin",STEEL,heel+3+4*i,blade+4,line,1,1,1);
                    m.box("tool_pommel",DARK,heel+9,blade+2,line-1,1,3,3);
                    if(alongZ)for(int i=first;i<m.blocks.size();i++){
                        var b=m.blocks.get(i);
                        m.blocks.set(i,new CurryModel.Block(b.name(),b.tile(),b.z(),b.y(),b.x(),b.d(),b.h(),b.w(),null));
                    }
                }else if(idle){
                    // Rest beside the serving if it leaves a clear strip on the board.
                    int radius=switch(tool){case "sticks","whisk" -> 2; case "spatula" -> 3; default -> 4;};
                    int height=switch(tool){case "sticks" -> 1; case "spatula" -> 2; case "tongs" -> 3; case "ladle" -> 4; default -> 5;};
                    int line=mid,base=top;
                    for(int candidate=31-radius;candidate>=radius;candidate--){
                        int level=surface(m,candidate,radius,false);
                        if(level<base){base=level;line=candidate;}
                        if(base==3)break;
                    }
                    if(base+height<=32)idle(m,tool,base,line);
                }
            }
            case "oven" -> {
                // Cutaway front and roof leave the rack and food visible from above.
                int height=clamp(top+4,13,23);
                m.box("tool_floor",DARK,x,0,z,w,1,d);
                m.box("tool_back",DARK,x,1,z,w,height,1);
                m.box("tool_panel",STEEL,x,1,z+1,1,height,2);
                m.box("tool_frame",STEEL,x,1,z+3,1,2,d-3);
                m.box("tool_panel",STEEL,end-1,1,z+1,1,height,d-1);
                for(int j=z+1;j<rear;j++)m.box("tool_rack",j%3==0?DARK:STEEL,x+1,2,j,w-2,1,1);
                for(int i=0;i<3;i++)m.box("tool_heater",HOT,x+2,5+3*i,z+1,w-4,1,1);
                m.box("tool_hood",STEEL,x,height+1,z,w,1,3);
                m.box("tool_sill",STEEL,x+1,1,rear-1,w-2,1,1);
            }
            case "pan","pot","sieve" -> {
                boolean sieve=tool.equals("sieve"),pan=tool.equals("pan");
                boolean measured=!sieve&&vessel!=null,lid=measured&&vessel.lid();
                int thickness=measured?vessel.thickness():sieve?1:2;
                int wall=measured?vessel.tile():pan?DARK:STEEL;
                int height=sieve?4:cookware.depth;
                if(lid)height=max(height,min(28,top-3));
                int rim=3+height;
                // A curved rim surrounds each occupied row, including off-centre ingredients.
                int[] inset=new int[d],clearance=new int[d];
                for(int j=0;j<d;j++){
                    double t=(2.*j+1-d)/d;
                    inset[j]=(int)round(w*.5*(1-sqrt(1-t*t)));
                    clearance[j]=w;
                }
                for(var b:m.blocks)for(int j=b.z()-z;j<b.z()+b.d()-z;j++){
                    int gap=min(b.x()-x,end-b.x()-b.w());
                    clearance[j]=min(clearance[j],gap);
                    for(int k=max(0,j-thickness);k<=min(d-1,j+thickness);k++)
                        inset[k]=min(inset[k],max(0,gap-thickness));
                }
                for(int j=0;j<d;j++){
                    int row=z+j,a=x+inset[j],length=w-2*inset[j];
                    if(!sieve)m.box("tool_base",wall,a,3-thickness,row,length,thickness,1);
                    else if(row%2==0)m.box("tool_wire",STEEL,a,2,row,length,1,1);
                    else for(int i=a;i<a+length;i+=2)m.box("tool_wire",DARK,i,2,row,1,1,1);
                    if(lid){
                        // At the build ceiling there is no room above projecting accessories.
                        int cap=top<=31||clearance[j]==w?length:clearance[j]-inset[j];
                        if(cap>0){
                            m.box("tool_lid",wall,a,rim,row,cap,1,1);
                            if(cap<length)m.box("tool_lid",wall,a+length-cap,rim,row,cap,1,1);
                        }
                    }
                    int side=j<thickness||j>=d-thickness?length:thickness+max(0,max(inset[j-1],inset[j+1])-inset[j]);
                    side=min(side,clearance[j]-inset[j]);
                    if(side<=0)continue;
                    if(side*2>=length&&clearance[j]==w)side=length;
                    for(int i=0;i<(side==length?1:2);i++){
                        int sx=i==0?a:a+length-side;
                        m.box("tool_wall",wall,sx,3,row,side,height-1,1);
                        m.box("tool_lip",sieve||wall==STEEL?DARK:wall==CLAY?CLAY:STEEL,sx,rim-1,row,side,1,1);
                    }
                }
                if(lid&&rim<=29){
                    int center=(x+end)/2;
                    m.box("tool_lid_mount",DARK,center-1,rim+1,mid-1,2,1,2);
                    m.box("tool_lid_knob",WOOD,center-2,rim+2,mid-2,4,1,4);
                }
                int y=rim-2;
                if(pan||sieve){
                    boolean leftHandle=x>32-end;
                    int span=leftHandle?x:32-end;
                    if(span>0)m.box("tool_neck",STEEL,leftHandle?x-min(2,span):end,y,mid-1,min(2,span),2,3);
                    if(span>2){
                        m.box("tool_handle",WOOD,leftHandle?0:end+2,y,mid-1,span-2,2,3);
                        if(span>=5)m.box("tool_pin",STEEL,leftHandle?1:30,y+2,mid,1,1,1);
                    }else if(span>0||rim<=27){
                        int a=leftHandle?0:31;
                        int bottom=rim+(span==0&&lid?1:0);
                        m.box("tool_handle",WOOD,a,bottom,mid-1,1,min(4,32-bottom),3);
                    }
                }else for(int i=0;i<2;i++){
                    int span=min(3,i==0?x:32-end);
                    if(span==0){
                        int a=i==0?x:end-1;
                        int bottom=rim+(lid?1:0);
                        if(bottom>30)continue;
                        m.box("tool_ear",DARK,a,bottom,mid-3,1,2,1);
                        m.box("tool_ear",DARK,a,bottom,mid+2,1,2,1);
                        m.box("tool_grip",WOOD,a,bottom+1,mid-2,1,1,4);
                        continue;
                    }
                    int a=i==0?x-span:end;
                    m.box("tool_ear",DARK,a,y,mid-3,span,1,1);
                    m.box("tool_ear",DARK,a,y,mid+2,span,1,1);
                    m.box("tool_grip",WOOD,i==0?a:a+span-1,y,mid-2,1,1,4);
                }
            }
            default -> throw new IllegalArgumentException("Unknown tool: "+tool);
        }
        return m;
    }
}
