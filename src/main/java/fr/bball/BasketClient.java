package fr.bball;

import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "bball", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class BasketClient {
    @SubscribeEvent
    public static void skinsDeBallon(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent e) {
        e.enqueueWork(() -> net.minecraft.client.renderer.item.ItemProperties.register(Basket.BALLON.get(),
                new net.minecraft.resources.ResourceLocation("bball", "skin"), (stack, level, entity, seed) -> {
                    int[] t = entity == null ? null : Tenues.CLIENT.get(entity.getUUID());
                    if (entity instanceof net.minecraft.world.entity.player.Player)
                        Tenues.dernierBallon = t == null ? 0 : t[1];
                    // ballon en vol ou au sol : il garde le skin du dernier porteur
                    return Tenues.dernierBallon / 10f;
                }));
    }

    @SubscribeEvent
    public static void rendus(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Basket.BALLON_LANCE.get(), BallonRenderer::new);
    }

    @SubscribeEvent
    public static void couches(EntityRenderersEvent.AddLayers e) {
        for (String skin : e.getSkins()) {
            if (e.getSkin(skin) instanceof PlayerRenderer r) r.addLayer(new CoucheMembres(r, skin.equals("slim")));
        }
    }
}
