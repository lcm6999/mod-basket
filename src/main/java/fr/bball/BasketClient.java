package fr.bball;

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
    public static void demarrage(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent e) {
        e.enqueueWork(AnimCorps::enregistrer);
    }
}
