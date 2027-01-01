package cooking.engine;

import java.util.*;

public class TestLod534 {
    public static void main(String[] args) {
        var a = new CurryModel.Block("a", 1, 0, 0, 0, 2, 2, 2, "a");
        var partial = new CurryModel.Block("b", 1, 2, 0, 0, 2, 1, 2, "b");
        int[] faces = Display523.visibleFaces(List.of(a, partial));
        assert (faces[0] & (1 << 4)) != 0;
        assert (faces[0] & (1 << 5)) != 0;
        assert (faces[1] & (1 << 5)) == 0;
        var rest=new CurryModel.Block("b",1,2,1,0,2,1,2,"b");
        assert (Display523.visibleFaces(List.of(a,partial,rest))[0]&16)==0;
        var stack=new ArrayList<CurryModel.Block>();
        for(int x=0;x<3;x++)for(int y=0;y<3;y++)for(int z=0;z<3;z++)
            stack.add(new CurryModel.Block("item",1,x,y,z,1,1,1,"p"+stack.size()));
        int level=0;
        int[] walk={8,10,8,25,26,24,22,7};
        int[] expected={0,16,16,16,32,32,16,0};
        for(int i=0;i<walk.length;i++){
            level=Display523.detail(walk[i]*walk[i],level);
            assert level==expected[i]:i;
        }
        assert Display523.visibleFaces(stack)[13]==0;
        assert Display523.lod(stack,12).size()==26;
        var full = new CurryModel.Block("c", 1, 2, 0, 0, 2, 2, 2, "c");
        assert (Display523.visibleFaces(List.of(a, full))[0] == 0b101111);
        int[] cut=Display523.movableFaces(List.of(a,partial,rest));
        assert (cut[0]&16)!=0 && (cut[1]&32)!=0 && (cut[2]&32)!=0;
        assert (cut[1]&1)==0 && (cut[2]&2)==0;
        System.out.println("TestLod534 OK: full face occlusion and partial-face preservation");
    }
}
