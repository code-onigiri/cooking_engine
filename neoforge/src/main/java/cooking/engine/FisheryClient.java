package cooking.engine;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.CodRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.Cod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = "cooking_engine", value = Dist.CLIENT)
public final class FisheryClient {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        for (Fishery.Species fish : Fishery.SPECIES) {
            var skin = ResourceLocation.fromNamespaceAndPath("cooking_engine", "textures/entity/" + fish.name + ".png");
            event.<Cod>registerEntityRenderer(fish.type.get(), context -> new CodRenderer(context) {
                @Override public ResourceLocation getTextureLocation(Cod entity) { return skin; }
                @Override protected void scale(Cod entity, PoseStack pose, float partialTick) {
                    pose.scale(fish.size * fish.width, fish.size * fish.height, fish.size * fish.length);
                }
            });
        }
    }
}
