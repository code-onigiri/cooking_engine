package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class NoodleDrainGameTests {
    private static final BlockPos BOARD=new BlockPos(1,1,1);
    private static final BlockPos STOVE=new BlockPos(3,1,2);
    private static final BlockPos POT=STOVE.above();

    @GameTest(template="kitchen",skyAccess=true)
    public static void handCutBoilDrainAndServe(GameTestHelper h)throws Exception{
        var level=h.getLevel();
        h.setBlock(BOARD,Worktops.block("cutting_board"));
        KitchenEntity board=h.getBlockEntity(BOARD);
        for(String step:("ware bowl;layer flour 70;layer wheat 30;pour water 45;layer salt 5;knead p0,p1,p2,p3 1;"
            +"dough p0 work 60;dough p0 rest 1800 20;rollingpin p0 1;dough p0 fold 1;noodle p0 width 3").split(";"))
            board.meal().apply(step);
        h.assertTrue(board.meal().snapshot().parts().stream().anyMatch(Noodles529::handCut),"width-cut dough strands");

        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(BOARD).getCenter());
        var boardHit=new BlockHitResult(h.absolutePos(BOARD).getCenter(),Direction.UP,h.absolutePos(BOARD),false);
        board.getBlockState().useWithoutItem(level,player,boardHit);
        h.assertTrue(player.getMainHandItem().is(Worktops.block("cutting_board").asItem()),"pick up filled cutting board");

        h.setBlock(STOVE,Worktops.block("stove"));
        h.setBlock(POT,Worktops.block("small_pot"));
        h.setBlock(POT.east(),Worktops.block("sink"));
        KitchenEntity pot=h.getBlockEntity(POT);
        pot.meal().apply("pour water 400");
        Carry.emptyInto(pot,player,16+32*16);
        h.assertTrue(pot.meal().snapshot().parts().stream().anyMatch(Noodles529::handCut),"board transferred hand-cut strands");
        long raw=pot.meal().snapshot().parts().stream().filter(Noodles529::noodle).mapToLong(p->p.massMg()).sum();

        player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        player.setPos(h.absolutePos(POT).getCenter());
        KitchenEntity stove=h.getBlockEntity(STOVE);
        h.assertTrue(Appliance.toggle(stove,player)&&pot.heating,"light stove underneath noodle pot");
        double clock=pot.meal().snapshot().clockSeconds();
        for(int i=0;i<20&&pot.meal().snapshot().clockSeconds()<clock+120;i++){
            for(int tick=0;tick<20;tick++)pot.advance();
            pot.shared();
        }
        h.assertTrue(pot.meal().snapshot().clockSeconds()>=clock+120,"appliance completed noodle boil");
        long cooked=pot.meal().snapshot().parts().stream().filter(Noodles529::noodle).mapToLong(p->p.massMg()).sum();
        h.assertTrue(cooked>raw,"boiling swells hand-cut noodles");
        for(var p:pot.meal().snapshot().parts())if(Noodles529.noodle(p)){
            var profile=Noodles529.profile(p);
            h.assertTrue(profile.thickness()==3&&profile.swell()>0&&profile.relax()>0,"cut width survives cooking");
        }

        h.assertTrue(Appliance.toggle(stove,player)&&!pot.heating,"turn off stove before draining");
        long active=pot.meal().snapshot().activeMg();
        long broth=pot.meal().snapshot().parts().stream().filter(Noodles529::broth).mapToLong(p->p.massMg()).sum();
        NoodleDrain.drain(pot,player);
        h.assertTrue(broth>0&&pot.meal().snapshot().activeMg()==active-broth,"sink drains exact free broth mass");
        h.assertTrue(pot.meal().snapshot().parts().stream().noneMatch(Noodles529::broth),"free broth removed");
        h.assertTrue(pot.meal().snapshot().parts().stream().filter(Noodles529::noodle).mapToLong(p->p.massMg()).sum()==cooked,
            "noodles and absorbed water stay in pot");

        var strainer=new ItemStack(KitchenTools.item("strainer"));
        player.setItemInHand(InteractionHand.MAIN_HAND,strainer);
        var noodle=pot.meal().snapshot().parts().stream().filter(Noodles529::noodle).findFirst().orElseThrow();
        long beforeScoop=pot.meal().snapshot().activeMg();
        h.assertTrue(NoodleDrain.scoop(pot,player,16,16,31,noodle),"scoop drained noodles");
        h.assertTrue(Carry.loaded(strainer),"strainer carries noodle portion");
        long scooped=beforeScoop-pot.meal().snapshot().activeMg();
        h.assertTrue(scooped>0,"scooped mass leaves pot");

        h.setBlock(BOARD,CookingMod.TABLE.get());
        KitchenEntity table=h.getBlockEntity(BOARD);
        long beforeServe=table.meal().snapshot().activeMg();
        h.assertTrue(Carry.use(table,player,16,16,31),"deposit strainer into serving vessel");
        h.assertTrue(!Carry.loaded(strainer)&&table.meal().snapshot().activeMg()-beforeServe==scooped,"served mass matches strainer");
        var served=table.meal().snapshot().parts().stream().filter(Noodles529::noodle).findFirst().orElseThrow().token();
        h.assertTrue(table.meal().snapshot().parts().stream().anyMatch(Noodles529::handCut),"served portion stays hand-cut");
        long revision=table.version();
        h.assertTrue(table.perform(player,revision,"loosen "+served+" 65"),"manual loosen command");
        h.assertTrue(table.perform(player,table.version(),"lift "+served+" 10"),"manual bundle with chopsticks control");
        h.assertTrue(table.meal().qualityBlocks().stream().anyMatch(Noodles529::tool),"lifted bundle is visible");
        h.succeed();
    }
}
