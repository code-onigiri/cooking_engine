package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class ProcessToolGameTests {
    private static final BlockPos POS=new BlockPos(2,1,2);
    private static final InteractionHand HAND=InteractionHand.MAIN_HAND;

    private static Player cook(GameTestHelper h){
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(POS).above().getCenter());
        player.setXRot(-90);
        return player;
    }
    private static KitchenEntity table(GameTestHelper h){
        h.setBlock(POS,Blocks.AIR);
        h.setBlock(POS,Worktops.block("cutting_board"));
        return h.getBlockEntity(POS);
    }
    private static void put(Player player,KitchenEntity kitchen,String method,String food,double grams,int x,int z)throws Exception{
        kitchen.shared().put(player.getStringUUID(),kitchen.version(),method,food,grams,x,z);
    }
    private static int[] cell(KitchenEntity kitchen,String token){
        for(var b:kitchen.meal().blocks())if(token.equals(b.token()))return new int[]{b.x(),b.z()};
        throw new AssertionError("missing geometry for "+token);
    }
    private static void use(GameTestHelper h,Player player,KitchenEntity kitchen,String tool,int x,int z){
        if(!KitchenTools.id(player.getMainHandItem()).equals(tool))player.setItemInHand(HAND,new ItemStack(KitchenTools.item(tool)));
        player.getCooldowns().removeCooldown(KitchenTools.item(tool));
        var pos=h.absolutePos(POS);
        var hit=new BlockHitResult(new Vec3(pos.getX()+(x+.5)/32.,pos.getY()+.125,pos.getZ()+(z+.5)/32.),Direction.UP,pos,false);
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player,HAND,pos,hit));
    }
    private static void useAtToken(GameTestHelper h,Player player,KitchenEntity kitchen,String tool,String token){
        int[] cell=cell(kitchen,token);
        use(h,player,kitchen,tool,cell[0],cell[1]);
    }
    private static CookingEngine.Part part(KitchenEntity kitchen,String token){
        return kitchen.meal().snapshot().parts().stream().filter(p->p.token().equals(token)).findFirst().orElseThrow();
    }
    private static boolean input(KitchenEntity kitchen,String token,String food){
        return !part(kitchen,token).inputs().isEmpty()&&part(kitchen,token).inputs().getFirst().equals(food);
    }

    @GameTest(template="kitchen")
    public static void millSiftAndRestBread(GameTestHelper h)throws Exception{
        var player=cook(h);
        var kitchen=table(h);
        put(player,kitchen,"layer","jp01014",100,16,16);
        useAtToken(h,player,kitchen,"mortar","p0");
        h.assertTrue(input(kitchen,"p0","wheat"),"mortar mills wheat grain");
        useAtToken(h,player,kitchen,"strainer","p0");
        h.assertTrue(input(kitchen,"p0","wheat")&&kitchen.meal().snapshot().parts().size()==3,"strainer sifts bran from flour");

        h.setBlock(POS,Blocks.AIR);
        h.setBlock(POS,Worktops.block("cutting_board"));
        kitchen=h.getBlockEntity(POS);
        put(player,kitchen,"layer","wheat",100,12,16);
        put(player,kitchen,"pour","water",55,20,16);
        kitchen.act(player,kitchen.version(),"knead p0,p1 60");
        player.setItemInHand(HAND,new ItemStack(Blocks.WHITE_WOOL));
        var pos=h.absolutePos(POS);
        var hit=new BlockHitResult(pos.getCenter().add(0,-.375,0),Direction.UP,pos,false);
        h.useBlock(POS,player,hit);
        KitchenTimerGameTests.age(kitchen,4000);
        h.assertTrue(kitchen.shared().effect().contains("休ませた"),"rolling pin rest mode rests dough");
        h.succeed();
    }

    @GameTest(template="kitchen")
    public static void curdCheeseAndMayonnaise(GameTestHelper h)throws Exception{
        var player=cook(h);
        var kitchen=table(h);
        put(player,kitchen,"pour","milk",100,10,16);
        put(player,kitchen,"layer","jp17016",5,22,16);
        useAtToken(h,player,kitchen,"whisk","p0");
        h.assertTrue(input(kitchen,"p0","jp13033"),"whisk acidifies milk into curds");
        useAtToken(h,player,kitchen,"strainer","p0");
        h.assertTrue(input(kitchen,"p0","cheese"),"strainer presses curds into cheese");

        h.setBlock(POS,Blocks.AIR);
        h.setBlock(POS,Worktops.block("cutting_board"));
        kitchen=h.getBlockEntity(POS);
        put(player,kitchen,"pour","milk",100,16,16);
        useAtToken(h,player,kitchen,"ladle","p0");
        h.assertTrue(input(kitchen,"p0","cream"),"ladle separates cream");
        useAtToken(h,player,kitchen,"whisk","p0");
        h.assertTrue(input(kitchen,"p0","jp14018"),"whisk churns unsalted butter");

        h.setBlock(POS,Blocks.AIR);
        h.setBlock(POS,Worktops.block("cutting_board"));
        kitchen=h.getBlockEntity(POS);
        put(player,kitchen,"layer","egg",55,10,16);
        put(player,kitchen,"pour","oil",100,16,16);
        put(player,kitchen,"layer","jp17016",5,22,16);
        useAtToken(h,player,kitchen,"whisk","p0");
        h.assertTrue(input(kitchen,"p0","jp17042"),"whisk emulsifies whole-egg mayonnaise");
        h.succeed();
    }

    @GameTest(template="kitchen")
    public static void tofuFromSoybeans(GameTestHelper h)throws Exception{
        var player=cook(h);
        var kitchen=table(h);
        put(player,kitchen,"layer","jp04023",40,10,16);
        put(player,kitchen,"pour","water",60,20,16);
        useAtToken(h,player,kitchen,"mortar","p0");
        KitchenTimerGameTests.age(kitchen,1000);
        h.assertTrue(part(kitchen,"p0").product().equals("soaked"),"mortar soaks soybeans");
        put(player,kitchen,"pour","water",180,22,16);
        useAtToken(h,player,kitchen,"mortar","p0");
        h.assertTrue(input(kitchen,"p0","jp04052"),"mortar grinds soy milk");
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Brine.NIGARI.get()));
        useAtToken(h,player,kitchen,"strainer","p0");
        h.assertTrue(input(kitchen,"p0","tofu"),"strainer and offhand nigari set tofu");
        h.assertTrue(player.getOffhandItem().isEmpty(),"nigari is consumed");
        h.succeed();
    }

    @GameTest(template="kitchen")
    public static void hamAndSoyBrewing(GameTestHelper h)throws Exception{
        var player=cook(h);
        var kitchen=table(h);
        put(player,kitchen,"layer","pork",150,10,16);
        put(player,kitchen,"layer","salt",8,22,16);
        useAtToken(h,player,kitchen,"rubber_spatula","p0");
        KitchenTimerGameTests.age(kitchen,1000);
        h.assertTrue(input(kitchen,"p0","jp11176"),"spatula cures pork into loin ham");

        h.setBlock(POS,Blocks.AIR);
        h.setBlock(POS,Worktops.block("cutting_board"));
        kitchen=h.getBlockEntity(POS);
        put(player,kitchen,"layer","jp04024",100,8,16);
        put(player,kitchen,"layer","jp01012",30,13,16);
        put(player,kitchen,"layer","jp01116",20,18,16);
        put(player,kitchen,"layer","salt",20,23,16);
        useAtToken(h,player,kitchen,"whisk","p0");
        KitchenTimerGameTests.age(kitchen,1000);
        h.assertTrue(input(kitchen,"p0","soy"),"whisk starts soy brewing");
        h.assertTrue(kitchen.meal().snapshot().parts().stream().anyMatch(p->p.product().equals("lees")),"brewing leaves lees");
        h.succeed();
    }
}
