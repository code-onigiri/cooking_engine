package cooking.engine;

import java.util.*;
import static java.lang.Math.*;
import static cooking.engine.Craft59.*;
import cooking.engine.CurryModel.Block;

/** The displayed serving is a preview. Only swallowing transfers the selected cells. */
record Utensil533(CurryModel preview,BitSet selected,List<Block> morsel) {
    static Utensil533 pick(CurryModel model,Ware526 ware,List<CookingEngine.Part> parts,String tool,int x,int z,int r,int aimY){
        return pick(model,ware,parts,tool,x,z,r,aimY,false);
    }
    /** @param grip true uses the coherent qualified grip; false is byte-for-byte legacy replay. */
    static Utensil533 pick(CurryModel model,Ware526 ware,List<CookingEngine.Part> parts,String tool,int x,int z,int r,int aimY,boolean grip){
        check(aimY>=3&&aimY<32,"食材の高さは3〜31です");
        ServingGrid.bounds(x,z,r);
        boolean spoon=tool.equals("spoon"),fork=tool.equals("pierce");
        check(spoon||fork||tool.equals("pluck"),"箸・スプーン・フォークを選んでください");
        check(r<=6,"道具の半径は1〜6です");
        var grid=new ServingGrid(model,CurryModel.Kind.PLATE);
        var food=grid.food;
        var liquids=new HashSet<String>();
        for(var p:parts)if(Liquids511.needsSpoon(p,model.blocks))liquids.add(p.token());
        // The tip can meet a morsel off centre, but never reach outside the aimed disk.
        int aimX=x,aimZ=z,hit=-1,nearest=r*r+1;
        for(int b=max(0,z-r);b<=min(31,z+r);b++)for(int a=max(0,x-r);a<=min(31,x+r);a++){
            int dist=(a-x)*(a-x)+(b-z)*(b-z);
            if(dist>=nearest)continue;
            for(int i=at(a,aimY,b);i>=3072;i-=1024){
                if(food[i]==null||!spoon&&liquids.contains(food[i].token()))continue;
                hit=i;nearest=dist;break;
            }
        }
        check(hit>=0,spoon?"すくう位置を選んでください":"固形物を選んでください。汁にはスプーンを使います");
        if(!spoon){x=x(hit);z=z(hit);}
        int top=y(hit);
        String target=food[hit].token();
        var selected=new BitSet(food.length);
        boolean noodle=!spoon&&parts.stream().anyMatch(p->p.token().equals(target)&&Noodles529.noodle(p));
        boolean bundle=noodle&&!fork;
        int low=top,high=top,depth=spoon?min(3,r):fork?5:3;
        int near=0,far=0;
        if(!spoon){
            int zreach=fork?1:max(1,r/2),bottom=max(3,top-depth);
            if(!grip)for(int dz=-r;dz<=r;dz++)for(int dx=-r;dx<=r;dx++){
                int a=x+dx,b=z+dz;
                if(a<0||a>31||b<0||b>31||dx*dx+dz*dz>r*r)continue;
                if((a-aimX)*(a-aimX)+(b-aimZ)*(b-aimZ)>r*r)continue;
                if(abs(dz)>zreach)continue;
                for(int y=top;y>=bottom;y--){
                    int i=at(a,y,b);var cell=food[i];if(cell==null)continue;
                    if(liquids.contains(cell.token())||!fork&&!cell.token().equals(target))continue;
                    selected.set(i);low=min(low,y);
                    near=min(near,dz);far=max(far,dz);
                }
            }else{
                // A grip can shear food at its boundary, but cannot jump through air or another food.
                int[] queue=new int[(2*r+1)*(2*r+1)*(depth+1)];
                int head=0,end=0;
                selected.set(hit);queue[end++]=hit;low=top;
                while(head<end){
                    int i=queue[head++];
                    int cx=x(i),cy=y(i),cz=z(i);
                    for(int[] side:SIDES){
                        int a=cx+side[0],y=cy+side[1],b=cz+side[2];
                        if(a<0||a>31||b<0||b>31||y<bottom||y>top)continue;
                        int dx=a-x,dz=b-z;
                        if(dx*dx+dz*dz>r*r||(a-aimX)*(a-aimX)+(b-aimZ)*(b-aimZ)>r*r||abs(dz)>zreach)continue;
                        int next=at(a,y,b);var cell=food[next];
                        if(cell==null||selected.get(next)||liquids.contains(cell.token())||!fork&&!cell.token().equals(target))continue;
                        selected.set(next);queue[end++]=next;low=min(low,y);
                        near=min(near,dz);far=max(far,dz);
                    }
                }
            }
        }
        int base=3;
        for(var block:model.blocks)if(!Noodles529.tool(block))base=max(base,block.y()+block.h());
        base+=4;
        int lanes=bundle?(int)ceil(sqrt(selected.cardinality())):0;
        int height=bundle?ceilDiv(selected.cardinality()-lanes,3*lanes):spoon?depth:high-low;
        check(base+height+(fork?4:1)<32,"道具を持ち上げる空間が足りません");
        var lifted=new CurryModel();
        if(spoon){
            // A stepped bowl: each ring samples only what fits above its floor.
            for(int dz=-r-1;dz<=r+1;dz++)for(int dx=-r-1;dx<=r+1;dx++){
                int dist=dx*dx+dz*dz;
                if(dist>(r+1)*(r+1))continue;
                int rise=max(0,depth-r+(int)ceil(sqrt(dist)));
                lifted.token=null;
                lifted.box("spoon",1,16+dx,base-1+max(0,rise-1),16+dz,1,rise==0?1:2,1);
                if(x+dx<0||x+dx>31||z+dz<0||z+dz>31)continue;
                int level=base+rise;
                for(int y=max(3,top-depth+rise);y<=top;y++){
                    int i=at(x+dx,y,z+dz);
                    var cell=food[i];if(cell==null)continue;
                    selected.set(i);food[i]=null;
                    lifted.token=cell.token();lifted.box(cell.name(),cell.tile(),16+dx,level++,16+dz,1,1,1);
                }
            }
        }else if(bundle){
            // Keep the original bite indices, but gather loose loops into one pinched row.
            int j=0;
            for(int i=selected.nextSetBit(0);i>=0;i=selected.nextSetBit(i+1),j++){
                var cell=food[i];food[i]=null;
                int row=j/lanes;
                lifted.token=target;
                int side=row==0?0:switch(row%3){case 1->0;case 2->-1;default->1;};
                lifted.box(cell.name(),cell.tile(),16-lanes/2+j%lanes,base+height-ceilDiv(row,3),16+side,1,1,1);
            }
        }else for(int i=selected.nextSetBit(0);i>=0;){
            var cell=food[i];int end=i+1;
            while(end%32!=0&&selected.get(end)&&food[end]==cell)end++;
            lifted.token=cell.token();lifted.box(cell.name(),cell.tile(),16+x(i)-x,base+y(i)-low,16+z(i)-z,end-i,1,1);
            Arrays.fill(food,i,end,null);i=selected.nextSetBit(end);
        }
        if(ware.deep())for(var p:parts)if(Noodles529.broth(p))
            Bath576.refill(food,ware,p.token());
        var preview=grid.model();preview.blocks.addAll(lifted.blocks);preview.token=null;
        if(spoon){
            preview.box("spoon",1,18+r,base+depth,16,14-r,1,1);
        }else if(fork){
            // Only the exposed ends of embedded tines are visible.
            for(int dx=-2;dx<=2;dx+=2){
                int y=high;
                while(y>=low&&(x+dx<0||x+dx>31||!selected.get(at(x+dx,y,z))))y--;
                preview.box("fork",1,16+dx,base+y-low+1,16,1,high-y+3,1);
            }
            preview.box("fork",1,14,base+high-low+4,16,6,1,1);
            preview.box("fork",1,20,base+high-low+4,16,12,1,1);
        }else{
            for(int sign:new int[]{-1,1}){
                int side=16+sign+(bundle?0:sign<0?near:far);
                int tip=bundle?15-lanes/2:15-r;
                preview.box("chopsticks",33,tip,base+(bundle?height:(high-low)/2),side,32-tip,1,1);
            }
        }
        if(noodle){
            for(var p:parts)if(Noodles529.broth(p)){
                boolean wet=false;
                for(var b:model.blocks)if(p.token().equals(b.token())&&b.y()+b.h()>=low&&
                        x+r>=b.x()&&x-r<b.x()+b.w()&&z+r>=b.z()&&z-r<b.z()+b.d()){wet=true;break;}
                if(wet){drip(preview,target,p.token(),base);break;}
            }
        }
        lifted.blocks.removeIf(b->b.token()==null);
        var carried=grip&&!spoon?compact(lifted.blocks):lifted.blocks;
        return new Utensil533(preview,selected,carried);
    }

    private static final int[][] SIDES={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};

    /** Exact greedy cuboid packing for the carried cells; unlike ServingGrid, nothing settles.
     * ponytail: not always the minimum box count; use exact meshing only if mouthful size matters. */
    private static List<Block> compact(List<Block> blocks){
        if(blocks.size()<2)return blocks;
        var cells=new Block[32768];
        for(var b:blocks)if(b.token()!=null)
            for(int y=b.y();y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++)
                Arrays.fill(cells,at(b.x(),y,z),at(b.x()+b.w(),y,z),b);
        var used=new BitSet(32768);
        var out=new ArrayList<Block>();
        for(int y=0;y<32;y++)for(int z=0;z<32;z++)for(int x=0;x<32;x++){
            int start=at(x,y,z);var first=cells[start];
            if(first==null||used.get(start))continue;
            int w=1;
            while(x+w<32&&mergeable(first,cells[start+w])&&!used.get(start+w))w++;
            int d=1;
            depth:while(z+d<32){
                for(int a=0;a<w;a++)if(!mergeable(first,cells[start+d*32+a])||used.get(start+d*32+a))break depth;
                d++;
            }
            int h=1;
            height:while(y+h<32){
                for(int j=0;j<d;j++)for(int a=0;a<w;a++){
                    int i=start+h*1024+j*32+a;
                    if(!mergeable(first,cells[i])||used.get(i))break height;
                }
                h++;
            }
            for(int k=0;k<h;k++)for(int j=0;j<d;j++)used.set(start+k*1024+j*32,start+k*1024+j*32+w);
            out.add(new Block(first.name(),first.tile(),x,y,z,w,h,d,first.token(),first.loose()));
        }
        return out;
    }
    private static boolean mergeable(Block a,Block b){
        return b!=null&&a.name().equals(b.name())&&a.tile()==b.tile()&&a.token().equals(b.token())&&a.loose()==b.loose();
    }

    /** A pendant bead belongs to the soup, not to the bite. Attach it after
     * settling so gravity doesn't detach it from the underside of the strand. */
    static void drip(CurryModel model,String noodle,String soup,int low){
        var occupied=new BitSet(32768);
        for(var b:model.blocks){
            for(int z=b.z();z<b.z()+b.d();z++)for(int y=b.y();y<b.y()+b.h();y++){
                int i=at(b.x(),y,z);occupied.set(i,i+b.w());
            }
        }
        Block source=null;
        for(var b:model.blocks)if(soup.equals(b.token())&&!b.name().equals("broth_drip")&&
                !occupied.get(at(b.x(),b.y()+b.h(),b.z()))&&
                (source==null||b.y()+b.h()>source.y()+source.h()))source=b;
        if(source==null)return;
        int tip=-1;
        for(var b:model.blocks)if(noodle.equals(b.token())&&b.y()>=low){
            for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++){
                int i=at(x,b.y()-1,z);
                if(!occupied.get(i)&&!occupied.get(i-1024)&&(tip<0||y(i)<y(tip)))tip=i;
            }
        }
        if(tip<0)return;
        var b=source;
        model.blocks.remove(b);
        model.token=soup;
        int y=b.y()+b.h()-1;
        if(b.h()>1)model.box(b.name(),b.tile(),b.x(),b.y(),b.z(),b.w(),b.h()-1,b.d());
        if(b.d()>1)model.box(b.name(),b.tile(),b.x(),y,b.z()+1,b.w(),1,b.d()-1);
        if(b.w()>1)model.box(b.name(),b.tile(),b.x()+1,y,b.z(),b.w()-1,1,1);
        model.box("broth_drip",b.tile(),x(tip),y(tip),z(tip),1,1,1);
        model.token=null;
    }
}
