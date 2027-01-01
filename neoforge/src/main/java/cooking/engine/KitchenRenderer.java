package cooking.engine;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import cooking.engine.CurryModel.Block;
import cooking.engine.CurryModel.Meal;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import javax.imageio.ImageIO;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.common.NeoForge;

@EventBusSubscriber(modid = "cooking_engine", value = Dist.CLIENT)
public final class KitchenRenderer implements BlockEntityRenderer<KitchenEntity> {
    private record View(Meal meal, boolean board, int lod, Mesh mesh) {}
    private static final Map<KitchenEntity, View> meshes = new IdentityHashMap<>();
    private static final Map<String, Mesh> shared = new HashMap<>();
    private static final Map<String, Page> textures = new HashMap<>();
    private static final class Carried {
        Mesh mesh;
        Bite portion;
        int unseen;
        void release(){if(mesh!=null)mesh.release();}
    }
    private static final Map<CustomData, Carried> carried = new IdentityHashMap<>();
    // RenderType memoizes texture keys forever. Reuse slots, never include a revision or position in a key.
    private static final BitSet slots = new BitSet();
    private static final ResourceLocation BASE = ResourceLocation.fromNamespaceAndPath("cooking_engine", "dynamic/serving");
    private static boolean uploaded;
    private static volatile BufferedImage source;
    private static final Map<KitchenEntity, Update> updates = new IdentityHashMap<>();
    private static final Map<KitchenEntity, Object> baking = new IdentityHashMap<>();
    private record Update(long revision, byte[] data) {}

    // Keep the last complete view on screen and coalesce bursts to the newest packet.
    static void receive(KitchenEntity entity, long revision, byte[] data) {
        var update = new Update(revision, data);
        var old = updates.get(entity);
        if (old != null && old.revision == revision) return;
        updates.put(entity, update);
        if (old == null) replay(entity, update);
    }

    private record Frame(Meal meal,Draft draft) {}
    // The back buffer belongs to one entity only. Baked geometry can be shared across
    // equal logs, but replaying into another pan's visible simulation would race the HUD.
    private static final Map<KitchenEntity,Meal> retired=new IdentityHashMap<>();
    private record HeatKey(java.nio.ByteBuffer log,boolean board,int lod) {}
    private static final com.google.common.cache.Cache<HeatKey,Draft> heatDrafts=
            com.google.common.cache.CacheBuilder.newBuilder().maximumSize(8)
                    .expireAfterWrite(2,java.util.concurrent.TimeUnit.SECONDS).build();

    private static void replay(KitchenEntity entity, Update update) {
        // For visible dishes bake on the replay worker, then switch hit boxes, HUD and
        // mesh together. Unseen dishes still defer mesh construction until first draw.
        var visible=meshes.get(entity);
        boolean hidePlate=Worktops.hidePlate(entity.getBlockState())&&!entity.ovenDish;
        var key=entity.heating&&visible!=null&&hidePlate&&update.data.length<=65536
                ?new HeatKey(java.nio.ByteBuffer.wrap(update.data),visible.board,visible.lod):null;
        var spare=retired.remove(entity);
        CompletableFuture.supplyAsync(() -> {
            try {
                var meal=Meal.resume(update.data,spare);
                if(visible==null||hidePlate&&meal.snapshot().activeMg()==0&&!meal.holding())return new Frame(meal,null);
                var draft=key==null?bake(meal,visible.board,visible.lod,visible.mesh):
                        heatDrafts.get(key,()->bake(meal,visible.board,visible.lod,visible.mesh));
                return new Frame(meal,draft);
            }catch(Exception e){throw new CompletionException(e);}
        },spare==null?KitchenEntity.REPLAYS:net.minecraft.Util.backgroundExecutor()).whenCompleteAsync((frame,error)->{
            var latest=updates.get(entity);
            if(entity.isRemoved()||entity.getLevel()!=Minecraft.getInstance().level||latest==null){
                updates.remove(entity);
                return;
            }
            if(error!=null)com.mojang.logging.LogUtils.getLogger().error("Cannot replay kitchen at {}",entity.getBlockPos(),error);
            else{
                if(frame.draft!=null&&visible==meshes.get(entity)){
                    meshes.put(entity,new View(frame.meal,visible.board,visible.lod,frame.draft.upload()));
                    visible.mesh.release();
                    if(entity.heating&&!baking.containsKey(entity)&&visible.meal==entity.meal())retired.put(entity,visible.meal);
                }
                entity.publish(frame.meal,update.revision);
            }
            // Don't starve the screen under continuous updates. Only the newest
            // queued snapshot is replayed after this completed frame.
            if(latest!=update)replay(entity,latest);
            else updates.remove(entity);
        },Minecraft.getInstance());
    }

    @SubscribeEvent
    public static void models(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional event){
        ApplianceRenderer.register(event);
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(CookingMod.ENTITY.get(), context -> new KitchenRenderer());
        NeoForge.EVENT_BUS.addListener(KitchenRenderer::cleanup);
    }

    @SubscribeEvent
    public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> {
            meshes.values().forEach(view -> view.mesh.release());
            meshes.clear();
            // Keep in-flight tickets until their worker has stopped reading the front buffer.
            heatDrafts.invalidateAll();
            retired.clear();
            carried.values().forEach(Carried::release);
            carried.clear();
            releaseAtlas();
            source = null;
        });
    }

    private static void cleanup(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if(level==null)heatDrafts.invalidateAll();
        retired.keySet().removeIf(entity->!entity.heating||entity.isRemoved()||entity.getLevel()!=level);
        meshes.entrySet().removeIf(entry -> {
            var entity = entry.getKey();
            if (level != null && entity.getLevel() == level && !entity.isRemoved() && entity.meal() != null
                    && level.hasChunkAt(entity.getBlockPos()) && level.getBlockEntity(entity.getBlockPos()) == entity.root()) return false;
            entry.getValue().mesh.release();
            return true;
        });
        // Several client ticks can run between frames. Don't discard a visible
        // plate or cancel its pending bake just because one tick saw no draw.
        carried.values().removeIf(item->{
            if(level!=null&&++item.unseen<20)return false;
            item.release();
            return true;
        });
        if (meshes.isEmpty() && carried.isEmpty()) releaseAtlas();
    }

    @SubscribeEvent
    public static void panItems(RegisterClientExtensionsEvent event) {
        var extension = new IClientItemExtensions() {
            private ServingRenderer renderer;
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new ServingRenderer(Minecraft.getInstance());
                return renderer;
            }
        };
        event.registerItem(extension,CookingMod.DISH.get(),CookingMod.HAND_FOOD.get());
        for (var block : Worktops.all())
            if (Worktops.portable(Worktops.id(block.defaultBlockState()))) event.registerItem(extension, block.asItem());
    }

    private static final class ServingRenderer extends BlockEntityWithoutLevelRenderer {
        ServingRenderer(Minecraft mc) { super(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels()); }

        @Override public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poses,
                                            MultiBufferSource buffers, int light, int overlay) {
            boolean pan=stack.getItem() instanceof BlockItem&&!stack.is(CookingMod.DISH.get());
            CustomData data;
            double offset;
            if(pan){
                var state=((BlockItem)stack.getItem()).getBlock().defaultBlockState();
                Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state,poses,buffers,light,overlay);
                data=stack.get(DataComponents.BLOCK_ENTITY_DATA);
                if(data==null||!data.contains("CookingTable"))return;
                offset=Worktops.offset(state);
            }else{
                data=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY);
                offset=-.68;
            }
            // A new component replaces the previous immutable snapshot after every serving.
            var item=carried.get(data);
            if(item==null){
                var entry=new Carried();
                carried.put(data,entry);
                prepare(null,data,stack.is(Worktops.block("cutting_board").asItem()),0).whenCompleteAsync((draft,error)->{
                    if(carried.get(data)!=entry)return;
                    if(error!=null)com.mojang.logging.LogUtils.getLogger().warn("Cannot display carried meal",error);
                    else if(draft!=null)entry.mesh=draft.upload();
                },Minecraft.getInstance());
                return;
            }
            item.unseen=0;
            var mesh=item.mesh;
            if (mesh == null) return;
            poses.pushPose();
            boolean plate=stack.is(CookingMod.DISH.get());
            if(plate&&context.firstPerson()){
                var player=Minecraft.getInstance().player;
                if(player!=null&&player.getUseItem()==stack&&!player.isShiftKeyDown()){
                    float degrees=Math.clamp(player.getXRot(),-48f,48f)*.65f;
                    poses.rotateAround(com.mojang.math.Axis.XP.rotationDegrees(-degrees),.5f,.32f,.5f);
                }
            }
            if(!pan&&!plate){
                var box=mesh.food;
                float scale=26f/Math.max(16,Math.max(box[5]-box[4],Math.max(box[2]-box[0],box[3]-box[1])));
                poses.translate(.5,.5,.5);
                poses.scale(scale,scale,scale);
                poses.translate(-(box[0]+box[2])/64.,-1-(box[4]+box[5])/64.,-(box[1]+box[3])/64.);
            }else poses.translate(0,offset,0);
            for (var batch : mesh.batches) if (plate||!batch.plate) {
                var out = buffers.getBuffer(batch.type);
                drawRuns(batch.quads,batch.ends,63,out,poses.last(),light,overlay,null,Double.NaN,Double.NaN,Double.NaN);
            }
            poses.popPose();
        }
    }
    private static void releaseAtlas() {
        if (uploaded) {
            Minecraft.getInstance().getTextureManager().release(BASE);
            uploaded = false;
        }
    }

    @Override
    public AABB getRenderBoundingBox(KitchenEntity entity) {
        double margin=entity.getBlockState().getBlock() instanceof CabinetBlock?1:.5;
        var bounds=new AABB(entity.getBlockPos()).inflate(margin,0,margin).expandTowards(0,2,0);
        return entity.getBlockState().is(Worktops.block("steamer"))?bounds.expandTowards(0,-.6,0):bounds;
    }

    @Override
    public void render(KitchenEntity entity, float partialTick, PoseStack poses, MultiBufferSource buffers,
                       int light, int overlay) {
        var state=entity.getBlockState();
        float drawer=ApplianceRenderer.render(entity,partialTick,poses,buffers,light,overlay);
        if(state.is(Worktops.block("sink"))){
            int water=entity.hygiene.water();
            if(water==0)return;
            var mc=Minecraft.getInstance();
            var atlas=net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS;
            var sprite=mc.getTextureAtlas(atlas).apply(ResourceLocation.withDefaultNamespace("block/water_still"));
            var out=buffers.getBuffer(RenderType.entityTranslucentCull(atlas));
            var pose=poses.last();
            float y=(9.1f+2.7f*water/Hygiene.CAPACITY)/16;
            int tint=net.minecraft.client.renderer.BiomeColors.getAverageWaterColor(entity.getLevel(),entity.getBlockPos());
            for(int corner:CORNERS[0]){
                float x=(corner&1)==0?1/16f:15/16f,z=(corner&4)==0?1/16f:15/16f;
                out.addVertex(pose,x,y,z).setColor(0xb0000000|tint).setUv(sprite.getU(x),sprite.getV(z))
                        .setOverlay(overlay).setLight(light).setNormal(pose,0,1,0);
            }
            return;
        }
        if(state.getBlock() instanceof CabinetBlock){
            if(!CabinetBlock.open(state)&&drawer<=0)return;
            var facing=state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
            light=LevelRenderer.getLightColor(entity.getLevel(),entity.getBlockPos().relative(facing));
            poses.pushPose();
            poses.rotateAround(com.mojang.math.Axis.YP.rotationDegrees(180-facing.toYRot()),.5f,0,.5f);
            boolean cupboard=state.is(Worktops.block("cupboard"));
            if(cupboard||state.is(Worktops.block("fridge"))){
                for(int i=0;i<9;i++){
                    if(i<6&&!CabinetBlock.open(state))continue;
                    var stack=cupboard?entity.cupboard.item(i):entity.hygiene.stored(i);
                    if(stack.isEmpty())continue;
                    poses.pushPose();
                    double shelf=switch(i/3){case 0->11;case 1->7;default->2;};
                    double height=stack.is(CookingMod.DISH.get())?.75:1.85;
                    poses.translate((12.4-4.4*(i%3))/16.,(shelf+height+(cupboard&&i>=6?.5:0))/16.,
                        (i>=6?5.8-6*drawer:4.8)/16.);
                    poses.scale(.23f,.23f,.23f);
                    Minecraft.getInstance().getItemRenderer().renderStatic(stack,ItemDisplayContext.NONE,light,overlay,
                            poses,buffers,entity.getLevel(),i);
                    poses.popPose();
                }
            }else if(entity.meal()!=null&&(entity.ovenDish||entity.meal().snapshot().activeMg()>0)){
                poses.translate(.5,5./16,.55);
                poses.scale(.69f,.42f,.69f);
                poses.translate(-.5,entity.ovenDish?-1:-1-3./32,-.5);
                renderDish(entity,partialTick,poses,buffers,light,overlay);
            }
            poses.popPose();
            return;
        }
        if (entity.getLevel() != null) light = LevelRenderer.getLightColor(entity.getLevel(), entity.getBlockPos().above());
        renderDish(entity,partialTick,poses,buffers,light,overlay);
        for(var dish:entity.others)renderDish(dish,partialTick,poses,buffers,light,overlay);
        var placement=KitchenClient.placement;
        if(placement!=null&&placement.dish().root()==entity){
            var dish=placement.dish();
            poses.pushPose();
            poses.translate(dish.shiftX(),1+Worktops.offset(state),dish.shiftZ());
            poses.scale(1/32f,1/32f,1/32f);
            var lines=buffers.getBuffer(RenderType.lines());
            boolean ok=placement.valid();
            for(var b:placement.boxes())
                LevelRenderer.renderLineBox(poses,lines,b.x(),b.y()+.04,b.z(),b.x()+b.w(),b.y()+b.h()+.04,b.z()+b.d(),
                    ok?.4f:1f,ok?1f:.32f,ok?.81f:.20f,.78f);
            poses.popPose();
        }
    }

    private static void renderDish(KitchenEntity entity,float partialTick,PoseStack poses,MultiBufferSource buffers,
                                   int light,int overlay){
        Meal meal = entity.meal();
        var state = entity.getBlockState();
        if (entity.bare || meal == null || !Worktops.hasFood(state)) return;
        boolean hidePlate = Worktops.hidePlate(state)&&!entity.ovenDish;
        if(hidePlate&&meal.snapshot().activeMg()==0&&!meal.holding()){
            var old=meshes.remove(entity);
            if(old!=null)old.mesh.release();
            MotionClient.visible(entity);
            return;
        }
        View view = meshes.get(entity);
        boolean board = state.is(Worktops.block("cutting_board"));
        var origin=entity.getBlockPos();
        double distance=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(origin.getX()+.5,origin.getY()+.5,origin.getZ()+.5);
        int lod=MotionClient.targets(entity)?0:Display523.detail(distance,view==null?0:view.lod);
        if ((view == null || view.meal != meal || view.board != board || view.lod!=lod) && !baking.containsKey(entity)) {
            Object ticket = new Object();
            baking.put(entity, ticket);
            prepare(meal, null, board,lod).whenCompleteAsync((draft,error) -> {
                if (!baking.remove(entity,ticket)) return;
                var level = Minecraft.getInstance().level;
                if (level == null || entity.isRemoved() || entity.meal()!=meal || entity.getLevel()!=level
                        || !level.hasChunkAt(entity.getBlockPos()) || level.getBlockEntity(entity.getBlockPos())!=entity.root()
                        || board != Worktops.id(entity.getBlockState()).equals("cutting_board")) return;
                if (error != null) {
                    com.mojang.logging.LogUtils.getLogger().error("Cannot draw kitchen at {}",entity.getBlockPos(),error);
                    return;
                }
                var old=meshes.put(entity,new View(meal,board,lod,draft.upload()));
                if (old!=null) old.mesh.release();
            }, Minecraft.getInstance());
        }
        if (view == null) return;
        Mesh mesh = view.mesh;
        poses.pushPose();
        poses.translate(entity.shiftX(), Worktops.offset(state), entity.shiftZ());
        var plate = poses.last();
        poses.pushPose();
        if(view.meal==meal)MotionClient.visible(entity);
        boolean animated=MotionClient.targets(entity);
        var falling=animated&&view.meal==meal?MotionClient.falling(entity,poses,partialTick,mesh.bounds):null;
        var stroke=animated&&view.meal==meal?meal.stroke():null;
        float progress=stroke==null?1:MotionClient.bladeProgress(entity,partialTick);
        String target=animated&&progress>=1?MotionClient.food(entity,poses,partialTick,mesh.bounds):"";
        // Only stationary, axis-aligned dishes share the world-space camera axes.
        boolean aligned=!animated&&!(state.getBlock() instanceof CabinetBlock);
        boolean pointed=aligned&&KitchenClient.pointed(entity,view.meal);
        int faces=63,foodFaces=63;
        double x=0,y=0,z=0;
        if(aligned){
            var camera=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            var pos=entity.getBlockPos();
            x=(camera.x-pos.getX()-entity.shiftX())*32;
            y=(camera.y-pos.getY()-1-Worktops.offset(state))*32;
            z=(camera.z-pos.getZ()-entity.shiftZ())*32;
            faces=visibleSides(x,y,z,GRID);
            foodFaces=visibleSides(x,y,z,mesh.food);
        }
        for (Batch batch : mesh.batches) {
            if (batch.plate && hidePlate) continue;
            var pose = batch.plate ? plate : poses.last();
            VertexConsumer out = buffers.getBuffer(batch.type);
            if(falling!=null&&!batch.plate){
                for(Quad quad:batch.quads){
                    var moving=falling.getOrDefault(quad.token,plate);
                    if(moving!=null)quad.draw(out,moving,light,overlay);
                }
            }else if(progress<1&&!batch.plate){
                var v=new org.joml.Vector3f();
                for(Quad quad:batch.quads){
                    boolean child=stroke.child().equals(quad.token);
                    if(child||stroke.parent().equals(quad.token))
                        quad.cut(out,pose,light,overlay,v,stroke,progress,child,mesh.bounds.get(quad.token)[4]);
                    else quad.draw(out,plate,light,overlay);
                }
            }else if(aligned){
                drawRuns(batch.quads,batch.ends,batch.foodOnly?foodFaces:faces,out,pose,light,overlay,
                        pointed?KitchenClient.focused:null,x/32,1+y/32,z/32);
            } else for (Quad quad : batch.quads)
                quad.draw(out, target.isEmpty()||target.equals(quad.token)?pose:plate, light, overlay);
        }
        int cell=pointed?KitchenClient.bladeCell(view.meal):-1;
        if(aligned&&cell>=0){
            var bounds=mesh.bounds.get(KitchenClient.bladeTarget);
            if(bounds!=null)bladeGuide(buffers,plate,cell,bounds);
        }else if(pointed&&(cell=KitchenClient.filmCell(view.meal))>=0){
            double left=(cell&31)/32.,front=(cell>>5&31)/32.,surface=1+((cell>>10)+.14)/32;
            LevelRenderer.renderLineBox(poses,buffers.getBuffer(RenderType.lines()),left,surface,front,
                    left+1/32.,surface+.001,front+1/32.,.28f,.74f,.94f,.85f);
        }
        poses.popPose();
        poses.popPose();
    }

    private static void bladeGuide(MultiBufferSource buffers,PoseStack.Pose pose,int cell,int[] box){
        double angle=Math.toRadians(KitchenClient.bladeDegrees);
        float dx=(float)Math.cos(angle),dz=(float)Math.sin(angle);
        float x=cell%32+.5f,z=cell/32+.5f,y=1+(box[5]+.08f)/32;
        float start=Math.min(run(x,-dx,box[0],box[2]),run(z,-dz,box[1],box[3]));
        float end=Math.min(run(x,dx,box[0],box[2]),run(z,dz,box[1],box[3]));
        var line=buffers.getBuffer(RenderType.lines());
        line.addVertex(pose,(x-dx*start)/32,y,(z-dz*start)/32).setColor(0xfffcf1a2).setNormal(pose,dx,0,dz);
        line.addVertex(pose,(x+dx*end)/32,y,(z+dz*end)/32).setColor(0xfffcf1a2).setNormal(pose,dx,0,dz);
    }
    private static float run(float x,float d,int lo,int hi){
        return Math.abs(d)<1e-6f?Float.POSITIVE_INFINITY:((d>0?hi:lo)-x)/d;
    }

    // Inside a slab either side can be visible. Outside, every face pointing
    // away from the eye would be discarded by the GPU's back-face culling.
    private static final int[] GRID={0,0,32,32,0,32};
    private static int visibleSides(double x,double y,double z,int[] box){
        return (y>=box[4]?1:0)|(y<=box[5]?2:0)|(z<=box[3]?4:0)|(z>=box[1]?8:0)|(x>=box[0]?16:0)|(x<=box[2]?32:0);
    }

    private static void drawRuns(Quad[] quads,int[] ends,int faces,VertexConsumer out,PoseStack.Pose pose,int light,int overlay,
                                 String focus,double x,double y,double z){
        var v=new org.joml.Vector3f();
        int start=0;
        for(int side=0;side<NORMAL.length;side++){
            var face=NORMAL[side];
            int end=ends[face.ordinal()];
            if(start<end&&(faces&(1<<side))!=0){
                pose.transformNormal(face.getStepX(),face.getStepY(),face.getStepZ(),v);
                float nx=v.x,ny=v.y,nz=v.z;
                // Inside the slab, test the actual plane before transforming four vertices.
                // Held items have no world-aligned eye (NaN), so both orientations survive.
                int axis=side<2?1:side<4?2:0;
                double eye=axis==0?x:axis==1?y:z;
                boolean positive=face.getAxisDirection()==Direction.AxisDirection.POSITIVE;
                boolean inside=(faces&(1<<(side^1)))!=0&&!Double.isNaN(eye);
                for(int i=start;i<end;i++){
                    Quad q=quads[i];
                    if(inside&&(positive?eye<q.vertices[axis]:eye>q.vertices[axis]))continue;
                    boolean aimed=focus!=null&&focus.equals(q.token);
                    q.emit(out,pose,aimed?Math.max(light&65535,160)|(light&0xffff0000):light,
                            overlay,v,nx,ny,nz,aimed?0xfff2d4:0xffffff);
                }
            }
            start=end;
        }
    }

    private record Batch(boolean plate, boolean foodOnly, RenderType type, Quad[] quads, int[] ends) {}
    private static final class Mesh {
        final String key;
        final Page[] pages;
        final Batch[] batches;
        final Map<Integer,Geometry> geometry;
        final Map<String,int[]> bounds;
        final int[] food={32,32,0,0,32,0};
        int users = 1;
        Mesh(String key, Page[] pages, Batch[] batches, Map<String,int[]> bounds,Map<Integer,Geometry> geometry) {
            this.key=key; this.pages=pages; this.batches=batches; this.bounds=bounds; this.geometry=geometry;
            for(var b:bounds.values()){
                food[0]=Math.min(food[0],b[0]);food[1]=Math.min(food[1],b[1]);food[4]=Math.min(food[4],b[4]);
                food[2]=Math.max(food[2],b[2]);food[3]=Math.max(food[3],b[3]);food[5]=Math.max(food[5],b[5]);
            }
        }
        void release() {
            if (--users!=0) return;
            shared.remove(key);
            for (Page page : pages) page.release();
        }
    }

    private static final class Page {
        final String key;
        final int slot = slots.nextClearBit(0);
        final ResourceLocation id = ResourceLocation.fromNamespaceAndPath(CookingMod.ID,"dynamic/meal_"+slot);
        int users;
        Page(String key, BufferedImage image) {
            this.key=key;
            registerPage(id,image);
            slots.set(slot);
        }
        void release() {
            if (--users!=0) return;
            textures.remove(key);
            Minecraft.getInstance().getTextureManager().release(id);
            slots.clear(slot);
        }
    }

    private static synchronized BufferedImage atlas() throws IOException {
        var image=source;
        if(image==null) source=image=ImageIO.read(new ByteArrayInputStream(CurryModel.atlas()));
        return image;
    }

    private static void registerPage(ResourceLocation id, BufferedImage page) {
        var image = new NativeImage(page.getWidth(),page.getHeight(),false);
        int[] pixels=page.getType()==BufferedImage.TYPE_INT_ARGB
                ? ((DataBufferInt)page.getRaster().getDataBuffer()).getData()
                : page.getRGB(0,0,page.getWidth(),page.getHeight(),null,0,page.getWidth());
        for(int i=0;i<pixels.length;i++){
            int c=pixels[i];
            image.setPixelRGBA(i%page.getWidth(),i/page.getWidth(),(c&0xff00ff00)|((c>>16)&255)|((c&255)<<16));
        }
        Minecraft.getInstance().getTextureManager().register(id,new DynamicTexture(image));
    }

    private record Geometry(List<Block> blocks,int[] visible,Layer fixed) {}
    private record Layer(boolean plate, boolean foodOnly, int page, boolean opaque, Quad[] quads, int[] ends) {}
    private record Draft(String key, BufferedImage base, List<BufferedImage> images, String[] keys,
                         List<Layer> layers, Map<String,int[]> bounds, Map<Integer,Geometry> geometry) {
        Mesh upload() {
            var existing = shared.get(key);
            if (existing!=null) { existing.users++; return existing; }
            if(!uploaded){ registerPage(BASE,base); uploaded=true; }
            var pages=new Page[images.size()];
            for(int i=0;i<images.size();i++){
                var image=images.get(i);
                pages[i]=textures.computeIfAbsent(keys[i], k -> new Page(k,image));
                pages[i].users++;
            }
            var batches=new Batch[layers.size()];
            for(int i=0;i<batches.length;i++){
                var layer=layers.get(i);
                var id=layer.page==0?BASE:pages[layer.page-1].id;
                batches[i]=new Batch(layer.plate,layer.foodOnly,layer.opaque?RenderType.entityCutout(id):RenderType.entityTranslucentCull(id),layer.quads,layer.ends);
            }
            var mesh=new Mesh(key,pages,batches,bounds,geometry);
            shared.put(key,mesh);
            return mesh;
        }
    }

    private static CompletableFuture<Draft> prepare(Meal meal, CustomData pan, boolean board,int lod){
        return CompletableFuture.supplyAsync(()->{
            try{
                if(pan==null)return bake(meal,board,lod,null);
                if(!pan.contains("CookingTable"))return bake(PortableMeal.read(pan),false,0,null);
                var table=SharedTable.load(pan.copyTag().getByteArray("CookingTable"));
                return table.snapshot().activeMg()>0?bake(table.meal(),board,0,null):null;
            }catch(Exception e){throw new CompletionException(e);}
        },net.minecraft.Util.backgroundExecutor());
    }

    private static Draft bake(Meal meal, boolean board,int lod,Mesh previous) throws IOException {
        var blocks = meal.blocks();
        if(lod!=0)blocks=Display523.lod(blocks,lod);
        var palette = meal.palette(blocks);
        var cuts = meal.cutSides();
        var bounds = new HashMap<String, int[]>();
        // Cull within each optical layer, not across glass, broth or translucent skin.
        var layers = new TreeMap<Integer, List<Block>>();
        for (Block b : blocks) {
            int layer = b.tile() == Tools539.GLASS && Tools539.material(b) ? 4 : palette.liquidLayer(b);
            if (layer == 0 && palette.transmission.containsKey(b.token())) layer = 1;
            // Food can leave the plate, so the contact faces must survive culling.
            boolean plate = b.token() == null && switch (b.name()) {
                case "foot", "porcelain", "cobalt", "lip", "base", "wall", "rim", "handle" -> true;
                default -> false;
            };
            if(plate&&board)continue;
            layers.computeIfAbsent(layer * 2 + (plate ? 0 : 1), k -> new ArrayList<>()).add(b);
            if (b.token()!=null) FoodHit.extend(bounds.computeIfAbsent(b.token(), k -> new int[]{32,32,0,0,32,0}), b);
        }
        var base=atlas();
        var images=palette.images(base);
        var batches = new ArrayList<Layer>();
        var geometry=new HashMap<Integer,Geometry>();
        layers.forEach((key, group) -> {
            int layer = key / 2;
            // Geometry and exposed faces are independent per optical layer. Only plain
            // base-atlas ware can reuse UVs too; cooked food can change color in place.
            Geometry old=previous==null?null:previous.geometry.get(key);
            if(old!=null&&!old.blocks.equals(group))old=null;
            if(old!=null&&old.fixed!=null){
                geometry.put(key,old);
                batches.add(old.fixed);
                return;
            }
            int[] visible = old!=null?old.visible:key%2==0 ? Display523.visibleFaces(group) : Display523.movableFaces(group);
            var byPage = new TreeMap<Integer, List<Quad>>();
            for (int i = 0; i < group.size(); i++) {
                if (visible[i] == 0) continue;
                Block b = group.get(i);
                int[] faces = palette.indices(b), inside = palette.interior(b);
                int cut = inside == null || b.token() == null ? 0 : cuts.getOrDefault(b.token(), 0);
                if (cut != 0 && cut != 60) {
                    int[] box = bounds.get(b.token());
                    if (b.x() != box[0]) cut &= ~32;
                    if (b.z() != box[1]) cut &= ~4;
                    if (b.x() + b.w() != box[2]) cut &= ~16;
                    if (b.z() + b.d() != box[3]) cut &= ~8;
                }
                int alpha = layer == 1 ? (int) Math.round(255 * (1 - palette.transmission.get(b.token()))) : 255;
                for (int side = 0; side < 6; side++) {
                    if ((visible[i] & (1 << side)) == 0) continue;
                    int tile = (cut & (1 << side)) != 0 ? inside[side] : faces == null ? b.tile() : faces[side];
                    int opacity=inside!=null&&tile==inside[side]?255:alpha;
                    byPage.computeIfAbsent(tile / 64, k -> new ArrayList<>()).add(quad(b, side, tile, opacity,
                            board && b.token()!=null && cuts.containsKey(b.token()) ? bounds.get(b.token()) : null));
                }
            }
            byPage.forEach((page, quads) -> {
                var sorted = new Quad[quads.size()];
                var ends = new int[6];
                // Untagged utensils may extend beyond the ingredient bounds.
                boolean foodOnly=true;
                for(var q:quads){
                    ends[q.normal.ordinal()]++;
                    if(q.token==null)foodOnly=false;
                }
                int n=0;
                for(Direction face:NORMAL){
                    int count=ends[face.ordinal()];
                    ends[face.ordinal()]=n;
                    n+=count;
                }
                for(var q:quads)sorted[ends[q.normal.ordinal()]++]=q;
                var batch=new Layer(key % 2 == 0,foodOnly,page,layer == 0,sorted,ends);
                batches.add(batch);
                boolean fixed=batch.plate&&byPage.size()==1&&page==0;
                geometry.put(key,new Geometry(group,visible,fixed?batch:null));
            });
        });
        // Fingerprint actual render inputs on the worker, not simulation history
        // or entity identity. Acquire new pages before dropping the previous view.
        var keys=new String[images.size()];
        var hash=com.google.common.hash.Hashing.sha256();
        var mesh=hash.newHasher().putInt(images.size());
        // Bulk-feed little-endian pixels without one digest update per texel.
        var bytes=java.nio.ByteBuffer.allocate(4096).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        var words=bytes.asIntBuffer();
        for(int i=0;i<images.size();i++){
            var page=hash.newHasher();
            int[] pixels=((DataBufferInt)images.get(i).getRaster().getDataBuffer()).getData();
            for(int p=0;p<pixels.length;p+=words.capacity()){
                int n=Math.min(words.capacity(),pixels.length-p);
                words.put(0,pixels,p,n);
                page.putBytes(bytes.array(),0,4*n);
            }
            var digest=page.hash();
            keys[i]=digest.toString();
            mesh.putBytes(digest.asBytes());
        }
        for(var entry:new TreeMap<>(bounds).entrySet()){
            mesh.putInt(entry.getKey().length()).putUnencodedChars(entry.getKey());
            for(int p:entry.getValue()) mesh.putInt(p);
        }
        mesh.putInt(-1);
        var vertices=bytes.asFloatBuffer();
        for(var batch:batches){
            mesh.putBoolean(batch.plate).putInt(batch.page).putBoolean(batch.opaque).putInt(batch.quads.length);
            for(var q:batch.quads){
                mesh.putInt(q.normal.ordinal()).putInt(q.alpha);
                if(q.token==null) mesh.putInt(-1);
                else mesh.putInt(q.token.length()).putUnencodedChars(q.token);
                vertices.put(0,q.vertices);
                mesh.putBytes(bytes.array(),0,Float.BYTES*q.vertices.length);
            }
        }
        return new Draft(mesh.hash().toString(),base,images,keys,batches,bounds,geometry);
    }

    // Use the saved donor's real cut and cooked tiles. Never replay a meal on the render thread.
    static Bite portion(ItemStack stack){
        boolean glove=HandWork.loaded(stack);
        if(!glove&&!Carry.loaded(stack))return null;
        var data=stack.get(DataComponents.CUSTOM_DATA);
        var entry=carried.get(data);
        if(entry==null){
            var pending=new Carried();
            carried.put(data,pending);
            CompletableFuture.supplyAsync(()->glove?new Bite(HandWork.heldBlocks(data),HandWork.heldTurns(data)):
                    new Bite(Carry.heldBlocks(data)),net.minecraft.Util.backgroundExecutor())
                .whenCompleteAsync((bite,error)->{
                    if(carried.get(data)!=pending)return;
                    if(error!=null)com.mojang.logging.LogUtils.getLogger().warn("Cannot display carried portion",error);
                    else pending.portion=bite;
                },Minecraft.getInstance());
            return null;
        }
        entry.unseen=0;
        return entry.portion;
    }

    static final class Bite {
        private final List<Quad> faces=new ArrayList<>();
        private final int[] box={32,32,0,0,32,0};
        private final int turns;
        Bite(List<Block> blocks){this(blocks,0);}
        Bite(List<Block> blocks,int turns){
            this.turns=turns;
            int[] visible=Display523.visibleFaces(blocks);
            for(int i=0;i<blocks.size();i++){
                var b=blocks.get(i);
                FoodHit.extend(box,b);
                for(int side=0;side<6;side++)if((visible[i] & 1<<side)!=0)
                    faces.add(quad(b,side,b.tile(),255,null));
            }
        }
        void draw(PoseStack poses, MultiBufferSource buffers, int light){
            if(!uploaded){
                try{registerPage(BASE,atlas());uploaded=true;}
                catch(IOException e){throw new java.io.UncheckedIOException(e);}
            }
            if(turns!=0)poses.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-90*turns));
            float size=4.8f/Math.max(3,Math.max(box[5]-box[4],Math.max(box[2]-box[0],box[3]-box[1])));
            poses.scale(size,size,size);
            poses.translate(-(box[0]+box[2])/64.,-1-(box[4]+box[5])/64.,-(box[1]+box[3])/64.);
            var out=buffers.getBuffer(RenderType.entityCutout(BASE));
            for(var face:faces)face.draw(out,poses.last(),light,net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
        }
    }

    // Outward winding in Texture521 face order. Bits select the high X, Y and Z corner respectively.
    private static final Direction[] NORMAL = {Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
    private static final int[][] CORNERS = {{2, 6, 7, 3}, {0, 1, 5, 4}, {0, 2, 3, 1},
            {4, 5, 7, 6}, {1, 3, 7, 5}, {0, 4, 6, 2}};

    private static Quad quad(Block b, int side, int tile, int alpha, int[] piece) {
        boolean cap = side < 2, lateral = side >= 4;
        boolean film = FoodHit.film(b);
        float[] vertices = new float[20];
        int i = 0;
        for (int corner : CORNERS[side]) {
            int x = b.x() + ((corner & 1) == 0 ? 0 : b.w());
            int z = b.z() + ((corner & 4) == 0 ? 0 : b.d());
            boolean top = (corner & 2) != 0;
            int u = lateral ? z : x;
            int v = cap ? z : 32 - b.y() - (top ? b.h() : 0);
            vertices[i++] = (piece == null ? x : FoodHit.edge(x,piece[0],piece[2])) / 32f;
            vertices[i++] = 1 + (b.y() + (top ? film ? .09f : b.h() : 0)) / 32f;
            vertices[i++] = (piece == null ? z : FoodHit.edge(z,piece[1],piece[3])) / 32f;
            vertices[i++] = (tile % 8 * 32 + u) / 256f;
            vertices[i++] = (tile % 64 / 8 * 32 + v) / 256f;
        }
        return new Quad(NORMAL[side], alpha, vertices, b.token());
    }

    private record Quad(Direction normal, int alpha, float[] vertices, String token) {
        void cut(VertexConsumer out,PoseStack.Pose pose,int light,int overlay,org.joml.Vector3f v,
                 Section5128.Stroke blade,float t,boolean child,int base){
            pose.transformNormal(normal.getStepX(),normal.getStepY(),normal.getStepZ(),v);
            float nx=v.x,ny=v.y,nz=v.z;
            float dx=child?blade.dx():0,dz=child?blade.dz():0,closed=blade.closed(t)/32;
            for(int i=0;i<vertices.length;i+=5){
                float x=vertices[i],y=vertices[i+1],z=vertices[i+2];
                float press=blade.compression(x*32-dx,z*32-dz,t);
                v.set(x-dx*closed,y-(y-1-base/32f)*press,z-dz*closed).mulPosition(pose.pose());
                out.addVertex(v.x,v.y,v.z,(alpha<<24)|0xffffff,vertices[i+3],vertices[i+4],overlay,light,nx,ny,nz);
            }
        }
        void draw(VertexConsumer out, PoseStack.Pose pose, int light, int overlay) {
            var v=new org.joml.Vector3f();
            pose.transformNormal(normal.getStepX(),normal.getStepY(),normal.getStepZ(),v);
            emit(out,pose,light,overlay,v,v.x,v.y,v.z,0xffffff);
        }
        void emit(VertexConsumer out,PoseStack.Pose pose,int light,int overlay,org.joml.Vector3f v,float nx,float ny,float nz,int rgb){
            int color=(alpha<<24)|rgb;
            for(int i=0;i<vertices.length;i+=5){
                v.set(vertices[i],vertices[i+1],vertices[i+2]).mulPosition(pose.pose());
                out.addVertex(v.x,v.y,v.z,color,vertices[i+3],vertices[i+4],overlay,light,nx,ny,nz);
            }
        }
    }
}
