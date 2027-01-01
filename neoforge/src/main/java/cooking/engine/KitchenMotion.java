package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

record KitchenMotion(int actor, BlockPos pos, String verb, String food, int cell, Contact contact) implements CustomPacketPayload {
    static final int STYLE_NONE=0,STYLE_BITE=1,STYLE_SLURP=2,STYLE_DRINK=3,STYLE_PICK=4;
    static final String PAN_SHAKE="shake",PAN_TILT="tiltpan",PAN_FLICK="flick";
    // Handheld pan strokes carry a six-bit intensity in bits 26-31. Bit 31 is
    // payload, not a sign bit: always shift the cell unsigned when decoding.
    static int withGesture(int cell,double intensity){
        int q=Math.round((float)Math.clamp(intensity,0,1)*63);
        return cell&0x03ffffff|q<<26;
    }
    static double gesture(int cell){return ((cell>>>26)&63)/63.;}
    static boolean panGesture(String verb){return verb.equals(PAN_SHAKE)||verb.equals(PAN_TILT)||verb.equals(PAN_FLICK);}
    record Contact(String target, java.util.List<CurryModel.Block> bite, int style, float shiftX, float shiftZ,long revision) {}
    int style(){return contact.style();}
    // Bits 0–14 are voxel coordinates and bit 16 marks a dish-local point.
    private static final int OFF_HAND=1<<15;
    InteractionHand hand(){return (cell&OFF_HAND)==0?InteractionHand.MAIN_HAND:InteractionHand.OFF_HAND;}
    static int withCut(int cell,int angle,int mode){
        int travel=switch(mode){case 4->1;case 5->2;case 6->3;default->0;};
        return withAngle(cell,angle)&0x03ffffff|travel<<26;
    }
    int cutTravel(){return verb.equals("cut")?cell>>>26:0;}
    float shiftX(){return contact.shiftX();}
    float shiftZ(){return contact.shiftZ();}
    boolean matches(KitchenEntity dish){
        return pos.equals(dish.getBlockPos())&&shiftX()==dish.shiftX()&&shiftZ()==dish.shiftZ();
    }
    // The utensil carries only geometry and atlas tiles, never the meal history.
    private static final StreamCodec<RegistryFriendlyByteBuf, CurryModel.Block> BOX = StreamCodec.of(
            (buf,b)->{
                buf.writeShort(b.x() | b.z()<<5 | b.y()<<10);
                buf.writeShort((b.w()-1) | (b.d()-1)<<5 | (b.h()-1)<<10);
                buf.writeByte(b.tile());
            },buf->{
                int p=buf.readUnsignedShort(),size=buf.readUnsignedShort(),tile=buf.readUnsignedByte();
                return new CurryModel.Block("bite",tile,p&31,p>>10,p>>5&31,
                        (size&31)+1,(size>>10)+1,(size>>5&31)+1,null);
            });
    private static final StreamCodec<RegistryFriendlyByteBuf, Contact> CONTACT=StreamCodec.composite(
            ByteBufCodecs.stringUtf8(24), Contact::target, BOX.apply(ByteBufCodecs.list(512)), Contact::bite,
            ByteBufCodecs.VAR_INT, Contact::style, ByteBufCodecs.FLOAT, Contact::shiftX,
            ByteBufCodecs.FLOAT, Contact::shiftZ, ByteBufCodecs.VAR_LONG,Contact::revision,Contact::new);
    private static final Type<KitchenMotion> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CookingMod.ID, "motion"));
    private static final StreamCodec<RegistryFriendlyByteBuf, KitchenMotion> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, KitchenMotion::actor, BlockPos.STREAM_CODEC, KitchenMotion::pos,
            ByteBufCodecs.stringUtf8(16), KitchenMotion::verb, ByteBufCodecs.stringUtf8(64), KitchenMotion::food,
            ByteBufCodecs.VAR_INT, KitchenMotion::cell, CONTACT, KitchenMotion::contact, KitchenMotion::new);

    @Override public Type<KitchenMotion> type() { return TYPE; }

    static void register(IEventBus bus) {
        bus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar("6").playToClient(TYPE, CODEC,
                (motion, context) -> MotionClient.start(motion)));
    }

    static void play(Player player, BlockPos pos, String verb) {
        if (player.level() instanceof ServerLevel level) {
            KitchenEntity kitchen=KitchenEntity.at(level,pos,player);
            if(kitchen==null)return;
            boolean control=verb.equals("heat");
            int cell=control?16+32*16+1024*16:16+32*16;
            if(player.pick(player.blockInteractionRange(),1,false) instanceof BlockHitResult hit&&pos.equals(hit.getBlockPos())){
                if(control){
                    var local=hit.getLocation().subtract(Vec3.atLowerCornerOf(pos));
                    cell=coordinate(local.x)+32*coordinate(local.z)+1024*coordinate(local.y);
                }else cell=Worktops.cell(hit);
            }
            send(player,level,kitchen,verb,cell);
        }
    }
    static void play(Player player,KitchenEntity kitchen,String verb,int cell){
        if(player.level() instanceof ServerLevel level)send(player,level,kitchen,verb,cell|(1<<16));
    }
    static void play(Player player,KitchenEntity kitchen,String verb,int cell,InteractionHand hand){
        play(player,kitchen,verb,hand==InteractionHand.OFF_HAND?cell|OFF_HAND:cell);
    }
    static void completed(KitchenEntity kitchen){
        var pos=kitchen.getBlockPos();
        var contact=new Contact(kitchen.lastTarget,java.util.List.of(),STYLE_NONE,(float)kitchen.shiftX(),(float)kitchen.shiftZ(),kitchen.version());
        // Timer completions belong to the dish, not to the player now using another tool.
        int actor=System.identityHashCode(kitchen)|Integer.MIN_VALUE;
        int cell=landing(kitchen,16+32*16)|65536;
        PacketDistributor.sendToPlayersNear((ServerLevel)kitchen.getLevel(),null,pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,
                32,new KitchenMotion(actor,pos,"proofed",kitchen.lastFood,cell,contact));
    }
    static void tip(Player player,KitchenEntity kitchen,int cell,boolean board,int count){
        var pos=kitchen.getBlockPos();
        var contact=new Contact(kitchen.lastTarget,java.util.List.of(),count,(float)kitchen.shiftX(),(float)kitchen.shiftZ(),kitchen.version());
        PacketDistributor.sendToPlayersNear((ServerLevel)player.level(),null,pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,
                32,new KitchenMotion(player.getId(),pos,board?"slide":"tip",kitchen.lastFood,cell|65536,contact));
    }
    // A carried pan has no block entity or stationary contact point. The block
    // position is only a network locality hint; clients derive the visible target
    // from the actor every frame.
    static void pan(Player player,String verb,double intensity){
        if(!(player.level() instanceof ServerLevel level)||!panGesture(verb))return;
        var pos=player.blockPosition();
        int cell=withGesture(16+32*16+1024*16,intensity)|65536;
        var contact=new Contact("",java.util.List.of(),STYLE_NONE,0,0,Long.MIN_VALUE);
        PacketDistributor.sendToPlayersNear(level,null,player.getX(),player.getY()+1,player.getZ(),
                32,new KitchenMotion(player.getId(),pos,verb,"",cell,contact));
    }
    boolean tipping(){return verb.equals("slide")||verb.equals("tip");}
    // Blade lean for angled cuts rides above the cell coordinates: degrees clockwise
    // from vertical, 0 means a straight downward cut. Bits 17-25, zero when absent.
    static int withAngle(int cell,int degrees){
        return cell&~(511<<17)|(((degrees%360+360)%360)<<17);
    }
    static int angle(int cell){
        int raw=cell>>17&511;
        return raw>180?raw-360:raw;
    }
    private static void send(Player player,ServerLevel level,KitchenEntity kitchen,String verb,int cell){
            if(verb.equals("pour")||verb.equals("measure")){
                if(Worktops.hasFood(kitchen.getBlockState())){
                    cell=landing(kitchen,cell)|65536|(cell&OFF_HAND);
                    if(verb.equals("pour")){
                        var meal=kitchen.meal();
                        for(var p:meal.snapshot().parts())if(p.token().equals(kitchen.lastTarget)){
                            cell=withGesture(cell,meal.qualitySurface().phase.viscosity(p));
                            break;
                        }
                    }
                }
                else if(kitchen.getBlockState().is(Worktops.block("sink")))cell=16+32*16;
            }
            String target=switch(verb){
                case "place","flip","knead","cut","roll","fold","proof","shape","stretch","proofed" -> kitchen.lastTarget;
                default -> "";
            };
            var pos=kitchen.getBlockPos();
            boolean waitForFood=Worktops.hasFood(kitchen.getBlockState())&&!verb.equals("heat")
                    &&!verb.equals("store")&&!verb.equals("retrieve");
            PacketDistributor.sendToPlayersNear(level, null, pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5,
                    32, new KitchenMotion(player.getId(),pos,verb,kitchen.lastFood,cell,
                            new Contact(target,verb.equals("eat")?kitchen.meal().mouthful():java.util.List.of(),
                                    style(player,kitchen,verb,cell),(float)kitchen.shiftX(),(float)kitchen.shiftZ(),
                                    waitForFood?kitchen.version():Long.MIN_VALUE)));
    }

    private static int style(Player player,KitchenEntity kitchen,String verb,int cell){
        String tool=KitchenTools.id((cell&OFF_HAND)==0?player.getMainHandItem():player.getOffhandItem());
        if(verb.equals("scoop"))return tool.equals("chopsticks")?STYLE_PICK:STYLE_NONE;
        if(!verb.equals("eat"))return STYLE_NONE;
        String food=kitchen.lastFood;
        if(CookingEngine.hasRole(food,"noodle")||CookingEngine.hasRole(food,"pasta"))return STYLE_SLURP;
        for(var block:kitchen.meal().mouthful()){
            if(block.name().equals("noodle"))return STYLE_SLURP;
            if(block.name().equals("broth"))return STYLE_DRINK;
        }
        if(tool.equals("chopsticks"))return STYLE_PICK;
        return liquid(food)?STYLE_DRINK:STYLE_BITE;
    }

    private static boolean liquid(String food){
        return switch(CookingEngine.role(food)){
            case "water","broth","soup","milk","cream","juice","sauce","stock409","soyMilk",
                 "soy","vinegar" -> true;
            default -> false;
        };
    }

    // The receiving surface can be above the bottom of a deep pot or offset
    // from the original hit when a pour spreads around other ingredients.
    static int landing(KitchenEntity kitchen,int cell){
        int x=cell&31,z=cell>>5&31,best=Integer.MAX_VALUE,top=0;
        for(var b:kitchen.meal().blocks()){
            if(!kitchen.lastTarget.equals(b.token()))continue;
            int bx=Math.clamp(x,b.x(),b.x()+b.w()-1),bz=Math.clamp(z,b.z(),b.z()+b.d()-1);
            int dist=(x-bx)*(x-bx)+(z-bz)*(z-bz);
            int y=b.y()+(FoodHit.film(b)?0:b.h());
            if(dist<best||dist==best&&y>top){
                best=dist;top=y;
                cell=bx+32*bz+1024*Math.min(31,y);
            }
        }
        return cell;
    }

    static double surface(Level level, BlockPos pos) {
        if(level.getBlockState(pos).is(Worktops.block("sink"))&&level.getBlockEntity(pos) instanceof KitchenEntity sink)
            return pos.getY()+(9.1+2.7*sink.hygiene.water()/Hygiene.CAPACITY)/16;
        return pos.getY() + 1.12 + Worktops.offset(level.getBlockState(pos));
    }

    private static int coordinate(double value) { return Math.clamp((int)(value*32),0,31); }

    Vec3 point(Level level) {
        if(panGesture(verb)){
            var actor=level.getEntity(this.actor);
            if(actor!=null){
                var look=actor.getViewVector(1);
                return actor.getEyePosition().add(look.scale(.46)).add(0,-.43,0);
            }
            return Vec3.atCenterOf(pos).add(0,1,0);
        }
        int x=cell&31, z=(cell>>5)&31;
        if((cell&65536)!=0){
            int height=cell>>10&31;
            double y=height==0?surface(level,pos):pos.getY()+1+Worktops.offset(level.getBlockState(pos))+(height+.5)/32;
            return new Vec3(pos.getX()+shiftX()+(x+.5)/32,y,pos.getZ()+shiftZ()+(z+.5)/32);
        }
        double y=verb.equals("heat") ? pos.getY()+(((cell>>10)&31)+.5)/32 : surface(level,pos);
        return new Vec3(pos.getX()+shiftX()+(x+.5)/32,y,pos.getZ()+shiftZ()+(z+.5)/32);
    }

    static final net.minecraft.core.particles.DustParticleOptions OIL=
            new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1f,.73f,.16f),.45f);
    static void ambient(Level level, KitchenEntity kitchen, String verb) {
        var random = level.random;
        var pos=kitchen.getBlockPos();
        var meal=kitchen.meal();
        // Anchor each effect to what produces it: bubbles and oil pop at the real liquid
        // surface, smoke rises off the hottest piece, steam off any hot food.
        var bath=new java.util.HashSet<String>();
        String hotToken=null;double hottest=0;
        for(var p:meal.snapshot().parts()){
            boolean oil=Craft59.fryingOil(p);
            if(verb.equals("fry")?oil:Liquids511.liquid(p)&&!oil)bath.add(p.token());
            if(p.surfaceC()>hottest){hottest=p.surfaceC();hotToken=p.token();}
        }
        if(hottest<45||verb.equals("fry")&&hottest<85)return;
        // Sample exposed columns uniformly, never an internal face under a topping.
        var blocks=meal.blocks();
        int[] surface=new int[1024];
        boolean smoking=verb.equals("smoke"),boiling=verb.equals("boil"),frying=verb.equals("fry");
        for(var b:blocks){
            if(b.token()==null)continue;
            boolean active=smoking?b.token().equals(hotToken):boiling||frying?bath.contains(b.token()):true;
            int height=b.y()+b.h();
            for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++){
                int i=x+32*z;
                if(height>Math.abs(surface[i]))surface[i]=active?height:-height;
            }
        }
        int pick=-1,n=0;
        for(int i=0;i<surface.length;i++)if(surface[i]>0&&random.nextInt(++n)==0)pick=i;
        boolean exposed=pick>=0;
        if(!exposed)for(int i=0;i<surface.length;i++)if(surface[i]<0&&random.nextInt(++n)==0)pick=i;
        if(pick<0)return;
        int xCell=pick&31,zCell=pick>>5,top=Math.abs(surface[pick]);
        double x=pos.getX()+kitchen.shiftX()+(xCell+.5)/32,z=pos.getZ()+kitchen.shiftZ()+(zCell+.5)/32;
        double y=pos.getY()+1+Worktops.offset(kitchen.getBlockState())+(top+.5)/32;
        if(frying&&exposed){
            MotionClient.sizzle(x,y,z,.018+random.nextDouble()*.024);
        }else{
            if(boiling&&exposed)level.addParticle(ParticleTypes.BUBBLE_POP,x,y,z,0,.025,0);
            level.addParticle(smoking?ParticleTypes.SMOKE:ParticleTypes.WHITE_SMOKE,x,y+.015,z,0,smoking?.03:.018,0);
        }
        if (random.nextInt(4) == 0) {
            var sound = switch (verb) {
                case "boil" -> SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT;
                case "fry" -> SoundEvents.CAMPFIRE_CRACKLE;
                case "smoke" -> SoundEvents.FIRE_AMBIENT;
                default -> SoundEvents.FIRE_EXTINGUISH;
            };
            float intensity=Math.clamp((float)(hottest-45)/135,.12f,1f);
            level.playLocalSound(x,y,z,sound,SoundSource.BLOCKS,.06f+.19f*intensity,1.12f+.32f*intensity,false);
        }
    }
}
