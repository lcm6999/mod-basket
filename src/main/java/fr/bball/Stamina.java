package fr.bball;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Sprint en match : 15 % plus rapide, 8 s de base plus 2 s par niveau de stamina. */
@Mod.EventBusSubscriber(modid = "bball", value = Dist.CLIENT)
public class Stamina {
    private static final UUID FATIGUE = UUID.fromString("0a9b8c7d-6e5f-4a3b-8c1d-2e3f4a5b6c7d");
    private static final UUID ELAN = UUID.fromString("7c1d2e3f-4a5b-4c6d-8e9f-0a1b2c3d4e5f");
    private static int pause;  // ticks avant que la recharge commence
    private static float reste = 1f;
    private static boolean epuise;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        var mc = Minecraft.getInstance();
        var j = mc.player;
        if (e.phase != TickEvent.Phase.END || j == null || mc.isPaused()) return;
        var a = j.getAttribute(Attributes.MOVEMENT_SPEED);
        if (Reseau.score.mode() < 0) {
            reste = 1f;
            epuise = false;
        } else {
            int duree = 20 * (8 + 2 * Stats.client[Stats.STAMINA]);
            if (Stats.client[Stats.GRAND] > 0) duree /= 2;  // grand : deux fois moins d'endurance
            if (j.isSprinting() && !epuise) {
                reste -= 1f / duree;
                pause = 15;
            } else if (pause > 0) pause--;
            else reste += 1f / 80;  // recharge complète en 4 s
            reste = Math.max(0f, Math.min(1f, reste));
            if (reste == 0f) epuise = true;
            if (reste > 0.2f) epuise = false;
        }
        if (a == null) return;
        if (Reseau.score.mode() >= 0 && j.isSprinting() && !epuise) {
            if (a.getModifier(ELAN) == null)
                a.addTransientModifier(new AttributeModifier(ELAN, "bball_elan", 0.15,
                        AttributeModifier.Operation.MULTIPLY_TOTAL));
        } else a.removeModifier(ELAN);
        if (epuise) {  // annule le bonus du sprint : le joueur marche
            j.setSprinting(false);
            if (a.getModifier(FATIGUE) == null)
                a.addTransientModifier(new AttributeModifier(FATIGUE, "bball_fatigue", 1 / 1.3 - 1,
                        AttributeModifier.Operation.MULTIPLY_TOTAL));
        } else a.removeModifier(FATIGUE);
    }

    @SubscribeEvent
    public static void dessiner(RenderGuiEvent.Post e) {
        if (Reseau.score.mode() < 0) return;
        var g = e.getGuiGraphics();
        int x = g.guiWidth() / 2 - 91, y = g.guiHeight() - 54;
        g.drawString(Minecraft.getInstance().font, epuise ? "ÉPUISÉ" : "SPRINT", x, y - 11, 0xFFFFFFFF);
        g.fill(x - 1, y - 1, x + 82, y + 6, 0xAA000000);
        g.fill(x, y, x + (int) (81 * reste), y + 5,
                epuise ? 0xFFE0402A : reste < 0.35f ? 0xFFF0A020 : 0xFF35D05A);
    }
}
