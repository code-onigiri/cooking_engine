package cooking.engine;

import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

final class Husbandry {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, "cooking_engine");
    private static final DeferredRegister.Items EGGS = DeferredRegister.createItems("cooking_engine");

    static final DeferredHolder<EntityType<?>, EntityType<Cattle>> CATTLE = breed("wagyu", Cattle::new, .9F, 1.4F, 0x352925, 0xc3966d);
    static final DeferredHolder<EntityType<?>, EntityType<Swine>> PIG = breed("porker", Swine::new, .9F, .9F, 0x443735, 0xffdcc0);
    static final DeferredHolder<EntityType<?>, EntityType<Swine>> BOAR = breed("boar", Swine::new, .9F, .9F, 0x784a2f, 0xd3a66d);
    static final DeferredHolder<EntityType<?>, EntityType<Fowl>> HEN = breed("hen", Fowl::new, .4F, .7F, 0xbd5e27, 0xf8d693);
    static final DeferredHolder<EntityType<?>, EntityType<Fowl>> AIGAMO = breed("aigamo", Fowl::new, .4F, .7F, 0x21634d, 0xb08a5d);
    static final DeferredHolder<EntityType<?>, EntityType<Fowl>> DUCK = breed("duck", Fowl::new, .4F, .7F, 0xf8eed3, 0xe59726);
    static final DeferredHolder<EntityType<?>, EntityType<Fowl>> TURKEY = breed("turkey", Fowl::new, .4F, .7F, 0x392c31, 0xc73d32);
    static final DeferredHolder<EntityType<?>, EntityType<Fowl>> QUAIL = breed("quail", Fowl::new, .4F, .7F, 0x805335, 0xe8ca8e);
    static final DeferredHolder<EntityType<?>, EntityType<Fowl>> GUINEA_FOWL = breed("guinea_fowl", Fowl::new, .4F, .7F, 0x34394a, 0xe5e5dc);

    static final DeferredHolder<EntityType<?>, EntityType<Cattle>> JERSEY = breed("jersey", Cattle::new, .9F, 1.4F, 0xab703e, 0xecd3aa);
    static final DeferredHolder<EntityType<?>, EntityType<Swine>> SPOTTED = breed("spotted", Swine::new, .9F, .9F, 0xe2a08b, 0x42373b);
    static final DeferredHolder<EntityType<?>, EntityType<Fowl>> PHEASANT = breed("pheasant", Fowl::new, .4F, .7F, 0x22584f, 0xa36032);

    private static <T extends Animal> DeferredHolder<EntityType<?>, EntityType<T>> breed(
            String name, EntityType.EntityFactory<T> factory, float width, float height, int coat, int spots) {
        String id = "herd_" + name;
        var type = TYPES.register(id, key -> EntityType.Builder.of(factory, MobCategory.CREATURE)
                .sized(width, height).clientTrackingRange(10).build(key.toString()));
        EGGS.register(id + "_spawn_egg", () -> new DeferredSpawnEggItem(type, coat, spots, new Item.Properties()));
        return type;
    }

    static void register(IEventBus bus) {
        TYPES.register(bus);
        EGGS.register(bus);
        bus.addListener(Husbandry::attributes);
        bus.addListener(Husbandry::placements);
        NeoForge.EVENT_BUS.addListener(Husbandry::trades);
        NeoForge.EVENT_BUS.addListener(Husbandry::milk);
        NeoForge.EVENT_BUS.addListener(Husbandry::cuts);
    }

    static void items(Consumer<Item> add) {
        EGGS.getEntries().forEach(egg -> add.accept(egg.get()));
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(CATTLE.get(), Cow.createAttributes().build());
        event.put(JERSEY.get(), Cow.createAttributes().add(Attributes.SCALE, .92).build());
        event.put(PHEASANT.get(), Chicken.createAttributes().add(Attributes.SCALE, 1.08).build());
        var swine = Pig.createAttributes().build();
        event.put(PIG.get(), swine);
        event.put(SPOTTED.get(), swine);
        event.put(BOAR.get(), swine);
        var fowl = Chicken.createAttributes().build();
        event.put(HEN.get(), fowl);
        event.put(AIGAMO.get(), fowl);
        event.put(DUCK.get(), fowl);
        event.put(TURKEY.get(), fowl);
        event.put(QUAIL.get(), Chicken.createAttributes().add(Attributes.SCALE, .65).build());
        event.put(GUINEA_FOWL.get(), Chicken.createAttributes().add(Attributes.SCALE, 1.15).build());
    }

    private static void placements(RegisterSpawnPlacementsEvent event) {
        for (EntityType<? extends Animal> type : java.util.List.of(CATTLE.get(), PIG.get(), BOAR.get(), HEN.get(),
                AIGAMO.get(), DUCK.get(), TURKEY.get(), QUAIL.get(), GUINEA_FOWL.get(), JERSEY.get(), SPOTTED.get(), PHEASANT.get())) {
            event.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    Animal::checkAnimalSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        }
    }

    private static void trades(VillagerTradesEvent event) {
        if (event.getType() == VillagerProfession.FARMER) {
            items(egg -> event.getTrades().get(2).add((merchant, random) ->
                    new MerchantOffer(new ItemCost(Items.EMERALD, 8), new ItemStack(egg, 2), 4, 5, .05F)));
        }
    }

    // Vanilla goals, diet tags, age and breeding cooldowns; never cross two breeds sharing a base class.
    static final class Cattle extends Cow {
        Cattle(EntityType<? extends Cattle> type, Level level) { super(type, level); }
        @Override public boolean canMate(Animal mate) { return getType() == mate.getType() && super.canMate(mate); }
        @Override public Cattle getBreedOffspring(ServerLevel level, AgeableMob mate) { return (Cattle) getType().create(level); }
    }

    static final class Swine extends Pig {
        Swine(EntityType<? extends Swine> type, Level level) { super(type, level); }
        @Override public boolean canMate(Animal mate) { return getType() == mate.getType() && super.canMate(mate); }
        @Override public Swine getBreedOffspring(ServerLevel level, AgeableMob mate) { return (Swine) getType().create(level); }
    }

    static final class Fowl extends Chicken {
        Fowl(EntityType<? extends Fowl> type, Level level) {
            super(type, level);
            if (getScale() != 1) refreshDimensions();
        }
        @Override public boolean canMate(Animal mate) { return getType() == mate.getType() && super.canMate(mate); }
        @Override public Fowl getBreedOffspring(ServerLevel level, AgeableMob mate) { return (Fowl) getType().create(level); }

        @Override public void aiStep() {
            // Don't play the vanilla egg sound or emit a game event for non-layers.
            if (eggTime <= 1 && getType() != HEN.get() && getType() != QUAIL.get()) eggTime = 6000;
            super.aiStep();
        }

        @Override public ItemEntity spawnAtLocation(ItemLike item) {
            if (item == Items.EGG) item = Ingredients.item(getType() == QUAIL.get() ? "jp12002" : "jp12004");
            return super.spawnAtLocation(item);
        }
    }

    private static void milk(PlayerInteractEvent.EntityInteract event) {
        if (!event.getItemStack().is(Items.GLASS_BOTTLE) || !(event.getTarget() instanceof Animal animal)
                || animal.isBaby() || !animal.isAlive()) return;
        boolean goat = animal.getType() == EntityType.GOAT;
        if (!goat && !(animal instanceof Cattle)) return;
        Player player = event.getEntity();
        if (!event.getLevel().isClientSide) {
            var milk = new ItemStack(Ingredients.item(goat ? "jp13052" : "jp13003"));
            player.setItemInHand(event.getHand(), ItemUtils.createFilledResult(event.getItemStack(), player, milk));
            animal.playSound(goat ? SoundEvents.GOAT_MILK : SoundEvents.COW_MILK, 1, 1);
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        event.setCanceled(true);
    }

    private static final String[] BEEF = {"beef", "ribs", "sirloin", "lean", "jp11015", "jp11020", "jp11029", "jp11046",
            "jp11072", "jp11073", "jp11077", "jp11086", "jp11088", "jp11099"};
    private static final String[] PORK = {"pork", "belly", "ham", "jp11123", "jp11127", "jp11129", "jp11130", "jp11131", "jp11154", "jp11166"};
    private static final String[] CHICKEN = {"chicken", "thigh", "breastSkin", "jp11215", "jp11218", "jp11219", "jp11221", "jp11236"};
    private static final String[] LAMB = {"jp11201", "jp11202", "jp11203", "jp11246"};

    static String source(String id){
        if(java.util.Arrays.asList(BEEF).contains(id))return "黒毛和牛の成牛から採肉（部位はランダム）";
        if(java.util.Arrays.asList(PORK).contains(id))return "黒豚の成豚から採肉（部位はランダム）";
        if(java.util.Arrays.asList(CHICKEN).contains(id))return "赤毛鶏の成鳥から採肉（部位はランダム）";
        if(java.util.Arrays.asList(LAMB).contains(id))return "成長後半の子羊をスニークしながら倒す";
        return switch(id){
            case "jp12004" -> "赤毛鶏が産む卵を拾う";
            case "jp12002" -> "ウズラが産む卵を拾う";
            case "jp13003" -> "ジャージー牛または黒毛和牛の成牛にガラス瓶を使う";
            case "jp11209" -> "森林のキジを種で繁殖させ、成鳥から採肉";
            case "jp13052" -> "ヤギにガラス瓶を使う";
            case "jp11199","jp11200" -> "成羊をスニークしながら倒す（生肉）";
            case "jp11003" -> "成長したウサギをスニークしながら倒す（生肉）";
            case "jp11001" -> "イノシシから採肉";
            case "jp11204" -> "ヤギから採肉";
            case "jp11205" -> "合鴨から採肉";
            case "jp11206" -> "アヒルから採肉";
            case "jp11210" -> "七面鳥から採肉";
            case "jp11207" -> "ウズラから採肉";
            case "jp11240" -> "ホロホロチョウから採肉";
            case "jp11242" -> "カエルから採肉";
            default -> null;
        };
    }

    private static void cuts(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Animal animal) || !animal.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;
        var type = animal.getType();
        var random = animal.getRandom();
        String id;
        int count = 1;
        if (type == EntityType.SHEEP || type == EntityType.RABBIT) {
            // Sneak to butcher in place of vanilla meat. Preserve wool, hide and unrelated loot.
            if (!(event.getSource().getEntity() instanceof Player player) || !player.isShiftKeyDown()) return;
            if (animal.isBaby()) {
                if (type != EntityType.SHEEP || animal.getAge() < -12000) return;
                id = LAMB[random.nextInt(LAMB.length)];
            } else {
                Item meat = type == EntityType.SHEEP ? Items.MUTTON : Items.RABBIT;
                if (!event.getDrops().removeIf(drop -> drop.getItem().is(meat))) return;
                id = type == EntityType.RABBIT ? "jp11003" : random.nextBoolean() ? "jp11199" : "jp11200";
            }
        } else if (animal.isBaby()) return;
        else if (type == CATTLE.get()) { id = BEEF[random.nextInt(BEEF.length)]; count = 3; }
        else if (type == PIG.get()) { id = PORK[random.nextInt(PORK.length)]; count = 2; }
        else if (type == JERSEY.get()) { id = "lean"; count = 2; }
        else if (type == SPOTTED.get()) { id = random.nextBoolean() ? "belly" : "ham"; count = 2; }
        else if (type == PHEASANT.get()) id = "jp11209";
        else if (type == BOAR.get()) { id = "jp11001"; count = 2; }
        else if (type == HEN.get()) id = CHICKEN[random.nextInt(CHICKEN.length)];
        else if (type == AIGAMO.get()) id = "jp11205";
        else if (type == DUCK.get()) id = "jp11206";
        else if (type == TURKEY.get()) id = "jp11210";
        else if (type == QUAIL.get()) id = "jp11207";
        else if (type == GUINEA_FOWL.get()) id = "jp11240";
        else if (type == EntityType.GOAT) id = "jp11204";
        else if (type == EntityType.FROG) id = "jp11242";
        else return;
        event.getDrops().add(new ItemEntity(animal.level(), animal.getX(), animal.getY(), animal.getZ(),
                new ItemStack(Ingredients.item(id), count)));
    }
}
