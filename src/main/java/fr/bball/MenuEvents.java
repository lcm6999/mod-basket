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
    static final KeyMapping DRIBBLE = new KeyMapping("Dribbler (maintenir)", InputConstants.KEY_R, "Basket");
    static final KeyMapping DUNK = new KeyMapping("Dunk", InputConstants.KEY_V, "Basket");
    static final KeyMapping PASSE = new KeyMapping("Passe", InputConstants.KEY_G, "Basket");
    // touche A d'un clavier français (nommée Q par Minecraft)
    static final KeyMapping CONTRE = new KeyMapping("Contrer (lever les bras)", InputConstants.KEY_Q, "Basket");
    private static boolean aOuvrir = false;
    private static boolean dribblait = false;
    private static int attente = 0;

    /** Rouvre le menu une demi-seconde après, le temps que le serveur ramène le joueur. */
    static void ouvrirBientot() { attente = 10; }

    @SubscribeEvent
    public static void connexion(ClientPlayerNetworkEvent.LoggingIn e) { aOuvrir = Reglages.menuDemarrage; dribblait = false; attente = 0; Reseau.CLIENT.clear(); Reseau.DUNKS.clear(); Taille.CLIENT.clear(); Reseau.score = new Reseau.Score(0, 0, -1); }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.player == null) return;
        boolean dribble = mc.screen == null && DRIBBLE.isDown();
        if (dribble != dribblait) {
            dribblait = dribble;
            Reseau.CANAL.sendToServer(new Reseau.Dribble(mc.player.getUUID(), dribble));
        }
        if (PASSE.consumeClick() && mc.screen == null) Reseau.CANAL.sendToServer(new Reseau.Passer());
        if (CONTRE.consumeClick() && mc.screen == null) Reseau.CANAL.sendToServer(new Reseau.Lever());
        if (attente > 0 && mc.screen == null && --attente == 0) aOuvrir = true;
        boolean touche = TOUCHE.consumeClick();
        if ((aOuvrir || touche) && mc.screen == null) {
            aOuvrir = false;
            mc.setScreen(new MenuBasket());
        }
    }

    @Mod.EventBusSubscriber(modid = "bball", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class Touches {
        @SubscribeEvent
        public static void enregistrer(RegisterKeyMappingsEvent e) { e.register(TOUCHE); e.register(DRIBBLE); e.register(DUNK); e.register(PASSE); e.register(CONTRE); }
    }
}
