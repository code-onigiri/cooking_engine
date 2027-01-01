package cooking.engine;

public class TestSoup545 {
    public static void main(String[] args)throws Exception{
        var meal=TestCraft59.make("ware bowl;pour stock409 260;layer jp01039 105");
        int level=meal.blocks().stream().filter(b->"p0".equals(b.token())).mapToInt(b->b.y()+b.h()).max().orElseThrow();
        int above=0,below=0;
        for(var b:meal.blocks())if("p1".equals(b.token())){
            int exposed=Math.max(0,b.y()+b.h()-Math.max(level,b.y()));
            above+=exposed*b.w()*b.d();below+=(b.h()-exposed)*b.w()*b.d();
        }
        assert above>0&&below>above:below+" submerged, "+above+" exposed";
        meal.apply("lift p1 13");
        assert meal.blocks().stream().anyMatch(b->"p1".equals(b.token())&&b.y()<level);
        assert meal.snapshot().activeMg()==365000;
    }
}
