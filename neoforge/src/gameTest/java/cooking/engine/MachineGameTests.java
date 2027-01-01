package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class MachineGameTests {
    private static final BlockPos MACHINE=new BlockPos(2,1,2);
    private static final InteractionHand HAND=InteractionHand.MAIN_HAND;

    private static Player cook(GameTestHelper h,BlockPos pos) {
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(pos).above().getCenter());
        player.setXRot(-90);
        player.setShiftKeyDown(false);
        return player;
    }

    private static void click(GameTestHelper h,Player player,BlockPos pos) {
        click(h,player,pos,false,0);
    }

    private static void click(GameTestHelper h,Player player,BlockPos pos,boolean shift,double side) {
        var at=h.absolutePos(pos);
        var hit=new BlockHitResult(at.getCenter().add(side,-.375,0),Direction.UP,at,false);
        player.setShiftKeyDown(shift);
        player.getCooldowns().removeCooldown(player.getMainHandItem().getItem());
        var event=NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player,HAND,at,hit));
        if(!event.isCanceled())h.useBlock(pos,player,hit);
        player.setShiftKeyDown(false);
    }

    private static long foodCells(CurryModel.Meal meal) {
        long cells=0;
        for(var b:meal.blocks())if(b.token()!=null)cells+=(long)b.w()*b.h()*b.d();
        return cells;
    }

    private static int height(CurryModel.Meal meal,String token) {
        int low=32,high=2;
        for(var b:meal.blocks())if(token.equals(b.token())){
            low=Math.min(low,b.y());
            high=Math.max(high,b.y()+b.h()-1);
        }
        return high-low+1;
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void mixerGrindsAndBlendsRealIngredients(GameTestHelper h) {
        h.setBlock(MACHINE,Worktops.block("mixer"));
        KitchenEntity mixer=h.getBlockEntity(MACHINE);
        var player=cook(h,MACHINE);

        player.setItemInHand(HAND,new ItemStack(Items.BEEF));
        click(h,player,MACHINE);
        h.assertTrue(mixer.meal().ware()==Ware526.ROUND&&mixer.meal().snapshot().activeMg()==150000,
            "beef is deposited into the open mixer bowl");
        var before=mixer.meal().snapshot().parts().getFirst();
        var beforeBlocks=mixer.meal().blocks();
        long cells=foodCells(mixer.meal());
        long version=mixer.version();
        click(h,player,MACHINE);
        var ground=mixer.meal().snapshot().parts().getFirst();
        h.assertTrue(mixer.version()!=version&&ground.massMg()==before.massMg()
                &&ground.mm()<before.mm()&&!mixer.meal().blocks().equals(beforeBlocks)&&foodCells(mixer.meal())==cells,
            "mixer grind changes processing state and shape without changing mass");

        player.setItemInHand(HAND,new ItemStack(Items.EGG));
        click(h,player,MACHINE);
        h.assertTrue(mixer.meal().snapshot().activeMg()==205000,"egg is deposited by the normal worktop click");
        click(h,player,MACHINE,true,0);
        h.assertTrue(mixer.machine.hint(mixer).contains("混ぜる"),"shift click selects mix");
        var unmixed=mixer.meal().blocks();
        version=mixer.version();
        click(h,player,MACHINE);
        h.assertTrue(mixer.version()!=version&&!mixer.meal().blocks().equals(unmixed)
                &&mixer.meal().snapshot().activeMg()==205000,
            "mixer blend rearranges the food while preserving mass");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void mixerEmulsifiesAndSaveKeepsMode(GameTestHelper h) {
        h.setBlock(MACHINE,Worktops.block("mixer"));
        KitchenEntity mixer=h.getBlockEntity(MACHINE);
        var player=cook(h,MACHINE);

        player.setItemInHand(HAND,new ItemStack(Items.WATER_BUCKET));
        click(h,player,MACHINE);
        player.setItemInHand(HAND,new ItemStack(Ingredients.item("oil")));
        click(h,player,MACHINE);
        player.setItemInHand(HAND,ItemStack.EMPTY);
        h.assertTrue(mixer.meal().snapshot().activeMg()==55000,"water and oil use normal measured deposits");
        click(h,player,MACHINE,true,0);
        click(h,player,MACHINE,true,0);
        h.assertTrue(mixer.machine.hint(mixer).contains("乳化"),"two shift clicks select emulsify");
        double clock=mixer.meal().snapshot().clockSeconds();
        long mass=mixer.meal().snapshot().activeMg();
        click(h,player,MACHINE);
        h.assertTrue(mixer.shared().effect().contains("乳化")
                &&mixer.meal().snapshot().clockSeconds()>=clock+20
                &&mixer.meal().snapshot().activeMg()==mass,
            "emulsify advances the existing phase state without losing mass");

        var saved=mixer.saveCustomOnly(h.getLevel().registryAccess());
        var probe=new KitchenMachine();
        probe.load(saved);
        h.assertTrue(probe.hint(mixer).equals(mixer.machine.hint(mixer)),"machine mode survives block entity save");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void pastaMachineCutsNonDoughSheet(GameTestHelper h) {
        h.setBlock(MACHINE,Worktops.block("pasta_machine"));
        KitchenEntity pasta=h.getBlockEntity(MACHINE);
        var player=cook(h,MACHINE);
        player.setItemInHand(HAND,new ItemStack(Items.BEEF));
        click(h,player,MACHINE);
        long mass=pasta.meal().snapshot().activeMg();
        click(h,player,MACHINE);
        click(h,player,MACHINE);
        var cut=pasta.meal().snapshot();
        h.assertTrue(cut.parts().size()>1&&cut.activeMg()==mass
                &&cut.parts().stream().allMatch(p->p.cut().equals("julienne")),
            "pasta machine also flattens and strip-cuts non-dough ingredients without losing mass");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void pastaMachineFlattensRestedDoughThenCutsWidth(GameTestHelper h) {
        h.setBlock(MACHINE,Worktops.block("pasta_machine"));
        KitchenEntity pasta=h.getBlockEntity(MACHINE);
        var player=cook(h,MACHINE);

        player.setItemInHand(HAND,Ingredients.sample("flour"));
        click(h,player,MACHINE);
        player.setItemInHand(HAND,new ItemStack(Items.WATER_BUCKET));
        click(h,player,MACHINE);
        player.setItemInHand(HAND,ItemStack.EMPTY);
        h.assertTrue(pasta.meal().ware()==Ware526.TRAY&&pasta.meal().snapshot().activeMg()==150000,
            "flour and water deposit onto the pasta machine tray");
        h.assertTrue(pasta.perform(player,pasta.version(),"knead p0,p1 60"),"knead command is valid on the machine tray");
        h.assertTrue(pasta.perform(player,pasta.version(),"dough p0 rest 600 25")&&!pasta.timerJobs.isEmpty(),"rest starts on the tray");
        KitchenTimerGameTests.age(pasta,300);
        h.assertTrue(pasta.timerJobs.isEmpty()&&pasta.shared().effect().contains("休ませた"),"dough rested before rolling");
        var dough=pasta.meal().snapshot().parts().getFirst();
        h.assertTrue(dough.product().equals("dough"),"rested dough remains one ingredient");

        click(h,player,MACHINE,true,.24);
        h.assertTrue(pasta.machine.hint(pasta).contains("厚さ3"),"machine-local left click cycles sheet thickness");
        click(h,player,MACHINE,true,-.24);
        h.assertTrue(pasta.machine.hint(pasta).contains("幅4 mm"),"machine-local right click cycles noodle width");

        long mass=pasta.meal().snapshot().activeMg();
        int before=height(pasta.meal(),dough.token());
        long version=pasta.version();
        click(h,player,MACHINE);
        int rolled=height(pasta.meal(),dough.token());
        h.assertTrue(pasta.version()!=version&&rolled<before&&rolled<=3
                &&pasta.meal().snapshot().activeMg()==mass,
            "first empty-hand click flattens rested dough to the selected thickness without changing mass");
        version=pasta.version();
        click(h,player,MACHINE);
        var cut=pasta.meal().snapshot();
        h.assertTrue(pasta.version()!=version&&cut.parts().size()>1
                &&cut.parts().stream().allMatch(p->p.cut().equals("julienne")&&Math.abs(p.mm()-4)<.01)
                &&cut.activeMg()==mass,
            "second empty-hand click cuts the selected 4 mm noodles without changing mass");
        var saved=pasta.saveCustomOnly(h.getLevel().registryAccess());
        var probe=new KitchenMachine();
        probe.load(saved);
        h.assertTrue(probe.hint(pasta).equals(pasta.machine.hint(pasta)),"pasta settings survive block entity save");
        h.succeed();
    }
}
