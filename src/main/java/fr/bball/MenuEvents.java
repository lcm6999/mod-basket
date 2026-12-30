package fr.bball;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "bball", value = Dist.CLIENT)
public class MenuEvents {
    static final KeyMapping TOUCHE = new KeyMapping("Menu basket", InputConstants.KEY_B, "Basket");
    private static boolean aOuvrir = false;

    @SubscribeEvent
    public static void connexion(ClientPlayerNetworkEvent.LoggingIn e) { aOuvrir = Reglages.menuDemarrage; }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.player == null) return;
        boolean touche = TOUCHE.consumeClick();
        if ((aOuvrir || touche) && mc.screen == null) {
            aOuvrir = false;
            mc.setScreen(new MenuBasket());
        }
    }

    @Mod.EventBusSubscriber(modid = "bball", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class Touches {
        @SubscribeEvent
        public static void enregistrer(RegisterKeyMappingsEvent e) { e.register(TOUCHE); }
    }
}
