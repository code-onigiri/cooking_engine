package cooking.engine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import net.minecraft.world.entity.player.Player;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

@EventBusSubscriber(modid = "cooking_engine", value = Dist.CLIENT)
public final class MotionClient {
    private static final ArrayList<Gesture> active = new ArrayList<>();
    // Retain the last visible load through the approach, before the first piece drops.
    private static ItemStack lastVessel=ItemStack.EMPTY;
    private static final IdentityHashMap<Player, Rotations> rotations = new IdentityHashMap<>();

    private record Pending(Level level,KitchenMotion motion,long expiry,ItemStack vessel){}
    private static final java.util.Map<Integer,Pending> pending=new java.util.HashMap<>();
    private static double clock;
    private record Gesture(Level level, KitchenMotion motion, double start, int duration, float initialReach, ParticleOptions crumbs,
                           ItemStack sample, KitchenRenderer.Bite bite) {
        int contactTick(){
            return switch(motion.verb()){
                case "eat" -> duration*2/3;
                case "cut","flip","heat","place" -> duration/2;
                default -> duration/4;
            };
        }
        float progress(float partial) {
            return Mth.clamp((float)((clock-start)/duration),0,1);
        }
    }

    private record Rotations(float x, float xO, float head, float headO, float body, float bodyO) {}

    static void start(KitchenMotion motion) {
        Level level = Minecraft.getInstance().level;
        if (level == null) return;
        pending.remove(motion.actor());
        if(motion.contact().revision()!=Long.MIN_VALUE){
            var held=motion.tipping()&&level.getEntity(motion.actor())==Minecraft.getInstance().player?lastVessel:ItemStack.EMPTY;
            pending.put(motion.actor(),new Pending(level,motion,level.getGameTime()+100,held));
        }else play(level,motion,ItemStack.EMPTY);
    }

    static boolean waiting(Player player,BlockPos pos){
        var p=pending.get(player.getId());
        if(p!=null&&p.level==player.level()&&p.motion.pos().equals(pos))return true;
        var activeHand=gesture(player.getId());
        return activeHand!=null&&activeHand.level==player.level()&&activeHand.motion.pos().equals(pos)
                &&activeHand.motion.hand()==KitchenTools.workingHand(player)&&clock-activeHand.start<activeHand.contactTick();
    }

    // Called on the first frame that can actually draw this revision, not on packet receipt.
    static void visible(KitchenEntity kitchen){
        if(pending.isEmpty())return;
        var it=pending.values().iterator();
        while(it.hasNext()){
            var p=it.next();
            var m=p.motion;
            if(p.level!=kitchen.getLevel()||!m.matches(kitchen)||kitchen.version()<m.contact().revision())continue;
            it.remove();
            // Superseded packets may refer to another serving with the same p0 token.
            if(kitchen.version()==m.contact().revision())play(p.level,m,p.vessel);
        }
    }

    private static void play(Level level,KitchenMotion motion,ItemStack vessel){
        double now=clock;
        float initialReach = 0;
        for (int i = active.size() - 1; i >= 0; i--) {
            var old = active.get(i);
            if (old.level == level && old.start == now && old.motion.equals(motion)) return;
            if (old.motion.actor() != motion.actor()) continue;
            if (old.level == level && old.motion.hand()==motion.hand() && old.motion.pos().equals(motion.pos()) && old.motion.verb().equals(motion.verb())
                    && !motion.verb().equals("eat")) initialReach = hold(old, 0);
            active.remove(i);
        }
        int duration = switch (motion.verb()) {
            case "cut" -> switch(motion.cutTravel()){case 1,2->14;case 3->8;default->11;};
            case "place", "heat" -> 11;
            case "eat" -> switch(motion.style()){
                case KitchenMotion.STYLE_SLURP -> 26;
                case KitchenMotion.STYLE_DRINK -> 22;
                case KitchenMotion.STYLE_PICK -> 19;
                default -> 16;
            };
            case "pour" -> 16+(int)(8*KitchenMotion.gesture(motion.cell()));
            case "wash" -> 16;
            case "shake" -> 10 + (int)(10 * KitchenMotion.gesture(motion.cell()));
            case "tiltpan" -> 16;
            case "flick" -> 15;
            case "tip", "slide" -> 24;
            case "stir" -> 20;
            case "roll" -> 18;
            case "fold" -> 14;
            case "proof" -> 22;
            case "stretch" -> 26;
            case "shape" -> 18;
            case "drain" -> 18;
            case "proofed" -> 22;
            case "measure" -> 12;
            default -> 12;
        };
        var sample = Ingredients.sample(motion.food());
        ParticleOptions crumbs = sample.isEmpty() ? ParticleTypes.POOF : new ItemParticleOption(ParticleTypes.ITEM, sample);
        var blocks=motion.contact().bite();
        if(motion.tipping())sample=vessel;
        active.add(new Gesture(level, motion, now, duration, initialReach, crumbs, sample,
                blocks.isEmpty()?null:new KitchenRenderer.Bite(blocks)));
    }

    private static void contactSound(Level level,KitchenMotion motion){
        var sound = switch (motion.verb()) {
            case "cut" -> motion.cutTravel()==3?SoundEvents.BAMBOO_WOOD_HIT:SoundEvents.AXE_STRIP;
            case "stir" -> SoundEvents.WET_GRASS_STEP;
            case "measure" -> liquidSound(motion) ? SoundEvents.BOTTLE_FILL : SoundEvents.SAND_STEP;
            case "shape" -> SoundEvents.SLIME_BLOCK_STEP;
            case "stretch" -> SoundEvents.HONEY_BLOCK_SLIDE;
            case "drain" -> SoundEvents.BUCKET_EMPTY;
            case "proofed" -> SoundEvents.AMETHYST_BLOCK_CHIME;
            case "flip" -> SoundEvents.BAMBOO_WOOD_HIT;
            case "knead", "roll", "fold" -> SoundEvents.SLIME_BLOCK_HIT;
            case "rest" -> SoundEvents.WOOL_PLACE;
            case "proof" -> SoundEvents.WOOL_STEP;
            case "pour", "tip" -> SoundEvents.BUCKET_EMPTY;
            case "shake" -> SoundEvents.BAMBOO_WOOD_STEP;
            case "tiltpan" -> SoundEvents.METAL_STEP;
            case "flick" -> SoundEvents.BAMBOO_WOOD_HIT;
            case "slide" -> SoundEvents.WOOD_STEP;
            case "scoop" -> SoundEvents.BOTTLE_FILL;
            case "eat" -> switch(motion.style()){
                case KitchenMotion.STYLE_SLURP, KitchenMotion.STYLE_DRINK -> SoundEvents.GENERIC_DRINK;
                default -> SoundEvents.GENERIC_EAT;
            };
            case "place" -> CookingEngine.role(motion.food()).equals("egg") ? SoundEvents.TURTLE_EGG_CRACK : SoundEvents.WOOD_PLACE;
            case "wash" -> SoundEvents.PLAYER_SPLASH;
            case "store", "retrieve" -> SoundEvents.WOODEN_BUTTON_CLICK_ON;
            case "heat" -> SoundEvents.CAMPFIRE_CRACKLE;
            default -> SoundEvents.WOOD_PLACE;
        };
        var soundAt = motion.point(level);
        level.playLocalSound(soundAt.x, soundAt.y, soundAt.z, sound, SoundSource.BLOCKS, .48f, 1 + level.random.nextFloat() * .25f, false);
    }


    private static boolean liquidSound(KitchenMotion motion){
        return switch(CookingEngine.role(motion.food())){
            case "water","broth","soup","milk","cream","juice","sauce","stock409","soyMilk",
                 "soy","vinegar","oil","honey","syrup","egg","white","yolk","kansui" -> true;
            default -> false;
        };
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (!rotations.isEmpty()) {
            rotations.forEach(MotionClient::restore);
            rotations.clear();
        }
        if(mc.level==null)lastVessel=ItemStack.EMPTY;
        if(!pending.isEmpty())pending.values().removeIf(p->p.level!=mc.level||p.level.getGameTime()>=p.expiry
                ||!(p.level.getBlockEntity(p.motion.pos()) instanceof KitchenEntity));
    }

    @SubscribeEvent
    public static void frame(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre event){
        var mc=Minecraft.getInstance();
        if(mc.isPaused())return;
        // A stalled frame must not consume a whole gesture or replay a burst of particles.
        double previous=clock;
        clock+=Mth.clamp(event.getPartialTick().getGameTimeDeltaTicks(),0,1);
        for(int i=active.size()-1;i>=0;i--){
            var g=active.get(i);
            if(g.level!=mc.level||g.progress(0)>=1)active.remove(i);
            else if((int)(clock-g.start)!=(int)(previous-g.start)){
                if((int)(clock-g.start)==g.contactTick())contactSound(g.level,g.motion);
                particles(g);
            }
        }
    }

    private static final ParticleOptions WATER=new net.minecraft.core.particles.DustParticleOptions(
            new org.joml.Vector3f(.37f,.69f,1f),.5f);

    private static final ParticleOptions MILK=new net.minecraft.core.particles.DustParticleOptions(
            new org.joml.Vector3f(.98f,.97f,.86f),.5f);
    private static final ParticleOptions STOCK=new net.minecraft.core.particles.DustParticleOptions(
            new org.joml.Vector3f(.6f,.31f,.1f),.45f);
    static void sizzle(double x,double y,double z,double speed){
        var drop=Minecraft.getInstance().particleEngine.createParticle(KitchenMotion.OIL,x,y,z,0,0,0);
        if(drop!=null){drop.setParticleSpeed(0,speed,0);drop.setLifetime(3);}
    }
    private static ParticleOptions stream(Gesture g){
        return switch(CookingEngine.role(g.motion.food())){
            case "oil","honey","syrup","egg","yolk" -> KitchenMotion.OIL;
            case "milk","cream","soyMilk","white" -> MILK;
            case "water","kansui","vinegar","" -> WATER;
            case "stock409","broth","soup","soy","sauce" -> STOCK;
            default -> g.crumbs;
        };
    }
    private static void particles(Gesture g) {
        var level = g.level;
        var pos = g.motion.pos();
        float t = g.progress(0);
        var point = g.motion.point(level);
        double x = point.x, y = point.y, z = point.z;
        var actor = level.getEntity(g.motion.actor());
        switch (g.motion.verb()) {
            case "store", "retrieve", "tip", "slide", "tiltpan" -> { return; }
            case "shake" -> {
                if(g.motion.food().isEmpty()||t<.12||t>.88)return;
                double strength=KitchenMotion.gesture(g.motion.cell());
                if(level.random.nextFloat()<.25f+.55f*strength)
                    level.addParticle(g.crumbs,x+(level.random.nextFloat()-.5)*.22,y+.05,
                            z+(level.random.nextFloat()-.5)*.22,(level.random.nextFloat()-.5)*.025,.025,0);
            }
            case "flick" -> {
                if(g.motion.food().isEmpty()||t<.24||t>.72)return;
                double strength=KitchenMotion.gesture(g.motion.cell());
                for(int i=0;i<1+(int)(2*strength);i++)
                    level.addParticle(g.crumbs,x+(level.random.nextFloat()-.5)*.13,y+.06+.12*strength*t,
                            z+(level.random.nextFloat()-.5)*.13,0,.035+.05*strength,0);
            }
            case "pour" -> {
                if(t<.15||t>.94)return;
                double viscosity=KitchenMotion.gesture(g.motion.cell());
                var lip=pourLip(g,point);
                double dx=lip.x-x,dz=lip.z-z;
                ParticleOptions stream=stream(g);
                if(stream!=g.crumbs&&t>.33&&t<.74&&level.random.nextDouble()>viscosity){
                    double angle=level.random.nextDouble()*Math.PI*2,speed=.018*(1-viscosity);
                    var splash=Minecraft.getInstance().particleEngine.createParticle(stream,x,y+.004,z,0,0,0);
                    if(splash!=null){
                        splash.setParticleSpeed(Math.cos(angle)*speed,speed*1.45,Math.sin(angle)*speed);
                        splash.setLifetime(3);
                    }
                }
                // The head falls first. Once the lip tips back, the remaining thread breaks into drops.
                double head=Math.min(1,(t-.15)/.18),tail=Math.max(0,(t-.67)/.27);
                int steps=7+(int)(6*viscosity);
                for(int i=0;i<steps;i++){
                    double u=(i+level.random.nextFloat())/steps;
                    if(u>head||u<tail||tail>0&&i%3!=0&&level.random.nextDouble()>viscosity)continue;
                    double r=1-u;
                    var drop=Minecraft.getInstance().particleEngine.createParticle(stream,
                            x+r*dx,y+.38*(1-u*u),z+r*dz,0,0,0);
                    if(drop!=null){
                        double step=Math.min(1-u,.065-.035*viscosity);
                        drop.setParticleSpeed(-dx*step,-.38*step*(2*u+step),-dz*step);
                        drop.setLifetime(2);
                    }
                }
            }
            case "measure" -> {
                // A slow sprinkle from the spoon tip, squeezed into the middle of the dip.
                if (t < .3 || t > .8) return;
                ParticleOptions stream=stream(g);
                for(int i=0;i<2;i++){
                    var drop=Minecraft.getInstance().particleEngine.createParticle(stream,x+(level.random.nextFloat()-.5)*.05,
                            y+.16-.1*t,z+(level.random.nextFloat()-.5)*.05,0,0,0);
                    if(drop!=null){drop.setParticleSpeed(0,-.025,0);drop.setLifetime(3);}
                }
            }
            case "stir" -> {
                // Crumbs orbiting with the turn instead of one midpoint puff.
                if (t < .18 || t > .82) return;
                float turn = stirAngle(t);
                double ox = Math.sin(turn) * .09, oz = Math.cos(turn) * .09;
                var fleck=Minecraft.getInstance().particleEngine.createParticle(g.crumbs,x+ox,y+.03,z+oz,0,0,0);
                if(fleck!=null){fleck.setParticleSpeed(oz*.14,.012,-ox*.14);fleck.setLifetime(3);}
            }
            case "shape" -> {
                if (t < .2 || t > .85) return;
                float ring = (int) (clock - g.start) * .9f;
                level.addParticle(ParticleTypes.DUST_PLUME, x + Math.sin(ring) * .1, y + .02, z + Math.cos(ring) * .1,
                        0, .03, 0);
            }
            case "stretch" -> {
                // Crumbs shed along the pull, highest at mid-stroke.
                if (t < .15 || t > .9) return;
                double lift = .1 + .22 * Math.abs(Mth.sin(2 * Mth.PI * t));
                level.addParticle(g.crumbs, x + (level.random.nextFloat() - .5) * .06, y + lift,
                        z + (level.random.nextFloat() - .5) * .06, 0, -.01, 0);
            }
            case "drain" -> {
                // Water threading down off the near edge of the worktop, never pooling on it.
                if (t < .2 || t > .92) return;
                var out = actor == null ? new Vec3(.3, 0, .3) : actor.position().subtract(x, 0, z).multiply(1, 0, 1)
                        .normalize().scale(-.22);
                for (int i = 0; i < 3; i++) {
                    var drop = Minecraft.getInstance().particleEngine.createParticle(ParticleTypes.SPLASH,
                            x + out.x + (level.random.nextFloat() - .5) * .08, y - .05 - level.random.nextFloat() * .1,
                            z + out.z + (level.random.nextFloat() - .5) * .08, 0, 0, 0);
                    if (drop != null) {
                        drop.setParticleSpeed(0, -.06, 0);
                        drop.setLifetime(6);
                    }
                }
            }
            case "proofed" -> {
                // One settling puff ring, done well before the gesture ends so nothing lingers.
                if ((int) (clock - g.start) > 6) return;
                double ring = (clock - g.start) / 6;
                for (int i = 0; i < 3; i++) {
                    double a = 2 * Math.PI * (i / 3. + level.random.nextFloat() * .2);
                    level.addParticle(ParticleTypes.WHITE_SMOKE, x + Math.sin(a) * .12 * ring, y + .05 + .1 * ring,
                            z + Math.cos(a) * .12 * ring, 0, .02, 0);
                }
            }
            case "eat" -> {
                if (actor == null || t < .58 || t > .9) return;
                var mc=Minecraft.getInstance();
                if(actor==mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson())return;
                var mouth = mouth(actor, 0);
                if(g.motion.style()==KitchenMotion.STYLE_DRINK){
                    level.addParticle(ParticleTypes.SPLASH,mouth.x,mouth.y,mouth.z,0,-.015,0);
                    return;
                }
                for (int i = 0; i < 2; i++)
                    level.addParticle(g.crumbs, mouth.x + level.random.nextGaussian() * .045,
                            mouth.y + level.random.nextGaussian() * .045, mouth.z + level.random.nextGaussian() * .045,
                            0, .025, 0);
            }
            default -> {
                if ((int)(clock-g.start) != g.duration / 2) return;
                var particle = switch (g.motion.verb()) {
                    case "wash" -> ParticleTypes.SPLASH;
                    case "stir", "scoop" -> g.crumbs;
                    case "heat", "flip" -> ParticleTypes.WHITE_SMOKE;
                    case "knead", "roll", "fold" -> ParticleTypes.DUST_PLUME;
                    case "rest", "proof" -> ParticleTypes.WHITE_SMOKE;
                    default -> g.crumbs;
                };
                for (int i = 0; i < 5; i++) level.addParticle(particle, x, y, z,
                        (level.random.nextFloat() - .5) * .22, .08, (level.random.nextFloat() - .5) * .22);
            }
        }
    }

    static boolean targets(KitchenEntity dish) {
        for(int i=active.size()-1;i>=0;i--){
            var motion=active.get(i).motion;
            if(motion.matches(dish)&&motion.contact().revision()==dish.version())return true;
        }
        return false;
    }

    // The synchronized mesh already contains the new portions. Animate just those
    // faces, so they land in the simulation's exact pose without a second copy.
    static java.util.Map<String,PoseStack.Pose> falling(KitchenEntity dish,PoseStack poses,float partial,
            java.util.Map<String,int[]> bounds){
        for(int i=active.size()-1;i>=0;i--){
            var g=active.get(i);
            var m=g.motion;
            if(!m.matches(dish)||m.contact().revision()!=dish.version())continue;
            float t=g.progress(partial);
            if(!m.tipping()||t>=.8f)return null;
            var parts=dish.meal().snapshot().parts();
            int first=parts.size()-m.style();
            if(first<0||parts.isEmpty()||!parts.getLast().token().equals(m.contact().target()))return null;
            var actor=g.level.getEntity(m.actor());
            var point=m.point(g.level);
            var back=actor==null?Vec3.ZERO:actor.position().subtract(point).multiply(1,0,1).normalize();
            double side=actor instanceof Player p&&p.getMainArm()==HumanoidArm.LEFT?-1:1;
            var lip=back.scale(.27).add(back.z*.14*side,0,-back.x*.14*side);
            var moving=new java.util.HashMap<String,PoseStack.Pose>();
            for(int j=first;j<parts.size();j++){
                var part=parts.get(j);
                var box=bounds.get(part.token());
                if(box==null)continue;
                boolean liquid=Liquids511.liquid(part);
                float delay=.19f*(j-first)/Math.max(1,m.style()-1);
                float u=Mth.clamp((t-.3f-delay)/.3f,0,1);
                if(u>=1)continue;
                if(u==0){
                    moving.put(part.token(),null);
                    continue;
                }
                float spread=smooth(u), size=smooth(Math.min(1,u*5));
                double x=(box[0]+box[2])/64.,y=(box[4]+box[5])/64.,z=(box[1]+box[3])/64.;
                double tx=((m.cell()&31)+.5)/32.+lip.x,tz=((m.cell()>>5&31)+.5)/32.+lip.z;
                poses.pushPose();
                double drop=Math.max(.61-y,.32);
                if(liquid){
                    float head=smooth(Math.min(1,u*2)),tail=smooth(Math.max(0,2*u-1));
                    poses.translate(Mth.lerp(head,tx,x),1+y+drop*(1-(head+tail)*.5),Mth.lerp(head,tz,z));
                    float width=size*(.12f+.88f*tail*tail);
                    poses.scale(width,size+(float)(drop*(head-tail)*32/Math.max(1,box[5]-box[4])),width);
                }else{
                    poses.translate(Mth.lerp(spread,tx,x),1+y+drop*(1-u*u),Mth.lerp(spread,tz,z));
                    poses.mulPose(Axis.ZP.rotationDegrees((float)side*38*(1-spread)));
                    float scale=size*(.58f+.42f*spread);
                    poses.scale(scale,scale,scale);
                }
                poses.translate(-x,-1-y,-z);
                moving.put(part.token(),poses.last());
                poses.popPose();
            }
            return moving;
        }
        return null;
    }
    static float bladeProgress(KitchenEntity dish,float partial){return progress(dish,partial,true);}
    static float machineProgress(KitchenEntity dish,float partial){return progress(dish,partial,false);}
    private static float progress(KitchenEntity dish,float partial,boolean cutting){
        for(int i=active.size()-1;i>=0;i--){
            var g=active.get(i);
            var m=g.motion;
            if(m.matches(dish)&&m.contact().revision()==dish.version())
                return !cutting||m.verb().equals("cut")?g.progress(partial):1;
        }
        return 1;
    }

    static String food(KitchenEntity dish, PoseStack poses, float partial, java.util.Map<String,int[]> bounds) {
        for (int i = active.size() - 1; i >= 0; i--) {
            var g = active.get(i);
            if (!g.motion.matches(dish)||g.motion.contact().revision()!=dish.version()) continue;
            float t = g.progress(partial), lift = Mth.sin(Mth.PI * t);
            switch (g.motion.verb()) {
                case "flip" -> {
                    var box=bounds.get(g.motion.contact().target());
                    if(box==null)break;
                    // The synchronized mesh is already flipped. Land it on its
                    // actual footprint, with clearance for the rotating edge.
                    float radius=(box[3]-box[1])/64f;
                    poses.translate(0,4*t*(1-t)*(.055f+radius),0);
                    poses.rotateAround(Axis.XP.rotationDegrees(-180*(1-t)),
                            (box[0]+box[2])/64f,1+(box[4]+box[5])/64f,(box[1]+box[3])/64f);
                }
                case "stir" -> {
                    float turn = stirAngle(t);
                    float gather = 1 - .09f * lift;
                    poses.translate(.5, 1, .5);
                    poses.scale(gather, 1, gather);
                    poses.mulPose(Axis.YP.rotation(turn));
                    poses.translate(-.5, -1, -.5);
                }
                case "knead", "cut", "roll", "fold" -> {
                    float press = g.motion.verb().equals("cut") ? .04f * lift : g.motion.verb().equals("roll") ? .07f * lift : .12f * lift;
                    poses.translate(.5, 1.094, .5);
                    poses.scale(1 + .15f * press, 1 - press, 1 + .15f * press);
                    poses.translate(-.5, -1.094, -.5);
                }
                case "proof" -> {
                    float grow=.82f+.18f*t;
                    poses.translate(.5, 1.094, .5);
                    poses.scale(1+.04f*t,grow,1+.04f*t);
                    poses.translate(-.5, -1.094, -.5);
                }
                case "proofed" -> {
                    // A small settle bounce as the risen dough relaxes, ending exactly at rest.
                    float bounce = Mth.sin(Mth.PI * t) * .05f;
                    poses.translate(.5, 1.094, .5);
                    poses.scale(1 + bounce * .6f, 1 + bounce, 1 + bounce * .6f);
                    poses.translate(-.5, -1.094, -.5);
                }
                case "shape" -> {
                    // Cupping rounds the mass: slightly narrower, slightly taller, back to rest.
                    float round = Mth.sin(Mth.PI * t);
                    poses.translate(.5, 1.094, .5);
                    poses.scale(1 - .05f * round, 1 + .07f * round, 1 - .05f * round);
                    poses.translate(-.5, -1.094, -.5);
                }
                case "stretch" -> {
                    float pull = Math.abs(Mth.sin(2 * Mth.PI * t));
                    poses.translate(.5, 1.094, .5);
                    poses.scale(1 + .28f * pull, 1 - .1f * pull, 1 - .12f * pull);
                    poses.translate(-.5, -1.094, -.5);
                }
                case "place" -> poses.translate(0, .06 * (1 - t) * (1 - t), 0);
            }
            return g.motion.contact().target();
        }
        return "";
    }

    private static Gesture gesture(int actor) {
        for (int i = 0; i < active.size(); i++) {
            var g = active.get(i);
            if (g.motion.actor() == actor) return g;
        }
        return null;
    }

    private record Stroke(float across, float up, float forward, float pitch, float roll) {}

    private static float stirAngle(float t) {
        return 2 * Mth.PI * smooth(Mth.clamp((t - .18f) / .64f, 0, 1));
    }

    private static Stroke stroke(Gesture g, float partial) {
        float t = g.progress(partial), a = hold(g, partial);
        float cycle = Mth.sin(2 * Mth.PI * t) * a;
        float press = Mth.sin(Mth.PI * t);
        press *= press;
        return switch (g.motion.verb()) {
            // Angled cuts lean the blade: degrees clockwise from vertical ride in the cell.
            case "cut" -> {
                int travel=g.motion.cutTravel();
                float sweep=(smooth(Mth.clamp((t-.24f)/.52f,0,1))-.5f)*a;
                float forward=travel==1?.22f*sweep:travel==2?-.22f*sweep:0;
                // Cock the blade on approach, not a second time on the way out.
                float rise=travel==3?.075f*(1-smooth(Mth.clamp((t-.24f)/.26f,0,1)))*a:0;
                // Blade tilt is axial. Reversing the separation side must not turn the wrist 180°.
                int lean=Math.floorMod(KitchenMotion.angle(g.motion.cell())+90,180)-90;
                yield new Stroke(0,rise-.023f*press,forward,-23*a-7*press,.55f*lean*a);
            }
            case "measure" -> new Stroke(0, -.018f * press, 0, -38 * a, (26 + 18 * press) * a);
            case "shape" -> {
                float cup = Mth.sin(2 * Mth.PI * t + 1.6f);
                yield new Stroke(.045f * cup * a, -.02f * press, .03f * cup * a, -46 * a, 30 * a);
            }
            case "stretch" -> {
                float pull = Mth.sin(2 * Mth.PI * t);
                yield new Stroke(0, .075f * pull * a, -.02f * press, (-30 - 18 * pull) * a, 8 * a);
            }
            case "drain" -> new Stroke(0, .015f * press, 0, -20 * a, (58 + 14 * press) * a);
            case "proofed" -> new Stroke(0, -.01f * press, 0, -18 * a, 0);
            case "stir" -> {
                float turn = stirAngle(t);
                float side=Mth.sin(turn),reach=Mth.cos(turn);
                yield new Stroke(.082f*side*a, (.012f*reach-.024f)*a,
                        .063f*reach*a, (-61-6*reach)*a, (17-9*side)*a);
            }
            case "flip" -> new Stroke(.026f*cycle,.085f*press-.012f*a,.054f*cycle,
                    -54*a-18*cycle,16*a-21*cycle);
            case "knead" -> new Stroke(0, -.04f * press, .025f * press, -42 * a, 14 * a);
            case "roll" -> new Stroke(.065f * cycle, -.025f * press, .055f * cycle, -38 * a, 4 * a);
            case "fold" -> new Stroke(.035f * cycle, -.035f * press, .018f * press, -46 * a, 24 * a);
            case "rest" -> new Stroke(0, -.018f * press, 0, -24 * a, 4 * a);
            case "proof" -> new Stroke(0, -.012f * press, 0, -20 * a, 0);
            case "pour" -> new Stroke(0,0,0,-14*a,(82+32*press)*a);
            case "scoop", "retrieve" -> g.motion.style()==KitchenMotion.STYLE_PICK
                    ? new Stroke(0,-.105f*cycle,0,-78*a+18*press,13*a+22*press)
                    : new Stroke(0, -.025f * press, 0, -55 * a, 22 * a);
            case "eat" -> {
                float move=eatMove(g,t);
                float pulse=Mth.sin(8*Mth.PI*t)*move;
                yield switch(g.motion.style()){
                    case KitchenMotion.STYLE_SLURP -> new Stroke(0,0,0,(-73+26*move+6*pulse)*a,(20+38*move)*a);
                    case KitchenMotion.STYLE_DRINK -> new Stroke(0,0,0,(-66+84*move)*a,(35-25*move)*a);
                    case KitchenMotion.STYLE_PICK -> new Stroke(0,0,0,(-80+43*move)*a,(12+41*move)*a);
                    default -> new Stroke(0,0,0,(-68+37*move+12*pulse)*a,36*a);
                };
            }
            case "wash" -> new Stroke(.06f * cycle, 0, 0, -48 * a, 15 * a);
            case "heat" -> new Stroke(0, -.025f * press, 0, -48 * a, 8 * a);
            case "shake" -> {
                float strength=(float)KitchenMotion.gesture(g.motion.cell());
                float turns=(float)(2*Mth.PI*(1.4+1.8*strength)*t);
                yield new Stroke((.035f+.07f*strength)*Mth.sin(turns)*a,.012f*press,0,-22*a,(8+15*strength)*a);
            }
            case "tiltpan" -> {
                float strength=(float)KitchenMotion.gesture(g.motion.cell());
                yield new Stroke(0,.01f*press,0,-16*a,(22+48*strength)*press*a);
            }
            case "flick" -> {
                float strength=(float)KitchenMotion.gesture(g.motion.cell());
                float lift=Mth.sin(Mth.PI*t);
                yield new Stroke(0,(.025f+.08f*strength)*lift*a,-(.018f+.045f*strength)*lift*a,
                        (-28-38*strength*lift)*a,10*a);
            }
            default -> new Stroke(0, 0, 0, -18 * a, 0);
        };
    }

    private static float smooth(float x) {
        return x * x * (3 - 2 * x);
    }

    private static float hold(Gesture g, float partial) {
        float t = g.progress(partial);
        float approach = smooth(Mth.clamp(t / .38f, 0, 1));
        return Mth.lerp(approach, g.initialReach, 1f) * smooth(Mth.clamp((1 - t) / .35f, 0, 1));
    }

    private static float eatMove(Gesture g,float t) {
        float u=switch(g.motion.style()){
            case KitchenMotion.STYLE_SLURP -> (t-.12f)/.61f;
            case KitchenMotion.STYLE_DRINK -> (t-.12f)/.38f;
            case KitchenMotion.STYLE_PICK -> (t-.30f)/.39f;
            default -> (t-.16f)/.5f;
        };
        return smooth(Mth.clamp(u,0,1));
    }

    private static Vec3 mouth(Entity actor, float partial) {
        var look = actor.getViewVector(partial);
        return actor.getEyePosition(partial).add(look.scale(.28)).add(0, -.16, 0);
    }

    private static Vec3 pourLip(Gesture g,Vec3 point){
        var actor=g.level.getEntity(g.motion.actor());
        double dx=actor==null?.3:actor.getX()-point.x,dz=actor==null?0:actor.getZ()-point.z;
        double scale=.14/Math.max(.1,Math.hypot(dx,dz));
        return point.add(dx*scale,.38,dz*scale);
    }

    private static Vec3 goal(Gesture g, float partial) {
        var cell = g.motion.point(g.level);
        if(g.motion.verb().equals("pour"))return pourLip(g,cell);
        if (!g.motion.verb().equals("eat")) return cell;
        var actor = g.level.getEntity(g.motion.actor());
        if (actor == null) return cell;
        float move = eatMove(g,g.progress(partial));
        var bite = cell.lerp(mouth(actor, partial), move);
        double arc=switch(g.motion.style()){
            case KitchenMotion.STYLE_SLURP -> .21;
            case KitchenMotion.STYLE_PICK -> .15;
            default -> .045;
        };
        return bite.add(0, arc * Mth.sin(Mth.PI * move), 0);
    }

    private static Vec3 cameraPoint(Vec3 goal) {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        var delta = goal.subtract(camera.getPosition());
        var look = camera.getLookVector();
        var up = camera.getUpVector();
        var left = camera.getLeftVector();
        double forward = delta.x * look.x + delta.y * look.y + delta.z * look.z;
        double right = -(delta.x * left.x + delta.y * left.y + delta.z * left.z);
        double height = delta.x * up.x + delta.y * up.y + delta.z * up.z;
        double scale = .72 / Math.max(.28, forward);
        return new Vec3(Mth.clamp(right * scale, -.9, .9), Mth.clamp(height * scale, -.75, .75), -.72);
    }

    private static final InteractionHand[] HANDS=InteractionHand.values();
    private static HumanoidArm physicalArm(Player player,InteractionHand hand){
        return hand==InteractionHand.MAIN_HAND?player.getMainArm():player.getMainArm().getOpposite();
    }

    private static boolean panItem(ItemStack stack){
        return stack.getItem() instanceof BlockItem item&&Worktops.pan(Worktops.id(item.getBlock().defaultBlockState()));
    }

    private static boolean twoHands(String verb){
        return verb.equals("knead")||verb.equals("fold")||verb.equals("wash")||verb.equals("shape")
                ||verb.equals("stretch")||verb.equals("roll");
    }

    private static boolean usesSupport(String verb){
        return twoHands(verb)||switch(verb){
            case "cut","stir","measure","pour","scoop","flip","place","drain","proof","proofed","rest" -> true;
            default -> false;
        };
    }

    /** Functional contact point in centered item-model coordinates. */
    private static Vec3 modelTip(ItemStack stack){
        if(stack.is(HandWork.item()))return new Vec3(0,.41,.04);
        String id=KitchenTools.id(stack);
        if(id.isEmpty())id=MeasureTools.id(stack);
        double x=8,y=switch(id){
            case "santoku" -> 11;
            case "chef_knife" -> 11.5;
            case "deba" -> 10.5;
            case "cleaver" -> 10;
            case "bread_knife" -> 11;
            case "table_knife" -> 10.5;
            case "peeler" -> 11.5;
            case "chopsticks" -> 12.5;
            case "chopsticks_cook" -> 15.5;
            case "fork" -> 14.5;
            case "spoon" -> 12;
            case "ramen_spoon" -> 11.5;
            case "wooden_spatula" -> 14;
            case "turner" -> 14.5;
            case "rubber_spatula" -> 14.5;
            case "whisk" -> 13;
            case "rolling_pin" -> 9;
            case "sushi_mat" -> 13;
            case "cutter" -> 10.5;
            case "mortar" -> 10;
            case "pestle" -> 13.5;
            case "small_ladle" -> 10.5;
            case "ladle","large_ladle" -> 11.5;
            case "tongs" -> 14;
            case "strainer" -> 12;
            case "rice_paddle" -> 14.5;
            case "measuring_spoon" -> 12;
            case "measuring_cup" -> 10;
            case "kitchen_scale" -> 6;
            default -> 12;
        };
        if(id.equals("santoku")||id.equals("cleaver"))x=9.5;
        else if(id.equals("deba"))x=7;
        else if(id.equals("bread_knife")||id.equals("table_knife"))x=8.5;
        return new Vec3((x-8)/16,(y-8)/16,0);
    }

    private static Quaternionf orientation(Gesture g,float partial,Stroke stroke,int side,boolean support){
        float t=g.progress(partial);
        float base=switch(g.motion.verb()){
            case "cut" -> -103;
            case "measure" -> -112;
            case "pour" -> -12;
            case "tip","slide" -> -108;
            case "stir","scoop" -> -112;
            case "flip" -> -96;
            case "wash" -> -100;
            case "eat" -> Mth.lerp(eatMove(g,t),-106,58);
            default -> -98;
        };
        if(support)base=-82;
        float pitch=base+stroke.pitch*(g.motion.verb().equals("eat")?.12f:.28f);
        float yaw=side*(support?-7:5);
        float roll=side*stroke.roll*(support?.55f:1);
        return new Quaternionf().rotationXYZ(pitch*Mth.DEG_TO_RAD,yaw*Mth.DEG_TO_RAD,roll*Mth.DEG_TO_RAD);
    }

    private record Display(Matrix4f transform,Matrix4f inverse){}
    private static Display display(ItemStack stack,ItemDisplayContext context,boolean left,Player player){
        var mc=Minecraft.getInstance();
        var probe=new PoseStack();
        var model=mc.getItemRenderer().getModel(stack,mc.level,player,player.getId()+context.ordinal());
        model.applyTransform(context,probe,left);
        return new Display(probe.last().pose(),new Matrix4f(probe.last().pose()).invertAffine());
    }

    /** Render with the model display transform cancelled, so the functional tip is
     * exactly at goal in camera space. At hold zero the blended matrix is the same
     * transform vanilla would have used, including left-handed mirroring. */
    private static void renderAlignedItem(RenderHandEvent event,Player player,ItemStack stack,HumanoidArm arm,
            Vec3 goal,Quaternionf orientation,float amount,boolean pouring){
        boolean right=arm==HumanoidArm.RIGHT;
        int side=right?1:-1;
        var context=right?ItemDisplayContext.FIRST_PERSON_RIGHT_HAND:ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        var display=display(stack,context,!right,player);
        var base=new Vec3(side*.56,-.52-.6*event.getEquipProgress(),-.72);
        var rest=new Matrix4f().translation((float)base.x,(float)base.y,(float)base.z).mul(display.transform);
        float scale=pouring?.36f:stack.getItem() instanceof BlockItem?.58f:.7f;
        var tip=modelTip(stack);
        var local=new Vector3f((float)tip.x,(float)tip.y,(float)tip.z);
        orientation.transform(local);
        local.mul(scale);
        var origin=goal.subtract(local.x,local.y,local.z);
        var target=new Matrix4f().translation((float)origin.x,(float)origin.y,(float)origin.z)
                .rotate(orientation).scale(scale);
        var poses=event.getPoseStack();
        poses.mulPose(new Matrix4f(rest).lerp(target,Mth.clamp(amount,0,1)));
        poses.mulPose(display.inverse);
        Minecraft.getInstance().gameRenderer.itemInHandRenderer.renderItem(player,stack,context,!right,
                poses,event.getMultiBufferSource(),event.getPackedLight());
        var portion=KitchenRenderer.portion(stack);
        if(portion!=null){
            poses.mulPose(display.transform);
            poses.translate(tip.x,tip.y,.045);
            if(HandWork.loaded(stack))poses.scale(2,2,2);
            portion.draw(poses,event.getMultiBufferSource(),event.getPackedLight());
        }
    }

    private static Vec3 supportPoint(Vec3 goal,int side,boolean two){
        return goal.add(side*(two?.13:.1),two?-.015:-.055,two?.035:.075);
    }

    private static void renderBareArm(RenderHandEvent event,Player player,HumanoidArm arm,Vec3 desired,float amount,boolean cupped){
        boolean right=arm==HumanoidArm.RIGHT;
        int side=right?1:-1;
        var base=new Vec3(side*.694,-.538-event.getEquipProgress()*.6,-1.036);
        var delta=desired.subtract(base).scale(amount);
        var poses=event.getPoseStack();
        poses.translate(delta.x,delta.y,delta.z);
        poses.rotateAround(Axis.YP.rotationDegrees(side*(cupped?52:28)*amount),
                (float)base.x,(float)base.y,(float)base.z);
        if(cupped)poses.rotateAround(Axis.ZP.rotationDegrees(-side*24*amount),(float)base.x,(float)base.y,(float)base.z);
        armTransform(poses,side,event.getEquipProgress());
        var mc=Minecraft.getInstance();
        if(mc.getEntityRenderDispatcher().<AbstractClientPlayer>getRenderer((AbstractClientPlayer)player) instanceof PlayerRenderer renderer){
            if(right)renderer.renderRightHand(poses,event.getMultiBufferSource(),event.getPackedLight(),(AbstractClientPlayer)player);
            else renderer.renderLeftHand(poses,event.getMultiBufferSource(),event.getPackedLight(),(AbstractClientPlayer)player);
        }
    }

    private static float lerpAngle(float from, float to, float amount) {
        return from + Mth.wrapDegrees(to - from) * amount;
    }

    private static void aim(Player player, Rotations old, Gesture g, float partial) {
        var eye = player.getEyePosition(partial);
        var target = g.motion.point(g.level);
        var delta = target.subtract(eye);
        double horizontal = Math.hypot(delta.x, delta.z);
        if (horizontal < .03 && Math.abs(delta.y) < .03) return;
        float amount = hold(g, partial);
        float yaw = (float) (Math.atan2(-delta.x, delta.z) * 180 / Math.PI);
        float pitch = (float) (-Math.atan2(delta.y, horizontal) * 180 / Math.PI);
        float t=g.progress(partial);
        if (g.motion.verb().equals("eat")) {
            float finish=switch(g.motion.style()){
                case KitchenMotion.STYLE_DRINK -> -28;
                case KitchenMotion.STYLE_SLURP -> 23+5*Mth.sin(8*Mth.PI*t);
                case KitchenMotion.STYLE_PICK -> 6;
                default -> 10*Mth.sin(8*Mth.PI*t);
            };
            pitch=Mth.lerp(eatMove(g,t),pitch,finish);
        } else if(g.motion.style()==KitchenMotion.STYLE_PICK) pitch+=14*Mth.sin(2*Mth.PI*t);
        float body = lerpAngle(old.body, yaw, amount * .7f);
        float head = lerpAngle(old.head, yaw, amount);
        float x = Mth.lerp(amount, old.x, pitch);
        player.setXRot(x);
        player.xRotO = x;
        player.yHeadRot = player.yHeadRotO = head;
        player.yBodyRot = player.yBodyRotO = body;
    }

    private static boolean showBite(Gesture g, float partial) {
        float t = g.progress(partial);
        return g.bite!=null && t>.15 && t<.86;
    }

    @SubscribeEvent
    public static void player(RenderPlayerEvent.Pre event) {
        var player = event.getEntity();
        var g = gesture(player.getId());
        if (g == null || player.isSpectator()) return;
        var old = rotations.get(player);
        if (old == null) {
            old = new Rotations(player.getXRot(), player.xRotO, player.yHeadRot, player.yHeadRotO, player.yBodyRot, player.yBodyRotO);
            rotations.put(player, old);
        }
        aim(player, old, g, event.getPartialTick());
        boolean right = physicalArm(player,g.motion.hand()) == HumanoidArm.RIGHT;
        float t=g.progress(event.getPartialTick());
        boolean pan=KitchenMotion.panGesture(g.motion.verb());
        var pose = g.motion.verb().equals("eat") && eatMove(g,t) > .62 ? ArmPose.TOOT_HORN : pan?ArmPose.ITEM:ArmPose.SPYGLASS;
        if(g.motion.tipping()||g.motion.style()==KitchenMotion.STYLE_PICK && t<.23f)pose=ArmPose.ITEM;
        var model = event.getRenderer().getModel();
        if (right) model.rightArmPose = pose;
        else model.leftArmPose = pose;
        boolean two=twoHands(g.motion.verb());
        var offhand=g.motion.hand()==InteractionHand.MAIN_HAND?player.getOffhandItem():player.getMainHandItem();
        boolean suitable=offhand.isEmpty()||MeasureTools.isTool(offhand)||KitchenTools.cloth(offhand);
        if(!pan&&usesSupport(g.motion.verb())&&suitable&&t>.08&&t<.94){
            var support=two?pose:ArmPose.SPYGLASS;
            if (right) model.leftArmPose = support;
            else model.rightArmPose = support;
        }
    }

    @SubscribeEvent
    public static void player(RenderPlayerEvent.Post event) {
        var player = event.getEntity();
        var g = gesture(player.getId());
        if(!player.isSpectator())for(var hand:HANDS){
            var utensil=player.getItemInHand(hand);
            boolean eating=g!=null&&hand==g.motion.hand()&&showBite(g,event.getPartialTick());
            var portion=eating?g.bite:KitchenRenderer.portion(utensil);
            if(portion==null)continue;
            float partial = event.getPartialTick();
            var arm = physicalArm(player,hand);
            boolean left = arm == HumanoidArm.LEFT;
            var poses = event.getPoseStack();
            poses.pushPose();
            float scale = player.getScale();
            poses.scale(scale, scale, scale);
            poses.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot)));
            poses.scale(-1, -1, 1);
            poses.scale(.9375f, .9375f, .9375f);
            poses.translate(0, -1.501, 0);
            event.getRenderer().getModel().translateToHand(arm, poses);
            poses.mulPose(Axis.XP.rotationDegrees(-90));
            poses.mulPose(Axis.YP.rotationDegrees(180));
            poses.translate((left ? -1 : 1) / 16f, .125, -.625);
            if(!utensil.isEmpty()){
                var context=left?ItemDisplayContext.THIRD_PERSON_LEFT_HAND:ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
                Minecraft.getInstance().getItemRenderer().getModel(utensil,player.level(),player,player.getId()+context.ordinal())
                    .applyTransform(context,poses,left);
                var tip=modelTip(utensil);
                poses.translate(tip.x,tip.y,.045);
            }
            if(HandWork.loaded(utensil))poses.scale(2,2,2);
            portion.draw(poses,event.getMultiBufferSource(),event.getPackedLight());
            poses.popPose();
        }
        var old = rotations.remove(player);
        if (old != null) restore(player, old);
    }

    private static void restore(Player player, Rotations old) {
        player.setXRot(old.x);
        player.xRotO = old.xO;
        player.yHeadRot = old.head;
        player.yHeadRotO = old.headO;
        player.yBodyRot = old.body;
        player.yBodyRotO = old.bodyO;
    }

    private static void armTransform(PoseStack poses, int side, float equip) {
        poses.translate(side * .64f, -.6f - .6f * equip, -.72f);
        poses.mulPose(Axis.YP.rotationDegrees(side * 45));
        poses.translate(-side, 3.6, 3.5);
        poses.mulPose(Axis.ZP.rotationDegrees(side * 120));
        poses.mulPose(Axis.XP.rotationDegrees(200));
        poses.mulPose(Axis.YP.rotationDegrees(side * -135));
        poses.translate(side * 5.6, 0, 0);
    }

    private static void renderHeldPan(RenderHandEvent event,Player player,Gesture g,ItemStack stack,HumanoidArm arm){
        boolean right=arm==HumanoidArm.RIGHT;
        int side=right?1:-1;
        float partial=event.getPartialTick(),t=g.progress(partial),a=hold(g,partial);
        float strength=(float)KitchenMotion.gesture(g.motion.cell());
        float x=0,y=0,z=0,pitch=0,roll=0;
        switch(g.motion.verb()){
            case "shake" -> {
                float turn=(float)(2*Mth.PI*(1.4+1.8*strength)*t);
                x=side*(.035f+.075f*strength)*Mth.sin(turn)*a;
                z=.022f*Mth.cos(turn)*a;
                roll=side*(5+10*strength)*Mth.sin(turn)*a;
            }
            case "tiltpan" -> {
                y=.012f*Mth.sin(Mth.PI*t)*a;
                roll=side*(22+48*strength)*a;
                pitch=-7*a;
            }
            case "flick" -> {
                float lift=Mth.sin(Mth.PI*t);
                y=(.035f+.09f*strength)*lift*a;
                z=-(.025f+.06f*strength)*lift*a;
                pitch=-(12+36*strength)*lift*a;
                roll=side*5*a;
            }
        }
        var poses=event.getPoseStack();
        poses.translate(side*.56+x,-.52-.6f*event.getEquipProgress()+y,-.72+z);
        poses.mulPose(Axis.XP.rotationDegrees(pitch));
        poses.mulPose(Axis.ZP.rotationDegrees(roll));
        Minecraft.getInstance().gameRenderer.itemInHandRenderer.renderItem(player,stack,
                right?ItemDisplayContext.FIRST_PERSON_RIGHT_HAND:ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                !right,poses,event.getMultiBufferSource(),event.getPackedLight());
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent event) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if(player==null||player.isScoping())return;
        var g=gesture(player.getId());
        boolean pouring=player.isUsingItem()&&player.isShiftKeyDown()&&Carry.continuousPourer(player.getUseItem());
        if(player.isUsingItem()&&!pouring)return;
        var stack = event.getItemStack();
        boolean main=event.getHand()==InteractionHand.MAIN_HAND;
        if(main&&pouring){
            event.setCanceled(true);
            var poses=event.getPoseStack();
            boolean right=player.getMainArm()==HumanoidArm.RIGHT;
            int side=right?1:-1;
            float reach=smooth(Math.min(1,(player.getTicksUsingItem()+event.getPartialTick())/6f));
            float degrees=Carry.angle(player)*reach;
            poses.pushPose();
            // Align the low lip, not the centre, with the top of the world-space stream.
            var lip=g!=null&&g.motion.verb().equals("pour")?cameraPoint(goal(g,event.getPartialTick())):new Vec3(0,.21,-.72);
            poses.translate(Mth.lerp(reach,side*.56,lip.x+side*.16),Mth.lerp(reach,-.52,lip.y+.23),-.72-.28*reach);
            float scale=1-.18f*reach;
            poses.scale(scale,scale,scale);
            poses.mulPose(Axis.ZP.rotationDegrees(side*degrees));
            if(stack.is(CookingMod.DISH.get()))poses.translate(side*.1875*reach,-.32*reach,.125*reach);
            mc.gameRenderer.itemInHandRenderer.renderItem(player,stack,
                right?ItemDisplayContext.FIRST_PERSON_RIGHT_HAND:ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                !right,poses,event.getMultiBufferSource(),event.getPackedLight());
            poses.popPose();
            return;
        }
        if(main){
            var wait=pending.get(player.getId());
            if(wait!=null&&!wait.vessel.isEmpty()&&wait.vessel.is(player.getMainHandItem().getItem())){
                event.setCanceled(true);
                var poses=event.getPoseStack();
                boolean right=player.getMainArm()==HumanoidArm.RIGHT;
                poses.pushPose();
                poses.translate(right?.56:-.56,-.52,-.72);
                mc.gameRenderer.itemInHandRenderer.renderItem(player,wait.vessel,
                        right?ItemDisplayContext.FIRST_PERSON_RIGHT_HAND:ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                        !right,poses,event.getMultiBufferSource(),event.getPackedLight());
                poses.popPose();
                return;
            }
            if(g==null||!g.motion.tipping())
                lastVessel=stack.is(CookingMod.DISH.get())||stack.is(Worktops.block("cutting_board").asItem())?stack:ItemStack.EMPTY;
        }
        if((Carry.loaded(stack)||HandWork.loaded(stack))&&(g==null||event.getHand()!=g.motion.hand())){
            var portion=KitchenRenderer.portion(stack);
            if(portion==null)return;
            event.setCanceled(true);
            var pose=event.getPoseStack();
            pose.pushPose();
            renderAlignedItem(event,player,stack,physicalArm(player,event.getHand()),Vec3.ZERO,new Quaternionf(),0,false);
            pose.popPose();
            return;
        }
        if (g == null) return;
        boolean decant=g.motion.verb().equals("pour")&&Carry.continuousPourer(player.getMainHandItem());
        if(g.motion.tipping()||decant){
            if(!main)return;
            var held=player.getMainHandItem();
            boolean board=g.motion.verb().equals("slide");
            if(!decant&&!held.is(board?Worktops.block("cutting_board").asItem():CookingMod.DISH.get()))return;
            event.setCanceled(true);
            float partial=event.getPartialTick(),t=g.progress(partial),reach=hold(g,partial);
            float tilt=smooth(Mth.clamp((t-.16f)/.29f,0,1))*smooth(Mth.clamp((.89f-t)/.22f,0,1));
            boolean right=player.getMainArm()==HumanoidArm.RIGHT;
            int side=right?1:-1;
            var aim=cameraPoint(g.motion.point(g.level));
            var poses=event.getPoseStack();
            poses.pushPose();
            float cx=side*(board?-.25f:-.1875f),cy=board?.23f:.3f,cz=board?-.24f:-.13f;
            poses.translate(Mth.lerp(reach,side*.56+cx,aim.x+side*(.32-.14*tilt)),
                    Mth.lerp(reach,-.52+cy,aim.y+.09+.235*tilt),Mth.lerp(reach,-.72+cz,-.94));
            float scale=1-.29f*reach;
            poses.scale(scale,scale,scale);
            poses.mulPose(Axis.ZP.rotationDegrees(side*(board?42:62)*tilt));
            poses.mulPose(Axis.XP.rotationDegrees(12*tilt));
            poses.translate(-cx,-cy,-cz);
            var vessel=t<.30f&&g.sample.is(held.getItem())?g.sample:held;
            mc.gameRenderer.itemInHandRenderer.renderItem(player,vessel,
                    right?ItemDisplayContext.FIRST_PERSON_RIGHT_HAND:ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                    !right,poses,event.getMultiBufferSource(),event.getPackedLight());
            poses.popPose();
            return;
        }

        var arm=physicalArm(player,event.getHand());
        boolean right=arm==HumanoidArm.RIGHT;
        int side=right?1:-1;
        float partial=event.getPartialTick();
        boolean two=twoHands(g.motion.verb());
        float reach=hold(g,partial);
        var poses=event.getPoseStack();
        var buffers=event.getMultiBufferSource();

        if(KitchenMotion.panGesture(g.motion.verb())){
            if(panItem(stack)){
                event.setCanceled(true);
                poses.pushPose();
                renderHeldPan(event,player,g,stack,arm);
                poses.popPose();
            }else if(!main&&stack.isEmpty()){
                // The free hand steadies the rim at high intensity without blocking the pan.
                if(KitchenMotion.gesture(g.motion.cell())<.45||reach<.08)return;
                event.setCanceled(true);
                poses.pushPose();
                var rim=cameraPoint(g.motion.point(g.level)).add(side*.11,-.02,.06);
                renderBareArm(event,player,arm,rim,reach*.7f,false);
                poses.popPose();
            }
            return;
        }

        boolean support=event.getHand()!=g.motion.hand();
        if(!support&&stack.isEmpty()&&g.motion.verb().equals("place"))stack=g.sample;
        if(stack.getItem() instanceof MapItem||stack.getItem() instanceof CrossbowItem)return;
        if(support&&(!usesSupport(g.motion.verb())||!stack.isEmpty()&&!MeasureTools.isTool(stack)&&!KitchenTools.cloth(stack)))return;

        var stroke=stroke(g,partial);
        var goal=cameraPoint(goal(g,partial)).add(side*stroke.across,stroke.up,-stroke.forward);
        if(support)goal=supportPoint(goal,side,two);
        float amount=reach*(support?(two?1:.62f):1);
        if(support&&stack.isEmpty()&&amount<.03)return;
        var facing=orientation(g,partial,stroke,side,support);
        event.setCanceled(true);
        poses.pushPose();
        if(stack.isEmpty()){
            renderBareArm(event,player,arm,goal,amount,two);
        }else{
            renderAlignedItem(event,player,stack,arm,goal,facing,amount,!support&&g.motion.verb().equals("pour"));
        }
        poses.popPose();
        if(!support&&showBite(g,partial)){
            poses.pushPose();
            poses.translate(goal.x,goal.y,goal.z);
            poses.mulPose(facing);
            poses.scale(.55f,.55f,.55f);
            poses.translate(0,-.06,0);
            g.bite.draw(poses,buffers,event.getPackedLight());
            poses.popPose();
        }
    }
}
