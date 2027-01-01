package cooking.engine;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.tags.ItemTags;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.registries.DeferredItem;

final class KitchenTools extends Item {
    private static final Map<String,DeferredItem<KitchenTools>> tools=new LinkedHashMap<>();
    private final String name;
    private static final String MODE="cooking_engine:task";
    final List<String> tasks;

    private KitchenTools(String name){
        super(new Item.Properties().stacksTo(1));
        this.name=name;
        tasks=switch(name){
            case "santoku" -> knifeTasks("切る","刻む","輪切り","千切り");
            case "chef_knife" -> knifeTasks("切る","薄削り","乱切り","千切り");
            case "deba" -> List.of("三枚おろし","骨抜き","身・骨・皮を見分ける","皮を引く");
            case "cleaver" -> List.of("叩き切る","叩き伸ばす","筋・脂・骨を見分ける","脂身を切り分ける","骨を外す");
            case "bread_knife" -> List.of("二等分","三等分");
            case "table_knife" -> List.of("二等分","筋切り");
            case "peeler" -> List.of("皮むき","薄削り");
            case "chopsticks_cook" -> List.of("炒める","裏返す","固めに茹でる","柔らかく茹でる");
            case "wooden_spatula" -> List.of("炒める","裏返す","衣を付ける","焦げ付きをこそげる");
            case "turner" -> List.of("裏返す","鍋を振る");
            case "whisk" -> List.of("泡立てる","乳化する","静置して油水分離","割った卵を黄身と白身に分ける");
            case "rubber_spatula" -> List.of("混ぜる","折り込む");
            case "rolling_pin" -> List.of("麺棒 1mm","こねる","布で休ませる 20℃/4℃","発酵 32℃/28℃","混ぜる","折り込む");
            case "sushi_mat" -> List.of("巻く","三角に握る");
            case "cutter" -> List.of("丸く抜く","穴を開ける");
            case "mortar" -> List.of("すりおろす","つぶす");
            case "pestle" -> List.of("つぶす","すりおろす");
            case "small_ladle","ladle","large_ladle" -> {
                int g=ladleGrams(name);
                yield List.of("すくう "+g+" g","すくう "+g/2+" g");
            }
            case "tongs" -> List.of("一切れつかむ","取り分ける 30 g");
            case "strainer" -> List.of("こし取る 120 g","こし取る 60 g");
            case "rice_paddle" -> List.of("よそう 100 g","よそう 50 g");
            case "chopsticks","fork","spoon","ramen_spoon" -> List.of("食べる","持ち上げる");
            default -> throw new IllegalArgumentException(name);
        };
    }
    static int ladleGrams(String name){
        return switch(name){case "small_ladle" -> 20;case "large_ladle" -> 120;default -> 60;};
    }
    static void register(){
        for(String id:("santoku chef_knife deba cleaver bread_knife peeler chopsticks_cook wooden_spatula whisk rubber_spatula "
                +"rolling_pin sushi_mat cutter mortar pestle small_ladle ladle large_ladle tongs strainer rice_paddle chopsticks fork table_knife spoon ramen_spoon turner").split(" "))
            tools.put(id,CookingMod.ITEMS.register(id,()->new KitchenTools(id)));
    }
    private static List<String> knifeTasks(String first,String second,String third,String fourth){
        var tasks=new ArrayList<String>(12);
        String[] names={first,second,third,fourth};
        for(int mm=1;mm<=4;mm++)tasks.add(names[mm-1]+" / 麺"+mm+"mm幅");
        tasks.add("押し切り / 麺5mm幅");
        tasks.add("引き切り / 麺6mm幅");
        tasks.add("叩き切り / 麺7mm幅");
        for(int mm=8;mm<=12;mm++)tasks.add("麺"+mm+"mm幅");
        return List.copyOf(tasks);
    }
    static Item item(String id){return tools.get(id).get();}
    static void items(Consumer<ItemLike> add){tools.values().forEach(tool->add.accept(tool.get()));}
    static String id(ItemStack stack){return stack.getItem() instanceof KitchenTools tool?tool.name:"";}

    static int mode(ItemStack stack){
        if(!(stack.getItem() instanceof KitchenTools tool))return 0;
        var data=stack.get(DataComponents.CUSTOM_DATA);
        if(data==null||!data.contains(MODE))return 0;
        int index=data.copyTag().getInt(MODE);
        return index>=0&&index<tool.tasks.size()?index:0;
    }
    String task(ItemStack stack){return SupplyGuide.local(tasks.get(mode(stack)));}
    static boolean dual(Player player){
        return player.getMainHandItem().getItem() instanceof KitchenTools&&player.getOffhandItem().getItem() instanceof KitchenTools;
    }
    static InteractionHand workingHand(Player player){
        return player.isShiftKeyDown()&&dual(player)?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND;
    }
    static int workingMode(Player player,ItemStack stack){
        int selected=mode(stack);
        return player.isShiftKeyDown()&&!dual(player)&&!stack.is(item("rolling_pin"))?(selected==0?1:0):selected;
    }
    static boolean strokeMode(int mode){return mode==0||mode>=4&&mode<=6;}

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        var main=player.getItemInHand(hand);
        if(hand!=InteractionHand.MAIN_HAND||player.pick(player.blockInteractionRange(),1,false).getType()!=HitResult.Type.MISS)
            return InteractionResultHolder.pass(main);
        var stack=player.getItemInHand(workingHand(player));
        var tool=(KitchenTools)stack.getItem();
        if(!level.isClientSide&&!player.isSpectator()&&(stack==main||!player.getCooldowns().isOnCooldown(tool))){
            if(Carry.loaded(stack)){
                player.displayClientMessage(SupplyGuide.translated("移し先の器を右クリックしてください"),true);
            }else{
                var tasks=tool.tasks;
                int next=Math.floorMod(mode(stack)+(player.isShiftKeyDown()&&!dual(player)?-1:1),tasks.size());
                CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->tag.putInt(MODE,next));
                player.displayClientMessage(stack.getHoverName().copy().append("  ・  ").append(SupplyGuide.translated(tasks.get(next))).append("  "+(next+1)+"/"+tasks.size()),true);
            }
            player.getCooldowns().addCooldown(tool,6);
        }
        return InteractionResultHolder.sidedSuccess(main,level.isClientSide);
    }

    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
        lines.add(Component.literal("作業： "+task(stack)).withColor(0xF5C577));
        lines.add(SupplyGuide.translated("空中で右クリック：切り替え").withColor(0xAAAAAA));
    }

    static String target(CurryModel.Meal meal,int x,int z){
        return target(meal,x,z,31);
    }
    static String target(CurryModel.Meal meal,int x,int z,int height){
        String token="";
        int top=0;
        for(var b:meal.blocks())if(b.token()!=null&&b.y()<=height&&b.y()+b.h()>top&&x>=b.x()&&x<b.x()+b.w()&&z>=b.z()&&z<b.z()+b.d()){
            token=b.token();top=b.y()+b.h();
        }
        return token;
    }

    // Vanilla repeats useOn while held, with a fresh hit and permission check each time.
    @Override public InteractionResult useOn(UseOnContext context){
        var level=context.getLevel();var player=context.getPlayer();var pos=context.getClickedPos();
        if(player==null||context.getHand()!=InteractionHand.MAIN_HAND||!(level.getBlockEntity(pos) instanceof KitchenEntity kitchen))
            return InteractionResult.PASS;
        if(kitchen.getBlockState().getBlock() instanceof CabinetBlock)return InteractionResult.PASS;
        if(Worktops.special(player,kitchen))return InteractionResult.sidedSuccess(level.isClientSide);
        boolean rim=context.getClickedFace().getAxis().isHorizontal()&&Worktops.burner(Worktops.id(kitchen.getBlockState()));
        if(!rim&&context.getClickedFace()!=Direction.UP)return InteractionResult.PASS;
        // The server sends a targeted gesture. Don't start a vanilla attack swing first.
        if(level.isClientSide)return InteractionResult.CONSUME;
        if(!kitchen.allowed(player))return InteractionResult.FAIL;
        var food=rim?null:FoodHit.at(kitchen,context.getClickLocation());
        kitchen=food==null?DishLayout.pick(kitchen,context.getClickLocation()):food.dish();
        if(!kitchen.allowed(player))return InteractionResult.FAIL;
        var hand=workingHand(player);
        var stack=player.getItemInHand(hand);
        // Vanilla already checked the initiating hand, not the alternate utensil.
        if(!(stack.getItem() instanceof KitchenTools tool)||hand==InteractionHand.OFF_HAND&&player.getCooldowns().isOnCooldown(tool))return InteractionResult.FAIL;
        int local=rim?16+32*16:food==null?kitchen.cell(context.getClickLocation()):food.cell();
        return tool.work(player,kitchen,hand,stack,local,food);
    }
    private InteractionResult work(Player player,KitchenEntity kitchen,InteractionHand hand,ItemStack stack,int local,FoodHit food){
        var level=player.level();
        int x=local&31,z=local>>5&31;
        String motion;
        try{
            switch(name){
                case "small_ladle","ladle","large_ladle","tongs","strainer","rice_paddle" -> {
                    motion=Carry.loaded(stack)?(name.endsWith("ladle")?"pour":"place"):"scoop";
                    if(!Carry.use(kitchen,player,x,z,food==null?31:food.y(),food==null?null:food.token(),hand))return InteractionResult.FAIL;
                    player.getCooldowns().addCooldown(this,10);
                }
                default -> {
                    var meal=kitchen.meal();
                    if(meal.snapshot().activeMg()==0)return InteractionResult.FAIL;
                    String token=food==null?target(meal,x,z):food.token();
                    boolean across=player.getDirection().getAxis()==Direction.Axis.Z;
                    boolean shiftKey=player.isShiftKeyDown()&&!dual(player);
                    int mode=workingMode(player,stack);
                    // Stirring works on the entire pan, including when the blade lands between pieces.
                    if(token.isEmpty()&&mode==0&&Worktops.burner(Worktops.id(kitchen.getBlockState()))
                            &&(name.equals("wooden_spatula")||name.equals("chopsticks_cook")))
                        token=meal.snapshot().parts().getFirst().token();
                    boolean slice=(name.equals("santoku")||name.equals("chef_knife"))&&strokeMode(mode);
                    if(slice)for(var part:meal.snapshot().parts())if(part.token().equals(token)){
                        slice=!Noodles529.noodle(part)&&!Material58.role(part,"dough");
                        break;
                    }
                    int angle=bladeAngle(player);
                    // A stroke opens a gap along the blade normal. Held use follows the player's movement across it.
                    Stroke stroke=null;
                    if(slice){
                        stroke=continuousStroke(kitchen,meal,player,token,x,z,angle,mode,level.getGameTime());
                        if(stroke==null)return InteractionResult.FAIL;
                        x=stroke.x();z=stroke.z();angle=stroke.angle();token=stroke.token();
                        local=x+32*z+(food==null?0:food.y()*1024);
                    }
                    boolean dining=switch(name){case "spoon","ramen_spoon","fork","chopsticks" -> true;default -> false;};
                    boolean held=dining&&meal.holding();
                    // Utensil533 tests the actual tip radius, including a last drop next to the crosshair.
                    if(!dining&&token.isEmpty())throw new IllegalArgumentException("食材の上を狙ってください");
                    String line=held?(shiftKey?"return":"swallow"):command(meal,token,x,z,mode,across,shiftKey,cloth(player.getOffhandItem()),angle);
                    if(food!=null&&(line.startsWith("pluck ")||line.startsWith("pierce ")||line.startsWith("spoon ")))line+=" "+food.y();
                    if(line.startsWith("pluck ")||line.startsWith("pierce "))line+=" grip";
                    if(line.startsWith("boil ")&&(!kitchen.heating||!Worktops.burner(Worktops.id(kitchen.getBlockState()))))
                        throw new IllegalArgumentException("コンロで加熱中にのみ茹でられます");
                    if(!kitchen.perform(player,kitchen.version(),line))return InteractionResult.FAIL;
                    if(slice){
                        rememberBlade(kitchen,player,stroke,mode,level.getGameTime());
                        if(stroke.spacing()>0)
                            player.displayClientMessage(Component.literal(sliceLabel(stroke.spacing())+" ・ 間隔 "+(Math.round(stroke.spacing()*10)/10.)+"マス ・ 刃 "+Math.floorMod(angle,180)+"°"),true);
                        player.getCooldowns().addCooldown(this,6);
                    }
                    if(dining&&mode==0&&meal.holding())kitchen.perform(player,kitchen.version(),"swallow");
                    // Manual lift stays raised. A completed slurp leaves only the animated utensil.
                    if(line.startsWith("slurp ")&&meal.revision()<512&&meal.qualityBlocks().stream().anyMatch(Noodles529::tool)){
                        kitchen.shared().shape(player.getStringUUID(),kitchen.version(),"settle");
                        kitchen.sync();
                    }
                    var words=line.split(" ");
                    motion=switch(words[0]){
                        case "prep" -> name.equals("whisk")?"scoop":"cut";
                        case "section","knife","carve","divide","noodle","anatomy" -> "cut";
                        case "stir","mix","whisk","blend","batter" -> "stir";
                        case "spatula" -> words[2].equals("flip")?"flip":"stir";
                        case "flip","turn","pan","tongs" -> "flip";
                        case "return" -> "place";
                        case "pluck","pierce","spoon" -> meal.holding()?"scoop":"eat";
                        case "swallow","slurp","eat" -> "eat";
                        case "knead" -> words[words.length-1].equals("1")?"stir":"knead";
                        case "dough" -> words.length>2&&words[2].equals("rest")?"rest":words.length>2&&words[2].equals("fold")?"fold":"knead";
                        case "proof" -> "proof";
                        case "rollingpin" -> "roll";
                        default -> "knead";
                    };
                    if(slice&&motion.equals("cut"))local=KitchenMotion.withCut(local,angle,mode);
                    else if(name.equals("cleaver")&&motion.equals("cut"))local=KitchenMotion.withCut(local,angle,6);
                }
            }
        }catch(IllegalArgumentException|IllegalStateException e){
            player.displayClientMessage(Component.translatable("message.cooking_engine.cannot_cook",SupplyGuide.translated(String.valueOf(e.getMessage()))),true);
            return InteractionResult.FAIL;
        }
        if(motion.equals("stir"))player.getCooldowns().addCooldown(this,20);
        Hygiene.soil(stack);
        KitchenMotion.play(player,kitchen,motion,local,hand);
        return InteractionResult.CONSUME;
    }

    /** Blade direction in plate plan coordinates: dx=cos(degrees), dz=sin(degrees), snapped to axes within 4°. */
    static int bladeAngle(Player player){
        double yaw=Math.toRadians(player.getYRot());
        double deg=Math.toDegrees(Math.atan2(Math.cos(yaw),-Math.sin(yaw)));
        deg=(deg%360+360)%360;
        for(int axis=0;axis<360;axis+=90){
            double d=Math.abs(deg-axis);
            if(d>180)d=360-d;
            if(d<=4){deg=axis;break;}
        }
        return (int)Math.round(deg)%360;
    }

    /** Normal of a blade line, used by both the server stroke and the client HUD. */
    static double bladeNormalX(int degrees){return Math.sin(Math.toRadians(degrees));}
    static double bladeNormalZ(int degrees){return -Math.cos(Math.toRadians(degrees));}
    /** Signed plate-cell displacement along the blade normal. Positive follows the normal. */
    static double bladeSpacingCells(int fromCell,int toCell,int degrees){
        return ((toCell&31)-(fromCell&31))*bladeNormalX(degrees)+((toCell>>5&31)-(fromCell>>5&31))*bladeNormalZ(degrees);
    }
    /** Japanese HUD label for the thickness produced by a continuous stroke. */
    static String sliceLabel(double spacingCells){
        int cells=(int)Math.max(1,Math.round(Math.abs(spacingCells)));
        return cells<=1?"千切り":cells<=2?"薄切り":cells>=5?"厚切り":"並切り";
    }

    private static final class Blade {
        KitchenEntity kitchen;String token;ItemStack knife;int mode,x,z,sign,base;
        double nx,nz,q;
        long until;
    }
    private record Stroke(int x,int z,int angle,String token,int sign,double spacing){}
    private static final Map<Player,Blade> blades=new WeakHashMap<>();

    private static boolean partExists(CurryModel.Meal meal,String token){
        for(var p:meal.snapshot().parts())if(p.token().equals(token))return true;
        return false;
    }
    private static boolean crossesToken(CurryModel.Meal meal,String token,int px,int pz,double nx,double nz){
        var seen=new BitSet(32768);
        boolean positive=false,negative=false;
        for(var block:meal.blocks()){
            if(!token.equals(block.token()))continue;
            for(int xx=block.x();xx<block.x()+block.w();xx++)for(int zz=block.z();zz<block.z()+block.d();zz++)for(int yy=block.y();yy<block.y()+block.h();yy++){
                int cell=yy*1024+zz*32+xx;
                if(seen.get(cell))continue;
                seen.set(cell);
                if((xx-px)*nx+(zz-pz)*nz>1e-9)positive=true;else negative=true;
                if(positive&&negative)return true;
            }
        }
        return false;
    }
    private static int smallerSideSign(CurryModel.Meal meal,String token,int px,int pz,double nx,double nz){
        var seen=new BitSet(32768);
        int positive=0,negative=0;
        for(var block:meal.blocks()){
            if(!token.equals(block.token()))continue;
            for(int xx=block.x();xx<block.x()+block.w();xx++)for(int zz=block.z();zz<block.z()+block.d();zz++)for(int yy=block.y();yy<block.y()+block.h();yy++){
                int cell=yy*1024+zz*32+xx;
                if(seen.get(cell))continue;
                seen.set(cell);
                if((xx-px)*nx+(zz-pz)*nz>1e-9)positive++;else negative++;
            }
        }
        return positive>negative?-1:1;
    }
    private static Stroke freshStroke(CurryModel.Meal meal,String token,int x,int z,int base,double nx,double nz){
        int sign=smallerSideSign(meal,token,x,z,nx,nz);
        return new Stroke(x,z,Math.floorMod(base+(sign<0?180:0),360),token,sign,0);
    }

    /** Continue the same physical piece while held. Movement of the aimed cell across the blade normal sets slice spacing. */
    private static Stroke continuousStroke(KitchenEntity kitchen,CurryModel.Meal meal,Player player,String token,int x,int z,int degrees,int mode,long now){
        int base=Math.floorMod(degrees,180);
        double nx=bladeNormalX(base),nz=bladeNormalZ(base);
        var last=blades.get(player);
        boolean resume=last!=null&&last.kitchen==kitchen&&last.knife==player.getItemInHand(workingHand(player))
            &&last.mode==mode&&last.until>=now&&last.base==base&&partExists(meal,last.token);
        if(resume){
            double q=x*nx+z*nz,delta=q-last.q;
            if(Math.abs(delta)>=.45){
                int sign=delta>0?-1:1;
                int angle=Math.floorMod(base+(sign<0?180:0),360);
                if(crossesToken(meal,last.token,x,z,sign*nx,sign*nz))
                    return new Stroke(x,z,angle,last.token,sign,Math.abs(delta));
            }else{
                int sx=(int)Math.round(last.sign*last.nx),sz=(int)Math.round(last.sign*last.nz);
                int px=last.x-sx,pz=last.z-sz;
                if(px>=0&&px<32&&pz>=0&&pz<32&&crossesToken(meal,last.token,px,pz,last.sign*last.nx,last.sign*last.nz)){
                    double spacing=Math.abs((px-last.x)*last.nx+(pz-last.z)*last.nz);
                    return new Stroke(px,pz,Math.floorMod(base+(last.sign<0?180:0),360),last.token,last.sign,spacing);
                }
            }
            int[] next=followBlade(meal,x,z,degrees);
            if(next==null)return null;
            x=next[0];z=next[1];
            token=target(meal,x,z);
        }
        if(token.isEmpty())return null;
        return freshStroke(meal,token,x,z,base,nx,nz);
    }
    private static void rememberBlade(KitchenEntity kitchen,Player player,Stroke stroke,int mode,long now){
        var blade=blades.computeIfAbsent(player,p->new Blade());
        int base=Math.floorMod(stroke.angle(),180);
        blade.kitchen=kitchen;blade.token=stroke.token();blade.mode=mode;blade.x=stroke.x();blade.z=stroke.z();blade.sign=stroke.sign();blade.base=base;
        blade.nx=bladeNormalX(base);blade.nz=bladeNormalZ(base);blade.q=stroke.x()*blade.nx+stroke.z()*blade.nz;
        blade.knife=player.getItemInHand(workingHand(player));
        blade.until=now+10;
    }

    // Nearest cuttable food across the opened gap, preferring the side the blade pushed away.
    private static int[] followBlade(CurryModel.Meal meal,int x,int z,int degrees){
        var top=new String[1024];
        var high=new int[1024];
        for(var block:meal.blocks()){
            if(block.token()==null)continue;
            for(int xx=block.x();xx<block.x()+block.w();xx++)for(int zz=block.z();zz<block.z()+block.d();zz++){
                int cell=xx+32*zz;
                if(block.y()+block.h()>high[cell]){high[cell]=block.y()+block.h();top[cell]=block.token();}
            }
        }
        double rad=Math.toRadians(degrees);
        double nx=Math.sin(rad),nz=-Math.cos(rad);
        int best=-1;double bestScore=Double.MAX_VALUE;
        for(int dz=-8;dz<=8;dz++)for(int dx=-8;dx<=8;dx++){
            if(dx==0&&dz==0)continue;
            int a=x+dx,b=z+dz;
            if(a<0||a>31||b<0||b>31||top[a+32*b]==null||!crosses(top,top[a+32*b],a,b,nx,nz))continue;
            double dist=Math.sqrt(dx*dx+dz*dz),along=(dx*nx+dz*nz)/dist;
            double score=dist-(along>0?2*along:0);
            if(score<bestScore){bestScore=score;best=a+32*b;}
        }
        return best<0?null:new int[]{best&31,best>>5};
    }
    // The follow-up plane must actually cross the token: cells of it on both sides.
    private static boolean crosses(String[] top,String token,int px,int pz,double nx,double nz){
        boolean positive=false,negative=false;
        for(int i=0;i<1024;i++){
            if(!token.equals(top[i]))continue;
            if((i%32-px)*nx+(i/32-pz)*nz>1e-9)positive=true;else negative=true;
            if(positive&&negative)return true;
        }
        return false;
    }

    private String command(CurryModel.Meal meal,String t,int x,int z,int mode,boolean across,boolean shiftKey,boolean covered,int angle){
        boolean shift=mode==1;
        return switch(name){
            case "santoku","chef_knife" -> {
                var part=meal.snapshot().parts().stream().filter(p->p.token().equals(t)).findFirst().orElseThrow();
                if(Noodles529.noodle(part)||Material58.role(part,"dough"))
                    yield "noodle "+t+" width "+(mode+1);
                if(mode>=4&&mode<=6)yield "section "+t+" stroke "+x+" "+z+" "+angle+switch(mode){
                    case 4->" push";case 5->" draw";default->" chop";
                };
                int classic=mode%4;
                if(classic==2)yield "carve "+t+(name.equals("santoku")?" round 0 3":" roll 0 3");
                if(classic==3)yield "carve "+t+" julienne "+angle+" 2";
                yield classic==1?"knife "+t+(name.equals("santoku")?" chop 4":" shave 3"):
                    "section "+t+" stroke "+x+" "+z+" "+angle;
            }
            case "deba" -> mode==2?"anatomy "+t:"prep "+t+(mode==3?" peel":shift?" debone":" fillet");
            case "cleaver" -> switch(mode){
                case 2 -> "anatomy "+t;
                case 3 -> "prep "+t+" trim";
                case 4 -> "prep "+t+" debone";
                default -> "knife "+t+(shift?" pound 3":" chop 4 cleaver 90");
            };
            case "bread_knife" -> "knife "+t+(shift?" cut 3 bread 60":" cut 2 bread 60")+(across?" x":" z");
            case "table_knife" -> shift?"prep "+t+" score":"knife "+t+" cut 2 chef 45";
            case "peeler" -> shift?"knife "+t+" shave 3":"prep "+t+" peel";
            case "chopsticks_cook" -> mode>=2?boilNoodles(meal,t,mode==2?60:180):shift?"tongs "+t+" flip":"stir "+group(meal,t)+" 1";
            case "wooden_spatula" -> switch(mode){
                case 1 -> "spatula "+t+" flip";
                case 2 -> batter(meal,t,x,z);
                case 3 -> "spatula "+t+" scrape 90";
                default -> "stir "+group(meal,t)+" 3";
            };
            case "turner" -> shift?"pan "+t+" toss 70":"spatula "+t+" flip";
            case "whisk" -> switch(mode){
                case 1 -> "whisk "+pair(meal,t)+" emulsify 60";
                case 2 -> "rest "+pair(meal,t)+" 1200";
                case 3 -> "prep "+t+" separate";
                default -> "whisk "+t+" foam 15";
            };
            case "rubber_spatula" -> shift?"spatula "+t+" fold":"mix "+x+" "+z+" 5";
            case "rolling_pin" -> switch(mode){
                case 1 -> knead(meal,t,60);
                case 2 -> rest(meal,t,shiftKey?4:20,covered);
                case 3 -> "proof "+t+" 1800 "+(shiftKey?28:32);
                case 4 -> knead(meal,t,1);
                case 5 -> "dough "+t+" fold "+(shiftKey?2:1);
                default -> "rollingpin "+t+" 1";
            };
            case "sushi_mat" -> shift?"grip "+t+" triangle":"roll "+group(meal,t);
            case "cutter" -> shift?"hole "+t+" 1":"carve "+t+" round 0 3";
            case "mortar" -> shift?"mash "+t+" 60":"grind "+t+" 80";
            case "pestle" -> shift?"grind "+t+" 45":"mash "+t+" 75";
            case "chopsticks","fork" -> {
                for(var p:meal.snapshot().parts())if(p.token().equals(t)&&Noodles529.noodle(p))
                    yield !shift?"slurp "+t+" 15":name.equals("fork")?"twirl "+t+" 2":"lift "+t+" 10";
                yield (name.equals("fork")?"pierce ":"pluck ")+x+" "+z+" 2";
            }
            case "spoon","ramen_spoon" -> "spoon "+x+" "+z+(name.equals("spoon")?" 2":" 4");
            default -> throw new IllegalStateException(name);
        };
    }
    private static String boilNoodles(CurryModel.Meal meal,String t,int seconds){
        var parts=meal.snapshot().parts();
        var liquid=parts.stream().filter(p->Noodles529.broth(p)&&p.waterMg()>.45*p.massMg()).findFirst()
            .orElseThrow(()->new IllegalArgumentException("麺を茹でる湯または汁を用意してください"));
        if(parts.stream().noneMatch(p->p.token().equals(t)&&Noodles529.noodle(p)))
            throw new IllegalArgumentException("麺を狙ってください");
        return "boil "+liquid.token()+",all "+seconds+" 100";
    }
    private static String batter(CurryModel.Meal meal,String target,int x,int z){
        var coatings=new java.util.HashSet<String>();
        var solids=new java.util.HashSet<String>();
        for(var p:meal.snapshot().parts()){
            if(Powder5214.powder(p)||Liquids511.liquid(p)&&!Liquids511.oil(p)&&!Craft59.plainWater(p))coatings.add(p.token());
            else if(!Liquids511.liquid(p)&&!p.product().equals("shell"))solids.add(p.token());
        }
        boolean coat=coatings.contains(target);
        Craft59.check(coat||solids.contains(target),"衣か具材を狙ってください");
        var candidates=coat?solids:coatings;
        String other=null;
        int best=Integer.MAX_VALUE;
        for(var b:meal.qualityBlocks())if(candidates.contains(b.token())){
            int dx=x-Math.clamp(x,b.x(),b.x()+b.w()-1),dz=z-Math.clamp(z,b.z(),b.z()+b.d()-1);
            int distance=dx*dx+dz*dz;
            if(distance<best){best=distance;other=b.token();}
        }
        Craft59.check(other!=null,"衣用の粉・卵・ソースと具材を並べてください");
        return "batter "+(coat?target+","+other:other+","+target)+" 85";
    }
    private static String pair(CurryModel.Meal meal,String t){
        var parts=meal.snapshot().parts();
        if(parts.size()!=2)throw new IllegalArgumentException("食材を2つ用意し、先に使う方を狙ってください");
        return t+","+(parts.getFirst().token().equals(t)?parts.getLast():parts.getFirst()).token();
    }
    private static String knead(CurryModel.Meal meal,String t,int work){
        var selected=new ArrayList<String>();
        boolean flour=false,liquid=false,targetDough=false,extra=false;
        for(var p:meal.snapshot().parts()){
            boolean dough=Material58.role(p,"dough");
            int kind=doughIngredient(p);
            if(t.equals(p.token())&&dough)targetDough=true;
            if(!dough&&kind>=0)extra=true;
            if(!dough&&kind<0)continue;
            flour|=dough||kind==0;liquid|=dough||kind==1;selected.add(p.token());
        }
        if(targetDough&&!extra){
            if(work==1)throw new IllegalArgumentException("既に生地です。こねるを選んでください");
            return "dough "+t+" work "+work;
        }
        if(!flour||!liquid)throw new IllegalArgumentException("小麦粉と水または卵を一つの器に用意してください");
        return "knead "+String.join(",",selected)+" "+work;
    }
    private static int doughIngredient(CookingEngine.Part p){
        if(Material58.role(p,"flour")||Material58.role(p,"wheat"))return 0;
        if(Material58.role(p,"water")||Material58.role(p,"egg")||Material58.role(p,"white")||Material58.role(p,"yolk"))return 1;
        if(Material58.role(p,"salt")||Material58.role(p,"kansui"))return 2;
        return -1;
    }
    private static String rest(CurryModel.Meal meal,String t,int celsius,boolean covered){
        if(!covered)throw new IllegalArgumentException("羊毛か羊毛カーペットを布としてオフハンドに持ってください");
        var part=meal.snapshot().parts().stream().filter(p->p.token().equals(t)).findFirst().orElseThrow();
        if(!Material58.role(part,"dough"))throw new IllegalArgumentException("こねた生地を狙ってください");
        return "dough "+t+" rest 1800 "+celsius;
    }
    static boolean cloth(ItemStack stack){
        return stack.is(ItemTags.WOOL)||stack.is(ItemTags.WOOL_CARPETS);
    }
    static void restWithCloth(KitchenEntity kitchen,Player player,Vec3 point){
        var food=FoodHit.at(kitchen,point);
        if(food!=null)kitchen=food.dish();
        else kitchen=DishLayout.pick(kitchen,point);
        var meal=kitchen.meal();
        int local=food==null?kitchen.cell(point):food.cell();
        String token=food==null?target(meal,local&31,local>>5&31):food.token();
        try{
            if(token.isEmpty())throw new IllegalArgumentException("生地の上を狙ってください");
            String line=rest(meal,token,player.isShiftKeyDown()?4:20,true);
            if(kitchen.perform(player,kitchen.version(),line))
                KitchenMotion.play(player,kitchen,"rest",local);
        }catch(IllegalArgumentException|IllegalStateException e){
            player.displayClientMessage(Component.translatable("message.cooking_engine.cannot_cook",SupplyGuide.translated(String.valueOf(e.getMessage()))),true);
        }
    }
    private static String group(CurryModel.Meal meal,String t){
        var parts=meal.snapshot().parts();
        if(parts.size()<2)throw new IllegalArgumentException("食材を2つ以上置いてください");
        var ids=new StringJoiner(",").add(t);
        for(var p:parts)if(!p.token().equals(t))ids.add(p.token());
        return ids.toString();
    }
}
