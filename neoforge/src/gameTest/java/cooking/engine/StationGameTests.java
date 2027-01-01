package cooking.engine;

import java.util.Arrays;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class StationGameTests {
    private static void reject(GameTestHelper h,Station station,Player player,SharedTable table,long revision,String line)throws Exception{
        byte[] before=station.save();
        long version=station.revision();
        try{station.act(player,revision,line,table);}
        catch(IllegalArgumentException|SharedKitchen.StaleRevisionException expected){
            h.assertTrue(version==station.revision()&&Arrays.equals(before,station.save()),"rejected station operation changed food: "+line);
            return;
        }
        h.fail("unexpected station operation: "+line);
    }
    @GameTest(template="kitchen",skyAccess=true)
    public static void oversizedServing(GameTestHelper h)throws Exception{
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var table=Menu54.open("plate");
        var station=new Station();
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BEEF,30));
        station.act(player,station.revision(),"station board add 4500",table);
        reject(h,station,player,table,station.revision(),"station serve board");
        var manual=station.act(player,station.revision(),"station serve plate",table);
        h.assertTrue(manual.snapshot().activeMg()==0&&manual.snapshot().parkedMg()==4500000&&player.getMainHandItem().isEmpty(),"oversized food retained for manual portions");
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.POTATO));
        station.act(player,station.revision(),"station pan add",manual);
        reject(h,station,player,manual,station.revision(),"station serve pan");
        h.succeed();
    }
    @GameTest(template="kitchen",skyAccess=true)
    public static void weighedCooking(GameTestHelper h)throws Exception{
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var table=Menu54.open("plate");
        var s=new Station();
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BEEF));
        long old=s.revision();
        s.act(player,old,"station pan add 40",table);
        for(String bad:new String[]{"station pan add 111","station pan add beef 100","station pan add -1","station pan tick 72000","station pan coat egg 55","station pan off\nadd water 100"})
            reject(h,s,player,table,s.revision(),bad);
        reject(h,s,player,table,old,"station pan add");
        h.assertTrue(Ingredients.available(player.getMainHandItem())==110,"one weighed portion debited");
        s.act(player,s.revision(),"station pan add",table);
        h.assertTrue(player.getMainHandItem().isEmpty(),"remaining beef used only once");
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WATER_BUCKET));
        s.act(player,s.revision(),"station pot add",table);
        h.assertTrue(player.getInventory().contains(new ItemStack(Items.BUCKET)),"empty bucket returned");
        s.act(player,s.revision(),"station pan burn sear 180 0",table);
        s.act(player,s.revision(),"station pot burn simmer 96 0.3",table);
        for(int i=0;i<27;i++)s.tick();
        h.assertTrue(s.suspend(),"flush subsecond cooking before unload");
        var restored=Station.load(s.save());
        h.assertTrue(restored.revision()!=s.revision()&&restored.running(),"resume burners under a fresh revision");
        for(int i=0;i<20;i++)restored.tick();
        var frame=SessionNbt.read(restored.save()).snapshot();
        h.assertTrue(Math.abs(frame.clockSeconds()-2.35)<.001&&frame.grossMg()==1150000,"only loaded ticks count and all mass is accounted for");
        h.assertTrue(frame.station().vessels().stream().filter(v->v.tempC()>20).count()==2,"both vessels heat in parallel");
        table.put(player.getStringUUID(),table.revision(),"layer","potato",50,16,16);
        reject(h,restored,player,table,restored.revision(),"station serve pan");
        var served=restored.act(player,restored.revision(),"station serve pan",Menu54.open("plate"));
        h.assertTrue(!restored.running()&&restored.save().length==0,"no copy remains in the station");
        h.assertTrue(served.snapshot().grossMg()==frame.grossMg()&&served.snapshot().activeMg()==frame.parkedMg()&&!served.meal().sources().isEmpty(),"cooked pan plated, pot retained");
        h.succeed();
    }
}
