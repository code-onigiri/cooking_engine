package cooking.engine;

import static cooking.engine.TestCraft59.*;

public class TestArc546 {
    public static void main(String[] args)throws Exception{
        String folded="layer flour 80;size p0 15 10 2;layer butter 30;fold p0 p1";
        String rolled=folded+";crescent p0,p1";
        var arc=make(rolled);
        assert arc.snapshot().equals(make(folded).snapshot());
        reject(arc,"crescent p0");reject(arc,"crescent p0,p1 1");
        var baked=make(rolled+";bake p0,p1 120 180");
        assert baked.dish().name().equals("クロワッサン"):baked.dish();
        for(var meal:java.util.List.of(arc,baked)){
            int[] height=new int[32],front=new int[32];
            int left=32,right=0,bands=0;
            for(var b:meal.blocks())if("p0".equals(b.token())||"p1".equals(b.token())){
                left=Math.min(left,b.x());right=Math.max(right,b.x()+b.w()-1);
                for(int x=b.x();x<b.x()+b.w();x++){
                    height[x]=Math.max(height[x],b.y()+b.h());
                    front[x]=Math.max(front[x],b.z()+b.d());
                }
            }
            int center=(left+right)/2;
            assert height[center]>=Math.max(height[left],height[right])+2;
            assert front[center]+3<=Math.min(front[left],front[right]);
            for(int x=left+1;x<right;x++)if(height[x]<height[x-1]&&height[x]<height[x+1])bands++;
            assert bands>=2;
            assert volume(meal,"p1")>0;
        }
    }
}
