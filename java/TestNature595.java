package cooking.engine;

import static cooking.engine.TestCraft59.*;

public class TestNature595 {
    static boolean has(CurryModel.Meal m,String tissue){
        return m.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.name().equals(tissue));
    }
    static java.util.BitSet cells(CurryModel.Meal m){
        var cells=new java.util.BitSet();
        for(var b:m.blocks())if("p0".equals(b.token()))
            for(int y=b.y();y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++)
                cells.set(y*1024+z*32+b.x(),y*1024+z*32+b.x()+b.w());
        return cells;
    }
    static void connected(CurryModel.Meal m){
        var cells=cells(m);
        var queue=new java.util.ArrayDeque<Integer>();
        int start=cells.nextSetBit(0);
        assert start>=3*1024&&start<4*1024:"not resting on plate";
        queue.add(start);
        cells.clear(start);
        int[] steps={1,-1,32,-32,1024,-1024};
        while(!queue.isEmpty()){
            int i=queue.remove();
            for(int step:steps)if(cells.get(i+step)){
                cells.clear(i+step);
                queue.add(i+step);
            }
        }
        assert cells.isEmpty():"detached voxels: "+cells.cardinality();
    }
    public static void main(String[] args)throws Exception{
        String fish="layer jp10134 100;natural p0 fish";
        var whole=make(fish);
        for(String tissue:new String[]{"head","eye","tail","fin","fiber","bone"})assert has(whole,tissue):tissue;
        int tip=whole.blocks().stream().filter(b->"p0".equals(b.token())&&b.name().equals("tail"))
            .mapToInt(b->b.x()+b.w()-1).max().orElseThrow();
        var lobes=new java.util.BitSet();
        for(var b:whole.blocks())if("p0".equals(b.token())&&b.name().equals("tail")&&b.x()+b.w()-1==tip)
            lobes.set(b.z(),b.z()+b.d());
        assert lobes.nextSetBit(lobes.nextClearBit(lobes.nextSetBit(0)))>=0:"unforked tail";
        var cut=make(fish+";prep p0 fillet");
        assert !has(cut,"bone")&&volume(cut,"p2")>0&&cut.snapshot().activeMg()==100000;
        var breast=make("layer chicken 90;natural p0 breast");
        var thigh=make("layer thigh 90;natural p0 auto");
        var wing=make("layer jp11218 90;natural p0 wing");
        assert !has(breast,"bone")&&has(thigh,"bone")&&has(wing,"bone")&&volume(wing,"p0")<volume(thigh,"p0");
        var leaf=make("layer jp06061 25;natural p0 leaf");
        assert has(leaf,"vein")&&has(leaf,"leaf");
        for(var m:new CurryModel.Meal[]{whole,breast,thigh,wing,leaf})connected(m);
        for(String script:new String[]{"layer beef 130;natural p0 auto","layer pork 130;natural p0 steak"}){
            var steak=make(script);
            connected(steak);
            assert has(steak,"fiber")&&has(steak,"fat")&&steak.snapshot().activeMg()==130000;
        }
        var beef=cells(make("layer beef 130;natural p0"));
        assert !beef.equals(cells(make("layer pork 130;natural p0"))):"identical meat outlines";
        String root="layer jp06214 100 16 16;natural p0 root";
        var carrot=make(root);
        connected(carrot);
        assert has(carrot,"pulp")&&has(carrot,"core");
        int[] sections=new int[32];
        int end=0;
        var shape=cells(carrot);
        for(int i=shape.nextSetBit(0);i>=0;i=shape.nextSetBit(i+1)){
            sections[Craft59.x(i)]++;
            end=Math.max(end,Craft59.x(i));
        }
        assert sections[end-12]>4*sections[end]:"blunt root";
        for(String script:new String[]{root,fish,"layer jp06061 25;natural p0","layer beef 130;natural p0"}){
            var outlines=new java.util.HashSet<java.util.BitSet>();
            for(int seed=1;seed<=4;seed++){
                var specimen=make("variant "+seed+";"+script);
                connected(specimen);
                outlines.add(cells(specimen));
            }
            assert outlines.size()>1:script;
        }
        var peeled=make(fish+";prep p0 peel");
        assert !has(peeled,"skin")&&has(peeled,"tail");
        connected(peeled);
        var boneless=make("layer thigh 90;natural p0;prep p0 debone");
        assert !has(boneless,"bone")&&boneless.snapshot().activeMg()==90000;
        connected(boneless);
        String fruit="layer jp07176 100 12 16;natural p0 fruit";
        var apple=make(fruit);
        for(String tissue:new String[]{"skin","core","seed","pulp"})assert has(apple,tissue):tissue;
        assert "p0".equals(TestPlateOps.at(apple,7,8,16))&&"p0".equals(TestPlateOps.at(apple,17,8,16));
        assert volume(apple,"p0")>volume(make("layer jp07176 30;natural p0"),"p0");
        var prepared=make(fruit+";prep p0 peel;prep p0 deseed");
        assert !has(prepared,"skin")&&!has(prepared,"seed")&&prepared.snapshot().activeMg()==100000;
        reject(prepared,"natural p0");
        var rice=make("layer rice 40");
        reject(rice,"natural p0 leaf");
        reject(make("layer tomato 50"),"natural p0 wing");
        System.out.println("TestNature595 OK");
    }
}
