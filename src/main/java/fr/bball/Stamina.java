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

/** Endurance pendant un match : 5 s de sprint, plus 1 s par niveau de stamina. */
@Mod.EventBusSubscriber(modid = "bball", value = Dist.CLIENT)
public class Stamina {
    private static final UUID FATIGUE = UUID.fromString("0a9b8c7d-6e5f-4a3b-8c1d-2e3f4a5b6c7d");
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
            int duree = 20 * (5 + Stats.client[Stats.STAMINA]);
            if (j.isSprinting() && !epuise) reste -= 1f / duree;
            else reste += 1f / 100;  // recharge complète en 5 s
            reste = Math.max(0f, Math.min(1f, reste));
            if (reste == 0f) epuise = true;
            if (reste > 0.3f) epuise = false;
        }
        if (a == null) return;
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
        int x = g.guiWidth() / 2 - 91, y = g.guiHeight() - 52;
        g.fill(x - 1, y - 1, x + 82, y + 4, 0xAA000000);
        g.fill(x, y, x + (int) (81 * reste), y + 3, epuise ? 0xFFE0402A : 0xFF35D05A);
    }
}
