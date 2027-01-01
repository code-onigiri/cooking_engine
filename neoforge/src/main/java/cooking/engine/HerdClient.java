package cooking.engine;

import net.minecraft.client.renderer.entity.ChickenRenderer;
import net.minecraft.client.renderer.entity.CowRenderer;
import net.minecraft.client.renderer.entity.PigRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = "cooking_engine", value = Dist.CLIENT)
final class HerdClient {
    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        for (var cattle : java.util.List.of(Husbandry.CATTLE, Husbandry.JERSEY)) {
            var hide = texture(cattle.get());
            event.registerEntityRenderer(cattle.get(), context -> new CowRenderer(context) {
                @Override public ResourceLocation getTextureLocation(Cow cow) { return hide; }
            });
        }
        for (var swine : java.util.List.of(Husbandry.PIG, Husbandry.BOAR, Husbandry.SPOTTED)) {
            var coat = texture(swine.get());
            event.registerEntityRenderer(swine.get(), context -> new PigRenderer(context) {
                @Override public ResourceLocation getTextureLocation(Pig pig) { return coat; }
            });
        }
        for (var fowl : java.util.List.of(Husbandry.HEN, Husbandry.AIGAMO, Husbandry.DUCK, Husbandry.TURKEY,
                Husbandry.QUAIL, Husbandry.GUINEA_FOWL, Husbandry.PHEASANT)) {
            var plumage = texture(fowl.get());
            event.registerEntityRenderer(fowl.get(), context -> new ChickenRenderer(context) {
                @Override public ResourceLocation getTextureLocation(Chicken bird) { return plumage; }
            });
        }
    }

    private static ResourceLocation texture(EntityType<?> type) {
        return EntityType.getKey(type).withPrefix("textures/entity/").withSuffix(".png");
    }
}
