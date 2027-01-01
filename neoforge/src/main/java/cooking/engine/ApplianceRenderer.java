package cooking.engine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Block models supply both the inventory assembly and the separately moving pieces. */
final class ApplianceRenderer {
    private static final HashMap<String,ModelResourceLocation> moving=new HashMap<>(),drawers=new HashMap<>();
    private static final WeakHashMap<KitchenEntity,ApplianceRenderer> poses=new WeakHashMap<>();
    private static final ModelResourceLocation COLLAR=model("steamer_collar");
    private static final ModelResourceLocation LIGHT=model("burner_light");
    private static final ModelResourceLocation WHISK=model("mixer_whisk");
    private float door,drawer;
    private double last=-1;
    static void register(ModelEvent.RegisterAdditional event){
        event.register(COLLAR);
        event.register(LIGHT);
        event.register(WHISK);
        for(String id:"fridge oven cupboard rice_cooker mixer pasta_machine smokehouse".split(" ")){
            var part=model(id+"_moving");
            moving.put(id,part);
            event.register(part);
            if(id.equals("fridge")||id.equals("cupboard")){
                var tray=model(id+"_drawer");
                drawers.put(id,tray);
                event.register(tray);
            }
        }
    }
    private static ModelResourceLocation model(String name){
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(CookingMod.ID,"block/"+name));
    }
    private static void draw(ModelResourceLocation id,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        var mc=Minecraft.getInstance();
        var model=mc.getModelManager().getModel(id);
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),buffers.getBuffer(Sheets.solidBlockSheet()),
                null,model,1,1,1,light,overlay,net.neoforged.neoforge.client.model.data.ModelData.EMPTY,null);
    }
    static float render(KitchenEntity k,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        var state=k.getBlockState();
        String id=Worktops.id(state);
        if(id.equals("stove")){
            if(k.getLevel().getBlockEntity(k.getBlockPos().above()) instanceof KitchenEntity pan
                    &&pan.heating&&Worktops.burner(Worktops.id(pan.getBlockState()))){
                pose.pushPose();
                pose.rotateAround(Axis.YP.rotationDegrees(180-state.getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot()),.5f,0,.5f);
                pose.translate(0,4/16f,0);
                for(int i=0;i<pan.heatPower;i++){
                    draw(LIGHT,pose,buffers,net.minecraft.client.renderer.LightTexture.FULL_BRIGHT,overlay);
                    pose.translate(0,2/16f,0);
                }
                pose.popPose();
            }
            return 0;
        }
        if(id.equals("steamer")){
            String base=Worktops.id(k.getLevel().getBlockState(k.getBlockPos().below()));
            int gap=switch(base){
                case "steamer" -> 6;
                case "saucepan","small_pot" -> 9;
                case "clay_pot" -> 8;
                case "stockpot" -> 5;
                case "large_pot" -> 4;
                default -> 0;
            };
            if(gap>0){
                pose.pushPose();
                pose.translate(.5,-gap/16f,.5);
                float width=base.equals("small_pot")?.75f:1;
                pose.scale(width,gap/6f,width);
                pose.translate(-.5,0,-.5);
                draw(COLLAR,pose,buffers,light,overlay);
                pose.popPose();
            }
            return 0;
        }
        var part=moving.get(id);
        if(part==null)return 0;
        var anim=poses.computeIfAbsent(k,ignored->new ApplianceRenderer());
        double now=k.getLevel().getGameTime()+partial;
        float step=anim.last<0?1:Mth.clamp((float)(now-anim.last)/6f,0,1);
        anim.last=now;
        boolean open=id.equals("rice_cooker")?!k.heating:CabinetBlock.open(state);
        anim.door=Mth.approach(anim.door,open?1:0,step);
        anim.drawer=Mth.approach(anim.drawer,k.cupboard.drawer()?1:0,step);
        var facing=state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        pose.pushPose();
        pose.rotateAround(Axis.YP.rotationDegrees(180-facing.toYRot()),.5f,0,.5f);
        var tray=drawers.get(id);
        if(tray!=null){
            pose.pushPose();
            pose.translate(0,0,-anim.drawer*6/16f);
            draw(tray,pose,buffers,light,overlay);
            pose.popPose();
        }
        switch(id){
            case "fridge","cupboard" -> pose.rotateAround(Axis.YP.rotationDegrees(-90*anim.door),15/16f,0,2/16f);
            case "oven" -> pose.rotateAround(Axis.XP.rotationDegrees(-90*anim.door),0,2/16f,2/16f);
            case "rice_cooker" -> pose.rotateAround(Axis.XP.rotationDegrees(87*anim.door),0,10/16f,15/16f);
            case "mixer" -> {
                float t=MotionClient.machineProgress(k,partial);
                float raise=1-Math.min(1,Math.min(t,1-t)*4);
                pose.rotateAround(Axis.XP.rotationDegrees(46*raise),0,13/16f,15/16f);
                pose.pushPose();
                float turns=Mth.clamp(2*t-.5f,0,1)*3;
                pose.rotateAround(Axis.YP.rotationDegrees(360*turns),.5f,0,7.5f/16);
                draw(WHISK,pose,buffers,light,overlay);
                pose.popPose();
            }
            case "pasta_machine" -> pose.rotateAround(Axis.ZP.rotationDegrees(360*MotionClient.machineProgress(k,partial)),12/16f,5/16f,0);
            case "smokehouse" -> pose.translate(k.smoker.vent()*2/16f,0,0);
        }
        draw(part,pose,buffers,light,overlay);
        pose.popPose();
        return anim.drawer;
    }
}
