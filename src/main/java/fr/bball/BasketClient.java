package fr.bball;

import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "bball", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class BasketClient {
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
