package cooking.engine;

import java.util.*;

/** Focused mass, containment, and replay checks for draping. */
public class TestDrape529 {
    private static int volume(CurryModel.Meal m,String id){
        return m.blocks().stream().filter(b->id.equals(b.token())).mapToInt(b->b.w()*b.h()*b.d()).sum();
    }

    private static int[] sheet(CurryModel.Meal m){
        var cells=new BitSet();
        int[] bottom=new int[1024],support=new int[1024];
        Arrays.fill(bottom,32);
        Arrays.fill(support,3);
        for(var b:m.blocks())if(b.token()!=null)
            for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++){
                int i=x+32*z;
                if(b.token().equals("p1")){
                    bottom[i]=Math.min(bottom[i],b.y());
                    for(int y=b.y();y<b.y()+b.h();y++)cells.set(Craft59.at(x,y,z));
                }else support[i]=Math.max(support[i],b.y()+b.h());
            }
        boolean grounded=false;
        for(int i=0;i<1024;i++){
            assert bottom[i]>=support[i];
            if(bottom[i]==support[i]&&support[i]>3&&bottom[i]<32)grounded=true;
        }
        assert grounded : "sheet missed the filling";
        var queue=new ArrayDeque<Integer>();
        int start=cells.nextSetBit(0);
        queue.add(start);cells.clear(start);
        int[] steps={1,-1,32,-32,1024,-1024};
        while(!queue.isEmpty()){
            int i=queue.remove();
            for(int d:steps)if(cells.get(i+d)){cells.clear(i+d);queue.add(i+d);}
        }
        assert cells.isEmpty() : "detached sheet fragment";
        return bottom;
    }

    public static void main(String[] args)throws Exception{
        var before=TestCraft59.make("layer rice 80;layer beef 35");
        var cold=TestCraft59.make("layer rice 80;layer beef 35;drape p1 slice 12");
        assert volume(cold,"p0")==volume(before,"p0");
        assert volume(cold,"p1")==volume(before,"p1");
        assert cold.snapshot().activeMg()==115000;
        assert cold.blocks().stream().filter(b->"p1".equals(b.token())).allMatch(b->b.x()>=2&&b.x()+b.w()<=30&&b.z()>=4&&b.z()+b.d()<=28);
        var leaf=TestCraft59.make("layer rice 80;layer jp06312 30;drape p1 leaf 16");
        assert leaf.snapshot().activeMg()==110000&&volume(leaf,"p1")>0;
        var hot=TestCraft59.make("layer rice 80;layer jp06312 30;bake p1 120 180");
        long mass=hot.snapshot().activeMg();int cells=volume(hot,"p1");
        hot.apply("drape p1 leaf 16");
        assert volume(hot,"p1")==cells&&hot.effect().contains("しんなり");
        assert hot.snapshot().activeMg()==mass;
        var nigiri=TestCraft59.make("scoop rice 32;grip p0 oval;layer jp10134 18;drape p1 slice 13 6");
        assert nigiri.dish().name().equals("握り寿司");
        var heights=nigiri.blocks().stream().filter(b->"p1".equals(b.token())).mapToInt(CurryModel.Block::y).summaryStatistics();
        assert heights.getMax()>heights.getMin() : "slice must bend over the edges";
        sheet(nigiri);
        String dome="scoop rice 150;ball p0;";
        var folded=TestCraft59.make(dome+"layer jp06312 30;drape p1 leaf 18");
        sheet(folded);
        var sashimi=TestCraft59.make(dome+"layer jp10134 35;size p1 14 12 3;drape p1 slice 14 12");
        int[] fish=sheet(sashimi);
        int mid=16+32*16;
        assert fish[mid-6]<fish[mid]&&fish[mid-6*32]<fish[mid] : "must bend in both directions";
        String cheese="layer loaf 80;size p0 8 8 5;layer cheese 50;size p1 14 8 2;melt p1 90 95";
        var melted=TestCraft59.make(cheese+";drape p1 slice 17 8");
        assert volume(melted,"p1")==volume(TestCraft59.make(cheese),"p1");
        int[] hanging=sheet(melted);
        assert hanging[mid+4]<hanging[mid]&&hanging[mid+4]>3 : "cheese should hang over the edge";
        var bowl=TestCraft59.make("ware small;scoop rice 195;pour soy 20");
        TestCraft59.reject(bowl,"move p0 5 16");
        TestCraft59.reject(bowl,"pour water 20 4 16");
        TestCraft59.make("ware small;pour water 280");
        System.out.println("TestDrape529 OK");
    }
}
